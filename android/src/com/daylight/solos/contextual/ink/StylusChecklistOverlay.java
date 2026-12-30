package com.daylight.solos.contextual.ink;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.daylight.solos.contextual.artifact.PrivacyModeController;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Full interactive Sol:OS Lined Checklist Notebook Modal overlay for Todoist on Daylight DC1.
 *
 * Wave 2 upgrades:
 * - Sacred Ink {@code SlipRoll} auto-persistence ({@code slip_roll_active.json} + 20-slip rolling history),
 *   auto-restore on re-open, and undoable Clear.
 * - 1-tap diagram re-assignment ({@code [-> Task #N]}), 1-tap Task <-> Diagram flip on both preview cards
 *   and canvas header pills, full inline task metadata toggles (checkbox, due, P1-P4, delete), and
 *   2-beat visual staging before commit.
 * - 100% off-main-thread OCR ({@link OcrPipeline#extractTasksAsync}) with task-only masked snapshots
 *   and clean Bitmap recycling.
 * - Calibrated Sol:OS grayscale tonal fills, architectural crop corner ticks, directional tether arrowheads,
 *   Wacom barrel-button clutch-erase, tap-to-zoom monochrome diagram lightbox, landscape-safe dynamic layout,
 *   and configurable {@code lineSpacingDp}.
 */
public final class StylusChecklistOverlay {

    // Official Sol:OS 8-bit grayscale palette (--os-0 .. --os-1000)
    private static final int OS_0 = 0xFFFFFFFF;
    private static final int OS_50 = 0xFFF7F7F7;
    private static final int OS_100 = 0xFFDCD5C9;
    private static final int OS_150 = 0xFFF5F5F5;
    private static final int OS_200 = 0xFFCCCCCC;
    private static final int OS_300 = 0xFF858585;
    private static final int OS_400 = 0xFF535353;
    private static final int OS_900 = 0xFF1A1A1A;
    private static final int SCRIM = 0x6B1A1A1A;
    private static final int TASK_FILL_WASH = 0x0A1A1A1A;
    private static final int DIAGRAM_FILL_WASH = 0x229D9D9E; // Brand gray wash (--os-brand-amber @ 13%)

    private static final String SLIP_ACTIVE_FILE = "slip_roll_active.json";
    private static final String SLIP_HISTORY_FILE = "slip_roll_history.json";
    private static final int MAX_SLIP_HISTORY = 20;
    private static final float DEFAULT_LINE_SPACING_DP = 42f;
    /** Timed palm-rejection window (Astra #224 P0-F): finger touch recovers after 1200ms without stylus activity. */
    public static final long PALM_REJECT_WINDOW_MS = 1200L;
    private static final int MOTION_FLAG_CANCELED = 0x20;

    public interface TodoistSubmitListener {
        void onTasksSubmitted(TodoistApiClient.BatchSubmissionReport report);
    }

    private static Handler sMainHandler;
    private static StylusChecklistOverlay sInstance;

    private static synchronized Handler mainHandler() {
        if (sMainHandler == null) {
            sMainHandler = new Handler(Looper.getMainLooper());
        }
        return sMainHandler;
    }

    private final Context appContext;
    private final WindowManager windowManager;
    private float density;
    private final float lineSpacingDp;
    private final Runnable onDismissCallback;
    private final TodoistSubmitListener submitListener;

    private FrameLayout rootScrim;
    private LinearLayout modalCard;
    private InkNotebookView notebookView;
    private ScrollView previewScroll;
    private FrameLayout lightboxLayer;
    private TextView statusBadge;
    private TextView stylusModeBadge;
    private TextView penBtn;
    private TextView eraserBtn;
    private TextView tagModeBtn;
    private TextView palmRejectBtn;
    private TextView recentSlipsBtn;
    private TextView convertBtn;
    private LinearLayout previewSection;
    private LinearLayout previewListContainer;
    private TextView previewSummaryText;
    private TextView sendTodoistBtn;
    private TextView shareFallbackBtn;

    private boolean isShowing = false;
    private boolean isStaged = false;
    private boolean cloudOcrConsentDismissed = false;
    private int draftGeneration = 0;
    private boolean eraserMode = false;
    private boolean palmRejectEnabled = true;
    private long lastStylusEventTimeMs = 0L;
    private String activeTagMode = null; // null = Auto, "task", "diagram"

    private StrokeClassifier.ClassificationResult lastClassification;
    private List<OcrPipeline.ParsedTask> lastParsedTasks = new ArrayList<>();
    private List<SpatialDiagramMatcher.DiagramAttachment> lastAttachments = new ArrayList<>();
    private final Map<String, Integer> manualDiagramAssignments = new HashMap<>();
    private final List<InkStroke> undoClearSnapshot = new ArrayList<>();
    private TodoistApiClient.BatchSubmissionReport lastReport;

    // -------------------------------------------------------------------------
    // Public Static Entrypoints (Contract for ShimEngineCoordinator)
    // -------------------------------------------------------------------------

    public static synchronized boolean isOpen() {
        return sInstance != null && sInstance.isShowing;
    }

    /**
     * Pure-Java timed palm-rejection check (Astra #224 P0-F): rejects finger touch while the
     * Wacom EMR stylus is hovering or within {@link #PALM_REJECT_WINDOW_MS} (1200ms) of the last
     * stylus hover/contact event, allowing natural finger recovery once the pen is lifted.
     */
    public static boolean shouldRejectFingerTouch(
            boolean palmRejectEnabled,
            boolean stylusHovering,
            long lastStylusEventTimeMs,
            long nowMs
    ) {
        if (!palmRejectEnabled) return false;
        if (stylusHovering) return true;
        if (lastStylusEventTimeMs <= 0L) return false;
        long elapsed = nowMs - lastStylusEventTimeMs;
        return elapsed >= 0L && elapsed < PALM_REJECT_WINDOW_MS;
    }

    public static synchronized boolean toggle(Context context, Runnable onDismiss) {
        if (isOpen()) {
            dismiss();
            return false;
        }
        open(context, onDismiss, null, DEFAULT_LINE_SPACING_DP);
        return true;
    }

    public static synchronized void open(Context context, Runnable onDismiss) {
        open(context, onDismiss, null, DEFAULT_LINE_SPACING_DP);
    }

    public static synchronized void open(
            Context context,
            Runnable onDismiss,
            TodoistSubmitListener submitListener
    ) {
        open(context, onDismiss, submitListener, DEFAULT_LINE_SPACING_DP);
    }

    public static synchronized void open(
            final Context context,
            final Runnable onDismiss,
            final TodoistSubmitListener submitListener,
            final float lineSpacingDp
    ) {
        if (context == null) return;
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler().post(new Runnable() {
                @Override
                public void run() {
                    open(context, onDismiss, submitListener, lineSpacingDp);
                }
            });
            return;
        }
        if (sInstance != null && sInstance.isShowing) {
            return;
        }
        float clampedSpacing = Math.max(32f, Math.min(56f, lineSpacingDp > 0f ? lineSpacingDp : DEFAULT_LINE_SPACING_DP));
        sInstance = new StylusChecklistOverlay(
                context.getApplicationContext(),
                onDismiss,
                submitListener,
                clampedSpacing
        );
        sInstance.showInternal();
    }

    public static synchronized void dismiss() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler().post(new Runnable() {
                @Override
                public void run() {
                    dismiss();
                }
            });
            return;
        }
        if (sInstance != null) {
            StylusChecklistOverlay inst = sInstance;
            sInstance = null;
            inst.dismissInternal();
        }
    }

    // -------------------------------------------------------------------------
    // Instance Construction & Overlay Lifecycle
    // -------------------------------------------------------------------------

    private StylusChecklistOverlay(
            Context context,
            Runnable onDismissCallback,
            TodoistSubmitListener submitListener,
            float lineSpacingDp
    ) {
        this.appContext = context;
        this.windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        this.density = dm.density > 0f ? dm.density : 1.5f;
        this.lineSpacingDp = lineSpacingDp;
        this.onDismissCallback = onDismissCallback;
        this.submitListener = submitListener;
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    private void showInternal() {
        rootScrim = new FrameLayout(appContext) {
            @Override
            public boolean dispatchKeyEvent(KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN
                        && event.getRepeatCount() == 0
                        && (event.getKeyCode() == KeyEvent.KEYCODE_BACK
                        || event.getKeyCode() == KeyEvent.KEYCODE_ESCAPE)) {
                    if (lightboxLayer != null && lightboxLayer.getVisibility() == View.VISIBLE) {
                        closeLightbox();
                        return true;
                    }
                    dismiss();
                    return true;
                }
                return super.dispatchKeyEvent(event);
            }

            @Override
            protected void onConfigurationChanged(Configuration newConfig) {
                super.onConfigurationChanged(newConfig);
                applyResponsiveModalDimensions();
            }
        };
        rootScrim.setBackgroundColor(SCRIM);
        rootScrim.setFocusableInTouchMode(true);
        rootScrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });

        modalCard = new LinearLayout(appContext);
        modalCard.setOrientation(LinearLayout.VERTICAL);
        modalCard.setBackground(makeRoundedBg(OS_0, OS_900, dp(2), dp(20)));
        modalCard.setClickable(true);
        modalCard.setPadding(dp(14), dp(12), dp(14), dp(12));

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        cardLp.gravity = Gravity.CENTER;
        rootScrim.addView(modalCard, cardLp);

        buildHeader();
        buildToolbar();
        buildNotebookCanvas();
        buildPreviewSection();
        buildFooterActions();
        buildLightboxLayer();
        applyResponsiveModalDimensions();

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT
        );
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;

        try {
            windowManager.addView(rootScrim, lp);
            isShowing = true;
            rootScrim.requestFocus();

            // Restore Sacred Ink SlipRoll draft if any unsent strokes exist
            int restored = restoreActiveSlipDraft();
            if (restored > 0) {
                statusBadge.setText("Restored draft (" + restored + " strokes) · Paper never evaporates");
            }
            updateRecentSlipsButton();

            // Automatically drain any pending offline Todoist outbox if a token is configured
            if (!TodoistApiClient.getApiToken(appContext).isEmpty()
                    && TodoistApiClient.getPendingOutboxCount(appContext) > 0) {
                TodoistApiClient.drainPendingOutboxAsync(appContext, new TodoistApiClient.Callback() {
                    @Override
                    public void onComplete(TodoistApiClient.BatchSubmissionReport report) {
                        if (report != null && !report.results.isEmpty() && statusBadge != null) {
                            statusBadge.setText(report.summary);
                        }
                    }
                });
            }

            modalCard.setAlpha(0f);
            modalCard.setScaleX(0.97f);
            modalCard.setScaleY(0.97f);
            modalCard.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(140)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        } catch (Exception e) {
            isShowing = false;
            Toast.makeText(
                    appContext,
                    "Overlay permission required for Ink Checklist",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void applyResponsiveModalDimensions() {
        if (modalCard == null) return;
        DisplayMetrics dm = appContext.getResources().getDisplayMetrics();
        if (dm.density > 0f) {
            density = dm.density;
        }
        boolean landscape = dm.widthPixels > dm.heightPixels;
        int marginX = dp(landscape ? 24 : 20);
        int marginY = dp(landscape ? 18 : 28);
        int maxCardW = Math.min(dm.widthPixels - marginX, dp(landscape ? 860 : 680));
        int maxCardH = Math.min(dm.heightPixels - marginY, dp(landscape ? 660 : 860));

        FrameLayout.LayoutParams cardLp = (FrameLayout.LayoutParams) modalCard.getLayoutParams();
        if (cardLp == null) {
            cardLp = new FrameLayout.LayoutParams(maxCardW, maxCardH);
        } else {
            cardLp.width = maxCardW;
            cardLp.height = maxCardH;
        }
        cardLp.gravity = Gravity.CENTER;
        modalCard.setLayoutParams(cardLp);

        if (previewScroll != null) {
            ViewGroup.LayoutParams pLp = previewScroll.getLayoutParams();
            if (pLp != null) {
                pLp.height = dp(landscape ? 132 : 190);
                previewScroll.setLayoutParams(pLp);
            }
        }
    }

    private void dismissInternal() {
        if (!isShowing) return;
        isShowing = false;
        OcrPipeline.cancelPendingAsync();
        saveActiveSlipDraft(); // Sacred Ink: always persist before dismiss
        recycleAttachmentBitmaps();
        try {
            if (rootScrim != null && rootScrim.isAttachedToWindow()) {
                windowManager.removeViewImmediate(rootScrim);
            }
        } catch (Exception ignored) {
        }
        rootScrim = null;
        if (onDismissCallback != null) {
            onDismissCallback.run();
        }
    }

    private void recycleAttachmentBitmaps() {
        for (SpatialDiagramMatcher.DiagramAttachment att : lastAttachments) {
            if (att != null) {
                att.recycleBitmap();
            }
        }
    }

    // -------------------------------------------------------------------------
    // UI Construction (Sol:OS Grayscale Design System)
    // -------------------------------------------------------------------------

    private void buildHeader() {
        LinearLayout header = new LinearLayout(appContext);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(8));

        LinearLayout titleCol = new LinearLayout(appContext);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView eyebrow = new TextView(appContext);
        eyebrow.setText("TODOIST · WACOM EMR NOTEBOOK");
        eyebrow.setTextColor(OS_400);
        eyebrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        eyebrow.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        eyebrow.setLetterSpacing(0.08f);
        titleCol.addView(eyebrow);

        TextView title = new TextView(appContext);
        title.setText("Ink Checklist & Sketch Capture");
        title.setTextColor(OS_900);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        titleCol.addView(title);

        header.addView(titleCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        stylusModeBadge = makePillText("EMR Ready", OS_50, OS_400, OS_100);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.rightMargin = dp(8);
        header.addView(stylusModeBadge, badgeLp);

        TextView closeBtn = makeActionChip("×", false);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        closeBtn.setPadding(dp(12), dp(4), dp(12), dp(4));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        header.addView(closeBtn);

        modalCard.addView(header);
    }

    private void buildToolbar() {
        HorizontalScrollView hsv = new HorizontalScrollView(appContext);
        hsv.setHorizontalScrollBarEnabled(false);

        LinearLayout row = new LinearLayout(appContext);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(2), 0, dp(8));

        penBtn = makeActionChip("Pen", true);
        penBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                eraserMode = false;
                refreshToolbarState();
            }
        });
        addChipWithMargin(row, penBtn);

        eraserBtn = makeActionChip("Eraser", false);
        eraserBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                eraserMode = true;
                refreshToolbarState();
            }
        });
        addChipWithMargin(row, eraserBtn);

        tagModeBtn = makeActionChip("Tag: Auto", false);
        tagModeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (activeTagMode == null) {
                    activeTagMode = InkStroke.TAG_TASK;
                } else if (InkStroke.TAG_TASK.equals(activeTagMode)) {
                    activeTagMode = InkStroke.TAG_DIAGRAM;
                } else {
                    activeTagMode = null;
                }
                refreshToolbarState();
            }
        });
        addChipWithMargin(row, tagModeBtn);

        palmRejectBtn = makeActionChip("Palm Reject: On", true);
        palmRejectBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                palmRejectEnabled = !palmRejectEnabled;
                refreshToolbarState();
            }
        });
        addChipWithMargin(row, palmRejectBtn);

        TextView undoBtn = makeActionChip("Undo", false);
        undoBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (notebookView.getStrokes().isEmpty() && !undoClearSnapshot.isEmpty()) {
                    notebookView.replaceStrokes(undoClearSnapshot);
                    undoClearSnapshot.clear();
                    statusBadge.setText("Recovered cleared ink slip");
                } else {
                    notebookView.undoLastStroke();
                }
                hidePreview();
                saveActiveSlipDraft();
                updateStatusSummary();
            }
        });
        addChipWithMargin(row, undoBtn);

        TextView clearBtn = makeActionChip("Clear", false);
        clearBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<InkStroke> existing = notebookView.getStrokes();
                if (!existing.isEmpty()) {
                    undoClearSnapshot.clear();
                    undoClearSnapshot.addAll(existing);
                    archiveSlipToHistory(existing, "Cleared draft");
                }
                notebookView.clearAll();
                manualDiagramAssignments.clear();
                hidePreview();
                saveActiveSlipDraft();
                updateRecentSlipsButton();
                statusBadge.setText("Cleared · tap Undo or Recent Slips to recover");
            }
        });
        addChipWithMargin(row, clearBtn);

        recentSlipsBtn = makeActionChip("Recent Slips", false);
        recentSlipsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                restoreMostRecentHistorySlip();
            }
        });
        addChipWithMargin(row, recentSlipsBtn);

        TextView sample1Btn = makeActionChip("Sample: Desk Lamp + Sprint", false);
        sample1Btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                manualDiagramAssignments.clear();
                notebookView.loadSampleNote(1);
                saveActiveSlipDraft();
                runAnalysisAndPreview();
            }
        });
        addChipWithMargin(row, sample1Btn);

        TextView sample2Btn = makeActionChip("Sample: Studio Spec", false);
        sample2Btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                manualDiagramAssignments.clear();
                notebookView.loadSampleNote(2);
                saveActiveSlipDraft();
                runAnalysisAndPreview();
            }
        });
        addChipWithMargin(row, sample2Btn);

        hsv.addView(row);
        modalCard.addView(hsv);
        refreshToolbarState();
    }

    private void buildNotebookCanvas() {
        FrameLayout canvasWrap = new FrameLayout(appContext);
        canvasWrap.setBackground(makeRoundedBg(OS_0, OS_200, dp(1), dp(12)));
        canvasWrap.setPadding(dp(1), dp(1), dp(1), dp(1));

        notebookView = new InkNotebookView(appContext);
        canvasWrap.addView(notebookView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        statusBadge = makePillText("Write tasks on left · sketch diagrams beside or below", OS_50, OS_400, OS_100);
        FrameLayout.LayoutParams stLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.gravity = Gravity.BOTTOM | Gravity.START;
        stLp.setMargins(dp(10), 0, dp(10), dp(8));
        canvasWrap.addView(statusBadge, stLp);

        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f);
        wrapLp.bottomMargin = dp(8);
        modalCard.addView(canvasWrap, wrapLp);
    }

    private void buildPreviewSection() {
        previewSection = new LinearLayout(appContext);
        previewSection.setOrientation(LinearLayout.VERTICAL);
        previewSection.setBackground(makeRoundedBg(OS_50, OS_100, dp(1), dp(12)));
        previewSection.setPadding(dp(10), dp(8), dp(10), dp(8));
        previewSection.setVisibility(View.GONE);

        previewSummaryText = new TextView(appContext);
        previewSummaryText.setTextColor(OS_900);
        previewSummaryText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        previewSummaryText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        previewSummaryText.setPadding(0, 0, 0, dp(6));
        previewSection.addView(previewSummaryText);

        previewScroll = new ScrollView(appContext);
        previewListContainer = new LinearLayout(appContext);
        previewListContainer.setOrientation(LinearLayout.VERTICAL);
        previewScroll.addView(previewListContainer);

        previewSection.addView(previewScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(190)));

        LinearLayout.LayoutParams secLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        secLp.bottomMargin = dp(8);
        modalCard.addView(previewSection, secLp);
    }

    private void buildFooterActions() {
        LinearLayout footer = new LinearLayout(appContext);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);

        shareFallbackBtn = makeActionChip("Share + PNGs", false);
        shareFallbackBtn.setVisibility(View.GONE);
        shareFallbackBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (lastReport != null && !lastReport.results.isEmpty()) {
                    TodoistApiClient.launchTodoistShareFallback(appContext, lastReport.results);
                }
            }
        });
        LinearLayout.LayoutParams shareLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        shareLp.rightMargin = dp(8);
        footer.addView(shareFallbackBtn, shareLp);

        View spacer = new View(appContext);
        footer.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        convertBtn = makeActionChip("Stage & Preview", false);
        convertBtn.setPadding(dp(12), dp(9), dp(12), dp(9));
        convertBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runAnalysisAndPreview();
            }
        });
        LinearLayout.LayoutParams convLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        convLp.rightMargin = dp(8);
        footer.addView(convertBtn, convLp);

        sendTodoistBtn = makeActionChip("Stage & Send to Todoist", true);
        sendTodoistBtn.setPadding(dp(15), dp(9), dp(15), dp(9));
        sendTodoistBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Two-beat visual staging: always stage & show editable preview before sending
                if (!isStaged || lastParsedTasks.isEmpty()) {
                    runAnalysisAndPreview();
                } else {
                    dispatchToTodoist();
                }
            }
        });
        footer.addView(sendTodoistBtn);

        modalCard.addView(footer);
    }

    private void buildLightboxLayer() {
        lightboxLayer = new FrameLayout(appContext);
        lightboxLayer.setBackgroundColor(0xA6121212);
        lightboxLayer.setVisibility(View.GONE);
        lightboxLayer.setClickable(true);
        lightboxLayer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeLightbox();
            }
        });
        rootScrim.addView(lightboxLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
    }

    private void openDiagramLightbox(SpatialDiagramMatcher.DiagramAttachment att) {
        if (lightboxLayer == null || att == null || att.previewBitmap == null || att.previewBitmap.isRecycled()) {
            return;
        }
        lightboxLayer.removeAllViews();

        LinearLayout box = new LinearLayout(appContext);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(makeRoundedBg(OS_0, OS_900, dp(2), dp(16)));
        box.setPadding(dp(14), dp(12), dp(14), dp(14));
        box.setClickable(true);

        LinearLayout hdr = new LinearLayout(appContext);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(0, 0, 0, dp(8));

        TextView lbl = new TextView(appContext);
        String targetStr = att.matchedTaskIndex >= 0
                ? ("Attached to Task #" + (att.matchedTaskIndex + 1) + " · " + Math.round(att.distancePx) + "px")
                : "Unattached sketch";
        lbl.setText(att.label + "\n" + targetStr + " · " + att.widthPx + "×" + att.heightPx + "px PNG");
        lbl.setTextColor(OS_900);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        lbl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hdr.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView closeX = makeActionChip("×", false);
        closeX.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeLightbox();
            }
        });
        hdr.addView(closeX);
        box.addView(hdr);

        ImageView fullImg = new ImageView(appContext);
        fullImg.setImageBitmap(att.previewBitmap);
        fullImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        fullImg.setBackground(makeRoundedBg(OS_0, OS_100, dp(1), dp(8)));
        box.addView(fullImg, new LinearLayout.LayoutParams(dp(340), dp(240)));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        lightboxLayer.addView(box, lp);
        lightboxLayer.setVisibility(View.VISIBLE);
    }

    private void closeLightbox() {
        if (lightboxLayer != null) {
            lightboxLayer.setVisibility(View.GONE);
            lightboxLayer.removeAllViews();
        }
    }

    // -------------------------------------------------------------------------
    // Analysis, Off-Main-Thread OCR, Re-Assignment & Todoist Dispatch
    // -------------------------------------------------------------------------

    private void runAnalysisAndPreview() {
        List<InkStroke> strokes = notebookView.getStrokes();
        if (strokes.isEmpty()) {
            statusBadge.setText("Draw tasks or tap a Sample button first");
            return;
        }

        // Recycle previous preview bitmaps before allocating new crops (P2-2)
        recycleAttachmentBitmaps();

        float lineSpacingPx = notebookView.getLineSpacingPx();
        lastClassification = StrokeClassifier.classify(
                strokes,
                lineSpacingPx,
                notebookView.getCheckboxMarginX()
        );

        // Instant local task extraction (<4ms on UI thread)
        lastParsedTasks = new ArrayList<>(OcrPipeline.extractTasksLocal(lastClassification));

        // Crop diagrams IN-MEMORY during staging (outputDir = null prevents orphaned disk PNGs!)
        float maxAttachDistPx = Math.max(
                SpatialDiagramMatcher.DEFAULT_MAX_ATTACH_DISTANCE_PX,
                SpatialDiagramMatcher.DEFAULT_MAX_ATTACH_DISTANCE_PX * density / 1.5f
        );
        lastAttachments = new ArrayList<>(SpatialDiagramMatcher.matchAndCrop(
                lastClassification.taskLines,
                lastClassification.diagrams,
                dp(12),
                null,
                lineSpacingPx,
                maxAttachDistPx
        ));

        // Re-apply any human manual diagram->task overrides if still in range
        for (SpatialDiagramMatcher.DiagramAttachment att : lastAttachments) {
            Integer overrideIdx = manualDiagramAssignments.get(att.diagramId);
            if (overrideIdx != null && overrideIdx >= -1 && overrideIdx < lastParsedTasks.size()) {
                att.rebindToTask(overrideIdx, lastClassification.taskLines);
            }
        }

        // If only diagrams were sketched, create an editable container task
        if (lastParsedTasks.isEmpty() && !lastAttachments.isEmpty()) {
            lastParsedTasks.add(new OcrPipeline.ParsedTask(
                    0, "Ink diagram note", "", 4, false, "Sol:OS Local Ink OCR", 1.0f, new RectF()
            ));
            for (SpatialDiagramMatcher.DiagramAttachment att : lastAttachments) {
                att.matchedTaskIndex = 0;
            }
        }

        isStaged = !lastParsedTasks.isEmpty();
        cloudOcrConsentDismissed = false;
        notebookView.setAnalysisOverlay(lastClassification, lastAttachments);
        populatePreviewCards(false);
        updateStatusSummary();
        updatePrimaryCtaLabel();
    }

    private void runApprovedCloudOcrRefinement() {
        if (lastClassification == null || lastClassification.taskLines.isEmpty()) return;
        PrivacyModeController privacy = PrivacyModeController.getInstance(appContext);
        if (!privacy.isCloudAllowed() || !OcrPipeline.hasCloudOcrConfigured(appContext)) {
            statusBadge.setText("Local-First Strict active · Cloud OCR blocked");
            populatePreviewCards(false);
            return;
        }
        cloudOcrConsentDismissed = true;
        Bitmap taskOnlyBmp = OcrPipeline.renderTaskOnlyOcrBitmap(
                lastClassification.taskLines,
                notebookView.getWidth(),
                notebookView.getHeight(),
                density
        );
        populatePreviewCards(true);
        OcrPipeline.extractTasksAsync(appContext, taskOnlyBmp, lastClassification, true,
                new OcrPipeline.AsyncOcrCallback() {
                    @Override
                    public void onOcrComplete(
                            List<OcrPipeline.ParsedTask> tasks,
                            String providerName,
                            boolean usedCloudOcr
                    ) {
                        if (!isShowing || !isStaged) return;
                        if (usedCloudOcr && tasks != null && !tasks.isEmpty()) {
                            lastParsedTasks = new ArrayList<>(tasks);
                            populatePreviewCards(false);
                            updateStatusSummary();
                            updatePrimaryCtaLabel();
                        } else {
                            populatePreviewCards(false);
                        }
                    }
                });
    }

    private void populatePreviewCards(boolean refiningCloudOcr) {
        previewListContainer.removeAllViews();
        if (lastParsedTasks.isEmpty() && lastAttachments.isEmpty()) {
            previewSection.setVisibility(View.GONE);
            return;
        }

        Map<Integer, List<SpatialDiagramMatcher.DiagramAttachment>> byTask = new HashMap<>();
        List<SpatialDiagramMatcher.DiagramAttachment> unattached = new ArrayList<>();
        for (SpatialDiagramMatcher.DiagramAttachment att : lastAttachments) {
            if (att.matchedTaskIndex < 0) {
                unattached.add(att);
                continue;
            }
            List<SpatialDiagramMatcher.DiagramAttachment> list = byTask.get(att.matchedTaskIndex);
            if (list == null) {
                list = new ArrayList<>();
                byTask.put(att.matchedTaskIndex, list);
            }
            list.add(att);
        }

        String provider = lastParsedTasks.isEmpty() ? "Local" : lastParsedTasks.get(0).providerName;
        String suffix = refiningCloudOcr ? " · REFINING GEMINI OCR..." : "";
        previewSummaryText.setText(String.format(
                Locale.US,
                "STAGED: %d TASK(S) · %d DIAGRAM(S) · %s%s",
                lastParsedTasks.size(),
                lastAttachments.size(),
                provider.toUpperCase(Locale.US),
                suffix
        ));

        // Per-action Nutrition Consent bar for Cloud AI Vision OCR (never auto-sends strokes!)
        PrivacyModeController privacy = PrivacyModeController.getInstance(appContext);
        if (!refiningCloudOcr
                && !cloudOcrConsentDismissed
                && privacy.isCloudAllowed()
                && OcrPipeline.hasCloudOcrConfigured(appContext)
                && lastClassification != null
                && !lastClassification.taskLines.isEmpty()) {
            LinearLayout consentBar = new LinearLayout(appContext);
            consentBar.setOrientation(LinearLayout.HORIZONTAL);
            consentBar.setGravity(Gravity.CENTER_VERTICAL);
            consentBar.setBackground(makeRoundedBg(OS_0, OS_900, dp(1), dp(8)));
            consentBar.setPadding(dp(8), dp(6), dp(8), dp(6));

            TextView consentLabel = new TextView(appContext);
            consentLabel.setText("Send task strokes to Gemini Vision?");
            consentLabel.setTextColor(OS_900);
            consentLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            consentLabel.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            consentBar.addView(consentLabel, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView allowBtn = makeActionChip("Allow Once", true);
            allowBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    runApprovedCloudOcrRefinement();
                }
            });
            LinearLayout.LayoutParams allowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            allowLp.rightMargin = dp(6);
            consentBar.addView(allowBtn, allowLp);

            TextView stayBtn = makeActionChip("Stay Local", false);
            stayBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cloudOcrConsentDismissed = true;
                    OcrPipeline.evaluateCloudOcrGate(
                            PrivacyModeController.getInstance(appContext),
                            false,
                            lastClassification != null ? lastClassification.taskLines.size() : 0
                    );
                    if (statusBadge != null) {
                        statusBadge.setText("Stayed local · On-device ink staging");
                    }
                    populatePreviewCards(false);
                }
            });
            consentBar.addView(stayBtn);

            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            barLp.bottomMargin = dp(6);
            previewListContainer.addView(consentBar, barLp);
        }

        for (int tIdx = 0; tIdx < lastParsedTasks.size(); tIdx++) {
            final OcrPipeline.ParsedTask task = lastParsedTasks.get(tIdx);
            final LinearLayout card = new LinearLayout(appContext);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(makeRoundedBg(OS_0, OS_100, dp(1), dp(10)));
            card.setPadding(dp(8), dp(7), dp(8), dp(7));

            LinearLayout topRow = new LinearLayout(appContext);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            // Interactive checkbox toggle
            final TextView checkBadge = makePillText(
                    (task.completed ? "[✓] #" : "[ ] #") + (task.lineIndex + 1),
                    task.completed ? OS_900 : OS_150,
                    task.completed ? OS_0 : OS_900,
                    OS_200
            );
            checkBadge.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    task.completed = !task.completed;
                    populatePreviewCards(false);
                }
            });
            LinearLayout.LayoutParams idxLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            idxLp.rightMargin = dp(6);
            topRow.addView(checkBadge, idxLp);

            EditText titleInput = new EditText(appContext);
            titleInput.setText(task.title);
            titleInput.setTextColor(OS_900);
            titleInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            titleInput.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            titleInput.setBackground(null);
            titleInput.setPadding(0, dp(2), 0, dp(2));
            titleInput.setSingleLine(true);
            titleInput.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    task.title = s != null ? s.toString().trim() : "";
                }
            });
            topRow.addView(titleInput, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            // 1-tap Due cycle pill
            String dueText = (task.dueString == null || task.dueString.isEmpty()) ? "No Due" : task.dueString;
            TextView duePill = makePillText(dueText, OS_150, OS_400, OS_100);
            duePill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    task.dueString = nextDueOption(task.dueString);
                    populatePreviewCards(false);
                }
            });
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.leftMargin = dp(4);
            topRow.addView(duePill, dlp);

            // 1-tap Priority cycle pill (P1..P4)
            TextView prioPill = makePillText(
                    "P" + task.priority,
                    task.priority < 4 ? OS_900 : OS_150,
                    task.priority < 4 ? OS_0 : OS_400,
                    task.priority < 4 ? OS_900 : OS_100
            );
            prioPill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    task.priority = (task.priority % 4) + 1;
                    populatePreviewCards(false);
                }
            });
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.leftMargin = dp(4);
            topRow.addView(prioPill, plp);

            // 1-tap Flip Task -> Sketch
            TextView flipBtn = makePillText("⇄ Sketch", OS_50, OS_400, OS_200);
            flipBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    flipTaskLineToDiagram(task.lineIndex);
                }
            });
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.leftMargin = dp(4);
            topRow.addView(flipBtn, flp);

            // 1-tap Delete row
            TextView delBtn = makePillText("×", OS_50, OS_400, OS_200);
            delBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    deleteStagedTask(task.lineIndex);
                }
            });
            LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            xlp.leftMargin = dp(4);
            topRow.addView(delBtn, xlp);

            card.addView(topRow);

            List<SpatialDiagramMatcher.DiagramAttachment> taskAtts = byTask.get(task.lineIndex);
            if (taskAtts != null && !taskAtts.isEmpty()) {
                addAttachmentRowToCard(card, taskAtts);
            }

            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.bottomMargin = dp(6);
            previewListContainer.addView(card, cLp);
        }

        if (!unattached.isEmpty()) {
            LinearLayout unCard = new LinearLayout(appContext);
            unCard.setOrientation(LinearLayout.VERTICAL);
            unCard.setBackground(makeRoundedBg(OS_0, OS_200, dp(1), dp(10)));
            unCard.setPadding(dp(8), dp(6), dp(8), dp(6));
            TextView hdr = new TextView(appContext);
            hdr.setText("UNATTACHED SKETCHES (tap → Task to attach)");
            hdr.setTextColor(OS_400);
            hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            hdr.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            unCard.addView(hdr);
            addAttachmentRowToCard(unCard, unattached);
            previewListContainer.addView(unCard);
        }

        previewSection.setVisibility(View.VISIBLE);
    }

    private void addAttachmentRowToCard(
            LinearLayout card,
            List<SpatialDiagramMatcher.DiagramAttachment> atts
    ) {
        HorizontalScrollView hsv = new HorizontalScrollView(appContext);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout attRow = new LinearLayout(appContext);
        attRow.setOrientation(LinearLayout.HORIZONTAL);
        attRow.setGravity(Gravity.CENTER_VERTICAL);
        attRow.setPadding(0, dp(6), 0, 0);

        for (final SpatialDiagramMatcher.DiagramAttachment att : atts) {
            LinearLayout thumbBox = new LinearLayout(appContext);
            thumbBox.setOrientation(LinearLayout.HORIZONTAL);
            thumbBox.setGravity(Gravity.CENTER_VERTICAL);
            thumbBox.setBackground(makeRoundedBg(OS_50, OS_200, dp(1), dp(8)));
            thumbBox.setPadding(dp(6), dp(4), dp(8), dp(4));

            if (att.previewBitmap != null && !att.previewBitmap.isRecycled()) {
                ImageView iv = new ImageView(appContext);
                iv.setImageBitmap(att.previewBitmap);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iv.setBackground(makeRoundedBg(OS_0, OS_100, dp(1), dp(4)));
                iv.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openDiagramLightbox(att);
                    }
                });
                LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(58), dp(42));
                ivLp.rightMargin = dp(8);
                thumbBox.addView(iv, ivLp);
            }

            LinearLayout metaCol = new LinearLayout(appContext);
            metaCol.setOrientation(LinearLayout.VERTICAL);

            TextView attMeta = new TextView(appContext);
            attMeta.setText(String.format(
                    Locale.US,
                    "%s · %.0fpx",
                    att.label,
                    att.distancePx
            ));
            attMeta.setTextColor(OS_900);
            attMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            attMeta.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            metaCol.addView(attMeta);

            LinearLayout actions = new LinearLayout(appContext);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setPadding(0, dp(3), 0, 0);

            String targetLbl = att.matchedTaskIndex >= 0
                    ? ("→ Task #" + (att.matchedTaskIndex + 1) + " ▾")
                    : "→ Attach ▾";
            TextView reassignPill = makePillText(targetLbl, OS_900, OS_0, OS_900);
            reassignPill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cycleDiagramTaskAssignment(att);
                }
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.rightMargin = dp(4);
            actions.addView(reassignPill, rlp);

            TextView flipToTaskPill = makePillText("⇄ Task", OS_0, OS_400, OS_200);
            flipToTaskPill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    flipDiagramToTask(att.diagramIndex);
                }
            });
            actions.addView(flipToTaskPill);

            metaCol.addView(actions);
            thumbBox.addView(metaCol);

            LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tbLp.rightMargin = dp(8);
            attRow.addView(thumbBox, tbLp);
        }

        hsv.addView(attRow);
        card.addView(hsv);
    }

    private void cycleDiagramTaskAssignment(SpatialDiagramMatcher.DiagramAttachment att) {
        if (att == null || lastClassification == null) return;
        int taskCount = lastParsedTasks.size();
        int nextIdx;
        if (taskCount == 0) {
            nextIdx = -1;
        } else if (att.matchedTaskIndex < 0) {
            nextIdx = lastParsedTasks.get(0).lineIndex;
        } else {
            int pos = -1;
            for (int i = 0; i < taskCount; i++) {
                if (lastParsedTasks.get(i).lineIndex == att.matchedTaskIndex) {
                    pos = i;
                    break;
                }
            }
            if (pos >= 0 && pos + 1 < taskCount) {
                nextIdx = lastParsedTasks.get(pos + 1).lineIndex;
            } else {
                nextIdx = -1; // cycle to Unattached
            }
        }
        manualDiagramAssignments.put(att.diagramId, nextIdx);
        att.rebindToTask(nextIdx, lastClassification.taskLines);
        notebookView.invalidate();
        populatePreviewCards(false);
        saveActiveSlipDraft();
    }

    private void flipTaskLineToDiagram(int lineIndex) {
        if (lastClassification == null) return;
        for (StrokeClassifier.TaskLineCluster tc : lastClassification.taskLines) {
            if (tc.lineIndex == lineIndex) {
                StrokeClassifier.applyManualTagToStrokes(tc.strokes, InkStroke.TAG_DIAGRAM);
                saveActiveSlipDraft();
                runAnalysisAndPreview();
                return;
            }
        }
    }

    private void flipDiagramToTask(int diagramIndex) {
        if (lastClassification == null) return;
        for (StrokeClassifier.DiagramCluster dc : lastClassification.diagrams) {
            if (dc.diagramIndex == diagramIndex) {
                StrokeClassifier.applyManualTagToStrokes(dc.strokes, InkStroke.TAG_TASK);
                manualDiagramAssignments.remove(dc.id);
                saveActiveSlipDraft();
                runAnalysisAndPreview();
                return;
            }
        }
    }

    private void deleteStagedTask(int lineIndex) {
        for (int i = lastParsedTasks.size() - 1; i >= 0; i--) {
            if (lastParsedTasks.get(i).lineIndex == lineIndex) {
                lastParsedTasks.remove(i);
                break;
            }
        }
        for (SpatialDiagramMatcher.DiagramAttachment att : lastAttachments) {
            if (att.matchedTaskIndex == lineIndex) {
                int fallback = lastParsedTasks.isEmpty() ? -1 : lastParsedTasks.get(0).lineIndex;
                att.rebindToTask(fallback, lastClassification != null ? lastClassification.taskLines : null);
            }
        }
        notebookView.invalidate();
        populatePreviewCards(false);
        updatePrimaryCtaLabel();
    }

    private static String nextDueOption(String current) {
        if (current == null || current.isEmpty()) return "Today";
        if ("Today".equalsIgnoreCase(current)) return "Tomorrow";
        if ("Tomorrow".equalsIgnoreCase(current)) return "Next Week";
        return "";
    }

    private void dispatchToTodoist() {
        Map<Integer, List<SpatialDiagramMatcher.DiagramAttachment>> byTask = new HashMap<>();
        for (SpatialDiagramMatcher.DiagramAttachment att : lastAttachments) {
            if (att.matchedTaskIndex < 0) continue;
            List<SpatialDiagramMatcher.DiagramAttachment> list = byTask.get(att.matchedTaskIndex);
            if (list == null) {
                list = new ArrayList<>();
                byTask.put(att.matchedTaskIndex, list);
            }
            list.add(att);
        }

        List<TodoistApiClient.TaskSubmission> submissions = new ArrayList<>();
        for (OcrPipeline.ParsedTask t : lastParsedTasks) {
            if (t.title == null || t.title.trim().isEmpty()) continue;
            List<SpatialDiagramMatcher.DiagramAttachment> atts = byTask.get(t.lineIndex);
            submissions.add(new TodoistApiClient.TaskSubmission(t, atts));
        }

        if (submissions.isEmpty()) return;

        sendTodoistBtn.setText("Sending...");
        sendTodoistBtn.setEnabled(false);
        final int submittedDraftGeneration = draftGeneration;
        final List<InkStroke> submittedStrokesSnapshot = new ArrayList<>(notebookView.getStrokes());

        TodoistApiClient.submitTasksAsync(appContext, submissions, new TodoistApiClient.Callback() {
            @Override
            public void onComplete(TodoistApiClient.BatchSubmissionReport report) {
                lastReport = report;
                sendTodoistBtn.setEnabled(true);
                sendTodoistBtn.setText("Sent ✓");
                previewSummaryText.setText(report.summary);
                statusBadge.setText(report.summary);
                shareFallbackBtn.setVisibility(report.syncedOnline ? View.GONE : View.VISIBLE);

                // Archive committed slip to history; ONLY clear active draft if no newer strokes were drawn!
                archiveSlipToHistory(submittedStrokesSnapshot, "Sent (" + report.results.size() + " tasks)");
                if (draftGeneration == submittedDraftGeneration) {
                    clearActiveSlipFile();
                }
                updateRecentSlipsButton();

                Toast.makeText(appContext, report.summary, Toast.LENGTH_LONG).show();
                if (submitListener != null) {
                    submitListener.onTasksSubmitted(report);
                }
            }
        });
    }

    private void hidePreview() {
        isStaged = false;
        OcrPipeline.cancelPendingAsync();
        recycleAttachmentBitmaps();
        lastClassification = null;
        lastParsedTasks.clear();
        lastAttachments.clear();
        lastReport = null;
        if (notebookView != null) {
            notebookView.clearAnalysisOverlay();
        }
        if (previewSection != null) {
            previewSection.setVisibility(View.GONE);
        }
        if (shareFallbackBtn != null) {
            shareFallbackBtn.setVisibility(View.GONE);
        }
        updatePrimaryCtaLabel();
    }

    private void updatePrimaryCtaLabel() {
        if (sendTodoistBtn == null) return;
        if (isStaged && !lastParsedTasks.isEmpty()) {
            sendTodoistBtn.setText("Confirm & Send " + lastParsedTasks.size() + " Task"
                    + (lastParsedTasks.size() == 1 ? "" : "s") + " →");
        } else {
            sendTodoistBtn.setText("Stage & Send to Todoist");
        }
    }

    private void refreshToolbarState() {
        styleChip(penBtn, !eraserMode);
        styleChip(eraserBtn, eraserMode);
        if (activeTagMode == null) {
            tagModeBtn.setText("Tag: Auto");
            styleChip(tagModeBtn, false);
        } else if (InkStroke.TAG_TASK.equals(activeTagMode)) {
            tagModeBtn.setText("Tag: Task");
            styleChip(tagModeBtn, true);
        } else {
            tagModeBtn.setText("Tag: Sketch");
            styleChip(tagModeBtn, true);
        }
        palmRejectBtn.setText(palmRejectEnabled ? "Palm Reject: On" : "Palm Reject: Off");
        styleChip(palmRejectBtn, palmRejectEnabled);
    }

    private void updateStatusSummary() {
        if (statusBadge == null || notebookView == null) return;
        int count = notebookView.getStrokes().size();
        if (count == 0) {
            statusBadge.setText("Write tasks on left · sketch diagrams beside or below");
        } else if (lastClassification != null) {
            statusBadge.setText(String.format(
                    Locale.US,
                    "%d strokes -> %d task(s) & %d diagram(s) · tap tags to flip/reassign",
                    count,
                    lastClassification.taskLines.size(),
                    lastAttachments.size()
            ));
        } else {
            statusBadge.setText(count + " ink stroke(s) auto-saved · tap Stage & Send to Todoist");
        }
    }

    // -------------------------------------------------------------------------
    // Sacred Ink SlipRoll Persistence (Atomic JSON Active Draft + History Ring)
    // -------------------------------------------------------------------------

    private void saveActiveSlipDraft() {
        if (notebookView == null) return;
        draftGeneration++;
        try {
            List<InkStroke> current = notebookView.getStrokes();
            if (current.isEmpty()) {
                clearActiveSlipFile();
                return;
            }
            JSONObject root = new JSONObject();
            root.put("savedAtMs", System.currentTimeMillis());
            JSONArray arr = new JSONArray();
            for (InkStroke s : current) {
                arr.put(s.toJson());
            }
            root.put("strokes", arr);
            JSONObject overrides = new JSONObject();
            for (Map.Entry<String, Integer> e : manualDiagramAssignments.entrySet()) {
                overrides.put(e.getKey(), e.getValue());
            }
            root.put("diagramAssignments", overrides);

            writeFileAtomic(
                    new File(TodoistApiClient.getCaptureDirectory(appContext), SLIP_ACTIVE_FILE),
                    root.toString()
            );
        } catch (Exception ignored) {
        }
    }

    private int restoreActiveSlipDraft() {
        try {
            File f = new File(TodoistApiClient.getCaptureDirectory(appContext), SLIP_ACTIVE_FILE);
            if (!f.isFile()) return 0;
            String raw = readTextFile(f);
            if (raw.isEmpty()) return 0;
            JSONObject root = new JSONObject(raw);
            JSONArray arr = root.optJSONArray("strokes");
            if (arr == null || arr.length() == 0) return 0;

            List<InkStroke> restored = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject sObj = arr.optJSONObject(i);
                if (sObj != null) {
                    InkStroke st = InkStroke.fromJson(sObj);
                    if (!st.isEmpty()) restored.add(st);
                }
            }
            if (restored.isEmpty()) return 0;

            manualDiagramAssignments.clear();
            JSONObject overrides = root.optJSONObject("diagramAssignments");
            if (overrides != null) {
                JSONArray names = overrides.names();
                if (names != null) {
                    for (int i = 0; i < names.length(); i++) {
                        String key = names.optString(i);
                        manualDiagramAssignments.put(key, overrides.optInt(key, -1));
                    }
                }
            }
            notebookView.replaceStrokes(restored);
            return restored.size();
        } catch (Exception ignored) {
            return 0;
        }
    }

    private void clearActiveSlipFile() {
        try {
            File f = new File(TodoistApiClient.getCaptureDirectory(appContext), SLIP_ACTIVE_FILE);
            if (f.exists()) f.delete();
        } catch (Exception ignored) {
        }
    }

    private void archiveSlipToHistory(List<InkStroke> strokesToArchive, String label) {
        if (strokesToArchive == null || strokesToArchive.isEmpty()) return;
        try {
            File histFile = new File(TodoistApiClient.getCaptureDirectory(appContext), SLIP_HISTORY_FILE);
            JSONArray existing = new JSONArray();
            if (histFile.isFile()) {
                JSONObject oldRoot = new JSONObject(readTextFile(histFile));
                JSONArray oldArr = oldRoot.optJSONArray("slips");
                if (oldArr != null) existing = oldArr;
            }

            JSONObject entry = new JSONObject();
            entry.put("savedAtMs", System.currentTimeMillis());
            entry.put("label", label);
            JSONArray sArr = new JSONArray();
            for (InkStroke s : strokesToArchive) {
                sArr.put(s.toJson());
            }
            entry.put("strokes", sArr);

            JSONArray updated = new JSONArray();
            updated.put(entry);
            int limit = Math.min(existing.length(), MAX_SLIP_HISTORY - 1);
            for (int i = 0; i < limit; i++) {
                updated.put(existing.get(i));
            }
            JSONObject root = new JSONObject();
            root.put("slips", updated);
            writeFileAtomic(histFile, root.toString());
        } catch (Exception ignored) {
        }
    }

    private int getHistorySlipCount() {
        try {
            File histFile = new File(TodoistApiClient.getCaptureDirectory(appContext), SLIP_HISTORY_FILE);
            if (!histFile.isFile()) return 0;
            JSONObject root = new JSONObject(readTextFile(histFile));
            JSONArray arr = root.optJSONArray("slips");
            return arr != null ? arr.length() : 0;
        } catch (Exception ignored) {
            return 0;
        }
    }

    private void updateRecentSlipsButton() {
        if (recentSlipsBtn == null) return;
        int n = getHistorySlipCount();
        recentSlipsBtn.setText(n > 0 ? ("Recent (" + n + ")") : "Recent Slips");
    }

    private void restoreMostRecentHistorySlip() {
        try {
            File histFile = new File(TodoistApiClient.getCaptureDirectory(appContext), SLIP_HISTORY_FILE);
            if (!histFile.isFile()) {
                statusBadge.setText("No archived ink slips yet");
                return;
            }
            JSONObject root = new JSONObject(readTextFile(histFile));
            JSONArray arr = root.optJSONArray("slips");
            if (arr == null || arr.length() == 0) {
                statusBadge.setText("No archived ink slips yet");
                return;
            }
            JSONObject latest = arr.getJSONObject(0);
            JSONArray sArr = latest.optJSONArray("strokes");
            if (sArr == null || sArr.length() == 0) return;

            List<InkStroke> restored = new ArrayList<>();
            for (int i = 0; i < sArr.length(); i++) {
                JSONObject sObj = sArr.optJSONObject(i);
                if (sObj != null) restored.add(InkStroke.fromJson(sObj));
            }
            notebookView.replaceStrokes(restored);
            saveActiveSlipDraft();
            runAnalysisAndPreview();
            statusBadge.setText("Restored slip: " + latest.optString("label", "Recent"));
        } catch (Exception ignored) {
        }
    }

    private static void writeFileAtomic(File target, String content) throws Exception {
        File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            fos.flush();
        }
        if (!tmp.renameTo(target)) {
            try (FileOutputStream fos = new FileOutputStream(target)) {
                fos.write(content.getBytes(StandardCharsets.UTF_8));
            }
            tmp.delete();
        }
    }

    private static String readTextFile(File f) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[4096];
            int r;
            while ((r = fis.read(buf)) != -1) {
                baos.write(buf, 0, r);
            }
        }
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }

    // -------------------------------------------------------------------------
    // Styling Helpers
    // -------------------------------------------------------------------------

    private void addChipWithMargin(LinearLayout row, View chip) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(6);
        row.addView(chip, lp);
    }

    private TextView makeActionChip(String label, boolean active) {
        TextView tv = new TextView(appContext);
        tv.setText(label);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setPadding(dp(10), dp(6), dp(10), dp(6));
        tv.setGravity(Gravity.CENTER);
        styleChip(tv, active);
        return tv;
    }

    private void styleChip(TextView tv, boolean active) {
        if (tv == null) return;
        if (active) {
            tv.setTextColor(OS_0);
            tv.setBackground(makeRoundedBg(OS_900, OS_900, dp(1), dp(100)));
        } else {
            tv.setTextColor(OS_900);
            tv.setBackground(makeRoundedBg(OS_50, OS_200, dp(1), dp(100)));
        }
    }

    private TextView makePillText(String label, int bg, int fg, int stroke) {
        TextView tv = new TextView(appContext);
        tv.setText(label);
        tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setPadding(dp(7), dp(4), dp(7), dp(4));
        tv.setBackground(makeRoundedBg(bg, stroke, dp(1), dp(100)));
        return tv;
    }

    private GradientDrawable makeRoundedBg(int fillColor, int strokeColor, int strokeWidthPx, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(radiusPx);
        if (strokeWidthPx > 0) {
            gd.setStroke(strokeWidthPx, strokeColor);
        }
        return gd;
    }

    // -------------------------------------------------------------------------
    // Pressure-Sensitive Wacom EMR Lined Checklist Canvas View
    // -------------------------------------------------------------------------

    private static final class CanvasHitTag {
        final RectF rect;
        final boolean isDiagram;
        final int index;

        CanvasHitTag(RectF rect, boolean isDiagram, int index) {
            this.rect = rect;
            this.isDiagram = isDiagram;
            this.index = index;
        }
    }

    private final class InkNotebookView extends View {
        private final List<InkStroke> strokes = new ArrayList<>();
        private final List<CanvasHitTag> hitTags = new ArrayList<>();
        private InkStroke activeStroke;
        private int activePointerId = MotionEvent.INVALID_POINTER_ID;

        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint marginPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint guideBoxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint inkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint taskFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint taskBarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint taskBoxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint diagramFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint diagramBoxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cropTickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint connectorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint badgeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint badgeTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint hoverPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path arrowPath = new Path();

        private float hoverX = -1f;
        private float hoverY = -1f;
        private boolean isHovering = false;

        private StrokeClassifier.ClassificationResult overlayClassification;
        private List<SpatialDiagramMatcher.DiagramAttachment> overlayAttachments = Collections.emptyList();

        InkNotebookView(Context context) {
            super(context);
            setLayerType(LAYER_TYPE_HARDWARE, null);

            linePaint.setColor(OS_100);
            linePaint.setStrokeWidth(Math.max(1f, density));

            marginPaint.setColor(OS_200);
            marginPaint.setStrokeWidth(Math.max(1f, density));

            guideBoxPaint.setStyle(Paint.Style.STROKE);
            guideBoxPaint.setColor(OS_200);
            guideBoxPaint.setStrokeWidth(Math.max(1.2f, density));

            inkPaint.setStyle(Paint.Style.STROKE);
            inkPaint.setStrokeCap(Paint.Cap.ROUND);
            inkPaint.setStrokeJoin(Paint.Join.ROUND);

            taskFillPaint.setStyle(Paint.Style.FILL);
            taskFillPaint.setColor(TASK_FILL_WASH);

            taskBarPaint.setStyle(Paint.Style.FILL);
            taskBarPaint.setColor(OS_900);

            taskBoxPaint.setStyle(Paint.Style.STROKE);
            taskBoxPaint.setColor(OS_900);
            taskBoxPaint.setStrokeWidth(dp(1.4f));
            taskBoxPaint.setPathEffect(new DashPathEffect(new float[]{dp(6), dp(4)}, 0));

            diagramFillPaint.setStyle(Paint.Style.FILL);
            diagramFillPaint.setColor(DIAGRAM_FILL_WASH);

            diagramBoxPaint.setStyle(Paint.Style.STROKE);
            diagramBoxPaint.setColor(OS_400);
            diagramBoxPaint.setStrokeWidth(dp(1.6f));

            cropTickPaint.setStyle(Paint.Style.STROKE);
            cropTickPaint.setColor(OS_900);
            cropTickPaint.setStrokeWidth(dp(2.2f));
            cropTickPaint.setStrokeCap(Paint.Cap.SQUARE);

            connectorPaint.setStyle(Paint.Style.STROKE);
            connectorPaint.setColor(OS_900);
            connectorPaint.setStrokeWidth(dp(1.75f));
            connectorPaint.setPathEffect(new DashPathEffect(new float[]{dp(4), dp(4)}, 0));

            badgeBgPaint.setStyle(Paint.Style.FILL);
            badgeTextPaint.setColor(OS_0);
            badgeTextPaint.setTextSize(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, 9.5f, getResources().getDisplayMetrics()));
            badgeTextPaint.setTypeface(Typeface.MONOSPACE);

            hoverPaint.setStyle(Paint.Style.STROKE);
            hoverPaint.setColor(OS_400);
            hoverPaint.setStrokeWidth(Math.max(1.2f, density));
        }

        float getLineSpacingPx() {
            return dp(lineSpacingDp);
        }

        float getCheckboxMarginX() {
            return dp(44);
        }

        List<InkStroke> getStrokes() {
            return Collections.unmodifiableList(strokes);
        }

        void replaceStrokes(List<InkStroke> next) {
            strokes.clear();
            if (next != null) strokes.addAll(next);
            invalidate();
        }

        void undoLastStroke() {
            if (!strokes.isEmpty()) {
                strokes.remove(strokes.size() - 1);
                invalidate();
            }
        }

        void clearAll() {
            strokes.clear();
            activeStroke = null;
            activePointerId = MotionEvent.INVALID_POINTER_ID;
            clearAnalysisOverlay();
            invalidate();
        }

        void setAnalysisOverlay(
                StrokeClassifier.ClassificationResult classification,
                List<SpatialDiagramMatcher.DiagramAttachment> attachments
        ) {
            this.overlayClassification = classification;
            this.overlayAttachments = attachments != null
                    ? new ArrayList<>(attachments)
                    : Collections.<SpatialDiagramMatcher.DiagramAttachment>emptyList();
            invalidate();
        }

        void clearAnalysisOverlay() {
            this.overlayClassification = null;
            this.overlayAttachments = Collections.emptyList();
            this.hitTags.clear();
            invalidate();
        }

        @Override
        public boolean onHoverEvent(MotionEvent event) {
            int tool = event.getToolType(0);
            long eventTimeMs = event.getEventTime() > 0L ? event.getEventTime() : SystemClock.uptimeMillis();
            if (tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER) {
                lastStylusEventTimeMs = eventTimeMs;
                updateStylusBadge(tool, isBarrelClutchActive(event));
            }
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_HOVER_ENTER || action == MotionEvent.ACTION_HOVER_MOVE) {
                hoverX = event.getX();
                hoverY = event.getY();
                isHovering = true;
                invalidate();
                return true;
            } else if (action == MotionEvent.ACTION_HOVER_EXIT) {
                isHovering = false;
                invalidate();
                return true;
            }
            return super.onHoverEvent(event);
        }

        private boolean isBarrelClutchActive(MotionEvent event) {
            return (event.getButtonState() & MotionEvent.BUTTON_STYLUS_PRIMARY) != 0;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            int actionIdx = event.getActionIndex();
            int pointerId = event.getPointerId(actionIdx);
            int toolType = event.getToolType(actionIdx);
            long eventTimeMs = event.getEventTime() > 0L ? event.getEventTime() : SystemClock.uptimeMillis();

            if (toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER) {
                lastStylusEventTimeMs = eventTimeMs;
            }

            // Timed palm rejection (1200ms after last stylus hover/contact): finger input recovers once pen lifts
            if (toolType == MotionEvent.TOOL_TYPE_FINGER
                    && shouldRejectFingerTouch(palmRejectEnabled, isHovering, lastStylusEventTimeMs, eventTimeMs)) {
                stylusModeBadge.setText("Palm Rejected");
                return true;
            }

            boolean barrelErase = isBarrelClutchActive(event);
            boolean isErasing = eraserMode || toolType == MotionEvent.TOOL_TYPE_ERASER || barrelErase;
            updateStylusBadge(toolType, barrelErase);

            switch (action) {
                case MotionEvent.ACTION_DOWN: {
                    float x = event.getX(actionIdx);
                    float y = event.getY(actionIdx);

                    // Check 1-tap hit on canvas [TASK #N] or [DIAGRAM -> TASK #N] header pills
                    for (CanvasHitTag tag : hitTags) {
                        if (tag.rect.contains(x, y)) {
                            if (tag.isDiagram) {
                                for (SpatialDiagramMatcher.DiagramAttachment att : lastAttachments) {
                                    if (att.diagramIndex == tag.index) {
                                        cycleDiagramTaskAssignment(att);
                                        return true;
                                    }
                                }
                            } else {
                                flipTaskLineToDiagram(tag.index);
                                return true;
                            }
                        }
                    }

                    activePointerId = pointerId;
                    if (isStaged) {
                        hidePreview();
                    }
                    if (isErasing) {
                        eraseAt(x, y);
                        activeStroke = null;
                    } else {
                        activeStroke = new InkStroke(
                                null,
                                toolType,
                                dp(2.5f),
                                OS_900,
                                activeTagMode,
                                null
                        );
                        activeStroke.addPoint(
                                x, y,
                                normalizePressure(event.getPressure(actionIdx), toolType),
                                event.getEventTime()
                        );
                        strokes.add(activeStroke);
                    }
                    invalidate();
                    return true;
                }

                case MotionEvent.ACTION_MOVE: {
                    int pIdx = event.findPointerIndex(activePointerId);
                    if (pIdx < 0) return true;
                    if (isErasing) {
                        int hist = event.getHistorySize();
                        for (int h = 0; h < hist; h++) {
                            eraseAt(event.getHistoricalX(pIdx, h), event.getHistoricalY(pIdx, h));
                        }
                        eraseAt(event.getX(pIdx), event.getY(pIdx));
                    } else if (activeStroke != null) {
                        int hist = event.getHistorySize();
                        for (int h = 0; h < hist; h++) {
                            activeStroke.addPoint(
                                    event.getHistoricalX(pIdx, h),
                                    event.getHistoricalY(pIdx, h),
                                    normalizePressure(event.getHistoricalPressure(pIdx, h), toolType),
                                    event.getHistoricalEventTime(h)
                            );
                        }
                        activeStroke.addPoint(
                                event.getX(pIdx),
                                event.getY(pIdx),
                                normalizePressure(event.getPressure(pIdx), toolType),
                                event.getEventTime()
                        );
                    }
                    invalidate();
                    return true;
                }

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_POINTER_UP: {
                    boolean isCanceledUp = (event.getFlags() & MOTION_FLAG_CANCELED) != 0;
                    if (pointerId == activePointerId) {
                        if (isCanceledUp && activeStroke != null) {
                            strokes.remove(activeStroke);
                            activeStroke = null;
                            activePointerId = MotionEvent.INVALID_POINTER_ID;
                            updateStatusSummary();
                            invalidate();
                        } else {
                            activeStroke = null;
                            activePointerId = MotionEvent.INVALID_POINTER_ID;
                            saveActiveSlipDraft();
                            updateStatusSummary();
                            invalidate();
                        }
                    }
                    return true;
                }

                case MotionEvent.ACTION_CANCEL:
                    // Astra #224 P0-F: roll back interrupted in-flight stroke — NEVER persist canceled strokes!
                    if (activeStroke != null) {
                        strokes.remove(activeStroke);
                        activeStroke = null;
                    }
                    activePointerId = MotionEvent.INVALID_POINTER_ID;
                    updateStatusSummary();
                    invalidate();
                    return true;
            }
            return super.onTouchEvent(event);
        }

        private float normalizePressure(float raw, int toolType) {
            if (toolType == MotionEvent.TOOL_TYPE_STYLUS) {
                return Math.max(0.12f, Math.min(1.0f, raw));
            }
            return raw > 0.05f ? Math.min(1.0f, raw) : 0.6f;
        }

        private void updateStylusBadge(int toolType, boolean barrelClutch) {
            if (stylusModeBadge == null) return;
            if (barrelClutch) {
                stylusModeBadge.setText("Barrel Clutch Erase");
            } else if (toolType == MotionEvent.TOOL_TYPE_ERASER || eraserMode) {
                stylusModeBadge.setText("EMR Eraser");
            } else if (toolType == MotionEvent.TOOL_TYPE_STYLUS) {
                stylusModeBadge.setText("Wacom EMR Active");
            } else {
                stylusModeBadge.setText("Touch / Pen");
            }
        }

        private void eraseAt(float x, float y) {
            float radius = dp(16);
            boolean removed = false;
            for (int i = strokes.size() - 1; i >= 0; i--) {
                if (strokes.get(i).hitsPoint(x, y, radius)) {
                    strokes.remove(i);
                    removed = true;
                }
            }
            if (removed) {
                updateStatusSummary();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            canvas.drawColor(OS_0);
            drawRuledBackground(canvas, w, h);

            if (overlayClassification != null) {
                drawSegmentationBackgroundWashes(canvas);
            }

            for (InkStroke stroke : strokes) {
                SpatialDiagramMatcher.drawStrokeToCanvas(canvas, stroke, inkPaint);
            }

            if (overlayClassification != null) {
                drawSegmentationOverlay(canvas);
            }

            if (isHovering) {
                canvas.drawCircle(hoverX, hoverY, eraserMode ? dp(14) : dp(4), hoverPaint);
            }
        }

        private void drawRuledBackground(Canvas canvas, int w, int h) {
            float step = getLineSpacingPx();
            float marginX = getCheckboxMarginX();
            canvas.drawLine(marginX, 0, marginX, h, marginPaint);

            float boxSize = dp(14);
            for (float y = step; y < h - dp(10); y += step) {
                canvas.drawLine(0, y, w, y, linePaint);
                float bx = (marginX - boxSize) * 0.5f;
                float by = y - step * 0.5f - boxSize * 0.5f;
                canvas.drawRoundRect(bx, by, bx + boxSize, by + boxSize, dp(2.5f), dp(2.5f), guideBoxPaint);
            }
        }

        private void drawSegmentationBackgroundWashes(Canvas canvas) {
            float pad = dp(6);
            for (StrokeClassifier.TaskLineCluster t : overlayClassification.taskLines) {
                RectF r = new RectF(
                        t.bounds.left - pad, t.bounds.top - pad,
                        t.bounds.right + pad, t.bounds.bottom + pad
                );
                canvas.drawRoundRect(r, dp(6), dp(6), taskFillPaint);
                canvas.drawRect(r.left, r.top + dp(2), r.left + dp(3), r.bottom - dp(2), taskBarPaint);
            }
            for (SpatialDiagramMatcher.DiagramAttachment att : overlayAttachments) {
                RectF r = new RectF(
                        att.sourceBounds.left - pad, att.sourceBounds.top - pad,
                        att.sourceBounds.right + pad, att.sourceBounds.bottom + pad
                );
                canvas.drawRoundRect(r, dp(8), dp(8), diagramFillPaint);
            }
        }

        private void drawSegmentationOverlay(Canvas canvas) {
            hitTags.clear();
            float pad = dp(6);
            float tick = dp(9);

            for (StrokeClassifier.TaskLineCluster t : overlayClassification.taskLines) {
                RectF r = new RectF(
                        t.bounds.left - pad, t.bounds.top - pad,
                        t.bounds.right + pad, t.bounds.bottom + pad
                );
                canvas.drawRoundRect(r, dp(6), dp(6), taskBoxPaint);
                RectF tagRect = drawLabelTag(canvas, "TASK #" + (t.lineIndex + 1) + " ⇄", r.left, r.top - dp(4), OS_900);
                hitTags.add(new CanvasHitTag(tagRect, false, t.lineIndex));
            }

            for (SpatialDiagramMatcher.DiagramAttachment att : overlayAttachments) {
                RectF r = new RectF(
                        att.sourceBounds.left - pad, att.sourceBounds.top - pad,
                        att.sourceBounds.right + pad, att.sourceBounds.bottom + pad
                );
                canvas.drawRoundRect(r, dp(8), dp(8), diagramBoxPaint);

                // Architectural L-shaped crop corner ticks
                canvas.drawLine(r.left, r.top + tick, r.left, r.top, cropTickPaint);
                canvas.drawLine(r.left, r.top, r.left + tick, r.top, cropTickPaint);
                canvas.drawLine(r.right - tick, r.top, r.right, r.top, cropTickPaint);
                canvas.drawLine(r.right, r.top, r.right, r.top + tick, cropTickPaint);
                canvas.drawLine(r.left, r.bottom - tick, r.left, r.bottom, cropTickPaint);
                canvas.drawLine(r.left, r.bottom, r.left + tick, r.bottom, cropTickPaint);
                canvas.drawLine(r.right - tick, r.bottom, r.right, r.bottom, cropTickPaint);
                canvas.drawLine(r.right, r.bottom, r.right, r.bottom - tick, cropTickPaint);

                String tag = att.matchedTaskIndex >= 0
                        ? String.format(Locale.US, "DIAGRAM → #%d (%.0fpx) ▾", att.matchedTaskIndex + 1, att.distancePx)
                        : "DIAGRAM (UNATTACHED) ▾";
                RectF tagRect = drawLabelTag(canvas, tag, r.left, r.top - dp(4), OS_400);
                hitTags.add(new CanvasHitTag(tagRect, true, att.diagramIndex));

                if (att.matchedTaskIndex >= 0) {
                    canvas.drawLine(
                            att.connectorFromX, att.connectorFromY,
                            att.connectorToX, att.connectorToY,
                            connectorPaint
                    );
                    badgeBgPaint.setColor(OS_900);
                    canvas.drawCircle(att.connectorFromX, att.connectorFromY, dp(3.5f), badgeBgPaint);

                    // Directional filled arrowhead pointing into the matched task
                    double angle = Math.atan2(
                            att.connectorToY - att.connectorFromY,
                            att.connectorToX - att.connectorFromX
                    );
                    float headLen = dp(8);
                    arrowPath.reset();
                    arrowPath.moveTo(att.connectorToX, att.connectorToY);
                    arrowPath.lineTo(
                            att.connectorToX - (float) (headLen * Math.cos(angle - 0.45)),
                            att.connectorToY - (float) (headLen * Math.sin(angle - 0.45))
                    );
                    arrowPath.lineTo(
                            att.connectorToX - (float) (headLen * Math.cos(angle + 0.45)),
                            att.connectorToY - (float) (headLen * Math.sin(angle + 0.45))
                    );
                    arrowPath.close();
                    canvas.drawPath(arrowPath, badgeBgPaint);
                }
            }
        }

        private RectF drawLabelTag(Canvas canvas, String text, float x, float baselineY, int bgColor) {
            float tw = badgeTextPaint.measureText(text);
            float th = dp(16);
            float top = Math.max(dp(4), baselineY - th);
            float left = Math.max(dp(4), Math.min(getWidth() - tw - dp(14), x));
            RectF bg = new RectF(left, top, left + tw + dp(10), top + th);
            badgeBgPaint.setColor(bgColor);
            canvas.drawRoundRect(bg, dp(4), dp(4), badgeBgPaint);
            canvas.drawText(text, left + dp(5), top + th - dp(4), badgeTextPaint);
            return bg;
        }

        void loadSampleNote(int variant) {
            strokes.clear();
            clearAnalysisOverlay();
            float step = getLineSpacingPx();
            float marginX = getCheckboxMarginX();
            float w = Math.max(dp(360), getWidth());

            if (variant == 1) {
                addSampleCheckbox(marginX, step * 0.5f, false, "Order brass desk lamp bracket today p1");
                addSampleHandwritingLine(marginX + dp(12), step * 0.56f, dp(195), 4, "Order brass desk lamp bracket today p1");

                float d1x = Math.min(w - dp(155), marginX + dp(220));
                float d1y = step * 0.35f;
                addSampleBracketDiagram(d1x, d1y, dp(128), dp(96), "Desk lamp L-bracket diagram (45x30mm)");

                addSampleCheckbox(marginX, step * 3.5f, false, "Review weekly sprint flow tomorrow p2");
                addSampleHandwritingLine(marginX + dp(12), step * 3.56f, dp(225), 5, "Review weekly sprint flow tomorrow p2");

                addSampleFlowchartDiagram(marginX + dp(18), step * 4.25f, dp(250), dp(74), "Weekly sprint flowchart (Plan -> Build -> Ship)");

                addSampleCheckbox(marginX, step * 6.5f, true, "Send Rachel coaching recap notes");
                addSampleHandwritingLine(marginX + dp(12), step * 6.56f, dp(210), 4, "Send Rachel coaching recap notes");
            } else {
                addSampleCheckbox(marginX, step * 0.5f, false, "Test DC1 Wacom EMR palm rejection today p1");
                addSampleHandwritingLine(marginX + dp(12), step * 0.56f, dp(230), 5, "Test DC1 Wacom EMR palm rejection today p1");

                addSampleCheckbox(marginX, step * 2.5f, false, "Finalize 6+6 split Quick Settings layout p2");
                addSampleHandwritingLine(marginX + dp(12), step * 2.56f, dp(215), 5, "Finalize 6+6 split Quick Settings layout p2");

                addSampleSplitGridDiagram(marginX + dp(24), step * 3.25f, dp(230), dp(112), "Sol:OS 6+6 split Quick Settings wireframe");

                addSampleCheckbox(marginX, step * 6.5f, false, "Upload signed APK to DC1 tablet tomorrow");
                addSampleHandwritingLine(marginX + dp(12), step * 6.56f, dp(210), 5, "Upload signed APK to DC1 tablet tomorrow");
            }
            invalidate();
        }

        private void addSampleCheckbox(float marginX, float centerY, boolean checked, String hint) {
            float s = dp(12);
            float cx = marginX * 0.5f;
            InkStroke box = makeStroke(null, hint);
            addSegment(box, cx - s / 2, centerY - s / 2, cx + s / 2, centerY - s / 2, 0.55f);
            addSegment(box, cx + s / 2, centerY - s / 2, cx + s / 2, centerY + s / 2, 0.6f);
            addSegment(box, cx + s / 2, centerY + s / 2, cx - s / 2, centerY + s / 2, 0.55f);
            addSegment(box, cx - s / 2, centerY + s / 2, cx - s / 2, centerY - s / 2, 0.55f);
            strokes.add(box);

            if (checked) {
                InkStroke check = makeStroke(null, hint);
                addSegment(check, cx - s * 0.35f, centerY, cx - s * 0.05f, centerY + s * 0.35f, 0.75f);
                addSegment(check, cx - s * 0.05f, centerY + s * 0.35f, cx + s * 0.45f, centerY - s * 0.38f, 0.8f);
                strokes.add(check);
            }
        }

        private void addSampleHandwritingLine(float startX, float baseY, float totalW, int words, String hint) {
            float gap = dp(12);
            float wordW = (totalW - gap * (words - 1)) / Math.max(1, words);
            float x = startX;
            for (int w = 0; w < words; w++) {
                // Untagged (manualTag = null) so sample lines prove the real auto-classifier works!
                InkStroke word = makeStroke(null, hint);
                int steps = 14;
                for (int i = 0; i <= steps; i++) {
                    float t = (float) i / steps;
                    float px = x + t * wordW;
                    float wave = (float) (Math.sin(t * Math.PI * 5.0 + w) * dp(5.5f)
                            + Math.cos(t * Math.PI * 2.5) * dp(2.2f));
                    float py = baseY + wave;
                    word.addPoint(px, py, 0.5f + 0.3f * (float) Math.abs(Math.sin(t * Math.PI * 3)), i * 12L);
                }
                strokes.add(word);
                x += wordW + gap;
            }
        }

        private void addSampleBracketDiagram(float x, float y, float w, float h, String hint) {
            InkStroke bracket = makeStroke(null, hint);
            float arm = w * 0.32f;
            addSegment(bracket, x, y, x + arm, y, 0.75f);
            addSegment(bracket, x + arm, y, x + arm, y + h - arm, 0.75f);
            addSegment(bracket, x + arm, y + h - arm, x + w, y + h - arm, 0.75f);
            addSegment(bracket, x + w, y + h - arm, x + w, y + h, 0.75f);
            addSegment(bracket, x + w, y + h, x, y + h, 0.75f);
            addSegment(bracket, x, y + h, x, y, 0.75f);
            strokes.add(bracket);

            addCircleStroke(x + arm * 0.5f, y + h * 0.3f, dp(5), hint);
            addCircleStroke(x + w * 0.72f, y + h - arm * 0.5f, dp(5), hint);

            InkStroke dim = makeStroke(null, hint);
            addSegment(dim, x + arm + dp(8), y + dp(12), x + w, y + dp(12), 0.5f);
            strokes.add(dim);
        }

        private void addSampleFlowchartDiagram(float x, float y, float w, float h, String hint) {
            float boxW = w * 0.25f;
            float boxH = h * 0.62f;
            float cy = y + h * 0.5f;
            float gap = (w - boxW * 3f) / 2f;

            for (int i = 0; i < 3; i++) {
                float bx = x + i * (boxW + gap);
                float by = cy - boxH * 0.5f;
                InkStroke rect = makeStroke(null, hint);
                addSegment(rect, bx, by, bx + boxW, by, 0.7f);
                addSegment(rect, bx + boxW, by, bx + boxW, by + boxH, 0.7f);
                addSegment(rect, bx + boxW, by + boxH, bx, by + boxH, 0.7f);
                addSegment(rect, bx, by + boxH, bx, by, 0.7f);
                strokes.add(rect);

                InkStroke inner = makeStroke(null, hint);
                addSegment(inner, bx + dp(8), cy, bx + boxW - dp(8), cy, 0.55f);
                strokes.add(inner);

                if (i < 2) {
                    float ax1 = bx + boxW + dp(4);
                    float ax2 = bx + boxW + gap - dp(4);
                    InkStroke arrow = makeStroke(null, hint);
                    addSegment(arrow, ax1, cy, ax2, cy, 0.65f);
                    addSegment(arrow, ax2 - dp(6), cy - dp(5), ax2, cy, 0.65f);
                    addSegment(arrow, ax2 - dp(6), cy + dp(5), ax2, cy, 0.65f);
                    strokes.add(arrow);
                }
            }
        }

        private void addSampleSplitGridDiagram(float x, float y, float w, float h, String hint) {
            InkStroke outer = makeStroke(null, hint);
            addSegment(outer, x, y, x + w, y, 0.75f);
            addSegment(outer, x + w, y, x + w, y + h, 0.75f);
            addSegment(outer, x + w, y + h, x, y + h, 0.75f);
            addSegment(outer, x, y + h, x, y, 0.75f);
            strokes.add(outer);

            InkStroke div = makeStroke(null, hint);
            addSegment(div, x + w * 0.5f, y + dp(6), x + w * 0.5f, y + h - dp(6), 0.7f);
            strokes.add(div);

            float tileW = (w * 0.42f) / 2f;
            float tileH = (h * 0.72f) / 3f;
            for (int side = 0; side < 2; side++) {
                float sx = x + dp(8) + side * (w * 0.5f);
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 2; c++) {
                        float tx = sx + c * (tileW + dp(4));
                        float ty = y + dp(12) + r * (tileH + dp(4));
                        InkStroke t = makeStroke(null, hint);
                        addSegment(t, tx, ty, tx + tileW - dp(2), ty, 0.55f);
                        addSegment(t, tx + tileW - dp(2), ty, tx + tileW - dp(2), ty + tileH - dp(2), 0.55f);
                        addSegment(t, tx + tileW - dp(2), ty + tileH - dp(2), tx, ty + tileH - dp(2), 0.55f);
                        addSegment(t, tx, ty + tileH - dp(2), tx, ty, 0.55f);
                        strokes.add(t);
                    }
                }
            }
        }

        private void addCircleStroke(float cx, float cy, float r, String hint) {
            InkStroke circle = makeStroke(null, hint);
            int segs = 16;
            for (int i = 0; i <= segs; i++) {
                double ang = (Math.PI * 2.0 * i) / segs;
                circle.addPoint(
                        cx + (float) Math.cos(ang) * r,
                        cy + (float) Math.sin(ang) * r,
                        0.65f,
                        i * 10L
                );
            }
            strokes.add(circle);
        }

        private InkStroke makeStroke(String manualTag, String hint) {
            return new InkStroke(
                    null,
                    MotionEvent.TOOL_TYPE_STYLUS,
                    dp(2.4f),
                    OS_900,
                    manualTag,
                    hint
            );
        }

        private void addSegment(InkStroke stroke, float x1, float y1, float x2, float y2, float pressure) {
            int steps = 6;
            for (int i = 0; i <= steps; i++) {
                float t = (float) i / steps;
                stroke.addPoint(
                        x1 + (x2 - x1) * t,
                        y1 + (y2 - y1) * t,
                        pressure,
                        i * 8L
                );
            }
        }
    }
}

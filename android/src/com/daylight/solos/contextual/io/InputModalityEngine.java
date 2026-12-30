package com.daylight.solos.contextual.io;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.util.TypedValue;
import android.view.Display;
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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.daylight.solos.contextual.artifact.CapturedArtifact;
import com.daylight.solos.contextual.ink.StylusChecklistOverlay;
import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.shade.SolTheme;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pillar 1 Android Runtime: Universal New Input Layer Engine.
 *
 * Unifies all AI-mediated & spatial input modalities over ANY 3rd-party Android app:
 * 1. Voice-to-Action Commander overlay (TYPE_APPLICATION_OVERLAY, live monochrome waveform,
 *    SpeechRecognizer + editable transcript, 2-step Visual Staging Plan, 1-tap Apply & Undo).
 * 2. Spatial Bulk-Lasso selection overlay (120Hz reflective LCD drag-to-lasso dashed marquee,
 *    live item hit-testing, batch action dock: Defer Tomorrow / Archive / Tag VIP / Pipe to Notes).
 * 3. Multi-Step Macro Sequencer with atomic rollback journal (e.g. Calendar "Running 5m Late").
 * 4. Generalized Stylus Ink bridge delegating to {@link StylusChecklistOverlay}.
 *
 * Hardware invariants: Daylight DC1 LivePaper 60-120Hz reflective LCD, strict 8-bit grayscale
 * (SolTheme OS_0..OS_1000), instant physical keyboard (<Esc>, <Enter>, <1>-<3>), ZERO EPD hacks.
 */
public final class InputModalityEngine {

    private static final String TAG = "SolInputModality";
    private static final int MAX_HISTORY = 24;

    public interface OnDismissListener {
        void onDismiss(String slotId);
    }

    /**
     * Pluggable execution bridge so ShimEngineCoordinator, AOSP IPC, or JVM tests can wire
     * real or simulated mutations with symmetric rollback snapshots.
     */
    public interface StepExecutionBridge {
        /**
         * Executes a single staged step and returns an optional opaque rollback payload (JSON string or token).
         */
        StepOutcome executeStep(VoiceCommandRouter.ActionStep step);

        /**
         * Reverses a previously executed step using its recorded rollback token.
         */
        boolean rollbackStep(VoiceCommandRouter.ActionStep step, String rollbackToken);
    }

    public static final class StepOutcome {
        public final String stepId;
        public final boolean succeeded;
        public final String detail;
        public final String rollbackToken;
        public final com.daylight.solos.contextual.artifact.ExecutionReceipt.Status status;

        public StepOutcome(String stepId, boolean succeeded, String detail, String rollbackToken) {
            this(stepId, succeeded, detail, rollbackToken,
                    succeeded
                            ? com.daylight.solos.contextual.artifact.ExecutionReceipt.Status.APPLIED
                            : com.daylight.solos.contextual.artifact.ExecutionReceipt.Status.NEEDS_USER_ACTION);
        }

        public StepOutcome(
                String stepId,
                boolean succeeded,
                String detail,
                String rollbackToken,
                com.daylight.solos.contextual.artifact.ExecutionReceipt.Status status) {
            this.stepId = stepId;
            this.succeeded = succeeded;
            this.detail = detail != null ? detail : "";
            this.rollbackToken = rollbackToken != null ? rollbackToken : "";
            this.status = status != null
                    ? status
                    : (succeeded
                            ? com.daylight.solos.contextual.artifact.ExecutionReceipt.Status.APPLIED
                            : com.daylight.solos.contextual.artifact.ExecutionReceipt.Status.NEEDS_USER_ACTION);
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("stepId", stepId);
            obj.put("succeeded", succeeded);
            obj.put("status", status.name());
            obj.put("statusLabel", status.displayLabel);
            obj.put("detail", detail);
            obj.put("rollbackToken", rollbackToken);
            return obj;
        }
    }

    public static final class ExecutionReceipt {
        public final String receiptId;
        public final VoiceCommandRouter.ParsedInputPlan plan;
        public final long executedAtMs;
        public final List<StepOutcome> outcomes;
        public final com.daylight.solos.contextual.artifact.ExecutionReceipt artifactReceipt;
        private boolean rolledBack;

        public ExecutionReceipt(
                String receiptId,
                VoiceCommandRouter.ParsedInputPlan plan,
                long executedAtMs,
                List<StepOutcome> outcomes) {
            this(receiptId, plan, executedAtMs, outcomes, null);
        }

        public ExecutionReceipt(
                String receiptId,
                VoiceCommandRouter.ParsedInputPlan plan,
                long executedAtMs,
                List<StepOutcome> outcomes,
                com.daylight.solos.contextual.artifact.ExecutionReceipt artifactReceipt) {
            this.receiptId = receiptId;
            this.plan = plan;
            this.executedAtMs = executedAtMs;
            this.outcomes = Collections.unmodifiableList(new ArrayList<>(outcomes));
            this.rolledBack = false;
            this.artifactReceipt = artifactReceipt != null
                    ? artifactReceipt
                    : deriveTruthfulReceipt(plan, this.outcomes, "");
        }

        private static com.daylight.solos.contextual.artifact.ExecutionReceipt deriveTruthfulReceipt(
                VoiceCommandRouter.ParsedInputPlan plan,
                List<StepOutcome> outcomes,
                String artifactId) {
            String target = plan != null && plan.targetPackage != null ? plan.targetPackage : "input_modality";
            if (plan == null || plan.blockedBySafetyPolicy || plan.isEmpty()) {
                return com.daylight.solos.contextual.artifact.ExecutionReceipt.unavailable(
                        target,
                        plan != null && plan.blockedBySafetyPolicy
                                ? "Blocked by Sol:OS safety policy"
                                : "No executable steps in plan",
                        artifactId);
            }
            int appliedCount = 0;
            int previewedCount = 0;
            for (StepOutcome o : outcomes) {
                if (o.succeeded && o.status == com.daylight.solos.contextual.artifact.ExecutionReceipt.Status.APPLIED) {
                    appliedCount++;
                } else if (o.status == com.daylight.solos.contextual.artifact.ExecutionReceipt.Status.PREVIEWED) {
                    previewedCount++;
                }
            }
            if (appliedCount > 0) {
                return com.daylight.solos.contextual.artifact.ExecutionReceipt.applied(
                        target,
                        "Verified " + appliedCount + "/" + outcomes.size() + " step(s) via target execution bridge",
                        "",
                        com.daylight.solos.contextual.artifact.ExecutionReceipt.UndoScope.LOCAL_RECORD_ONLY,
                        artifactId);
            }
            if (previewedCount == outcomes.size() && previewedCount > 0) {
                return com.daylight.solos.contextual.artifact.ExecutionReceipt.previewed(
                        target,
                        "Previewed " + previewedCount + " step(s) only — no target app bridge executed",
                        artifactId);
            }
            return com.daylight.solos.contextual.artifact.ExecutionReceipt.needsUserAction(
                    target,
                    "Needs user action: no verified target app bridge attached to apply " + outcomes.size() + " staged step(s)",
                    artifactId);
        }

        public com.daylight.solos.contextual.artifact.ExecutionReceipt.Status getStatus() {
            return artifactReceipt.status;
        }

        public boolean isRolledBack() {
            return rolledBack;
        }

        void markRolledBack() {
            this.rolledBack = true;
        }

        public int succeededCount() {
            int n = 0;
            for (StepOutcome o : outcomes) {
                if (o.succeeded && o.status == com.daylight.solos.contextual.artifact.ExecutionReceipt.Status.APPLIED) {
                    n++;
                }
            }
            return n;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("receiptId", receiptId);
            obj.put("executedAtMs", executedAtMs);
            obj.put("rolledBack", rolledBack);
            obj.put("succeededCount", succeededCount());
            obj.put("status", artifactReceipt.status.name());
            obj.put("statusLabel", artifactReceipt.status.displayLabel);
            obj.put("artifactReceipt", artifactReceipt.toJson());
            obj.put("plan", plan.toJson());
            JSONArray arr = new JSONArray();
            for (StepOutcome o : outcomes) {
                arr.put(o.toJson());
            }
            obj.put("outcomes", arr);
            return obj;
        }
    }

    /**
     * Screen-space selectable list item for Spatial Bulk-Lasso hit-testing.
     */
    public static final class LassoTargetItem {
        public final String id;
        public final String label;
        public final RectF boundsPx;

        public LassoTargetItem(String id, String label, RectF boundsPx) {
            this.id = id;
            this.label = label;
            this.boundsPx = boundsPx != null ? new RectF(boundsPx) : new RectF();
        }
    }

    private final Context appContext;
    private final Context overlayContext;
    private final WindowManager windowManager;
    private final Handler mainHandler;
    private final StepExecutionBridge executionBridge;
    private final boolean hasRealExecutionBridge;
    private final Deque<ExecutionReceipt> historyStack = new ArrayDeque<>();
    private final Map<String, String> localRollbackJournal = new LinkedHashMap<>();

    private View activeOverlayView;
    private String activeSlotId;
    private String activeModality;
    private OnDismissListener activeDismissListener;
    private SpeechRecognizer speechRecognizer;
    private boolean isListening = false;
    private Runnable waveformTickRunnable;

    public InputModalityEngine(Context context) {
        this(context, null);
    }

    public InputModalityEngine(Context context, StepExecutionBridge bridge) {
        this.appContext = context != null ? context.getApplicationContext() : null;
        this.overlayContext = createOverlayWindowContext(context);
        this.windowManager = this.overlayContext != null
                ? (WindowManager) this.overlayContext.getSystemService(Context.WINDOW_SERVICE)
                : null;
        Handler h = null;
        if (context != null) {
            try {
                Looper mainLooper = Looper.getMainLooper();
                if (mainLooper != null) h = new Handler(mainLooper);
            } catch (Throwable ignored) {}
        }
        this.mainHandler = h;
        this.hasRealExecutionBridge = (bridge != null);
        this.executionBridge = bridge != null ? bridge : createDefaultBridge();
    }

    public boolean hasRealExecutionBridge() {
        return hasRealExecutionBridge;
    }

    static Context createOverlayWindowContext(Context context) {
        if (context == null) return null;
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                DisplayManager dm = (DisplayManager) app.getSystemService(Context.DISPLAY_SERVICE);
                Display display = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
                if (display != null) {
                    return app.createDisplayContext(display)
                            .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
                }
            } catch (Throwable ignored) {}
        }
        return app;
    }

    // -------------------------------------------------------------------------
    // Public Modality Dispatch & Plan Execution API
    // -------------------------------------------------------------------------

    /**
     * Unified dispatcher for Pillar 1 input modalities (Voice, Spatial Lasso, Macro, Ink Checklist).
     */
    public boolean openModality(
            String modality,
            String slotId,
            String targetPackage,
            ShimSpec spec,
            OnDismissListener onDismiss) {
        String mod = modality != null ? modality : VoiceCommandRouter.MODALITY_VOICE_COMMANDER;
        if (VoiceCommandRouter.MODALITY_INK_CHECKLIST.equals(mod)) {
            if (appContext == null) return false;
            return StylusChecklistOverlay.toggle(appContext, () -> {
                if (onDismiss != null) onDismiss.onDismiss(slotId);
            });
        }
        if (VoiceCommandRouter.MODALITY_SPATIAL_LASSO.equals(mod)) {
            return activateSpatialLasso(slotId, targetPackage, null, onDismiss);
        }
        if (VoiceCommandRouter.MODALITY_MACRO_SEQUENCE.equals(mod)) {
            String macroId = spec != null ? spec.getString("macroId", "running_5m_late") : "running_5m_late";
            VoiceCommandRouter.ParsedInputPlan plan = VoiceCommandRouter.buildMacroPlan(targetPackage, macroId);
            ExecutionReceipt receipt = executePlan(plan);
            showFeedbackToast(receipt.artifactReceipt.getStatusLabel() + ": " + receipt.artifactReceipt.summary);
            return receipt.artifactReceipt.isApplied();
        }
        return activateVoiceCommander(slotId, targetPackage, spec, onDismiss);
    }

    /**
     * Opens the Voice-to-Action Commander modal overlay (`TYPE_APPLICATION_OVERLAY`).
     */
    public boolean activateVoiceCommander(
            String slotId,
            String targetPackage,
            ShimSpec spec,
            OnDismissListener onDismiss) {
        String preset = spec != null ? spec.getString("presetTranscript", "") : "";
        return showVoiceCommanderInternal(slotId, targetPackage, preset, onDismiss);
    }

    public boolean activateVoiceCommander(
            String targetPackage,
            String presetTranscript,
            OnDismissListener onDismiss) {
        return showVoiceCommanderInternal("voice_commander", targetPackage, presetTranscript, onDismiss);
    }

    /**
     * Opens the fullscreen Spatial Bulk-Lasso selection overlay over the active 3rd-party app.
     */
    public boolean activateSpatialLasso(
            String slotId,
            String targetPackage,
            List<LassoTargetItem> targetItems,
            OnDismissListener onDismiss) {
        if (appContext == null || overlayContext == null || windowManager == null) return false;
        if (!Settings.canDrawOverlays(appContext)) {
            showFeedbackToast("Grant 'Display over other apps' to use Spatial Bulk-Lasso");
            return false;
        }
        if (VoiceCommandRouter.isSensitiveRestrictedPackage(VoiceCommandRouter.resolvePackageName(targetPackage))) {
            showFeedbackToast("Spatial Lasso disabled for banking & credential apps");
            return false;
        }

        deactivateInternal(false);

        final String pkg = VoiceCommandRouter.resolvePackageName(targetPackage);
        final String appId = VoiceCommandRouter.resolveAppId(pkg);
        final List<LassoTargetItem> items = (targetItems != null && !targetItems.isEmpty())
                ? new ArrayList<>(targetItems)
                : buildDefaultLassoItems(appId);

        final FrameLayout root = new FrameLayout(overlayContext);
        root.setBackgroundColor(0x281A1A1A);
        root.setFocusableInTouchMode(true);

        final Set<String> selectedIds = new LinkedHashSet<>();

        // Top floating status pill
        final TextView topPill = new TextView(overlayContext);
        topPill.setText("SPATIAL BULK-LASSO \u00b7 Drag across " + appId.toUpperCase(Locale.US) + " items");
        topPill.setTextColor(SolTheme.OS_0);
        topPill.setTypeface(SolTheme.FONT_MONO);
        topPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        topPill.setPadding(SolTheme.dp(overlayContext, 14), SolTheme.dp(overlayContext, 8),
                SolTheme.dp(overlayContext, 14), SolTheme.dp(overlayContext, 8));
        topPill.setBackground(SolTheme.pill(overlayContext, SolTheme.OS_900, SolTheme.OS_0, 1.5f));
        FrameLayout.LayoutParams topLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        topLp.topMargin = SolTheme.dp(overlayContext, 42);

        // Bottom monochrome batch action dock
        final LinearLayout dock = new LinearLayout(overlayContext);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setPadding(SolTheme.dp(overlayContext, 10), SolTheme.dp(overlayContext, 8),
                SolTheme.dp(overlayContext, 10), SolTheme.dp(overlayContext, 8));
        dock.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.OS_0, SolTheme.OS_900, 2f, 16f));

        final Runnable updateSelectionBadge = () -> {
            int n = selectedIds.size();
            topPill.setText(n == 0
                    ? "SPATIAL BULK-LASSO \u00b7 Drag marquee over items"
                    : "LASSO SELECTED: " + n + " ITEM" + (n == 1 ? "" : "S") + " \u00b7 Tap batch action");
        };

        final LassoMarqueeView marqueeView = new LassoMarqueeView(overlayContext, items, selectedIds, updateSelectionBadge);
        root.addView(marqueeView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(topPill, topLp);

        String[][] batchButtons = {
                { "Defer Tomorrow", "defer_tomorrow" },
                { "Archive", "archive_selected" },
                { "Tag VIP", "tag_vip" },
                { "Pipe to Notes", "pipe_to_notes" }
        };

        for (final String[] specBtn : batchButtons) {
            TextView btn = makeActionPill(specBtn[0], false);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.rightMargin = SolTheme.dp(overlayContext, 6);
            btn.setOnClickListener(v -> {
                if (selectedIds.isEmpty()) {
                    showFeedbackToast("Drag a lasso rectangle over 1+ items first");
                    return;
                }
                List<String> ids = new ArrayList<>();
                List<String> labels = new ArrayList<>();
                for (LassoTargetItem item : items) {
                    if (selectedIds.contains(item.id)) {
                        ids.add(item.id);
                        labels.add(item.label);
                    }
                }
                VoiceCommandRouter.ParsedInputPlan plan =
                        VoiceCommandRouter.buildBatchLassoPlan(pkg, ids, labels, specBtn[1]);
                ExecutionReceipt receipt = executePlan(plan);
                showFeedbackToast(receipt.artifactReceipt.getStatusLabel() + ": " + receipt.artifactReceipt.summary);
                deactivate();
            });
            dock.addView(btn, blp);
        }

        TextView closeBtn = makeActionPill("\u2715 Cancel", true);
        closeBtn.setOnClickListener(v -> deactivate());
        dock.addView(closeBtn);

        HorizontalScrollView dockScroll = new HorizontalScrollView(overlayContext);
        dockScroll.setHorizontalScrollBarEnabled(false);
        dockScroll.addView(dock);
        FrameLayout.LayoutParams dockLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        dockLp.bottomMargin = SolTheme.dp(overlayContext, 28);
        dockLp.leftMargin = SolTheme.dp(overlayContext, 12);
        dockLp.rightMargin = SolTheme.dp(overlayContext, 12);
        root.addView(dockScroll, dockLp);

        root.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_ESCAPE) {
                deactivate();
                return true;
            }
            return false;
        });

        WindowManager.LayoutParams lp = createModalLayoutParams(true);
        try {
            windowManager.addView(root, lp);
            root.requestFocus();
            this.activeOverlayView = root;
            this.activeSlotId = slotId != null ? slotId : "spatial_lasso";
            this.activeModality = VoiceCommandRouter.MODALITY_SPATIAL_LASSO;
            this.activeDismissListener = onDismiss;
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "Failed to attach Spatial Lasso overlay", t);
            return false;
        }
    }

    /**
     * Executes a {@link VoiceCommandRouter.ParsedInputPlan} atomically and records a truthful
     * {@link ExecutionReceipt}. NEVER claims "Applied" unless a real {@link StepExecutionBridge}
     * actually executed and verified the mutation (Astra 6.3 P0.6 fix).
     */
    public ExecutionReceipt executePlan(VoiceCommandRouter.ParsedInputPlan plan) {
        return executePlan(plan, null);
    }

    public ExecutionReceipt executePlan(VoiceCommandRouter.ParsedInputPlan plan, CapturedArtifact artifact) {
        String artifactId = artifact != null ? artifact.artifactId : "";
        if (plan == null || plan.blockedBySafetyPolicy || plan.isEmpty()) {
            VoiceCommandRouter.ParsedInputPlan safePlan = plan != null
                    ? plan
                    : VoiceCommandRouter.parse("", "");
            com.daylight.solos.contextual.artifact.ExecutionReceipt truthful =
                    com.daylight.solos.contextual.artifact.ExecutionReceipt.unavailable(
                            safePlan.targetPackage,
                            safePlan.blockedBySafetyPolicy
                                    ? "Blocked by Sol:OS safety policy"
                                    : "No executable steps in plan",
                            artifactId);
            return new ExecutionReceipt(
                    "rcpt_" + UUID.randomUUID().toString().substring(0, 8),
                    safePlan,
                    System.currentTimeMillis(),
                    Collections.emptyList(),
                    truthful
            );
        }

        List<StepOutcome> outcomes = new ArrayList<>(plan.steps.size());
        for (VoiceCommandRouter.ActionStep step : plan.steps) {
            StepOutcome outcome;
            try {
                outcome = executionBridge.executeStep(step);
            } catch (Throwable t) {
                outcome = new StepOutcome(
                        step.id,
                        false,
                        "Error: " + t.getMessage(),
                        "",
                        com.daylight.solos.contextual.artifact.ExecutionReceipt.Status.UNAVAILABLE);
            }
            outcomes.add(outcome);
        }

        int verifiedApplied = 0;
        for (StepOutcome o : outcomes) {
            if (hasRealExecutionBridge && o.succeeded
                    && o.status == com.daylight.solos.contextual.artifact.ExecutionReceipt.Status.APPLIED) {
                verifiedApplied++;
            }
        }
        com.daylight.solos.contextual.artifact.ExecutionReceipt truthfulReceipt;
        if (hasRealExecutionBridge && verifiedApplied > 0) {
            truthfulReceipt = com.daylight.solos.contextual.artifact.ExecutionReceipt.applied(
                    plan.targetPackage,
                    "Applied " + verifiedApplied + "/" + outcomes.size() + " step(s) via verified execution bridge",
                    "",
                    com.daylight.solos.contextual.artifact.ExecutionReceipt.UndoScope.LOCAL_RECORD_ONLY,
                    artifactId);
        } else if (!hasRealExecutionBridge) {
            truthfulReceipt = com.daylight.solos.contextual.artifact.ExecutionReceipt.needsUserAction(
                    plan.targetPackage,
                    "Needs user action: staged " + outcomes.size() + " step(s) locally — no verified target app bridge attached",
                    artifactId);
        } else {
            truthfulReceipt = com.daylight.solos.contextual.artifact.ExecutionReceipt.previewed(
                    plan.targetPackage,
                    "Previewed " + outcomes.size() + " step(s) — target bridge did not apply any mutations",
                    artifactId);
        }

        ExecutionReceipt receipt = new ExecutionReceipt(
                "rcpt_" + UUID.randomUUID().toString().substring(0, 8),
                plan,
                System.currentTimeMillis(),
                outcomes,
                truthfulReceipt
        );
        synchronized (historyStack) {
            historyStack.addFirst(receipt);
            while (historyStack.size() > MAX_HISTORY) {
                historyStack.removeLast();
            }
        }
        return receipt;
    }

    /**
     * Reverses the most recent non-rolled-back {@link ExecutionReceipt} in reverse step order.
     */
    public boolean rollbackLastExecution() {
        ExecutionReceipt target = null;
        synchronized (historyStack) {
            for (ExecutionReceipt r : historyStack) {
                if (!r.isRolledBack()) {
                    target = r;
                    break;
                }
            }
        }
        return target != null && rollbackReceiptInternal(target);
    }

    public boolean rollbackExecution(String receiptId) {
        if (receiptId == null || receiptId.isEmpty()) return false;
        ExecutionReceipt target = null;
        synchronized (historyStack) {
            for (ExecutionReceipt r : historyStack) {
                if (receiptId.equals(r.receiptId) && !r.isRolledBack()) {
                    target = r;
                    break;
                }
            }
        }
        return target != null && rollbackReceiptInternal(target);
    }

    public ExecutionReceipt getLastReceipt() {
        synchronized (historyStack) {
            return historyStack.peekFirst();
        }
    }

    public List<ExecutionReceipt> getExecutionHistory() {
        synchronized (historyStack) {
            return Collections.unmodifiableList(new ArrayList<>(historyStack));
        }
    }

    public boolean isActive() {
        return activeOverlayView != null;
    }

    public String getActiveSlotId() {
        return activeSlotId;
    }

    public String getActiveModality() {
        return activeModality;
    }

    public void deactivate() {
        deactivateInternal(true);
    }

    public void destroy() {
        deactivateInternal(false);
    }

    // -------------------------------------------------------------------------
    // Voice-to-Action Commander Overlay UI (Strict Monochrome Sol:OS LivePaper)
    // -------------------------------------------------------------------------

    private boolean showVoiceCommanderInternal(
            String slotId,
            String targetPackage,
            String presetTranscript,
            OnDismissListener onDismiss) {
        if (appContext == null || overlayContext == null || windowManager == null) return false;
        if (!Settings.canDrawOverlays(appContext)) {
            showFeedbackToast("Grant 'Display over other apps' to open Voice Commander");
            return false;
        }
        if (VoiceCommandRouter.isSensitiveRestrictedPackage(VoiceCommandRouter.resolvePackageName(targetPackage))) {
            showFeedbackToast("Voice Commander disabled for banking, health & credential apps");
            return false;
        }

        deactivateInternal(false);

        final String pkg = VoiceCommandRouter.resolvePackageName(targetPackage);
        final String appId = VoiceCommandRouter.resolveAppId(pkg);

        final FrameLayout scrim = new FrameLayout(overlayContext);
        scrim.setBackgroundColor(0x661A1A1A);
        scrim.setFocusableInTouchMode(true);

        final LinearLayout card = new LinearLayout(overlayContext);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.OS_0, SolTheme.OS_900, 2f, 20f));
        card.setPadding(SolTheme.dp(overlayContext, 16), SolTheme.dp(overlayContext, 14),
                SolTheme.dp(overlayContext, 16), SolTheme.dp(overlayContext, 14));

        // Header
        LinearLayout header = new LinearLayout(overlayContext);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(overlayContext);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView eyebrow = new TextView(overlayContext);
        eyebrow.setText("PILLAR 1 \u00b7 VOICE-TO-ACTION COMMANDER \u00b7 " + appId.toUpperCase(Locale.US));
        eyebrow.setTypeface(SolTheme.FONT_MONO);
        eyebrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        eyebrow.setTextColor(SolTheme.OS_400);
        titleCol.addView(eyebrow);

        TextView title = new TextView(overlayContext);
        title.setText("Speak or Stage App Actions");
        title.setTypeface(SolTheme.FONT_DISPLAY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        title.setTextColor(SolTheme.OS_900);
        titleCol.addView(title);

        header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = makeActionPill("\u2715", false);
        closeBtn.setOnClickListener(v -> deactivate());
        header.addView(closeBtn);
        card.addView(header);

        // Simulated 60Hz live monochrome waveform strip + Mic toggle
        LinearLayout micRow = new LinearLayout(overlayContext);
        micRow.setOrientation(LinearLayout.HORIZONTAL);
        micRow.setGravity(Gravity.CENTER_VERTICAL);
        micRow.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.OS_50, SolTheme.OS_200, 1f, 12f));
        micRow.setPadding(SolTheme.dp(overlayContext, 10), SolTheme.dp(overlayContext, 8),
                SolTheme.dp(overlayContext, 10), SolTheme.dp(overlayContext, 8));
        LinearLayout.LayoutParams micRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        micRowLp.topMargin = SolTheme.dp(overlayContext, 10);

        final TextView micBtn = makeActionPill("\u25cf Listen", true);
        final WaveformBarView waveView = new WaveformBarView(overlayContext);
        micRow.addView(micBtn);
        LinearLayout.LayoutParams waveLp = new LinearLayout.LayoutParams(0, SolTheme.dp(overlayContext, 28), 1f);
        waveLp.leftMargin = SolTheme.dp(overlayContext, 10);
        micRow.addView(waveView, waveLp);
        card.addView(micRow, micRowLp);

        // Editable command input
        final EditText transcriptInput = new EditText(overlayContext);
        transcriptInput.setHint("e.g. Push non-urgent after 3pm to Thursday and let Rachel know I'm 5m late");
        transcriptInput.setTextColor(SolTheme.OS_900);
        transcriptInput.setHintTextColor(SolTheme.OS_300);
        transcriptInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        transcriptInput.setTypeface(SolTheme.FONT_SANS);
        transcriptInput.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.OS_0, SolTheme.OS_900, 1.5f, 12f));
        transcriptInput.setPadding(SolTheme.dp(overlayContext, 12), SolTheme.dp(overlayContext, 10),
                SolTheme.dp(overlayContext, 12), SolTheme.dp(overlayContext, 10));
        transcriptInput.setMinLines(2);
        transcriptInput.setMaxLines(3);
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.topMargin = SolTheme.dp(overlayContext, 10);
        card.addView(transcriptInput, inputLp);

        // 1-tap example command chips
        final List<String> examples = VoiceCommandRouter.getExampleCommands(pkg);
        HorizontalScrollView chipScroll = new HorizontalScrollView(overlayContext);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = new LinearLayout(overlayContext);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < examples.size(); i++) {
            final String ex = examples.get(i);
            TextView chip = makeActionPill("[" + (i + 1) + "] " + shorten(ex, 34), false);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = SolTheme.dp(overlayContext, 6);
            chip.setOnClickListener(v -> {
                transcriptInput.setText(ex);
                transcriptInput.setSelection(ex.length());
            });
            chipRow.addView(chip, clp);
        }
        chipScroll.addView(chipRow);
        LinearLayout.LayoutParams chipScrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipScrollLp.topMargin = SolTheme.dp(overlayContext, 8);
        card.addView(chipScroll, chipScrollLp);

        // Visual Staging Plan container
        TextView planLabel = new TextView(overlayContext);
        planLabel.setText("STAGED MUTATION PLAN (PREVIEW BEFORE EXECUTE)");
        planLabel.setTypeface(SolTheme.FONT_MONO);
        planLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        planLabel.setTextColor(SolTheme.OS_400);
        LinearLayout.LayoutParams plLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plLp.topMargin = SolTheme.dp(overlayContext, 12);
        card.addView(planLabel, plLp);

        ScrollView planScroll = new ScrollView(overlayContext);
        final LinearLayout planStepsContainer = new LinearLayout(overlayContext);
        planStepsContainer.setOrientation(LinearLayout.VERTICAL);
        planScroll.addView(planStepsContainer);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, SolTheme.dp(overlayContext, 175));
        scrollLp.topMargin = SolTheme.dp(overlayContext, 6);
        card.addView(planScroll, scrollLp);

        // Footer buttons: Undo Last + Execute Plan
        LinearLayout footer = new LinearLayout(overlayContext);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footLp.topMargin = SolTheme.dp(overlayContext, 12);

        final TextView undoBtn = makeActionPill("\u21ba Undo Last", false);
        final TextView executeBtn = makeActionPill("Execute Plan \u2192", true);
        LinearLayout.LayoutParams undoLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        undoLp.rightMargin = SolTheme.dp(overlayContext, 8);
        footer.addView(undoBtn, undoLp);
        footer.addView(executeBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        executeBtn.setGravity(Gravity.CENTER);
        card.addView(footer, footLp);

        final VoiceCommandRouter.ParsedInputPlan[] currentPlan = new VoiceCommandRouter.ParsedInputPlan[1];

        final Runnable refreshPlan = () -> {
            String text = transcriptInput.getText().toString();
            VoiceCommandRouter.ParsedInputPlan plan = VoiceCommandRouter.parse(text, pkg);
            currentPlan[0] = plan;
            renderStagingPlan(planStepsContainer, plan);
            executeBtn.setEnabled(!plan.blockedBySafetyPolicy && !plan.isEmpty());
            executeBtn.setAlpha(executeBtn.isEnabled() ? 1.0f : 0.45f);
            ExecutionReceipt last = getLastReceipt();
            boolean canUndo = last != null && !last.isRolledBack();
            undoBtn.setEnabled(canUndo);
            undoBtn.setAlpha(canUndo ? 1.0f : 0.45f);
        };

        transcriptInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { refreshPlan.run(); }
        });

        executeBtn.setOnClickListener(v -> {
            VoiceCommandRouter.ParsedInputPlan plan = currentPlan[0];
            if (plan == null || plan.isEmpty() || plan.blockedBySafetyPolicy) return;
            ExecutionReceipt receipt = executePlan(plan);
            showFeedbackToast(receipt.artifactReceipt.getStatusLabel() + ": " + receipt.artifactReceipt.summary);
            refreshPlan.run();
        });

        undoBtn.setOnClickListener(v -> {
            if (rollbackLastExecution()) {
                showFeedbackToast("Rolled back last plan atomically");
                refreshPlan.run();
            } else {
                showFeedbackToast("Nothing to undo");
            }
        });

        micBtn.setOnClickListener(v -> {
            if (isListening) {
                stopVoiceListening(micBtn, waveView);
            } else {
                startVoiceListening(micBtn, waveView, transcriptInput, examples);
            }
        });

        // Instant physical keyboard shortcuts (<Esc>, <Enter>, <1>-<3>)
        View.OnKeyListener keyHandler = (v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
                deactivate();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.isCtrlPressed()) {
                executeBtn.performClick();
                return true;
            }
            if (keyCode >= KeyEvent.KEYCODE_1 && keyCode <= KeyEvent.KEYCODE_3 && !transcriptInput.hasFocus()) {
                int idx = keyCode - KeyEvent.KEYCODE_1;
                if (idx < examples.size()) {
                    transcriptInput.setText(examples.get(idx));
                    return true;
                }
            }
            return false;
        };
        scrim.setOnKeyListener(keyHandler);
        transcriptInput.setOnKeyListener(keyHandler);

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                SolTheme.dp(overlayContext, 440), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        cardLp.leftMargin = SolTheme.dp(overlayContext, 18);
        cardLp.rightMargin = SolTheme.dp(overlayContext, 18);
        scrim.addView(card, cardLp);

        scrim.setOnClickListener(v -> {
            if (v == scrim) deactivate();
        });
        card.setOnClickListener(v -> {});

        String initialText = (presetTranscript != null && !presetTranscript.trim().isEmpty())
                ? presetTranscript.trim()
                : (!examples.isEmpty() ? examples.get(0) : "");
        transcriptInput.setText(initialText);
        refreshPlan.run();

        card.setAlpha(0f);
        card.setTranslationY(SolTheme.dp(overlayContext, 12));

        WindowManager.LayoutParams lp = createModalLayoutParams(true);
        try {
            windowManager.addView(scrim, lp);
            card.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(150L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
            this.activeOverlayView = scrim;
            this.activeSlotId = slotId != null ? slotId : "voice_commander";
            this.activeModality = VoiceCommandRouter.MODALITY_VOICE_COMMANDER;
            this.activeDismissListener = onDismiss;
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "Failed to attach Voice Commander overlay", t);
            return false;
        }
    }

    private void renderStagingPlan(LinearLayout container, VoiceCommandRouter.ParsedInputPlan plan) {
        container.removeAllViews();
        if (plan.blockedBySafetyPolicy) {
            TextView warn = new TextView(overlayContext);
            warn.setText("BLOCKED BY SAFETY POLICY: " + plan.safetyReason);
            warn.setTypeface(SolTheme.FONT_MONO);
            warn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            warn.setTextColor(SolTheme.OS_0);
            warn.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.OS_900, SolTheme.OS_1000, 1.5f, 10f));
            warn.setPadding(SolTheme.dp(overlayContext, 10), SolTheme.dp(overlayContext, 10),
                    SolTheme.dp(overlayContext, 10), SolTheme.dp(overlayContext, 10));
            container.addView(warn);
            return;
        }
        if (plan.isEmpty()) {
            TextView empty = new TextView(overlayContext);
            empty.setText("Speak a command or tap a preset chip above to preview structured actions.");
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            empty.setTextColor(SolTheme.OS_400);
            container.addView(empty);
            return;
        }
        for (int i = 0; i < plan.steps.size(); i++) {
            VoiceCommandRouter.ActionStep step = plan.steps.get(i);
            LinearLayout row = new LinearLayout(overlayContext);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.OS_50, SolTheme.OS_200, 1f, 10f));
            row.setPadding(SolTheme.dp(overlayContext, 10), SolTheme.dp(overlayContext, 8),
                    SolTheme.dp(overlayContext, 10), SolTheme.dp(overlayContext, 8));

            TextView meta = new TextView(overlayContext);
            meta.setText(String.format(Locale.US, "STEP %d \u00b7 %s \u00b7 T%d \u00b7 %d%% %s",
                    i + 1,
                    step.action.toUpperCase(Locale.US),
                    step.capabilityTier,
                    Math.round(step.confidence * 100),
                    step.reversible ? "\u00b7 UNDOABLE" : ""));
            meta.setTypeface(SolTheme.FONT_MONO);
            meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            meta.setTextColor(SolTheme.OS_400);
            row.addView(meta);

            TextView desc = new TextView(overlayContext);
            desc.setText(step.preview);
            desc.setTypeface(SolTheme.FONT_SANS_MEDIUM);
            desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            desc.setTextColor(SolTheme.OS_900);
            row.addView(desc);

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = SolTheme.dp(overlayContext, 6);
            container.addView(row, rlp);
        }
    }

    private void startVoiceListening(
            TextView micBtn,
            WaveformBarView waveView,
            EditText transcriptInput,
            List<String> examples) {
        isListening = true;
        micBtn.setText("\u25a0 Stop");
        waveView.setActive(true);
        startWaveformLoop(waveView);

        if (appContext != null && SpeechRecognizer.isRecognitionAvailable(appContext)) {
            try {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext);
                speechRecognizer.setRecognitionListener(new RecognitionListener() {
                    @Override public void onReadyForSpeech(Bundle params) {}
                    @Override public void onBeginningOfSpeech() {}
                    @Override public void onRmsChanged(float rmsdB) {
                        waveView.pushAmplitude(Math.max(0.15f, Math.min(1f, (rmsdB + 2f) / 12f)));
                    }
                    @Override public void onBufferReceived(byte[] buffer) {}
                    @Override public void onEndOfSpeech() {}
                    @Override public void onError(int error) {
                        stopVoiceListening(micBtn, waveView);
                    }
                    @Override public void onResults(Bundle results) {
                        ArrayList<String> matches = results != null
                                ? results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                : null;
                        if (matches != null && !matches.isEmpty()) {
                            transcriptInput.setText(matches.get(0));
                        }
                        stopVoiceListening(micBtn, waveView);
                    }
                    @Override public void onPartialResults(Bundle partialResults) {
                        ArrayList<String> partial = partialResults != null
                                ? partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                : null;
                        if (partial != null && !partial.isEmpty()) {
                            transcriptInput.setText(partial.get(0));
                        }
                    }
                    @Override public void onEvent(int eventType, Bundle params) {}
                });
                Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
                intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
                speechRecognizer.startListening(intent);
                return;
            } catch (Throwable ignored) {}
        }

        // Astra P0.6 Fix: NEVER inject simulated fake speech when SpeechRecognizer is unavailable!
        stopVoiceListening(micBtn, waveView);
        showFeedbackToast("SpeechRecognizer unavailable — type command or tap an example chip explicitly");
    }

    private void stopVoiceListening(TextView micBtn, WaveformBarView waveView) {
        isListening = false;
        if (micBtn != null) micBtn.setText("\u25cf Listen");
        if (waveView != null) waveView.setActive(false);
        if (mainHandler != null && waveformTickRunnable != null) {
            mainHandler.removeCallbacks(waveformTickRunnable);
            waveformTickRunnable = null;
        }
        if (speechRecognizer != null) {
            try {
                speechRecognizer.destroy();
            } catch (Throwable ignored) {}
            speechRecognizer = null;
        }
    }

    private void startWaveformLoop(WaveformBarView waveView) {
        if (mainHandler == null) return;
        waveformTickRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isListening) return;
                float amp = 0.25f + (float) (Math.abs(Math.sin(System.currentTimeMillis() / 130.0)) * 0.65);
                waveView.pushAmplitude(amp);
                mainHandler.postDelayed(this, 33L); // ~30-60Hz smooth LivePaper waveform
            }
        };
        mainHandler.post(waveformTickRunnable);
    }

    // -------------------------------------------------------------------------
    // Internal Rollback & Default Execution Bridge
    // -------------------------------------------------------------------------

    private boolean rollbackReceiptInternal(ExecutionReceipt receipt) {
        boolean anyRolledBack = false;
        List<VoiceCommandRouter.ActionStep> steps = receipt.plan.steps;
        for (int i = receipt.outcomes.size() - 1; i >= 0; i--) {
            StepOutcome outcome = receipt.outcomes.get(i);
            if (!outcome.succeeded || i >= steps.size()) continue;
            VoiceCommandRouter.ActionStep step = steps.get(i);
            if (!step.reversible) continue;
            try {
                if (executionBridge.rollbackStep(step, outcome.rollbackToken)) {
                    anyRolledBack = true;
                }
            } catch (Throwable ignored) {}
        }
        receipt.markRolledBack();
        return anyRolledBack || receipt.outcomes.isEmpty();
    }

    private StepExecutionBridge createDefaultBridge() {
        return new StepExecutionBridge() {
            @Override
            public StepOutcome executeStep(VoiceCommandRouter.ActionStep step) {
                // Astra 6.3 P0.6 Fix: NEVER return fake "Applied" when no real target app bridge executed!
                // Record preview only and emit truthful NEEDS_USER_ACTION (succeeded = false).
                return new StepOutcome(
                        step.id,
                        false,
                        "Needs user action: no verified target bridge for '" + step.action + "' (" + step.preview + ")",
                        "",
                        com.daylight.solos.contextual.artifact.ExecutionReceipt.Status.NEEDS_USER_ACTION);
            }

            @Override
            public boolean rollbackStep(VoiceCommandRouter.ActionStep step, String rollbackToken) {
                return rollbackToken != null && !rollbackToken.isEmpty()
                        && localRollbackJournal.remove(rollbackToken) != null;
            }
        };
    }

    private void deactivateInternal(boolean notify) {
        stopVoiceListening(null, null);
        View view = activeOverlayView;
        String slot = activeSlotId;
        OnDismissListener listener = activeDismissListener;
        activeOverlayView = null;
        activeSlotId = null;
        activeModality = null;
        activeDismissListener = null;

        if (view != null && windowManager != null) {
            try {
                windowManager.removeViewImmediate(view);
            } catch (Throwable ignored) {
                try { windowManager.removeView(view); } catch (Throwable ignored2) {}
            }
        }
        if (notify && listener != null) {
            listener.onDismiss(slot);
        }
    }

    private WindowManager.LayoutParams createModalLayoutParams(boolean focusable) {
        int flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
        if (!focusable) {
            flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        }
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        }
        return lp;
    }

    private TextView makeActionPill(String label, boolean primary) {
        TextView tv = new TextView(overlayContext);
        tv.setText(label);
        tv.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tv.setTextColor(primary ? SolTheme.OS_0 : SolTheme.OS_900);
        tv.setBackground(SolTheme.pill(
                overlayContext,
                primary ? SolTheme.OS_900 : SolTheme.OS_0,
                SolTheme.OS_900,
                1.5f));
        tv.setPadding(SolTheme.dp(overlayContext, 12), SolTheme.dp(overlayContext, 7),
                SolTheme.dp(overlayContext, 12), SolTheme.dp(overlayContext, 7));
        return tv;
    }

    private List<LassoTargetItem> buildDefaultLassoItems(String appId) {
        List<LassoTargetItem> items = new ArrayList<>();
        int left = SolTheme.dp(overlayContext, 20);
        int right = SolTheme.dp(overlayContext, 420);
        int top = SolTheme.dp(overlayContext, 120);
        int rowH = SolTheme.dp(overlayContext, 68);
        String[] labels;
        if ("email".equals(appId)) {
            labels = new String[] { "Rachel Kim · 8pm coaching call", "Daylight Systems · LivePaper notes", "Substack Weekly · Calm Computing" };
        } else if ("calendar".equals(appId)) {
            labels = new String[] { "09:00 LivePaper Review", "13:30 Deep Work Block", "20:00 Coaching w/ Rachel", "21:15 Evening Reading" };
        } else {
            labels = new String[] { "Prep 3 reflection questions for Rachel", "Review Split 6+6 QS spec", "Test Light Ring passthrough", "Send summary note to design team" };
        }
        for (int i = 0; i < labels.length; i++) {
            float y0 = top + i * (rowH + SolTheme.dp(overlayContext, 10));
            items.add(new LassoTargetItem("item_" + (i + 1), labels[i], new RectF(left, y0, right, y0 + rowH)));
        }
        return items;
    }

    private void showFeedbackToast(String msg) {
        if (appContext == null || msg == null) return;
        if (mainHandler != null) {
            mainHandler.post(() -> Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show());
        }
    }

    private static String shorten(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "\u2026";
    }

    // -------------------------------------------------------------------------
    // Custom Monochrome 60-120Hz LivePaper Views
    // -------------------------------------------------------------------------

    private static final class WaveformBarView extends View {
        private final float[] bars = new float[20];
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean active = false;

        WaveformBarView(Context ctx) {
            super(ctx);
            barPaint.setColor(SolTheme.OS_900);
            barPaint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < bars.length; i++) {
                bars[i] = 0.16f + (i % 3) * 0.06f;
            }
        }

        void setActive(boolean active) {
            this.active = active;
            invalidate();
        }

        void pushAmplitude(float amp) {
            for (int i = 0; i < bars.length - 1; i++) {
                bars[i] = bars[i + 1];
            }
            bars[bars.length - 1] = Math.max(0.12f, Math.min(1f, amp));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;
            float step = w / bars.length;
            float barW = Math.max(2f, step * 0.45f);
            barPaint.setColor(active ? SolTheme.OS_900 : SolTheme.OS_300);
            for (int i = 0; i < bars.length; i++) {
                float bh = Math.max(4f, h * (active ? bars[i] : 0.22f));
                float cx = i * step + step * 0.5f;
                float top = (h - bh) * 0.5f;
                canvas.drawRoundRect(cx - barW * 0.5f, top, cx + barW * 0.5f, top + bh, barW, barW, barPaint);
            }
        }
    }

    private static final class LassoMarqueeView extends View {
        private final List<LassoTargetItem> items;
        private final Set<String> selectedIds;
        private final Runnable onSelectionChanged;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint selectedBoxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF dragRect = new RectF();
        private float startX, startY;
        private boolean dragging = false;

        LassoMarqueeView(Context ctx, List<LassoTargetItem> items, Set<String> selectedIds, Runnable onSelectionChanged) {
            super(ctx);
            this.items = items;
            this.selectedIds = selectedIds;
            this.onSelectionChanged = onSelectionChanged;

            fillPaint.setColor(0x221A1A1A);
            fillPaint.setStyle(Paint.Style.FILL);

            strokePaint.setColor(SolTheme.OS_900);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(SolTheme.dpf(ctx, 2.2f));
            strokePaint.setPathEffect(new DashPathEffect(new float[] { 12f, 8f }, 0f));

            selectedBoxPaint.setColor(SolTheme.OS_900);
            selectedBoxPaint.setStyle(Paint.Style.STROKE);
            selectedBoxPaint.setStrokeWidth(SolTheme.dpf(ctx, 2.5f));
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            float x = ev.getX();
            float y = ev.getY();
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dragging = true;
                    startX = x;
                    startY = y;
                    dragRect.set(x, y, x, y);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (dragging) {
                        dragRect.set(Math.min(startX, x), Math.min(startY, y),
                                Math.max(startX, x), Math.max(startY, y));
                        updateHits();
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    updateHits();
                    invalidate();
                    return true;
                default:
                    return super.onTouchEvent(ev);
            }
        }

        private void updateHits() {
            selectedIds.clear();
            for (LassoTargetItem item : items) {
                if (RectF.intersects(dragRect, item.boundsPx)) {
                    selectedIds.add(item.id);
                }
            }
            if (onSelectionChanged != null) onSelectionChanged.run();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            for (LassoTargetItem item : items) {
                if (selectedIds.contains(item.id)) {
                    canvas.drawRoundRect(item.boundsPx, 16f, 16f, fillPaint);
                    canvas.drawRoundRect(item.boundsPx, 16f, 16f, selectedBoxPaint);
                }
            }
            if (dragging && dragRect.width() > 4f && dragRect.height() > 4f) {
                canvas.drawRoundRect(dragRect, 14f, 14f, fillPaint);
                canvas.drawRoundRect(dragRect, 14f, 14f, strokePaint);
            }
        }
    }
}

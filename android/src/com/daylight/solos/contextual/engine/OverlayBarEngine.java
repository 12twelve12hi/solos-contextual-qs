package com.daylight.solos.contextual.engine;

import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.shade.SolTheme;

import java.util.Locale;

/**
 * Floating Sol:OS bordered top/bottom pill HUD engine for timers, pacers, and media controls.
 *
 * Powers: Zoom Call Pace Bar, Calendar Next-Up Countdown, Todoist Focus Sprint, Kindle Chapter ETA
 * & Reading Pacer, Anki Card Pace & Streak Goal, Spotify Sleep Timer & +/-15s Skip Bar.
 */
public final class OverlayBarEngine {

    private static final String TAG = "SolOverlayBar";

    public interface DismissCallback {
        void onBarDismissed(String slotId);
    }

    private final Context context;
    private final WindowManager windowManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final QuickActionEngine quickActionEngine;

    private View pillRoot;
    private WindowManager.LayoutParams layoutParams;
    private TextView labelView;
    private TextView clockView;
    private TextView pauseBtn;
    private String activeSlotId;
    private DismissCallback dismissCallback;

    private String mode = "pomodoro";
    private String labelPrefix = "Timer";
    private int totalSeconds = 25 * 60;
    private int remainingSeconds = 25 * 60;
    private int elapsedSeconds = 0;
    private int warnRemainingSeconds = 5 * 60;
    private int targetWpm = 280;
    private int targetSecPerCard = 8;
    private int cardsDone = 8;
    private int cardsTarget = 50;
    private boolean paused = false;
    private boolean warnInverted = false;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (pillRoot == null) return;
            if (!paused) {
                elapsedSeconds++;
                if (remainingSeconds > 0) {
                    remainingSeconds--;
                }
                updateClockText();
            }
            mainHandler.postDelayed(this, 1000L);
        }
    };

    public OverlayBarEngine(Context context, QuickActionEngine quickActionEngine) {
        this.context = context.getApplicationContext();
        this.windowManager = (WindowManager) this.context.getSystemService(Context.WINDOW_SERVICE);
        this.quickActionEngine = quickActionEngine;
    }

    public boolean isActive() {
        return pillRoot != null;
    }

    public String getActiveSlotId() {
        return activeSlotId;
    }

    public boolean activate(String slotId, ShimSpec spec, DismissCallback callback) {
        if (spec == null) return false;
        if (!Settings.canDrawOverlays(context)) {
            Log.w(TAG, "Cannot show overlay bar: SYSTEM_ALERT_WINDOW not granted");
            return false;
        }
        deactivate();

        this.activeSlotId = slotId;
        this.dismissCallback = callback;
        this.mode = spec.getString("mode", "pomodoro");
        this.labelPrefix = spec.getString("labelPrefix", "Timer");
        int durationMinutes = Math.max(1, spec.getInt("durationMinutes", 25));
        this.totalSeconds = durationMinutes * 60;
        this.remainingSeconds = this.totalSeconds;
        this.elapsedSeconds = 0;
        this.warnRemainingSeconds = Math.max(0, spec.getInt("warnRemainingMinutes", 5)) * 60;
        this.targetWpm = spec.getInt("targetWpm", 280);
        this.targetSecPerCard = spec.getInt("targetSecondsPerCard", 8);
        this.cardsDone = spec.getInt("cardsDone", 8);
        this.cardsTarget = spec.getInt("cardsTarget", 50);
        this.paused = false;
        this.warnInverted = false;

        boolean bottom = "bottom_bar".equals(spec.getString("position", "top_pill"))
                || "bottom_pill".equals(spec.getString("position", "top_pill"));
        boolean showControls = spec.getBoolean("showControls", true);

        pillRoot = buildPillView(showControls);
        layoutParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        layoutParams.gravity = (bottom ? Gravity.BOTTOM : Gravity.TOP) | Gravity.CENTER_HORIZONTAL;
        layoutParams.y = SolTheme.dp(context, bottom ? 72 : 28);

        try {
            windowManager.addView(pillRoot, layoutParams);
        } catch (Throwable t) {
            Log.e(TAG, "Failed to attach OverlayBar", t);
            pillRoot = null;
            layoutParams = null;
            activeSlotId = null;
            return false;
        }

        updateClockText();
        mainHandler.removeCallbacks(tickRunnable);
        if (!"podcast_controls".equals(mode)) {
            mainHandler.postDelayed(tickRunnable, 1000L);
        }
        return true;
    }

    public void updateParam(String key, Object value) {
        if (pillRoot == null || key == null) return;
        if ("durationMinutes".equals(key)) {
            int mins = 25;
            if (value instanceof Number) mins = ((Number) value).intValue();
            else {
                try { mins = Integer.parseInt(String.valueOf(value)); } catch (Throwable ignored) {}
            }
            mins = Math.max(1, Math.min(180, mins));
            this.totalSeconds = mins * 60;
            this.remainingSeconds = this.totalSeconds;
            this.elapsedSeconds = 0;
            updateClockText();
        }
    }

    public void deactivate() {
        mainHandler.removeCallbacks(tickRunnable);
        if (pillRoot != null) {
            try {
                windowManager.removeViewImmediate(pillRoot);
            } catch (Throwable ignored) {
                try { windowManager.removeView(pillRoot); } catch (Throwable ignored2) {}
            }
            pillRoot = null;
            layoutParams = null;
        }
        activeSlotId = null;
        dismissCallback = null;
    }

    private View buildPillView(boolean showControls) {
        LinearLayout bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(SolTheme.pill(context, SolTheme.OS_0, SolTheme.OS_900, 1.5f));
        bar.setElevation(SolTheme.dpf(context, 6f));
        int hPad = SolTheme.dp(context, 14);
        int vPad = SolTheme.dp(context, 8);
        bar.setPadding(hPad, vPad, SolTheme.dp(context, 10), vPad);

        // Drag handle dot
        TextView grip = new TextView(context);
        grip.setText("⋮");
        grip.setTextColor(SolTheme.OS_300);
        grip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        grip.setPadding(0, 0, SolTheme.dp(context, 6), 0);
        bar.addView(grip);

        labelView = new TextView(context);
        labelView.setText(labelPrefix);
        labelView.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        labelView.setTextColor(SolTheme.OS_400);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        bar.addView(labelView);

        clockView = new TextView(context);
        clockView.setTypeface(SolTheme.FONT_MONO);
        clockView.setTextColor(SolTheme.OS_900);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        clockView.setPadding(SolTheme.dp(context, 8), 0, SolTheme.dp(context, 8), 0);
        bar.addView(clockView);

        if (showControls) {
            if ("podcast_controls".equals(mode)) {
                bar.addView(makeChip("-15s", v -> {
                    if (quickActionEngine != null) quickActionEngine.dispatchMediaAction("rewind");
                }));
                bar.addView(makeChip("⏯", v -> {
                    if (quickActionEngine != null) quickActionEngine.dispatchMediaAction("play_pause");
                }));
                bar.addView(makeChip("+15s", v -> {
                    if (quickActionEngine != null) quickActionEngine.dispatchMediaAction("fast_forward");
                }));
            } else if ("daily_goal".equals(mode)) {
                bar.addView(makeChip("+1", v -> {
                    cardsDone = Math.min(cardsTarget, cardsDone + 1);
                    updateClockText();
                }));
            } else {
                pauseBtn = makeChip("⏸", v -> {
                    paused = !paused;
                    pauseBtn.setText(paused ? "▶" : "⏸");
                });
                bar.addView(pauseBtn);
                bar.addView(makeChip("+5m", v -> {
                    remainingSeconds += 5 * 60;
                    totalSeconds += 5 * 60;
                    updateClockText();
                }));
            }
        }

        TextView closeBtn = makeChip("×", v -> {
            String dismissedId = activeSlotId;
            DismissCallback cb = dismissCallback;
            deactivate();
            if (cb != null && dismissedId != null) {
                cb.onBarDismissed(dismissedId);
            }
        });
        bar.addView(closeBtn);

        attachVerticalDrag(bar);
        return bar;
    }

    private TextView makeChip(String text, View.OnClickListener listener) {
        TextView btn = new TextView(context);
        btn.setText(text);
        btn.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        btn.setTextColor(SolTheme.OS_900);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(SolTheme.pill(context, SolTheme.OS_50, SolTheme.OS_100, 1f));
        int hp = SolTheme.dp(context, 9);
        int vp = SolTheme.dp(context, 4);
        btn.setPadding(hp, vp, hp, vp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = SolTheme.dp(context, 4);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(listener);
        return btn;
    }

    private void attachVerticalDrag(View target) {
        target.setOnTouchListener(new View.OnTouchListener() {
            private float startRawY;
            private int startY;
            private boolean dragging;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (layoutParams == null) return false;
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startRawY = event.getRawY();
                        startY = layoutParams.y;
                        dragging = false;
                        return false;
                    case MotionEvent.ACTION_MOVE:
                        float dy = event.getRawY() - startRawY;
                        if (Math.abs(dy) > SolTheme.dp(context, 6)) {
                            dragging = true;
                        }
                        if (dragging) {
                            boolean isBottom = (layoutParams.gravity & Gravity.BOTTOM) == Gravity.BOTTOM;
                            int delta = Math.round(isBottom ? -dy : dy);
                            layoutParams.y = Math.max(SolTheme.dp(context, 16), startY + delta);
                            try {
                                windowManager.updateViewLayout(pillRoot, layoutParams);
                            } catch (Throwable ignored) {}
                            return true;
                        }
                        return false;
                    default:
                        return dragging;
                }
            }
        });
    }

    private void updateClockText() {
        if (clockView == null || pillRoot == null) return;
        String text;
        if ("podcast_controls".equals(mode)) {
            text = "Skip ±15s";
        } else if ("reading_pacer".equals(mode)) {
            text = String.format(Locale.US, "%d wpm · %s", targetWpm, formatMmSs(remainingSeconds));
        } else if ("card_pace".equals(mode)) {
            text = String.format(Locale.US, "%ds/card · %s", targetSecPerCard, formatMmSs(remainingSeconds));
        } else if ("daily_goal".equals(mode)) {
            text = String.format(Locale.US, "%d/%d cards", cardsDone, cardsTarget);
        } else if ("call_timer".equals(mode)) {
            text = String.format(Locale.US, "%s · -%s", formatMmSs(elapsedSeconds), formatMmSs(remainingSeconds));
        } else {
            text = formatMmSs(remainingSeconds);
        }
        clockView.setText(text);

        // Gentle high-contrast inversion when within wrap-up warning window
        boolean shouldWarn = !"podcast_controls".equals(mode)
                && !"daily_goal".equals(mode)
                && warnRemainingSeconds > 0
                && remainingSeconds <= warnRemainingSeconds
                && remainingSeconds > 0;
        if (shouldWarn != warnInverted) {
            warnInverted = shouldWarn;
            pillRoot.setBackground(SolTheme.pill(
                    context,
                    shouldWarn ? SolTheme.OS_900 : SolTheme.OS_0,
                    SolTheme.OS_1000,
                    1.5f));
            labelView.setTextColor(shouldWarn ? SolTheme.OS_200 : SolTheme.OS_400);
            clockView.setTextColor(shouldWarn ? SolTheme.OS_0 : SolTheme.OS_900);
        }
    }

    private static String formatMmSs(int totalSec) {
        int s = Math.max(0, totalSec);
        int mins = s / 60;
        int secs = s % 60;
        return String.format(Locale.US, "%02d:%02d", mins, secs);
    }
}

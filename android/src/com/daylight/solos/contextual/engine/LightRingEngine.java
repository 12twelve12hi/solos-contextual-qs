package com.daylight.solos.contextual.engine;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.animation.PathInterpolator;

import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.shade.SolTheme;

import org.json.JSONObject;

/**
 * HERO ENGINE #1 — Zoom "Light Ring" Edge Illumination Overlay for Daylight DC1.
 *
 * Wave 2 Hardware-Grade Upgrades:
 * - Crash-proof synchronous hardware lease journal (.commit()) for screen_brightness_amber_rate,
 *   while relying on kernel-auto-restored lp.screenBrightness (zero global SCREEN_BRIGHTNESS leak!).
 * - Smooth ~280ms 60-120Hz ValueAnimator rotary-dimmer ocular ramp on activation (180ms fade-out)
 *   so dark-room night calls never flash-shock night-adapted eyes.
 * - Bottom Control Safe-Zone Arch Cutout (archCutoutDp) + asymmetric edgeMultipliers (top/right/bottom/left)
 *   + innerFeatherDp so Zoom's bottom toolbar stays 100% crisp and unobstructed.
 * - Proper Display-0 WindowContext (API 30+) + LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS for clean
 *   portrait <-> landscape rotation (1184x1584 <-> 1584x1184) across 200 & 270 dpi DC1 units.
 */
public final class LightRingEngine {

    private static final String TAG = "SolLightRing";
    private static final long RAMP_ON_MS = 280L;
    private static final long RAMP_OFF_MS = 180L;

    private final Context overlayContext;
    private final WindowManager windowManager;
    private final DisplayFrontlightController frontlight;

    private LightRingView ringView;
    private WindowManager.LayoutParams layoutParams;
    private ValueAnimator activeAnimator;
    private String activeSlotId;
    private ShimSpec activeSpec;
    private boolean boostBrightness = true;
    private float targetBrightness = 1.0f;
    private int amberRateTarget = DisplayFrontlightController.AMBER_MIN_PAPER_WHITE;
    private boolean preferPaperWhite = true;
    private boolean restoreOnDisable = true;
    private float archCutoutDp = LightRingGeometry.DEFAULT_ARCH_CUTOUT_DP;
    private LightRingGeometry.EdgeMultipliers edgeMultipliers = LightRingGeometry.EdgeMultipliers.UNIFORM;

    public LightRingEngine(Context context, DisplayFrontlightController frontlight) {
        this.overlayContext = createOverlayWindowContext(context);
        this.windowManager = (WindowManager) this.overlayContext.getSystemService(Context.WINDOW_SERVICE);
        this.frontlight = frontlight;
    }

    static Context createOverlayWindowContext(Context context) {
        Context app = context.getApplicationContext();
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

    public boolean isActive() {
        return ringView != null;
    }

    public String getActiveSlotId() {
        return activeSlotId;
    }

    public float getCurrentThicknessDp() {
        return ringView != null ? ringView.getThicknessDp() : LightRingGeometry.DEFAULT_THICKNESS_DP;
    }

    public float getCurrentTargetBrightness() {
        return targetBrightness;
    }

    public int getCurrentAmberRateTarget() {
        return amberRateTarget;
    }

    public boolean activate(String slotId, ShimSpec spec) {
        if (spec == null) return false;
        if (!Settings.canDrawOverlays(overlayContext)) {
            Log.w(TAG, "Cannot activate Light Ring: SYSTEM_ALERT_WINDOW not granted");
            return false;
        }

        cancelAnimator();
        boolean freshActivation = (ringView == null);
        if (freshActivation) {
            frontlight.acquireCrashSafeLease();
        }

        this.activeSlotId = slotId;
        this.activeSpec = spec;

        float thicknessDp = spec.getFloat("thicknessDp", LightRingGeometry.DEFAULT_THICKNESS_DP);
        float minThicknessDp = spec.getFloat("minThicknessDp", LightRingGeometry.DEFAULT_MIN_THICKNESS_DP);
        float maxThicknessDp = spec.getFloat("maxThicknessDp", LightRingGeometry.DEFAULT_MAX_THICKNESS_DP);
        float innerRadiusDp = spec.getFloat("innerCornerRadiusDp", LightRingGeometry.DEFAULT_INNER_RADIUS_DP);
        float featherDp = spec.hasParam("innerFeatherDp")
                ? spec.getFloat("innerFeatherDp", LightRingGeometry.DEFAULT_FEATHER_DP)
                : spec.getFloat("featherDp", LightRingGeometry.DEFAULT_FEATHER_DP);
        int color = SolTheme.parseColorSafe(spec.getString("color", "#FFFFFF"), SolTheme.OS_0);
        float opacity = spec.getFloat("opacity", 1.0f);
        this.archCutoutDp = spec.getFloat("archCutoutDp", LightRingGeometry.DEFAULT_ARCH_CUTOUT_DP);
        this.edgeMultipliers = parseEdgeMultipliers(spec.getConfig().optJSONObject("edgeMultipliers"));

        this.boostBrightness = spec.getBoolean("boostBrightness", true);
        this.targetBrightness = clampBrightness(spec.getFloat("targetBrightness", 1.0f));
        this.preferPaperWhite = spec.getBoolean("preferPaperWhiteFrontlight", true);
        this.amberRateTarget = clampAmberRate(spec.getInt(
                "amberRateTarget",
                preferPaperWhite ? DisplayFrontlightController.AMBER_MIN_PAPER_WHITE : 340));
        this.restoreOnDisable = spec.getBoolean("restoreOnDisable", true);

        if (freshActivation) {
            ringView = new LightRingView(overlayContext);
            ringView.configure(
                    thicknessDp, minThicknessDp, maxThicknessDp, innerRadiusDp,
                    color, opacity, featherDp, edgeMultipliers, archCutoutDp);
            ringView.setRampFraction(0f);
            layoutParams = buildOverlayParams();
            float startBrightness = Math.max(0.15f, frontlight.getSliderBrightness());
            if (boostBrightness) {
                layoutParams.screenBrightness = startBrightness;
            }
            try {
                windowManager.addView(ringView, layoutParams);
            } catch (Throwable t) {
                Log.e(TAG, "Failed to add LightRingView overlay", t);
                ringView = null;
                layoutParams = null;
                restoreDisplayIfNeeded();
                return false;
            }
            startRampAnimator(0f, 1f, startBrightness, targetBrightness, RAMP_ON_MS, null);
        } else {
            ringView.configure(
                    thicknessDp, minThicknessDp, maxThicknessDp, innerRadiusDp,
                    color, opacity, featherDp, edgeMultipliers, archCutoutDp);
            ringView.setRampFraction(1f);
            applyWindowBrightnessUpdate(targetBrightness);
        }

        // Only write amber register (protected by synchronous lease journal); panel luminance
        // is safely overridden per-window via lp.screenBrightness (auto-restored by WMS on SIGKILL!).
        applyAmberFrontlightTarget();
        return true;
    }

    public void updateParam(String key, Object value) {
        if (ringView == null || key == null) return;
        if ("thicknessDp".equals(key)) {
            ringView.setThicknessDp(toFloat(value, ringView.getThicknessDp()));
        } else if ("targetBrightness".equals(key)) {
            this.targetBrightness = clampBrightness(toFloat(value, targetBrightness));
            applyWindowBrightnessUpdate(targetBrightness);
        } else if ("boostBrightness".equals(key)) {
            this.boostBrightness = toBoolean(value, boostBrightness);
            applyWindowBrightnessUpdate(targetBrightness);
            if (boostBrightness) {
                applyAmberFrontlightTarget();
            } else {
                restoreDisplayIfNeeded();
            }
        } else if ("amberRateTarget".equals(key)) {
            this.amberRateTarget = clampAmberRate(Math.round(toFloat(value, amberRateTarget)));
            this.preferPaperWhite = (amberRateTarget <= DisplayFrontlightController.AMBER_MIN_PAPER_WHITE + 8);
            frontlight.writeAmberRate(amberRateTarget);
        } else if ("preferPaperWhiteFrontlight".equals(key)) {
            this.preferPaperWhite = toBoolean(value, preferPaperWhite);
            this.amberRateTarget = preferPaperWhite
                    ? DisplayFrontlightController.AMBER_MIN_PAPER_WHITE
                    : 380;
            frontlight.writeAmberRate(amberRateTarget);
        } else if ("opacity".equals(key)) {
            ringView.setOpacity(toFloat(value, 1.0f));
        } else if ("innerFeatherDp".equals(key) || "featherDp".equals(key)) {
            ringView.setFeatherDp(toFloat(value, LightRingGeometry.DEFAULT_FEATHER_DP));
        } else if ("archCutoutDp".equals(key)) {
            this.archCutoutDp = Math.max(0f, Math.min(120f, toFloat(value, 0f)));
            ringView.setArchCutoutDp(this.archCutoutDp);
        } else if ("edgeMultipliers".equals(key) && value instanceof JSONObject) {
            this.edgeMultipliers = parseEdgeMultipliers((JSONObject) value);
            ringView.setEdgeMultipliers(this.edgeMultipliers);
        }
    }

    public void deactivate() {
        deactivate(false);
    }

    public void deactivate(boolean immediate) {
        cancelAnimator();
        if (ringView == null) {
            activeSlotId = null;
            activeSpec = null;
            restoreDisplayIfNeeded();
            return;
        }
        if (immediate) {
            removeRingViewNow();
            activeSlotId = null;
            activeSpec = null;
            restoreDisplayIfNeeded();
            return;
        }
        final LightRingView fadingView = ringView;
        float startB = layoutParams != null && layoutParams.screenBrightness > 0f
                ? layoutParams.screenBrightness : targetBrightness;
        float endB = Math.max(0.15f, frontlight.getSliderBrightness());
        startRampAnimator(1f, 0f, startB, endB, RAMP_OFF_MS, () -> {
            if (ringView == fadingView) {
                removeRingViewNow();
                activeSlotId = null;
                activeSpec = null;
                restoreDisplayIfNeeded();
            }
        });
    }

    public void destroy() {
        restoreOnDisable = true;
        deactivate(true);
    }

    private void startRampAnimator(
            float fromAlpha, float toAlpha,
            float fromBrightness, float toBrightness,
            long durationMs, Runnable onEnd) {
        cancelAnimator();
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(durationMs);
        anim.setInterpolator(new PathInterpolator(0.22f, 0.61f, 0.36f, 1f));
        anim.addUpdateListener(a -> {
            float t = (Float) a.getAnimatedValue();
            if (ringView != null) {
                ringView.setRampFraction(fromAlpha + (toAlpha - fromAlpha) * t);
            }
            if (boostBrightness && layoutParams != null) {
                applyWindowBrightnessUpdate(fromBrightness + (toBrightness - fromBrightness) * t);
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;
            @Override public void onAnimationCancel(Animator animation) { cancelled = true; }
            @Override public void onAnimationEnd(Animator animation) {
                if (activeAnimator == animation) activeAnimator = null;
                if (!cancelled && onEnd != null) onEnd.run();
            }
        });
        activeAnimator = anim;
        anim.start();
    }

    private void cancelAnimator() {
        if (activeAnimator != null) {
            ValueAnimator a = activeAnimator;
            activeAnimator = null;
            a.cancel();
        }
    }

    private void removeRingViewNow() {
        if (ringView != null) {
            try {
                windowManager.removeViewImmediate(ringView);
            } catch (Throwable ignored) {
                try { windowManager.removeView(ringView); } catch (Throwable ignored2) {}
            }
            ringView = null;
            layoutParams = null;
        }
    }

    private WindowManager.LayoutParams buildOverlayParams() {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = 0;
        lp.y = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            lp.setFitInsetsTypes(0);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        lp.screenBrightness = boostBrightness
                ? targetBrightness
                : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        return lp;
    }

    private void applyWindowBrightnessUpdate(float brightness) {
        if (ringView == null || layoutParams == null) return;
        layoutParams.screenBrightness = boostBrightness
                ? clampBrightness(brightness)
                : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        try {
            windowManager.updateViewLayout(ringView, layoutParams);
        } catch (Throwable t) {
            Log.w(TAG, "updateViewLayout failed for LightRing", t);
        }
    }

    private void applyAmberFrontlightTarget() {
        if (!boostBrightness) return;
        if (preferPaperWhite) {
            frontlight.writeAmberRate(DisplayFrontlightController.AMBER_MIN_PAPER_WHITE);
        } else {
            frontlight.writeAmberRate(amberRateTarget);
        }
    }

    private void restoreDisplayIfNeeded() {
        if (restoreOnDisable) {
            frontlight.releaseAndRestoreCrashSafeLease();
        }
    }

    private static LightRingGeometry.EdgeMultipliers parseEdgeMultipliers(JSONObject obj) {
        if (obj == null) return LightRingGeometry.EdgeMultipliers.UNIFORM;
        return new LightRingGeometry.EdgeMultipliers(
                (float) obj.optDouble("top", 1.0),
                (float) obj.optDouble("right", 1.0),
                (float) obj.optDouble("bottom", 1.0),
                (float) obj.optDouble("left", 1.0));
    }

    private static float clampBrightness(float v) {
        return Math.max(0.25f, Math.min(1.0f, v));
    }

    private static int clampAmberRate(int rate) {
        return Math.max(
                DisplayFrontlightController.AMBER_MIN_PAPER_WHITE,
                Math.min(DisplayFrontlightController.AMBER_MAX_FULL, rate));
    }

    private static float toFloat(Object v, float fallback) {
        if (v instanceof Number) return ((Number) v).floatValue();
        try {
            return Float.parseFloat(String.valueOf(v));
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static boolean toBoolean(Object v, boolean fallback) {
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof String) {
            String s = ((String) v).trim().toLowerCase();
            if ("true".equals(s) || "1".equals(s)) return true;
            if ("false".equals(s) || "0".equals(s)) return false;
        }
        return fallback;
    }
}

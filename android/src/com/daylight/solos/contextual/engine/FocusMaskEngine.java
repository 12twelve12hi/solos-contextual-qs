package com.daylight.solos.contextual.engine;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.shade.SolTheme;

/**
 * Focus Mask / Reading Ruler / Privacy Curtain / Peripheral Edge Dimmer Engine.
 *
 * Wave 2 Upgrades:
 * - Hollow peripheral dimming (maskKind="peripheral_dim" or maskRegion="peripheral_edges") using
 *   Path.FillType.EVEN_ODD so the central content stays 100% crisp and clear!
 * - Automatic WCAG foreground ink contrast (white ink on dark masks, black ink on light masks —
 *   fixes the 1.00:1 black-on-black contrast collapse!).
 * - Proportional rotation-safe layout (MATCH_PARENT container with dynamic weights / onConfigurationChanged
 *   so 1184x1584 <-> 1584x1184 never leaves stale portrait pixel heights).
 */
public final class FocusMaskEngine {

    private static final String TAG = "SolFocusMask";

    public interface DismissCallback {
        void onMaskDismissed(String slotId);
    }

    private final Context overlayContext;
    private final WindowManager windowManager;

    private View maskRoot;
    private String activeSlotId;
    private DismissCallback dismissCallback;
    private RulerOverlayView rulerView;
    private PeripheralDimView peripheralView;
    private float rulerCenterRatio = 0.45f;

    public FocusMaskEngine(Context context) {
        this.overlayContext = LightRingEngine.createOverlayWindowContext(context);
        this.windowManager = (WindowManager) this.overlayContext.getSystemService(Context.WINDOW_SERVICE);
    }

    public boolean isActive() {
        return maskRoot != null;
    }

    public String getActiveSlotId() {
        return activeSlotId;
    }

    public boolean activate(String slotId, ShimSpec spec, DismissCallback callback) {
        if (spec == null) return false;
        if (!Settings.canDrawOverlays(overlayContext)) {
            Log.w(TAG, "Cannot show FocusMask: SYSTEM_ALERT_WINDOW not granted");
            return false;
        }
        deactivate();

        this.activeSlotId = slotId;
        this.dismissCallback = callback;

        String maskKind = spec.getString("maskKind", "dim_veil");
        String maskRegion = spec.getString("maskRegion", "full");
        int baseColor = SolTheme.parseColorSafe(spec.getString("color", "#1A1A1A"), SolTheme.OS_900);
        float opacity = Math.max(0.10f, Math.min(1.0f, spec.getFloat("opacity", 0.55f)));
        String headline = spec.getString("headline", "Focus Mask Active");
        String subtext = spec.getString("subtext", "Tap anywhere or toggle off in Quick Settings");
        float windowHeightDp = spec.getFloat("windowHeightDp", 96f);
        boolean passthrough = spec.getBoolean("touchPassthrough", spec.touchPassthrough);

        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;

        WindowManager.LayoutParams lp;

        if ("hide_self_view".equals(maskKind)) {
            flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            maskRoot = buildPipMaskCard(baseColor, headline);
            lp = new WindowManager.LayoutParams(
                    SolTheme.dp(overlayContext, 150),
                    SolTheme.dp(overlayContext, 200),
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    flags,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.BOTTOM | Gravity.END;
            lp.x = SolTheme.dp(overlayContext, 16);
            lp.y = SolTheme.dp(overlayContext, 110);
        } else if ("peripheral_dim".equals(maskKind) || "peripheral_edges".equals(maskRegion)) {
            // Always touch-passthrough hollow peripheral dimmer — never opaque full-screen veil!
            flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            peripheralView = new PeripheralDimView(overlayContext, baseColor, opacity);
            maskRoot = peripheralView;
            lp = fullScreenParams(flags);
        } else if ("reading_ruler".equals(maskKind)) {
            if (passthrough) {
                flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            }
            rulerView = new RulerOverlayView(overlayContext, baseColor, opacity, windowHeightDp);
            maskRoot = rulerView;
            lp = fullScreenParams(flags);
        } else if ("distraction_blinder".equals(maskKind) || "answer_reveal_mask".equals(maskKind)
                || "bottom_half".equals(maskRegion)) {
            if (passthrough) {
                flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            }
            // Rotation-safe full-screen container where bottom 50% holds the blinder proportionally
            maskRoot = buildProportionalBottomHalfMask(baseColor, opacity, headline, !passthrough);
            lp = fullScreenParams(flags);
        } else if ("privacy_curtain".equals(maskKind)) {
            maskRoot = buildCurtainView(baseColor, opacity, headline, subtext);
            lp = fullScreenParams(flags);
        } else {
            if (passthrough) {
                flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            }
            maskRoot = buildDimVeil(baseColor, opacity, !passthrough);
            lp = fullScreenParams(flags);
        }

        try {
            windowManager.addView(maskRoot, lp);
        } catch (Throwable t) {
            Log.e(TAG, "Failed to add FocusMask overlay", t);
            maskRoot = null;
            rulerView = null;
            peripheralView = null;
            activeSlotId = null;
            return false;
        }
        return true;
    }

    public void updateParam(String key, Object value) {
        if (key == null) return;
        if (rulerView != null && "windowHeightDp".equals(key)) {
            float h = 96f;
            if (value instanceof Number) h = ((Number) value).floatValue();
            rulerView.setWindowHeightDp(h);
        } else if (peripheralView != null && "opacity".equals(key)) {
            float o = 0.45f;
            if (value instanceof Number) o = ((Number) value).floatValue();
            peripheralView.setOpacity(o);
        }
    }

    public void deactivate() {
        if (maskRoot != null) {
            try {
                windowManager.removeViewImmediate(maskRoot);
            } catch (Throwable ignored) {
                try { windowManager.removeView(maskRoot); } catch (Throwable ignored2) {}
            }
            maskRoot = null;
        }
        rulerView = null;
        peripheralView = null;
        activeSlotId = null;
        dismissCallback = null;
    }

    private WindowManager.LayoutParams fullScreenParams(int flags) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            lp.setFitInsetsTypes(0);
        }
        return lp;
    }

    private View buildCurtainView(int baseColor, float opacity, String headline, String subtext) {
        int bg = Color.argb(Math.round(opacity * 255f), Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor));
        boolean darkSurface = SolTheme.isDarkColor(baseColor);
        int cardBg = darkSurface ? SolTheme.NIGHT_SURFACE : SolTheme.OS_0;
        int cardStroke = darkSurface ? SolTheme.OS_0 : SolTheme.OS_900;
        int titleInk = darkSurface ? SolTheme.OS_0 : SolTheme.OS_900;
        int subInk = darkSurface ? SolTheme.NIGHT_SECONDARY : SolTheme.OS_400;

        FrameLayout root = new FrameLayout(overlayContext);
        root.setBackgroundColor(bg);

        LinearLayout card = new LinearLayout(overlayContext);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(SolTheme.roundedBox(overlayContext, cardBg, cardStroke, 1.5f, 18f));
        int p = SolTheme.dp(overlayContext, 24);
        card.setPadding(p, p, p, p);

        TextView title = new TextView(overlayContext);
        title.setText(headline);
        title.setTypeface(SolTheme.FONT_DISPLAY);
        title.setTextColor(titleInk);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        card.addView(title);

        TextView sub = new TextView(overlayContext);
        sub.setText(subtext);
        sub.setTypeface(SolTheme.FONT_SANS);
        sub.setTextColor(subInk);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setPadding(0, SolTheme.dp(overlayContext, 8), 0, SolTheme.dp(overlayContext, 16));
        card.addView(sub);

        TextView dismiss = new TextView(overlayContext);
        dismiss.setText("Dismiss Curtain");
        dismiss.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        dismiss.setTextColor(darkSurface ? SolTheme.OS_900 : SolTheme.OS_0);
        dismiss.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        dismiss.setBackground(SolTheme.pill(
                overlayContext,
                darkSurface ? SolTheme.OS_0 : SolTheme.OS_900,
                darkSurface ? SolTheme.OS_0 : SolTheme.OS_900,
                1f));
        dismiss.setPadding(SolTheme.dp(overlayContext, 22), SolTheme.dp(overlayContext, 12),
                SolTheme.dp(overlayContext, 22), SolTheme.dp(overlayContext, 12));
        dismiss.setOnClickListener(v -> dismissByUser());
        card.addView(dismiss);

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(card, clp);
        root.setOnClickListener(v -> dismissByUser());
        return root;
    }

    private View buildProportionalBottomHalfMask(int baseColor, float opacity, String headline, boolean clickable) {
        int bg = Color.argb(Math.round(opacity * 255f), Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor));
        boolean darkSurface = SolTheme.isDarkColor(baseColor);
        int textInk = darkSurface ? SolTheme.OS_0 : SolTheme.OS_900;
        int ruleInk = darkSurface ? SolTheme.OS_0 : SolTheme.OS_900;

        LinearLayout outer = new LinearLayout(overlayContext);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Color.TRANSPARENT);

        View topSpacer = new View(overlayContext);
        outer.addView(topSpacer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout box = new LinearLayout(overlayContext);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackgroundColor(bg);

        View topRule = new View(overlayContext);
        topRule.setBackgroundColor(ruleInk);
        box.addView(topRule, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(2, SolTheme.dp(overlayContext, 1.5f))));

        TextView tv = new TextView(overlayContext);
        tv.setText(headline);
        tv.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        tv.setTextColor(textInk);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(SolTheme.dp(overlayContext, 20), SolTheme.dp(overlayContext, 32),
                SolTheme.dp(overlayContext, 20), SolTheme.dp(overlayContext, 24));
        box.addView(tv);

        if (clickable) {
            box.setOnClickListener(v -> dismissByUser());
        }
        outer.addView(box, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return outer;
    }

    private View buildPipMaskCard(int baseColor, String headline) {
        boolean darkSurface = SolTheme.isDarkColor(baseColor);
        LinearLayout card = new LinearLayout(overlayContext);
        card.setGravity(Gravity.CENTER);
        card.setBackground(SolTheme.roundedBox(
                overlayContext,
                baseColor,
                darkSurface ? SolTheme.NIGHT_BORDER : SolTheme.OS_200,
                1.5f,
                14f));
        TextView tv = new TextView(overlayContext);
        tv.setText(headline);
        tv.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        tv.setTextColor(darkSurface ? SolTheme.OS_0 : SolTheme.OS_900);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        card.addView(tv);
        return card;
    }

    private View buildDimVeil(int baseColor, float opacity, boolean tapDismiss) {
        View veil = new View(overlayContext);
        int bg = Color.argb(Math.round(opacity * 255f), Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor));
        veil.setBackgroundColor(bg);
        if (tapDismiss) {
            veil.setOnClickListener(v -> dismissByUser());
        }
        return veil;
    }

    private void dismissByUser() {
        String id = activeSlotId;
        DismissCallback cb = dismissCallback;
        deactivate();
        if (cb != null && id != null) {
            cb.onMaskDismissed(id);
        }
    }

    /**
     * Hollow peripheral edge dimmer using Path.FillType.EVEN_ODD so central content stays crystal clear
     * while the outer perimeter is gently dimmed. Handles portrait <-> landscape cleanly.
     */
    private static final class PeripheralDimView extends View {
        private final Paint dimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF inner = new RectF();
        private final int baseColor;
        private float opacity;

        PeripheralDimView(Context ctx, int color, float opacity) {
            super(ctx);
            this.baseColor = color;
            this.opacity = Math.max(0.10f, Math.min(0.90f, opacity));
            path.setFillType(Path.FillType.EVEN_ODD);
            applyColor();
        }

        void setOpacity(float op) {
            this.opacity = Math.max(0.10f, Math.min(0.90f, op));
            applyColor();
            invalidate();
        }

        private void applyColor() {
            int alpha = Math.round(opacity * 255f);
            dimPaint.setColor(Color.argb(alpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)));
        }

        @Override
        protected void onConfigurationChanged(Configuration newConfig) {
            super.onConfigurationChanged(newConfig);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            float mx = w * 0.14f;
            float my = h * 0.12f;
            float r = SolTheme.dpf(getContext(), 20f);
            path.reset();
            path.addRect(0f, 0f, w, h, Path.Direction.CW);
            inner.set(mx, my, w - mx, h - my);
            path.addRoundRect(inner, r, r, Path.Direction.CW);
            canvas.drawPath(path, dimPaint);
        }
    }

    private final class RulerOverlayView extends View {
        private final Paint dimPaint = new Paint();
        private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float windowHeightDp;

        RulerOverlayView(Context ctx, int color, float opacity, float windowHeightDp) {
            super(ctx);
            this.windowHeightDp = windowHeightDp;
            int alpha = Math.round(opacity * 255f);
            dimPaint.setColor(Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)));
            guidePaint.setColor(SolTheme.OS_900);
            guidePaint.setStrokeWidth(Math.max(2f, SolTheme.dpf(ctx, 1.5f)));
        }

        void setWindowHeightDp(float dp) {
            this.windowHeightDp = Math.max(48f, Math.min(240f, dp));
            invalidate();
        }

        @Override
        protected void onConfigurationChanged(Configuration newConfig) {
            super.onConfigurationChanged(newConfig);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            float bandPx = SolTheme.dpf(getContext(), windowHeightDp);
            float centerY = h * rulerCenterRatio;
            float top = Math.max(0f, centerY - bandPx * 0.5f);
            float bottom = Math.min(h, centerY + bandPx * 0.5f);

            canvas.drawRect(0f, 0f, w, top, dimPaint);
            canvas.drawRect(0f, bottom, w, h, dimPaint);
            canvas.drawLine(0f, top, w, top, guidePaint);
            canvas.drawLine(0f, bottom, w, bottom, guidePaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_MOVE && getHeight() > 0) {
                rulerCenterRatio = Math.max(0.12f, Math.min(0.88f, event.getY() / getHeight()));
                invalidate();
                return true;
            }
            return super.onTouchEvent(event);
        }
    }
}

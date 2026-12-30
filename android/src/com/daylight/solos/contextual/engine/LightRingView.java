package com.daylight.solos.contextual.engine;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import com.daylight.solos.contextual.shade.SolTheme;

/**
 * Custom hardware-accelerated View for the Sol:OS Zoom "Light Ring" hero shim.
 *
 * Uses Path.FillType.EVEN_ODD (with optional Path.Op.DIFFERENCE bottom arch cutout) to carve a crisp
 * rounded inner aperture out of a pure #FFFFFF full-viewport rectangle across ALL 4 edges, with:
 * - Asymmetric edgeMultipliers (top/right/bottom/left)
 * - Bottom Control Safe-Zone Arch Cutout (archCutoutDp) so Zoom's Mute/Video/Leave bar stays 100% clear
 * - Soft inner luminance feather ramp (innerFeatherDp)
 * - Smooth 60-120Hz rampFraction for ~300ms rotary-dimmer ocular comfort (ZERO EPD hacks!)
 */
public final class LightRingView extends View {

    private float thicknessDp = LightRingGeometry.DEFAULT_THICKNESS_DP;
    private float minThicknessDp = LightRingGeometry.DEFAULT_MIN_THICKNESS_DP;
    private float maxThicknessDp = LightRingGeometry.DEFAULT_MAX_THICKNESS_DP;
    private float innerCornerRadiusDp = LightRingGeometry.DEFAULT_INNER_RADIUS_DP;
    private float featherDp = LightRingGeometry.DEFAULT_FEATHER_DP;
    private float archCutoutDp = LightRingGeometry.DEFAULT_ARCH_CUTOUT_DP;
    private LightRingGeometry.EdgeMultipliers edgeMultipliers = LightRingGeometry.EdgeMultipliers.UNIFORM;
    private int ringColor = SolTheme.OS_0;
    private float ringOpacity = 1.0f;
    private float rampFraction = 1.0f;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint featherPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hairlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path outerPath = new Path();
    private final Path cutoutPath = new Path();
    private final Path ringPath = new Path();
    private final RectF innerRect = new RectF();
    private final RectF archRect = new RectF();
    private final RectF featherRect = new RectF();

    public LightRingView(Context context) {
        super(context);
        setWillNotDraw(false);
        fillPaint.setStyle(Paint.Style.FILL);
        featherPaint.setStyle(Paint.Style.STROKE);
        hairlinePaint.setStyle(Paint.Style.STROKE);
        hairlinePaint.setColor(SolTheme.OS_100_ALPHA);
        ringPath.setFillType(Path.FillType.EVEN_ODD);
        applyPaintConfig();
    }

    public void configure(
            float thicknessDp,
            float minThicknessDp,
            float maxThicknessDp,
            float innerCornerRadiusDp,
            int color,
            float opacity,
            float featherDp,
            LightRingGeometry.EdgeMultipliers edgeMultipliers,
            float archCutoutDp) {
        this.minThicknessDp = minThicknessDp > 0f ? minThicknessDp : LightRingGeometry.DEFAULT_MIN_THICKNESS_DP;
        this.maxThicknessDp = maxThicknessDp > 0f ? maxThicknessDp : LightRingGeometry.DEFAULT_MAX_THICKNESS_DP;
        this.thicknessDp = LightRingGeometry.clampThicknessDp(thicknessDp, this.minThicknessDp, this.maxThicknessDp);
        this.innerCornerRadiusDp = Math.max(0f, innerCornerRadiusDp);
        this.ringColor = color;
        this.ringOpacity = Math.max(0.15f, Math.min(1.0f, opacity));
        this.featherDp = Math.max(0f, featherDp);
        this.edgeMultipliers = edgeMultipliers != null ? edgeMultipliers : LightRingGeometry.EdgeMultipliers.UNIFORM;
        this.archCutoutDp = Math.max(0f, Math.min(120f, archCutoutDp));
        applyPaintConfig();
        invalidate();
    }

    public void setThicknessDp(float thicknessDp) {
        this.thicknessDp = LightRingGeometry.clampThicknessDp(thicknessDp, minThicknessDp, maxThicknessDp);
        invalidate();
    }

    public float getThicknessDp() {
        return thicknessDp;
    }

    public void setOpacity(float opacity) {
        this.ringOpacity = Math.max(0.15f, Math.min(1.0f, opacity));
        applyPaintConfig();
        invalidate();
    }

    public void setFeatherDp(float featherDp) {
        this.featherDp = Math.max(0f, featherDp);
        invalidate();
    }

    public void setArchCutoutDp(float archCutoutDp) {
        this.archCutoutDp = Math.max(0f, Math.min(120f, archCutoutDp));
        invalidate();
    }

    public void setEdgeMultipliers(LightRingGeometry.EdgeMultipliers multipliers) {
        this.edgeMultipliers = multipliers != null ? multipliers : LightRingGeometry.EdgeMultipliers.UNIFORM;
        invalidate();
    }

    public LightRingGeometry.EdgeMultipliers getEdgeMultipliers() {
        return edgeMultipliers;
    }

    public void setRampFraction(float fraction) {
        this.rampFraction = Math.max(0f, Math.min(1f, fraction));
        applyPaintConfig();
        invalidate();
    }

    private void applyPaintConfig() {
        float effectiveOpacity = ringOpacity * rampFraction;
        int alpha = Math.round(effectiveOpacity * 255f);
        fillPaint.setColor(Color.argb(alpha, Color.red(ringColor), Color.green(ringColor), Color.blue(ringColor)));
        hairlinePaint.setStrokeWidth(Math.max(1f, SolTheme.dpf(getContext(), 1f)));
        hairlinePaint.setAlpha(Math.round(0x14 * rampFraction));
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyPaintConfig();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || rampFraction <= 0.005f) return;

        float density = getResources().getDisplayMetrics().density;
        LightRingGeometry.Bounds b = LightRingGeometry.compute(
                w, h, density, thicknessDp, minThicknessDp, maxThicknessDp,
                innerCornerRadiusDp, featherDp, edgeMultipliers, archCutoutDp);

        innerRect.set(b.innerLeft, b.innerTop, b.innerRight, b.innerBottom);

        if (b.hasArchCutout()) {
            // Carve BOTH the rounded center aperture AND the bottom control safe-zone arch out of the ring
            outerPath.reset();
            outerPath.addRect(0f, 0f, w, h, Path.Direction.CW);

            cutoutPath.reset();
            cutoutPath.addRoundRect(innerRect, b.innerCornerRadiusPx, b.innerCornerRadiusPx, Path.Direction.CW);
            float archR = Math.min(b.innerCornerRadiusPx, (b.archRight - b.archLeft) * 0.25f);
            archRect.set(b.archLeft, b.archTop, b.archRight, h + archR);
            cutoutPath.addRoundRect(archRect, archR, archR, Path.Direction.CW);

            ringPath.reset();
            ringPath.op(outerPath, cutoutPath, Path.Op.DIFFERENCE);
            canvas.drawPath(ringPath, fillPaint);
        } else {
            ringPath.reset();
            ringPath.setFillType(Path.FillType.EVEN_ODD);
            ringPath.addRect(0f, 0f, w, h, Path.Direction.CW);
            ringPath.addRoundRect(innerRect, b.innerCornerRadiusPx, b.innerCornerRadiusPx, Path.Direction.CW);
            canvas.drawPath(ringPath, fillPaint);
        }

        // Optional soft inner feather ramp (3 stepped concentric translucent strokes toward center)
        if (b.featherWidthPx > 1f) {
            int steps = 3;
            float stepW = b.featherWidthPx / steps;
            for (int i = 0; i < steps; i++) {
                float inset = (i + 0.5f) * stepW;
                float frac = (steps - i) / (float) (steps + 1);
                int alpha = Math.round(ringOpacity * rampFraction * frac * 140f);
                featherPaint.setColor(Color.argb(
                        alpha, Color.red(ringColor), Color.green(ringColor), Color.blue(ringColor)));
                featherPaint.setStrokeWidth(stepW + 0.5f);
                featherRect.set(
                        b.innerLeft + inset,
                        b.innerTop + inset,
                        b.innerRight - inset,
                        b.innerBottom - inset);
                float r = Math.max(0f, b.innerCornerRadiusPx - inset);
                canvas.drawRoundRect(featherRect, r, r, featherPaint);
            }
        }

        // Subtle Sol:OS paper-frame inner hairline
        canvas.drawRoundRect(innerRect, b.innerCornerRadiusPx, b.innerCornerRadiusPx, hairlinePaint);
    }
}

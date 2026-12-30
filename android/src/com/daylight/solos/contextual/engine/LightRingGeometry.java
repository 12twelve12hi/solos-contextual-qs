package com.daylight.solos.contextual.engine;

/**
 * Pure JVM-testable geometry calculator for the Daylight DC1 Light Ring illumination border.
 *
 * Supports:
 * - Density-scaled thickness across 200 dpi (1.25x) and 270 dpi (1.6875x) DC1 units in both
 *   portrait (1184x1584) and landscape (1584x1184).
 * - Asymmetric per-edge multipliers (top, right, bottom, left) so conversational refinements like
 *   "make the top border thicker and softer" render accurately.
 * - Bottom Control Safe-Zone Cutout / Arch Mode (archCutoutDp) so Zoom's bottom Mute/Video/Leave
 *   toolbar remains 100% legible and unobstructed!
 * - Inner aperture safety guard preserving >= 40% of each axis.
 */
public final class LightRingGeometry {

    public static final float DEFAULT_MIN_THICKNESS_DP = 16f;
    public static final float DEFAULT_MAX_THICKNESS_DP = 96f;
    public static final float DEFAULT_THICKNESS_DP = 36f;
    public static final float DEFAULT_INNER_RADIUS_DP = 24f;
    public static final float DEFAULT_FEATHER_DP = 8f;
    public static final float DEFAULT_ARCH_CUTOUT_DP = 0f;

    public static final class EdgeMultipliers {
        public final float top;
        public final float right;
        public final float bottom;
        public final float left;

        public static final EdgeMultipliers UNIFORM = new EdgeMultipliers(1f, 1f, 1f, 1f);

        public EdgeMultipliers(float top, float right, float bottom, float left) {
            this.top = clampMul(top);
            this.right = clampMul(right);
            this.bottom = clampMul(bottom);
            this.left = clampMul(left);
        }

        private static float clampMul(float v) {
            if (Float.isNaN(v) || v <= 0f) return 1f;
            return Math.max(0.25f, Math.min(2.5f, v));
        }
    }

    public static final class Bounds {
        public final int viewportWidthPx;
        public final int viewportHeightPx;
        public final float thicknessDp;
        public final float thicknessPx;
        public final float topPx;
        public final float rightPx;
        public final float bottomPx;
        public final float leftPx;
        public final float innerLeft;
        public final float innerTop;
        public final float innerRight;
        public final float innerBottom;
        public final float innerCornerRadiusPx;
        public final float featherWidthPx;
        public final float archCutoutPx;
        public final float archLeft;
        public final float archRight;
        public final float archTop;

        public Bounds(
                int viewportWidthPx,
                int viewportHeightPx,
                float thicknessDp,
                float thicknessPx,
                float topPx,
                float rightPx,
                float bottomPx,
                float leftPx,
                float innerLeft,
                float innerTop,
                float innerRight,
                float innerBottom,
                float innerCornerRadiusPx,
                float featherWidthPx,
                float archCutoutPx,
                float archLeft,
                float archRight,
                float archTop) {
            this.viewportWidthPx = viewportWidthPx;
            this.viewportHeightPx = viewportHeightPx;
            this.thicknessDp = thicknessDp;
            this.thicknessPx = thicknessPx;
            this.topPx = topPx;
            this.rightPx = rightPx;
            this.bottomPx = bottomPx;
            this.leftPx = leftPx;
            this.innerLeft = innerLeft;
            this.innerTop = innerTop;
            this.innerRight = innerRight;
            this.innerBottom = innerBottom;
            this.innerCornerRadiusPx = innerCornerRadiusPx;
            this.featherWidthPx = featherWidthPx;
            this.archCutoutPx = archCutoutPx;
            this.archLeft = archLeft;
            this.archRight = archRight;
            this.archTop = archTop;
        }

        public boolean hasArchCutout() {
            return archCutoutPx > 1f && archRight > archLeft;
        }

        public float innerWidth() {
            return Math.max(0f, innerRight - innerLeft);
        }

        public float innerHeight() {
            return Math.max(0f, innerBottom - innerTop);
        }

        public float illuminatedAreaFraction() {
            float total = viewportWidthPx * (float) viewportHeightPx;
            if (total <= 0f) return 0f;
            float aperture = innerWidth() * innerHeight();
            if (hasArchCutout()) {
                float cutoutW = Math.max(0f, archRight - archLeft);
                float cutoutH = Math.max(0f, viewportHeightPx - archTop);
                aperture = Math.min(total, aperture + cutoutW * Math.min(bottomPx, cutoutH));
            }
            return Math.max(0f, Math.min(1f, 1f - (aperture / total)));
        }
    }

    private LightRingGeometry() {}

    public static float clampThicknessDp(float thicknessDp, float minDp, float maxDp) {
        float lo = Math.max(8f, minDp > 0f ? minDp : DEFAULT_MIN_THICKNESS_DP);
        float hi = Math.max(lo, maxDp > 0f ? maxDp : DEFAULT_MAX_THICKNESS_DP);
        return Math.max(lo, Math.min(hi, thicknessDp));
    }

    public static Bounds compute(
            int viewportWidthPx,
            int viewportHeightPx,
            float density,
            float requestedThicknessDp,
            float minThicknessDp,
            float maxThicknessDp,
            float innerCornerRadiusDp,
            float featherDp) {
        return compute(
                viewportWidthPx,
                viewportHeightPx,
                density,
                requestedThicknessDp,
                minThicknessDp,
                maxThicknessDp,
                innerCornerRadiusDp,
                featherDp,
                EdgeMultipliers.UNIFORM,
                DEFAULT_ARCH_CUTOUT_DP);
    }

    public static Bounds compute(
            int viewportWidthPx,
            int viewportHeightPx,
            float density,
            float requestedThicknessDp,
            float minThicknessDp,
            float maxThicknessDp,
            float innerCornerRadiusDp,
            float featherDp,
            EdgeMultipliers multipliers,
            float archCutoutDp) {
        float safeDensity = density > 0f ? density : 1.0f;
        EdgeMultipliers mul = multipliers != null ? multipliers : EdgeMultipliers.UNIFORM;
        float clampedDp = clampThicknessDp(requestedThicknessDp, minThicknessDp, maxThicknessDp);
        float rawThicknessPx = clampedDp * safeDensity;

        int minDim = Math.max(1, Math.min(viewportWidthPx, viewportHeightPx));
        float maxSafeThicknessPx = minDim * 0.30f;
        float baseThicknessPx = Math.min(rawThicknessPx, maxSafeThicknessPx);

        float leftPx = baseThicknessPx * mul.left;
        float rightPx = baseThicknessPx * mul.right;
        float topPx = baseThicknessPx * mul.top;
        float bottomPx = baseThicknessPx * mul.bottom;

        // Guarantee >= 40% unobstructed aperture on both X and Y axes
        float maxTotalX = viewportWidthPx * 0.60f;
        if (leftPx + rightPx > maxTotalX && (leftPx + rightPx) > 0f) {
            float scale = maxTotalX / (leftPx + rightPx);
            leftPx *= scale;
            rightPx *= scale;
        }
        float maxTotalY = viewportHeightPx * 0.60f;
        if (topPx + bottomPx > maxTotalY && (topPx + bottomPx) > 0f) {
            float scale = maxTotalY / (topPx + bottomPx);
            topPx *= scale;
            bottomPx *= scale;
        }

        float innerLeft = leftPx;
        float innerTop = topPx;
        float innerRight = Math.max(innerLeft, viewportWidthPx - rightPx);
        float innerBottom = Math.max(innerTop, viewportHeightPx - bottomPx);

        float maxRadius = Math.min(innerRight - innerLeft, innerBottom - innerTop) * 0.25f;
        float radiusPx = Math.max(0f, Math.min(innerCornerRadiusDp * safeDensity, maxRadius));
        float minEdgePx = Math.min(Math.min(leftPx, rightPx), Math.min(topPx, bottomPx));
        float featherPx = Math.max(0f, Math.min(featherDp * safeDensity, Math.max(baseThicknessPx * 0.5f, minEdgePx)));

        // Bottom Control Safe-Zone Cutout (Arch Mode): leaves Zoom's centered Mute/Video/Leave bar clear
        float archPx = Math.max(0f, Math.min(120f, archCutoutDp)) * safeDensity;
        float archLeft = 0f;
        float archRight = 0f;
        float archTop = viewportHeightPx;
        if (archPx > 1f) {
            float safeMarginX = Math.max(leftPx, rightPx) + Math.min(viewportWidthPx * 0.08f, 36f * safeDensity);
            archLeft = Math.min(viewportWidthPx * 0.25f, safeMarginX);
            archRight = Math.max(viewportWidthPx * 0.75f, viewportWidthPx - safeMarginX);
            archTop = Math.max(innerTop + 20f, viewportHeightPx - Math.max(archPx, bottomPx));
        }

        return new Bounds(
                viewportWidthPx,
                viewportHeightPx,
                clampedDp,
                baseThicknessPx,
                topPx,
                rightPx,
                bottomPx,
                leftPx,
                innerLeft,
                innerTop,
                innerRight,
                innerBottom,
                radiusPx,
                featherPx,
                archPx,
                archLeft,
                archRight,
                archTop);
    }
}

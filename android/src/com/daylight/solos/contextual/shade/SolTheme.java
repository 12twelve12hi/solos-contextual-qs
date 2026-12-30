package com.daylight.solos.contextual.shade;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;

/**
 * Official Daylight Sol:OS 8-bit grayscale design tokens & density-safe sizing helpers.
 *
 * Hardware target: Daylight DC1 LivePaper Reflective/Transflective LCD (60-120Hz, 8-bit grayscale).
 * Never assumes 270 dpi (DC1 fleet spans 200 dpi consumer and 270 dpi dev units).
 * Enforces WCAG AA (>=4.5:1) / AAA (>=7.0:1) contrast in BOTH Day Paper and Night Invert polarities.
 */
public final class SolTheme {

    // Official Sol:OS Neutral Scale (Day Paper Mode)
    public static final int OS_0 = 0xFFFFFFFF;         // Base paper ground / pure white Light Ring
    public static final int OS_50 = 0xFFF7F7F7;        // Surface panels / cards / inactive tiles
    public static final int OS_100 = 0xFFDCD5C9;       // Solid hairline border fallback
    public static final int OS_100_ALPHA = 0x14000000; // rgba(0,0,0,0.08) hairline
    public static final int OS_150 = 0xFFF5F5F5;       // Recessed canvas / track / well
    public static final int OS_200 = 0xFFCCCCCC;       // Crisp inactive tile border / disabled
    public static final int OS_300 = 0xFF858585;       // Decorative glyphs & >=24sp only (never <18sp!)
    public static final int OS_400 = 0xFF535353;       // Secondary ink / subtitles (7.69:1 AAA on #FFF)
    public static final int OS_800 = 0xFF343434;       // Pressed dark fields
    public static final int OS_900 = 0xFF1A1A1A;       // Primary ink / active tile fill (17.4:1 AAA)
    public static final int OS_1000 = 0xFF000000;      // Max black ink / high-contrast borders

    // Calibrated Sol:OS Brand Grays (49 gray levels apart)
    public static final int BRAND_YELLOW = 0xFFCECECE;
    public static final int BRAND_AMBER = 0xFF9D9D9E;
    public static final int BRAND_ORANGE = 0xFF6C6C6D;

    // Night Polarity Tokens
    public static final int NIGHT_BG = 0xFF121212;
    public static final int NIGHT_SURFACE = 0xFF1A1A1A;
    public static final int NIGHT_BORDER = 0xFF545454;
    public static final int NIGHT_RECESS = 0xFF2B2B2B;
    public static final int NIGHT_SECONDARY = 0xFFD9D9D9;
    public static final int NIGHT_PRIMARY = 0xFFFFFFFF;

    // Typography
    public static final Typeface FONT_DISPLAY = Typeface.create(Typeface.SERIF, Typeface.BOLD);
    public static final Typeface FONT_SERIF = Typeface.create(Typeface.SERIF, Typeface.NORMAL);
    public static final Typeface FONT_SANS = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL);
    public static final Typeface FONT_SANS_MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static final Typeface FONT_MONO = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL);

    private SolTheme() {}

    public static int dp(Context ctx, float dp) {
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        return Math.round(dp * dm.density);
    }

    public static float dpf(Context ctx, float dp) {
        return dp * ctx.getResources().getDisplayMetrics().density;
    }

    public static float sp(Context ctx, float sp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, sp, ctx.getResources().getDisplayMetrics());
    }

    public static int bgGround(boolean dark) {
        return dark ? NIGHT_BG : OS_0;
    }

    public static int bgSurface(boolean dark) {
        return dark ? NIGHT_SURFACE : OS_50;
    }

    public static int bgRecessed(boolean dark) {
        return dark ? NIGHT_RECESS : OS_150;
    }

    public static int borderHairline(boolean dark) {
        return dark ? NIGHT_BORDER : OS_200;
    }

    public static int borderStrong(boolean dark) {
        return dark ? OS_0 : OS_900;
    }

    public static int inkPrimary(boolean dark) {
        return dark ? NIGHT_PRIMARY : OS_900;
    }

    /** >= 7.0:1 AAA secondary ink for both Day (#535353 on #FFF/#F7F7F7) and Night (#D9D9D9 on #121212). */
    public static int inkSecondary(boolean dark) {
        return dark ? NIGHT_SECONDARY : OS_400;
    }

    /** Safe tertiary ink (>= 7.0:1 for <18sp text; never returns 3.69:1 #858585 for small copy). */
    public static int inkTertiary(boolean dark) {
        return dark ? NIGHT_SECONDARY : OS_400;
    }

    public static int activeFill(boolean dark) {
        return dark ? OS_0 : OS_900;
    }

    public static int activeInk(boolean dark) {
        return dark ? OS_900 : OS_0;
    }

    /**
     * High-contrast secondary ink inside an active (inverted) tile:
     * - Dark Mode (active fill is #FFFFFF): returns #535353 (7.69:1 AAA, fixing 1.61:1 bug!)
     * - Day Mode (active fill is #1A1A1A): returns #CCCCCC (10.84:1 AAA)
     */
    public static int activeSecondaryInk(boolean dark) {
        return dark ? OS_400 : OS_200;
    }

    /** Returns true when the given opaque color has dark perceived luminance (< 0.45). */
    public static boolean isDarkColor(int color) {
        double r = Color.red(color) / 255.0;
        double g = Color.green(color) / 255.0;
        double b = Color.blue(color) / 255.0;
        double luma = 0.2126 * r + 0.7152 * g + 0.0722 * b;
        return luma < 0.45;
    }

    public static GradientDrawable roundedBox(
            Context ctx, int fillColor, int strokeColor, float strokeDp, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fillColor);
        d.setCornerRadius(dpf(ctx, radiusDp));
        if (strokeDp > 0f && strokeColor != Color.TRANSPARENT) {
            d.setStroke(Math.max(1, dp(ctx, strokeDp)), strokeColor);
        }
        return d;
    }

    public static GradientDrawable pill(
            Context ctx, int fillColor, int strokeColor, float strokeDp) {
        return roundedBox(ctx, fillColor, strokeColor, strokeDp, 999f);
    }

    public static int parseColorSafe(String hex, int fallback) {
        if (hex == null || hex.trim().isEmpty()) {
            return fallback;
        }
        try {
            return Color.parseColor(hex.trim());
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }
}

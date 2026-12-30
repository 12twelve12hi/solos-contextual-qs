package com.daylight.solos.contextual.engine;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.util.Log;

/**
 * Daylight DC-1 Frontlight & Amber Warmth Controller with Crash-Proof Hardware Lease Journal.
 *
 * Implements the verified DC-1 display pipeline from docs/SOLOS_GROUND_TRUTH.md:
 * - Perceptual brightness dial: raw = round(153^p) with soft cap 153; raw 1 = off; raw 2 skipped -> 3.
 * - Amber warmth: Settings.System "screen_brightness_amber_rate" in [256 (paper white), 511 (full amber)].
 *   NEVER writes below 256 (MTK sentinel). Triggers pokeBacklight() nudge so LightsService re-reads amber.
 * - Persistent synchronous (.commit()) hardware lease journal in SharedPreferences so am force-stop,
 *   LMK SIGKILL, or reboot NEVER strands the DC-1 at boosted brightness or paper-white warmth!
 * - Always calls pokeBacklight() inside restoreSnapshot() when restoring amber rate so physical
 *   frontlight LEDs actually latch back to the restored warmth even if SCREEN_BRIGHTNESS is unchanged.
 */
public final class DisplayFrontlightController {

    private static final String TAG = "SolFrontlight";
    public static final String KEY_AMBER_RATE = "screen_brightness_amber_rate";
    public static final int AMBER_MIN_PAPER_WHITE = 256;
    public static final int AMBER_MAX_FULL = 511;
    public static final int PERCEPTUAL_CAP = 153;

    private static final String LEASE_PREFS = "solos_hardware_lease_journal";
    private static final String KEY_LEASE_ACTIVE = "lease_active";
    private static final String KEY_LEASE_MODE = "lease_brightness_mode";
    private static final String KEY_LEASE_RAW = "lease_brightness_raw";
    private static final String KEY_LEASE_AMBER = "lease_amber_rate";
    private static final String KEY_LEASE_HAS_AMBER = "lease_has_amber";

    public static final class DisplaySnapshot {
        public final int brightnessMode;
        public final int brightnessRaw;
        public final int amberRate;
        public final boolean hasAmber;

        public DisplaySnapshot(int brightnessMode, int brightnessRaw, int amberRate, boolean hasAmber) {
            this.brightnessMode = brightnessMode;
            this.brightnessRaw = brightnessRaw;
            this.amberRate = amberRate;
            this.hasAmber = hasAmber;
        }
    }

    private final Context context;
    private float cachedSliderBrightness = 0.62f;
    private float cachedWarmthFraction = 0.35f; // 0 = paper white (256), 1 = full amber (511)

    public DisplayFrontlightController(Context context) {
        this.context = context.getApplicationContext();
        syncFromSystem();
    }

    public boolean canWriteSettings() {
        return Settings.System.canWrite(context);
    }

    /**
     * Convert perceptual slider [0..1] to DC1 raw brightness [1..153], skipping dead rung 2.
     */
    public static int perceptualToRaw(float p) {
        float clamped = Math.max(0f, Math.min(1f, p));
        if (clamped <= 0.01f) return 1; // backlight off (pure reflective)
        int raw = (int) Math.round(Math.pow(PERCEPTUAL_CAP, clamped));
        if (raw == 2) raw = 3; // DC-1 dead rung skip
        return Math.max(1, Math.min(PERCEPTUAL_CAP, raw));
    }

    /**
     * Convert DC1 raw brightness [1..255] to perceptual slider [0..1].
     */
    public static float rawToPerceptual(int raw) {
        if (raw <= 1) return 0f;
        int capped = Math.min(raw, PERCEPTUAL_CAP);
        double p = Math.log(capped) / Math.log(PERCEPTUAL_CAP);
        return (float) Math.max(0.0, Math.min(1.0, p));
    }

    /**
     * Convert warmth [0..1] (0 = paper white, 1 = full amber) to DC-1 register [256..511].
     */
    public static int warmthFractionToAmberRate(float warmth) {
        float clamped = Math.max(0f, Math.min(1f, warmth));
        int rate = AMBER_MIN_PAPER_WHITE + Math.round(clamped * (AMBER_MAX_FULL - AMBER_MIN_PAPER_WHITE));
        return Math.max(AMBER_MIN_PAPER_WHITE, Math.min(AMBER_MAX_FULL, rate));
    }

    public static float amberRateToWarmthFraction(int amberRate) {
        int clamped = Math.max(AMBER_MIN_PAPER_WHITE, Math.min(AMBER_MAX_FULL, amberRate));
        return (clamped - AMBER_MIN_PAPER_WHITE) / (float) (AMBER_MAX_FULL - AMBER_MIN_PAPER_WHITE);
    }

    /**
     * Human-readable Sol:OS brightness zone label for the shade slider.
     */
    public static String brightnessZoneLabel(float p) {
        if (p <= 0.01f) return "pure reflective";
        if (p <= 0.15f) return "candlelit";
        if (p <= 0.30f) return "paper-like";
        return "screen-like";
    }

    /**
     * Human-readable Sol:OS warmth zone label for the shade slider.
     */
    public static String warmthZoneLabel(float warmth) {
        if (warmth <= 0.15f) return "paper white";
        if (warmth <= 0.55f) return "warm paper";
        if (warmth <= 0.85f) return "amber glow";
        return "pure amber";
    }

    public void syncFromSystem() {
        ContentResolver cr = context.getContentResolver();
        try {
            int raw = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 64);
            cachedSliderBrightness = rawToPerceptual(raw);
        } catch (Throwable ignored) {}
        try {
            int amber = Settings.System.getInt(cr, KEY_AMBER_RATE, AMBER_MIN_PAPER_WHITE + 90);
            if (amber >= AMBER_MIN_PAPER_WHITE) {
                cachedWarmthFraction = amberRateToWarmthFraction(amber);
            }
        } catch (Throwable ignored) {}
    }

    public float getSliderBrightness() {
        return cachedSliderBrightness;
    }

    public float getWarmthFraction() {
        return cachedWarmthFraction;
    }

    public DisplaySnapshot captureSnapshot() {
        ContentResolver cr = context.getContentResolver();
        int mode = Settings.System.getInt(
                cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
        int raw = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, perceptualToRaw(cachedSliderBrightness));
        int amber = warmthFractionToAmberRate(cachedWarmthFraction);
        boolean hasAmber = false;
        try {
            int existing = Settings.System.getInt(cr, KEY_AMBER_RATE);
            if (existing >= AMBER_MIN_PAPER_WHITE && existing <= AMBER_MAX_FULL) {
                amber = existing;
                hasAmber = true;
            }
        } catch (Settings.SettingNotFoundException ignored) {
            hasAmber = false;
        }
        return new DisplaySnapshot(mode, raw, amber, hasAmber);
    }

    /**
     * Synchronously commits (.commit()) a hardware display lease baseline to SharedPreferences
     * ONLY if no active lease is already recorded (preserving the true pre-shim baseline across
     * nested shims or restarts).
     */
    public synchronized DisplaySnapshot acquireCrashSafeLease() {
        SharedPreferences prefs = context.getSharedPreferences(LEASE_PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(KEY_LEASE_ACTIVE, false)) {
            return readLeaseSnapshot(prefs);
        }
        DisplaySnapshot snap = captureSnapshot();
        prefs.edit()
                .putBoolean(KEY_LEASE_ACTIVE, true)
                .putInt(KEY_LEASE_MODE, snap.brightnessMode)
                .putInt(KEY_LEASE_RAW, snap.brightnessRaw)
                .putInt(KEY_LEASE_AMBER, snap.amberRate)
                .putBoolean(KEY_LEASE_HAS_AMBER, snap.hasAmber)
                .commit();
        return snap;
    }

    /**
     * If the user manually adjusts the main Quick Settings Brightness slider while a shim holds
     * a hardware lease, update the lease baseline so turning off the shim respects their manual edit.
     */
    public synchronized void updateLeaseBaselineBrightness(int raw) {
        SharedPreferences prefs = context.getSharedPreferences(LEASE_PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(KEY_LEASE_ACTIVE, false)) {
            prefs.edit()
                    .putInt(KEY_LEASE_RAW, Math.max(1, Math.min(255, raw)))
                    .putInt(KEY_LEASE_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                    .commit();
        }
    }

    /**
     * If the user manually adjusts the main Quick Settings Warmth slider while a shim holds
     * a hardware lease, update the lease baseline so turning off the shim respects their manual edit.
     */
    public synchronized void updateLeaseBaselineAmber(int amberRate) {
        SharedPreferences prefs = context.getSharedPreferences(LEASE_PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(KEY_LEASE_ACTIVE, false)) {
            int safe = Math.max(AMBER_MIN_PAPER_WHITE, Math.min(AMBER_MAX_FULL, amberRate));
            prefs.edit()
                    .putInt(KEY_LEASE_AMBER, safe)
                    .putBoolean(KEY_LEASE_HAS_AMBER, true)
                    .commit();
        }
    }

    /**
     * Restores the active hardware lease and synchronously clears the journal.
     */
    public synchronized void releaseAndRestoreCrashSafeLease() {
        SharedPreferences prefs = context.getSharedPreferences(LEASE_PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean(KEY_LEASE_ACTIVE, false)) {
            return;
        }
        DisplaySnapshot snap = readLeaseSnapshot(prefs);
        restoreSnapshot(snap);
        prefs.edit().putBoolean(KEY_LEASE_ACTIVE, false).commit();
    }

    /**
     * Called on process startup (ContextualSlotProvider.onCreate / ShimRuntimeHost) and
     * BootRestoreReceiver (BOOT_COMPLETED / MY_PACKAGE_REPLACED) to heal any orphaned display
     * lease left behind by LMK SIGKILL or `am force-stop`.
     */
    public synchronized boolean restoreOrphanedLeaseIfNeeded(boolean hasActiveDisplayLease) {
        if (hasActiveDisplayLease) return false;
        SharedPreferences prefs = context.getSharedPreferences(LEASE_PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean(KEY_LEASE_ACTIVE, false)) {
            return false;
        }
        Log.i(TAG, "Recovering orphaned DC-1 display lease after unexpected process death");
        DisplaySnapshot snap = readLeaseSnapshot(prefs);
        restoreSnapshot(snap);
        prefs.edit().putBoolean(KEY_LEASE_ACTIVE, false).commit();
        return true;
    }

    private static DisplaySnapshot readLeaseSnapshot(SharedPreferences prefs) {
        return new DisplaySnapshot(
                prefs.getInt(KEY_LEASE_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL),
                prefs.getInt(KEY_LEASE_RAW, 64),
                prefs.getInt(KEY_LEASE_AMBER, AMBER_MIN_PAPER_WHITE + 90),
                prefs.getBoolean(KEY_LEASE_HAS_AMBER, false));
    }

    public boolean setPerceptualBrightness(float p) {
        cachedSliderBrightness = Math.max(0f, Math.min(1f, p));
        int raw = perceptualToRaw(cachedSliderBrightness);
        updateLeaseBaselineBrightness(raw);
        return writeRawBrightness(raw);
    }

    public boolean setLinearBrightnessFraction(float fraction) {
        float clamped = Math.max(0.01f, Math.min(1f, fraction));
        int raw = Math.max(3, Math.min(255, Math.round(clamped * 255f)));
        cachedSliderBrightness = rawToPerceptual(raw);
        return writeRawBrightness(raw);
    }

    public boolean setWarmthFraction(float warmth) {
        cachedWarmthFraction = Math.max(0f, Math.min(1f, warmth));
        int rate = warmthFractionToAmberRate(cachedWarmthFraction);
        updateLeaseBaselineAmber(rate);
        return writeAmberRate(rate);
    }

    public boolean writeRawBrightness(int raw) {
        int clamped = Math.max(1, Math.min(255, raw));
        if (clamped == 2) clamped = 3;
        if (!canWriteSettings()) {
            return false;
        }
        try {
            ContentResolver cr = context.getContentResolver();
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, clamped);
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "Unable to write SCREEN_BRIGHTNESS: " + e.getMessage());
            return false;
        }
    }

    /**
     * Writes DC-1 amber frontlight register (256..511) and performs pokeBacklight()
     * so LightsService re-reads the amber register immediately.
     * Gracefully returns false on non-system sideloads where custom Settings.System keys are blocked.
     */
    public boolean writeAmberRate(int amberRate) {
        int safeRate = Math.max(AMBER_MIN_PAPER_WHITE, Math.min(AMBER_MAX_FULL, amberRate));
        cachedWarmthFraction = amberRateToWarmthFraction(safeRate);
        if (!canWriteSettings()) {
            return false;
        }
        try {
            ContentResolver cr = context.getContentResolver();
            Settings.System.putInt(cr, KEY_AMBER_RATE, safeRate);
            pokeBacklight(cr);
            return true;
        } catch (SecurityException | IllegalArgumentException e) {
            // Expected on non-FLAG_SYSTEM sideloads; never crash.
            Log.d(TAG, "Amber rate write requires system privileges: " + e.getMessage());
            return false;
        }
    }

    private void pokeBacklight(ContentResolver cr) {
        try {
            int cur = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 64);
            int nudge = (cur <= 3) ? cur + 1 : cur - 1;
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, nudge);
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, cur);
        } catch (Throwable ignored) {}
    }

    public void restoreSnapshot(DisplaySnapshot snap) {
        if (snap == null) return;
        cachedSliderBrightness = rawToPerceptual(snap.brightnessRaw);
        cachedWarmthFraction = amberRateToWarmthFraction(snap.amberRate);
        if (!canWriteSettings()) return;
        try {
            ContentResolver cr = context.getContentResolver();
            int targetRaw = Math.max(1, Math.min(255, snap.brightnessRaw));
            int currentRaw = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, targetRaw);
            boolean restoredAmber = false;
            if (snap.hasAmber) {
                try {
                    Settings.System.putInt(cr, KEY_AMBER_RATE,
                            Math.max(AMBER_MIN_PAPER_WHITE, Math.min(AMBER_MAX_FULL, snap.amberRate)));
                    restoredAmber = true;
                } catch (Throwable ignored) {}
            }
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, snap.brightnessMode);
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, targetRaw);
            // CRITICAL DC-1 HARDWARE INVARIANT: MTK LightsService only latches screen_brightness_amber_rate
            // into physical LEDs when SCREEN_BRIGHTNESS changes value. Always pokeBacklight() if unchanged!
            if (restoredAmber && currentRaw == targetRaw) {
                pokeBacklight(cr);
            }
        } catch (Throwable e) {
            Log.w(TAG, "Snapshot restore partial failure: " + e.getMessage());
        }
    }
}

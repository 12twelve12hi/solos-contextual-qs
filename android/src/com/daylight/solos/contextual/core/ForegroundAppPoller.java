package com.daylight.solos.contextual.core;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Process;

import com.daylight.solos.contextual.model.ActiveAppState;
import com.daylight.solos.contextual.model.AppContextualProfile;
import com.daylight.solos.contextual.store.ShimRegistryStore;

import java.util.Locale;

/**
 * UsageStatsManager fallback helper + unified foreground app resolver.
 * Never depends on AccessibilityService being enabled — seamlessly combines:
 *   1. Manual/demo simulated package override (for testing all 8 apps immediately)
 *   2. Real-time AccessibilityService observation (when bound)
 *   3. UsageStatsManager ACTIVITY_RESUMED event polling (when PACKAGE_USAGE_STATS granted)
 *   4. Default fallback ("us.zoom.videomeetings")
 */
public final class ForegroundAppPoller {

    public static final long DEFAULT_LOOKBACK_MS = 120_000L;
    public static final String DEFAULT_FALLBACK_PACKAGE = "us.zoom.videomeetings";

    private ForegroundAppPoller() {}

    /** Returns true if PACKAGE_USAGE_STATS (OPSTR_GET_USAGE_STATS) is granted to this app. */
    public static boolean hasUsageStatsPermission(Context context) {
        if (context == null) return false;
        try {
            AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
            if (appOps == null) return false;
            int mode = appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Scans UsageStatsManager events over the past {@code lookbackMs} for the most recent
     * ACTIVITY_RESUMED event, filtering out self, SystemUI, transient system dialogs, IMEs, and launchers.
     */
    public static String pollForegroundPackage(Context context, long lookbackMs) {
        if (context == null || !hasUsageStatsPermission(context)) {
            return null;
        }
        try {
            UsageStatsManager usm = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return null;

            long end = System.currentTimeMillis();
            long start = Math.max(0L, end - Math.max(5_000L, lookbackMs));
            UsageEvents events = usm.queryEvents(start, end);
            if (events == null) return null;

            String selfPkg = context.getPackageName();
            String latestPkg = null;
            long latestTs = -1L;
            UsageEvents.Event event = new UsageEvents.Event();

            while (events.hasNextEvent()) {
                events.getNextEvent(event);
                int type = event.getEventType();
                if (type == UsageEvents.Event.ACTIVITY_RESUMED
                        || type == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                    String pkg = event.getPackageName();
                    if (!shouldIgnorePackage(pkg, selfPkg) && event.getTimeStamp() >= latestTs) {
                        latestTs = event.getTimeStamp();
                        latestPkg = pkg;
                    }
                }
            }
            return latestPkg;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Resolves the current active app using priority:
     * Simulated override -> AccessibilityService -> UsageStatsManager -> Default (Zoom).
     */
    public static ActiveAppState resolveCurrentActiveApp(Context context, ShimRegistryStore store) {
        ShimEventBus bus = ShimEventBus.getInstance();
        String simulated = bus.getSimulatedPackage();
        if (simulated != null && !simulated.isEmpty()) {
            AppContextualProfile profile = store.getProfileForPackage(simulated);
            return ActiveAppState.fromProfile(profile, ActiveAppState.SOURCE_SIMULATED, true);
        }

        String a11yPkg = ForegroundAppObserverService.getLastObservedPackage();
        if (a11yPkg != null && !a11yPkg.isEmpty()) {
            AppContextualProfile profile = store.getProfileForPackage(a11yPkg);
            return ActiveAppState.fromProfile(profile, ActiveAppState.SOURCE_ACCESSIBILITY, false);
        }

        String usagePkg = pollForegroundPackage(context, DEFAULT_LOOKBACK_MS);
        if (usagePkg != null && !usagePkg.isEmpty()) {
            AppContextualProfile profile = store.getProfileForPackage(usagePkg);
            return ActiveAppState.fromProfile(profile, ActiveAppState.SOURCE_USAGE_STATS, false);
        }

        AppContextualProfile fallback = store.getProfileForPackage(DEFAULT_FALLBACK_PACKAGE);
        return ActiveAppState.fromProfile(fallback, ActiveAppState.SOURCE_DEFAULT, false);
    }

    /**
     * Filters out own overlay package, SystemUI, transient system permission/share dialogs,
     * IMEs, and launchers so pulling down Quick Settings or accepting a Zoom mic/cam dialog
     * NEVER clobbers the active foreground app or kills an active Light Ring mid-call.
     */
    public static boolean shouldIgnorePackage(String packageName, String selfPackage) {
        if (packageName == null || packageName.trim().isEmpty()) return true;
        if (packageName.equals(selfPackage)) return true;
        String lower = packageName.trim().toLowerCase(Locale.US);
        if ("com.android.systemui".equals(lower)) return true;
        if ("android".equals(lower)) return true;
        if ("com.google.android.permissioncontroller".equals(lower)
                || "com.android.permissioncontroller".equals(lower)
                || "com.android.intentresolver".equals(lower)
                || "com.android.packageinstaller".equals(lower)
                || "com.google.android.packageinstaller".equals(lower)
                || "com.android.captiveportallogin".equals(lower)
                || "com.android.bluetooth".equals(lower)
                || "com.android.mtp".equals(lower)) {
            return true;
        }
        if (lower.contains("inputmethod") || lower.contains("keyboard") || lower.contains("gboard")) {
            return true;
        }
        if (lower.contains("launcher") || "com.daylight.solos.home".equals(lower)) {
            return true;
        }
        return false;
    }
}

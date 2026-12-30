package com.daylight.solos.contextual.core;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;

import com.daylight.solos.contextual.model.ActiveAppState;
import com.daylight.solos.contextual.model.AppContextualProfile;
import com.daylight.solos.contextual.store.ShimRegistryStore;

import java.lang.reflect.Method;

/**
 * Zero-PII Display-0 foreground app observer for Sol:OS Contextual Quick Settings.
 *
 * CRITICAL DC-1 LATENCY & PRIVACY INVARIANTS:
 * - Listens STRICTLY to TYPE_WINDOW_STATE_CHANGED on Display.DEFAULT_DISPLAY (zero content scraping,
 *   never calls getRootInActiveWindow()).
 * - Explicitly FORBIDS FLAG_REQUEST_TOUCH_EXPLORATION_MODE and FLAG_REQUEST_FILTER_KEY_EVENTS
 *   so physical keyboard latency remains sub-frame (<16ms) on LivePaper 60-120Hz displays.
 * - Ignores transient permission/share/resolver system overlays so mid-call dialogs never tear down
 *   an active Zoom Light Ring.
 * - Suspends observation while screen is off for ~0% idle battery drain.
 * - Supports instant manual/demo override via {@link #setSimulatedPackage(Context, String)}.
 */
public class ForegroundAppObserverService extends AccessibilityService {

    private static volatile boolean serviceRunning = false;
    private static volatile String lastObservedPackage = null;

    // Optional Android 14+/AOSP AccessibilityEvent.getDisplayId() method resolved once
    private static final Method EVENT_GET_DISPLAY_ID_METHOD = resolveEventDisplayIdMethod();

    private volatile boolean screenOn = true;
    private BroadcastReceiver screenReceiver;

    private static Method resolveEventDisplayIdMethod() {
        try {
            return AccessibilityEvent.class.getMethod("getDisplayId");
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean isServiceRunning() {
        return serviceRunning;
    }

    public static String getLastObservedPackage() {
        return lastObservedPackage;
    }

    /**
     * Sets or clears a manual/demo simulated foreground package (e.g. "us.zoom.videomeetings" or "zoom").
     * Pass null or empty string to return to live foreground detection.
     */
    public static void setSimulatedPackage(String pkg) {
        setSimulatedPackage(null, pkg);
    }

    /**
     * Sets or clears a manual/demo simulated foreground package and immediately publishes
     * the updated {@link ActiveAppState} on {@link ShimEventBus}.
     */
    public static ActiveAppState setSimulatedPackage(Context context, String pkg) {
        ShimEventBus bus = ShimEventBus.getInstance();
        if (context != null) {
            bus.attachContext(context);
        }
        String trimmed = (pkg != null && !pkg.trim().isEmpty()) ? pkg.trim() : null;
        bus.setSimulatedPackageInternal(trimmed);

        if (context != null) {
            ShimRegistryStore store = ShimRegistryStore.getInstance(context);
            ActiveAppState next = ForegroundAppPoller.resolveCurrentActiveApp(context, store);
            bus.publishActiveAppChanged(next);
            return next;
        }
        if (trimmed != null) {
            ActiveAppState minimal = new ActiveAppState(
                    trimmed, trimmed, trimmed, trimmed,
                    ActiveAppState.SOURCE_SIMULATED, true, System.currentTimeMillis());
            bus.publishActiveAppChanged(minimal);
            return minimal;
        }
        return bus.getCurrentActiveApp();
    }

    public static ActiveAppState getActiveAppState(Context context) {
        ShimRegistryStore store = ShimRegistryStore.getInstance(context);
        return ForegroundAppPoller.resolveCurrentActiveApp(context, store);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        serviceRunning = true;
        ShimEventBus.getInstance().attachContext(getApplicationContext());

        // Enforce strict zero-PII, zero-input-latency AccessibilityServiceInfo flags programmatically
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) {
            info = new AccessibilityServiceInfo();
        }
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
        info.notificationTimeout = 50;
        info.flags &= ~AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE;
        info.flags &= ~AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        info.flags &= ~AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
        setServiceInfo(info);

        registerScreenStateReceiver();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!screenOn || event == null) return;
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;

        // Enforce Display-0 isolation so virtual/cast displays never clobber foreground app state
        if (!isDefaultDisplayEvent(event)) {
            return;
        }

        CharSequence pkgCs = event.getPackageName();
        if (pkgCs == null || pkgCs.length() == 0) return;
        String pkg = pkgCs.toString();

        // Ignore own package, SystemUI, permission/share dialogs, IMEs, and launchers
        if (ForegroundAppPoller.shouldIgnorePackage(pkg, getPackageName())) {
            return;
        }

        CharSequence clsCs = event.getClassName();
        if (clsCs != null && isTransientDialogClass(pkg, clsCs.toString())) {
            return;
        }

        if (pkg.equals(lastObservedPackage)) {
            return;
        }
        lastObservedPackage = pkg;

        // If user has not pinned a demo simulation package, publish immediately
        if (ShimEventBus.getInstance().getSimulatedPackage() == null) {
            ShimRegistryStore store = ShimRegistryStore.getInstance(getApplicationContext());
            AppContextualProfile profile = store.getProfileForPackage(pkg);
            ActiveAppState state = ActiveAppState.fromProfile(
                    profile, ActiveAppState.SOURCE_ACCESSIBILITY, false);
            ShimEventBus.getInstance().publishActiveAppChanged(state);
        }
    }

    private static boolean isDefaultDisplayEvent(AccessibilityEvent event) {
        if (EVENT_GET_DISPLAY_ID_METHOD != null) {
            try {
                Object val = EVENT_GET_DISPLAY_ID_METHOD.invoke(event);
                if (val instanceof Integer) {
                    return ((Integer) val) == Display.DEFAULT_DISPLAY;
                }
            } catch (Throwable ignored) {
            }
        }
        return true;
    }

    private static boolean isTransientDialogClass(String pkg, String cls) {
        if (cls.startsWith("android.widget.Toast")
                || cls.startsWith("android.inputmethodservice.")
                || cls.equals("com.android.internal.app.ResolverActivity")
                || cls.equals("com.android.internal.app.ChooserActivity")) {
            return true;
        }
        if ("com.android.settings".equals(pkg)
                && (cls.equals("android.app.Dialog")
                || cls.equals("android.app.AlertDialog")
                || cls.contains("VolumeDialog")
                || cls.contains("Panel"))) {
            return true;
        }
        return false;
    }

    @Override
    public void onInterrupt() {
        // No audio/visual feedback channels used.
    }

    @Override
    public void onDestroy() {
        serviceRunning = false;
        unregisterScreenStateReceiver();
        super.onDestroy();
    }

    private void registerScreenStateReceiver() {
        if (screenReceiver != null) return;
        screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                String action = intent.getAction();
                if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    screenOn = false;
                } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    screenOn = true;
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
    }

    private void unregisterScreenStateReceiver() {
        if (screenReceiver != null) {
            try {
                unregisterReceiver(screenReceiver);
            } catch (Throwable ignored) {
            }
            screenReceiver = null;
        }
    }
}

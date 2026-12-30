package com.daylight.solos.contextual.core;

import android.content.Context;
import android.content.Intent;

import com.daylight.solos.contextual.ipc.ContextualSlotContract;
import com.daylight.solos.contextual.model.ActiveAppState;
import com.daylight.solos.contextual.model.ShortcutSlot;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Thread-safe in-process event bus and Android broadcast emitter for Sol:OS Contextual Quick Settings.
 * Coordinates runtime shim state, SystemUI permission-scoped broadcasts, and headless
 * {@link ShimRuntimeBootstrapper} attachment so ContextualSlotProvider IPC drives real overlays
 * even when ContextualShadeService has not been started yet.
 */
public final class ShimEventBus {

    public static final String ACTION_ACTIVE_APP_CHANGED = ContextualSlotContract.ACTION_ACTIVE_APP_CHANGED;
    public static final String ACTION_SLOTS_UPDATED = ContextualSlotContract.ACTION_SLOTS_UPDATED;
    public static final String ACTION_SHIM_STATE_CHANGED = ContextualSlotContract.ACTION_SHIM_STATE_CHANGED;
    public static final String SYSTEMUI_PACKAGE = "com.android.systemui";
    public static final String DEFAULT_RUNTIME_HOST_CLASS =
            "com.daylight.solos.contextual.engine.ShimRuntimeHost";

    public interface ActiveAppListener {
        void onActiveAppChanged(ActiveAppState state);
    }

    public interface SlotsUpdatedListener {
        void onSlotsUpdated(String packageName);
    }

    public interface ShimStateListener {
        void onShimStateChanged(String packageName, String slotId, boolean active);
    }

    /**
     * Headless runtime bootstrapper invoked by ContextualSlotProvider.onCreate() and before
     * TOGGLE_SHIM / UPDATE_SHIM_PARAM so AOSP SystemUI IPC attaches ShimEngineCoordinator cleanly.
     */
    public interface ShimRuntimeBootstrapper {
        void ensureRuntimeAttached(Context context);
    }

    /**
     * Runtime execution hook registered by ShimEngineCoordinator / ShimRuntimeHost so
     * ContentProvider IPC calls immediately activate/update/deactivate live DC1 overlay windows.
     */
    public interface ShimExecutionDelegate {
        boolean onToggleShim(String packageName, ShortcutSlot slot, boolean requestedActive);

        void onUpdateShimParam(String packageName, ShortcutSlot updatedSlot, String key, Object value);
    }

    private static final ShimEventBus INSTANCE = new ShimEventBus();

    private final Set<ActiveAppListener> appListeners = new CopyOnWriteArraySet<>();
    private final Set<SlotsUpdatedListener> slotListeners = new CopyOnWriteArraySet<>();
    private final Set<ShimStateListener> shimListeners = new CopyOnWriteArraySet<>();

    private final Map<String, Map<String, Boolean>> activeShimsByPackage = new LinkedHashMap<>();

    private volatile Context appContext;
    private volatile ActiveAppState currentActiveApp;
    private volatile String simulatedPackage;
    private volatile ShimExecutionDelegate executionDelegate;
    private volatile ShimRuntimeBootstrapper runtimeBootstrapper;

    private ShimEventBus() {}

    public static ShimEventBus getInstance() {
        return INSTANCE;
    }

    public void attachContext(Context context) {
        if (context != null) {
            this.appContext = context.getApplicationContext();
        }
    }

    public void setExecutionDelegate(ShimExecutionDelegate delegate) {
        this.executionDelegate = delegate;
    }

    public ShimExecutionDelegate getExecutionDelegate() {
        return executionDelegate;
    }

    public void setRuntimeBootstrapper(ShimRuntimeBootstrapper bootstrapper) {
        this.runtimeBootstrapper = bootstrapper;
    }

    /**
     * Ensures the headless runtime engine host is attached before executing IPC toggles.
     * Uses registered {@link ShimRuntimeBootstrapper} if present, otherwise reflexively invokes
     * {@code com.daylight.solos.contextual.engine.ShimRuntimeHost.ensureAttached(Context)}.
     */
    public boolean ensureRuntimeAttached(Context context) {
        if (executionDelegate != null) {
            return true;
        }
        Context ctx = context != null ? context.getApplicationContext() : this.appContext;
        if (ctx == null) {
            return false;
        }
        ShimRuntimeBootstrapper bootstrapper = this.runtimeBootstrapper;
        if (bootstrapper != null) {
            try {
                bootstrapper.ensureRuntimeAttached(ctx);
            } catch (Throwable ignored) {
            }
            if (executionDelegate != null) {
                return true;
            }
        }
        // Reflective headless bootstrap hook for ShimRuntimeHost.ensureAttached(Context)
        try {
            Class<?> hostClass = Class.forName(DEFAULT_RUNTIME_HOST_CLASS);
            Method ensureMethod = hostClass.getMethod("ensureAttached", Context.class);
            ensureMethod.invoke(null, ctx);
        } catch (Throwable ignored) {
        }
        return executionDelegate != null;
    }

    public void addActiveAppListener(ActiveAppListener listener) {
        if (listener != null) appListeners.add(listener);
    }

    public void removeActiveAppListener(ActiveAppListener listener) {
        if (listener != null) appListeners.remove(listener);
    }

    public void addSlotsUpdatedListener(SlotsUpdatedListener listener) {
        if (listener != null) slotListeners.add(listener);
    }

    public void removeSlotsUpdatedListener(SlotsUpdatedListener listener) {
        if (listener != null) slotListeners.remove(listener);
    }

    public void addShimStateListener(ShimStateListener listener) {
        if (listener != null) shimListeners.add(listener);
    }

    public void removeShimStateListener(ShimStateListener listener) {
        if (listener != null) shimListeners.remove(listener);
    }

    public ActiveAppState getCurrentActiveApp() {
        return currentActiveApp;
    }

    public String getSimulatedPackage() {
        return simulatedPackage;
    }

    public void setSimulatedPackageInternal(String pkg) {
        this.simulatedPackage = (pkg != null && !pkg.trim().isEmpty()) ? pkg.trim() : null;
    }

    public void publishActiveAppChanged(ActiveAppState state) {
        if (state == null) return;
        this.currentActiveApp = state;
        for (ActiveAppListener l : appListeners) {
            try {
                l.onActiveAppChanged(state);
            } catch (Throwable ignored) {
            }
        }
        Context ctx = this.appContext;
        if (ctx != null) {
            try {
                Intent base = new Intent(ACTION_ACTIVE_APP_CHANGED);
                base.putExtra(ContextualSlotContract.EXTRA_PACKAGE, state.packageName);
                base.putExtra(ContextualSlotContract.RESULT_ACTIVE_APP_JSON, state.toJson().toString());
                sendScopedBroadcasts(ctx, base);
                ctx.getContentResolver().notifyChange(ContextualSlotContract.URI_ACTIVE_APP, null);
            } catch (Throwable ignored) {
            }
        }
    }

    public void publishSlotsUpdated(String packageName) {
        String pkg = packageName != null ? packageName : "";
        for (SlotsUpdatedListener l : slotListeners) {
            try {
                l.onSlotsUpdated(pkg);
            } catch (Throwable ignored) {
            }
        }
        Context ctx = this.appContext;
        if (ctx != null) {
            try {
                Intent base = new Intent(ACTION_SLOTS_UPDATED);
                base.putExtra(ContextualSlotContract.EXTRA_PACKAGE, pkg);
                sendScopedBroadcasts(ctx, base);
                ctx.getContentResolver().notifyChange(ContextualSlotContract.slotsUriForPackage(pkg), null);
                ctx.getContentResolver().notifyChange(ContextualSlotContract.URI_SLOTS, null);
            } catch (Throwable ignored) {
            }
        }
    }

    public void publishShimStateChanged(String packageName, String slotId, boolean active) {
        String pkg = packageName != null ? packageName : "";
        if (slotId != null && !slotId.isEmpty()) {
            synchronized (activeShimsByPackage) {
                Map<String, Boolean> perPkg = activeShimsByPackage.get(pkg);
                if (active) {
                    if (perPkg == null) {
                        perPkg = new LinkedHashMap<>();
                        activeShimsByPackage.put(pkg, perPkg);
                    }
                    perPkg.put(slotId, Boolean.TRUE);
                } else if (perPkg != null) {
                    perPkg.remove(slotId);
                    if (perPkg.isEmpty()) {
                        activeShimsByPackage.remove(pkg);
                    }
                }
            }
        }
        for (ShimStateListener l : shimListeners) {
            try {
                l.onShimStateChanged(pkg, slotId, active);
            } catch (Throwable ignored) {
            }
        }
        Context ctx = this.appContext;
        if (ctx != null) {
            try {
                Intent base = new Intent(ACTION_SHIM_STATE_CHANGED);
                base.putExtra(ContextualSlotContract.EXTRA_PACKAGE, pkg);
                base.putExtra(ContextualSlotContract.EXTRA_SLOT_ID, slotId);
                base.putExtra(ContextualSlotContract.EXTRA_ACTIVE, active);
                sendScopedBroadcasts(ctx, base);
                ctx.getContentResolver().notifyChange(ContextualSlotContract.URI_ACTIVE_SHIMS, null);
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Emits broadcasts both intra-package (standalone overlay shade) AND to com.android.systemui
     * guarded by signature|privileged ACCESS_CONTEXTUAL_SLOTS so SystemUI receives live state updates
     * without leaking events to arbitrary 3rd-party apps.
     */
    private static void sendScopedBroadcasts(Context ctx, Intent template) {
        Intent selfIntent = new Intent(template);
        selfIntent.setPackage(ctx.getPackageName());
        ctx.sendBroadcast(selfIntent);

        if (!SYSTEMUI_PACKAGE.equals(ctx.getPackageName())) {
            Intent sysUiIntent = new Intent(template);
            sysUiIntent.setPackage(SYSTEMUI_PACKAGE);
            ctx.sendBroadcast(sysUiIntent, ContextualSlotContract.PERMISSION_ACCESS_CONTEXTUAL_SLOTS);
        }
    }

    public boolean isShimActive(String packageName, String slotId) {
        if (slotId == null) return false;
        String pkg = packageName != null ? packageName : "";
        synchronized (activeShimsByPackage) {
            Map<String, Boolean> perPkg = activeShimsByPackage.get(pkg);
            return perPkg != null && Boolean.TRUE.equals(perPkg.get(slotId));
        }
    }

    public Map<String, Set<String>> getActiveShimsSnapshot(String packageNameFilter) {
        synchronized (activeShimsByPackage) {
            Map<String, Set<String>> out = new LinkedHashMap<>();
            for (Map.Entry<String, Map<String, Boolean>> entry : activeShimsByPackage.entrySet()) {
                if (packageNameFilter != null && !packageNameFilter.isEmpty()
                        && !packageNameFilter.equals(entry.getKey())) {
                    continue;
                }
                Set<String> ids = new java.util.LinkedHashSet<>();
                for (Map.Entry<String, Boolean> se : entry.getValue().entrySet()) {
                    if (Boolean.TRUE.equals(se.getValue())) {
                        ids.add(se.getKey());
                    }
                }
                if (!ids.isEmpty()) {
                    out.put(entry.getKey(), Collections.unmodifiableSet(ids));
                }
            }
            return Collections.unmodifiableMap(out);
        }
    }

    /** Resets volatile runtime state (intended for unit tests). */
    public void resetForTest() {
        synchronized (activeShimsByPackage) {
            activeShimsByPackage.clear();
        }
        currentActiveApp = null;
        simulatedPackage = null;
        executionDelegate = null;
        runtimeBootstrapper = null;
        appListeners.clear();
        slotListeners.clear();
        shimListeners.clear();
    }
}

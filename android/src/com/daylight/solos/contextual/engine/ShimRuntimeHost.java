package com.daylight.solos.contextual.engine;

import android.content.Context;

import com.daylight.solos.contextual.shade.ContextualShadeService;

/**
 * Process-wide singleton runtime host decoupling ShimEngineCoordinator from ContextualShadeService.
 *
 * Allows headless AOSP SystemUI ContentProvider IPC (ContextualSlotProvider.onCreate ->
 * ShimRuntimeHost.bootstrap(ctx)) to execute real DC-1 overlays (Light Ring, Todoist Ink Checklist,
 * Overlay Bars, Focus Masks) even when ContextualShadeService was never started!
 *
 * Also heals any orphaned DC-1 frontlight/amber hardware lease left behind by LMK SIGKILL or
 * `am force-stop`, and promotes ContextualShadeService in headless keepalive mode (without
 * attaching the standalone top-edge catch strip) while overlays are active.
 */
public final class ShimRuntimeHost {

    private static volatile ShimRuntimeHost instance;

    private final Context appContext;
    private final DisplayFrontlightController frontlight;
    private final SystemSettingsController systemSettings;
    private final ShimEngineCoordinator coordinator;
    private volatile boolean attached = false;

    private ShimRuntimeHost(Context context) {
        this.appContext = context.getApplicationContext();
        this.frontlight = new DisplayFrontlightController(this.appContext);
        this.systemSettings = new SystemSettingsController(this.appContext);
        this.coordinator = new ShimEngineCoordinator(this.appContext, this.frontlight, this.systemSettings);
        // Heal any orphaned frontlight/amber lease left behind by a previous process crash / force-stop
        this.frontlight.restoreOrphanedLeaseIfNeeded(false);
        this.coordinator.setActiveCountListener(activeCount -> {
            if (activeCount > 0 && !ContextualShadeService.isStandaloneRunning()) {
                ContextualShadeService.dispatchAction(
                        this.appContext, ContextualShadeService.ACTION_KEEPALIVE_HEADLESS);
            } else if (activeCount == 0 && ContextualShadeService.isHeadlessKeepaliveOnly()) {
                ContextualShadeService.stopHeadlessKeepalive(this.appContext);
            }
        });
    }

    public static ShimRuntimeHost getInstance(Context context) {
        ShimRuntimeHost local = instance;
        if (local == null) {
            synchronized (ShimRuntimeHost.class) {
                local = instance;
                if (local == null) {
                    local = new ShimRuntimeHost(context);
                    instance = local;
                }
            }
        }
        return local;
    }

    /**
     * Static headless bootstrap entrypoint invoked reflectively by ShimEventBus.ensureRuntimeAttached(Context)
     * during ContextualSlotProvider.onCreate().
     */
    public static void ensureAttached(Context context) {
        if (context == null) return;
        getInstance(context).ensureAttached();
    }

    public static void bootstrap(Context context) {
        ensureAttached(context);
    }

    public synchronized void ensureAttached() {
        if (!attached) {
            coordinator.attach();
            attached = true;
        }
    }

    public DisplayFrontlightController getFrontlight() {
        return frontlight;
    }

    public SystemSettingsController getSystemSettings() {
        return systemSettings;
    }

    public ShimEngineCoordinator getCoordinator() {
        ensureAttached();
        return coordinator;
    }

    public boolean hasActiveDisplayLease() {
        return coordinator.hasActiveDisplayLease();
    }
}

package com.daylight.solos.contextual.engine;

import android.content.Context;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import com.daylight.solos.contextual.core.ShimEventBus;
import com.daylight.solos.contextual.ink.StylusChecklistOverlay;
import com.daylight.solos.contextual.model.ActiveAppState;
import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.model.ShortcutSlot;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central runtime execution coordinator for Sol:OS Contextual Quick Settings.
 *
 * Wave 2 Upgrades:
 * - Decoupled via ShimRuntimeHost so headless AOSP SystemUI IPC executes overlays immediately.
 * - Caps Binder->Main sync wait to 250ms (well within SystemUI's 400ms IPC timeout) and fast-checks
 *   overlay permission on the calling thread.
 * - Acquires/releases crash-proof hardware display lease journal for automation macros.
 * - Exposes hasActiveShims(), getActiveShimCount(), and hasActiveDisplayLease().
 */
public final class ShimEngineCoordinator
        implements ShimEventBus.ShimExecutionDelegate, ShimEventBus.ActiveAppListener {

    private static final String TAG = "SolShimCoordinator";
    public static final String TYPE_INK_CHECKLIST_MODAL = "ink_checklist_modal";
    private static final long IPC_SYNC_TIMEOUT_MS = 250L;

    public interface ActiveCountListener {
        void onActiveCountChanged(int activeCount);
    }

    private static final class ActiveEntry {
        final String packageName;
        final ShortcutSlot slot;
        boolean holdsDisplayLease;
        final Map<String, Boolean> macroPriorSystemSettings = new LinkedHashMap<>();
        final List<String> macroChildTypes = new ArrayList<>();

        ActiveEntry(String packageName, ShortcutSlot slot) {
            this.packageName = packageName;
            this.slot = slot;
        }
    }

    private final Context context;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final DisplayFrontlightController frontlight;
    private final SystemSettingsController systemSettings;
    private final LightRingEngine lightRingEngine;
    private final FloatingDrawerEngine floatingDrawerEngine;
    private final QuickActionEngine quickActionEngine;
    private final OverlayBarEngine overlayBarEngine;
    private final FocusMaskEngine focusMaskEngine;

    // Keyed by "packageName::slotId"
    private final Map<String, ActiveEntry> activeEntries = new LinkedHashMap<>();
    private String lastForegroundPackage = "";
    private volatile boolean pinActiveShimsAcrossApps = false;
    private Runnable onShadeDismissRequested;
    private ActiveCountListener activeCountListener;

    public ShimEngineCoordinator(
            Context context,
            DisplayFrontlightController frontlight,
            SystemSettingsController systemSettings) {
        this.context = context.getApplicationContext();
        this.frontlight = frontlight;
        this.systemSettings = systemSettings;
        this.lightRingEngine = new LightRingEngine(this.context, frontlight);
        this.floatingDrawerEngine = new FloatingDrawerEngine(this.context);
        this.quickActionEngine = new QuickActionEngine(this.context, floatingDrawerEngine);
        this.overlayBarEngine = new OverlayBarEngine(this.context, quickActionEngine);
        this.focusMaskEngine = new FocusMaskEngine(this.context);
    }

    public void attach() {
        ShimEventBus bus = ShimEventBus.getInstance();
        bus.attachContext(context);
        bus.setExecutionDelegate(this);
        bus.addActiveAppListener(this);
    }

    public void detachAndDestroy() {
        ShimEventBus bus = ShimEventBus.getInstance();
        bus.removeActiveAppListener(this);
        if (bus.getExecutionDelegate() == this) {
            bus.setExecutionDelegate(null);
        }
        deactivateAll();
        lightRingEngine.destroy();
        quickActionEngine.dismissToast();
    }

    public void setOnShadeDismissRequested(Runnable callback) {
        this.onShadeDismissRequested = callback;
    }

    public void setActiveCountListener(ActiveCountListener listener) {
        this.activeCountListener = listener;
    }

    public boolean isPinActiveShimsAcrossApps() {
        return pinActiveShimsAcrossApps;
    }

    public void setPinActiveShimsAcrossApps(boolean pin) {
        this.pinActiveShimsAcrossApps = pin;
    }

    public LightRingEngine getLightRingEngine() {
        return lightRingEngine;
    }

    public QuickActionEngine getQuickActionEngine() {
        return quickActionEngine;
    }

    public DisplayFrontlightController getFrontlightController() {
        return frontlight;
    }

    public SystemSettingsController getSystemSettingsController() {
        return systemSettings;
    }

    public boolean isLightRingActive() {
        return lightRingEngine.isActive();
    }

    public String getActiveLightRingSlotId() {
        return lightRingEngine.getActiveSlotId();
    }

    public int getActiveShimCount() {
        synchronized (activeEntries) {
            return activeEntries.size();
        }
    }

    public boolean hasActiveShims() {
        return getActiveShimCount() > 0;
    }

    public boolean hasActiveDisplayLease() {
        if (lightRingEngine.isActive()) return true;
        synchronized (activeEntries) {
            for (ActiveEntry e : activeEntries.values()) {
                if (e.holdsDisplayLease) return true;
            }
        }
        return false;
    }

    public String getActiveLightRingPackage() {
        synchronized (activeEntries) {
            for (ActiveEntry e : activeEntries.values()) {
                if (ShimSpec.TYPE_LIGHT_RING.equals(e.slot.shim.type)) {
                    return e.packageName;
                }
            }
        }
        return null;
    }

    @Override
    public void onActiveAppChanged(ActiveAppState state) {
        if (state == null || state.packageName == null) return;
        String nextPkg = state.packageName;
        if (!lastForegroundPackage.isEmpty()
                && !lastForegroundPackage.equals(nextPkg)
                && !pinActiveShimsAcrossApps) {
            final String prevPkg = lastForegroundPackage;
            runOnMain(() -> deactivateForPackage(prevPkg));
        }
        lastForegroundPackage = nextPkg;
    }

    @Override
    public boolean onToggleShim(String packageName, ShortcutSlot slot, boolean requestedActive) {
        if (slot == null || slot.shim == null) return false;
        String type = slot.shim.type;
        // Fast-path overlay permission check on Binder thread to avoid blocking SystemUI unnecessarily
        if (requestedActive && requiresOverlayPermission(type) && !Settings.canDrawOverlays(context)) {
            quickActionEngine.showSolToast("Grant 'Display over other apps' to enable " + slot.label);
            return false;
        }
        final String pkg = packageName != null ? packageName : "";
        final boolean[] result = new boolean[] { false };
        runOnMainSync(() -> result[0] = toggleInternal(pkg, slot, requestedActive));
        return result[0];
    }

    private static boolean requiresOverlayPermission(String type) {
        return ShimSpec.TYPE_LIGHT_RING.equals(type)
                || TYPE_INK_CHECKLIST_MODAL.equals(type)
                || ShimSpec.TYPE_OVERLAY_BAR.equals(type)
                || ShimSpec.TYPE_FLOATING_DRAWER.equals(type)
                || ShimSpec.TYPE_FOCUS_MASK.equals(type);
    }

    @Override
    public void onUpdateShimParam(String packageName, ShortcutSlot updatedSlot, String key, Object value) {
        if (updatedSlot == null || updatedSlot.shim == null || key == null) return;
        runOnMain(() -> {
            String type = updatedSlot.shim.type;
            if (ShimSpec.TYPE_LIGHT_RING.equals(type)
                    && updatedSlot.id.equals(lightRingEngine.getActiveSlotId())) {
                lightRingEngine.updateParam(key, value);
            } else if (ShimSpec.TYPE_OVERLAY_BAR.equals(type)
                    && updatedSlot.id.equals(overlayBarEngine.getActiveSlotId())) {
                overlayBarEngine.updateParam(key, value);
            } else if (ShimSpec.TYPE_FOCUS_MASK.equals(type)
                    && updatedSlot.id.equals(focusMaskEngine.getActiveSlotId())) {
                focusMaskEngine.updateParam(key, value);
            }
        });
    }

    private boolean toggleInternal(String pkg, ShortcutSlot slot, boolean requestedActive) {
        String key = entryKey(pkg, slot.id);
        ShimSpec spec = slot.shim;
        String type = spec.type;

        if (ShimSpec.TYPE_QUICK_ACTION.equals(type) || !slot.toggleable) {
            quickActionEngine.execute(spec);
            return false;
        }

        if (!requestedActive) {
            deactivateEntry(pkg, slot.id);
            notifyActiveCount();
            return false;
        }

        deactivateConflictingSurface(type, pkg, slot.id);

        ActiveEntry entry = new ActiveEntry(pkg, slot);
        boolean activated = false;

        if (ShimSpec.TYPE_LIGHT_RING.equals(type)) {
            activated = lightRingEngine.activate(slot.id, spec);
            if (!activated) {
                quickActionEngine.showSolToast("Grant 'Display over other apps' to enable Light Ring");
            }
        } else if (TYPE_INK_CHECKLIST_MODAL.equals(type)) {
            if (onShadeDismissRequested != null) {
                onShadeDismissRequested.run();
            }
            activated = StylusChecklistOverlay.toggle(context, () -> {
                synchronized (activeEntries) {
                    activeEntries.remove(key);
                }
                notifyActiveCount();
                ShimEventBus.getInstance().publishShimStateChanged(pkg, slot.id, false);
            });
        } else if (ShimSpec.TYPE_OVERLAY_BAR.equals(type)) {
            activated = overlayBarEngine.activate(slot.id, spec, dismissedId -> {
                synchronized (activeEntries) {
                    activeEntries.remove(entryKey(pkg, dismissedId));
                }
                notifyActiveCount();
                ShimEventBus.getInstance().publishShimStateChanged(pkg, dismissedId, false);
            });
        } else if (ShimSpec.TYPE_FLOATING_DRAWER.equals(type)) {
            if (onShadeDismissRequested != null) {
                onShadeDismissRequested.run();
            }
            activated = floatingDrawerEngine.activate(slot.id, spec, dismissedId -> {
                synchronized (activeEntries) {
                    activeEntries.remove(entryKey(pkg, dismissedId));
                }
                notifyActiveCount();
                ShimEventBus.getInstance().publishShimStateChanged(pkg, dismissedId, false);
            });
        } else if (ShimSpec.TYPE_FOCUS_MASK.equals(type)) {
            if (!spec.touchPassthrough && onShadeDismissRequested != null) {
                onShadeDismissRequested.run();
            }
            activated = focusMaskEngine.activate(slot.id, spec, dismissedId -> {
                synchronized (activeEntries) {
                    activeEntries.remove(entryKey(pkg, dismissedId));
                }
                notifyActiveCount();
                ShimEventBus.getInstance().publishShimStateChanged(pkg, dismissedId, false);
            });
        } else if (ShimSpec.TYPE_AUTOMATION.equals(type)) {
            activated = executeAutomation(entry, spec);
        }

        if (activated) {
            synchronized (activeEntries) {
                activeEntries.put(key, entry);
            }
            notifyActiveCount();
        }
        return activated;
    }

    private boolean executeAutomation(ActiveEntry entry, ShimSpec spec) {
        JSONObject cfg = spec.getConfig();
        JSONArray steps = cfg.optJSONArray("steps");
        if (steps == null || steps.length() == 0) {
            quickActionEngine.showSolToast(entry.slot.label + " active");
            return true;
        }
        for (int i = 0; i < steps.length(); i++) {
            JSONObject step = steps.optJSONObject(i);
            if (step == null) continue;
            String op = step.optString("op", "");
            JSONObject params = step.optJSONObject("params");
            if (params == null) params = new JSONObject();

            switch (op) {
                case "set_system_setting": {
                    String sKey = params.optString("key", "");
                    boolean val = params.optBoolean("value", true);
                    if (!sKey.isEmpty() && systemSettings != null) {
                        if (!entry.macroPriorSystemSettings.containsKey(sKey)) {
                            entry.macroPriorSystemSettings.put(sKey, systemSettings.getState(sKey));
                        }
                        systemSettings.set(sKey, val);
                    }
                    break;
                }
                case "set_display": {
                    if (!entry.holdsDisplayLease) {
                        frontlight.acquireCrashSafeLease();
                        entry.holdsDisplayLease = true;
                    }
                    if (params.has("brightness")) {
                        frontlight.writeRawBrightness(
                                DisplayFrontlightController.perceptualToRaw(
                                        (float) params.optDouble("brightness", 0.45)));
                    }
                    if (params.has("warmth")) {
                        frontlight.writeAmberRate(
                                DisplayFrontlightController.warmthFractionToAmberRate(
                                        (float) params.optDouble("warmth", 0.8)));
                    }
                    break;
                }
                case "activate_shim": {
                    String childType = params.optString("shimType", "");
                    JSONObject childCfg = params.optJSONObject("config");
                    if (childCfg == null) childCfg = new JSONObject();
                    ShimSpec childSpec = new ShimSpec(
                            childType, ShimSpec.defaultSurfaceForType(childType), true, childCfg);
                    String childId = entry.slot.id + "_macro_" + childType;
                    if (ShimSpec.TYPE_OVERLAY_BAR.equals(childType)) {
                        if (overlayBarEngine.activate(childId, childSpec, null)) {
                            entry.macroChildTypes.add(childType);
                        }
                    } else if (ShimSpec.TYPE_FOCUS_MASK.equals(childType)) {
                        if (focusMaskEngine.activate(childId, childSpec, null)) {
                            entry.macroChildTypes.add(childType);
                        }
                    } else if (ShimSpec.TYPE_LIGHT_RING.equals(childType)) {
                        if (lightRingEngine.activate(childId, childSpec)) {
                            entry.macroChildTypes.add(childType);
                        }
                    }
                    break;
                }
                case "set_media_volume": {
                    int pct = Math.max(0, Math.min(100, params.optInt("percent", 50)));
                    try {
                        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
                        if (am != null) {
                            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                            am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(max * pct / 100f), 0);
                        }
                    } catch (Throwable ignored) {}
                    break;
                }
                case "toast": {
                    quickActionEngine.showSolToast(params.optString("message", entry.slot.label));
                    break;
                }
                case "launch_intent": {
                    ShimSpec intentSpec = new ShimSpec(
                            ShimSpec.TYPE_QUICK_ACTION,
                            ShimSpec.SURFACE_ACTION_DISPATCH,
                            true,
                            params);
                    quickActionEngine.execute(intentSpec);
                    break;
                }
                default:
                    Log.d(TAG, "Unhandled automation op: " + op);
                    break;
            }
        }
        String badge = cfg.optString("summaryBadge", entry.slot.label);
        quickActionEngine.showSolToast(badge + " enabled");
        return true;
    }

    private void rollbackAutomation(ActiveEntry entry) {
        boolean rollback = entry.slot.shim.getBoolean("rollbackOnDisable", true);
        for (String childType : entry.macroChildTypes) {
            if (ShimSpec.TYPE_OVERLAY_BAR.equals(childType)) overlayBarEngine.deactivate();
            else if (ShimSpec.TYPE_FOCUS_MASK.equals(childType)) focusMaskEngine.deactivate();
            else if (ShimSpec.TYPE_LIGHT_RING.equals(childType)) lightRingEngine.deactivate();
        }
        if (rollback) {
            if (entry.holdsDisplayLease && !lightRingEngine.isActive()) {
                frontlight.releaseAndRestoreCrashSafeLease();
            }
            if (systemSettings != null) {
                for (Map.Entry<String, Boolean> e : entry.macroPriorSystemSettings.entrySet()) {
                    systemSettings.set(e.getKey(), Boolean.TRUE.equals(e.getValue()));
                }
            }
        }
    }

    private void deactivateConflictingSurface(String type, String newPkg, String newSlotId) {
        List<ActiveEntry> toStop = new ArrayList<>();
        synchronized (activeEntries) {
            for (ActiveEntry e : activeEntries.values()) {
                if (type.equals(e.slot.shim.type)
                        && !(e.packageName.equals(newPkg) && e.slot.id.equals(newSlotId))) {
                    toStop.add(e);
                }
            }
        }
        for (ActiveEntry e : toStop) {
            deactivateEntry(e.packageName, e.slot.id);
            ShimEventBus.getInstance().publishShimStateChanged(e.packageName, e.slot.id, false);
        }
    }

    private void deactivateEntry(String pkg, String slotId) {
        ActiveEntry entry;
        synchronized (activeEntries) {
            entry = activeEntries.remove(entryKey(pkg, slotId));
        }
        if (entry == null) return;
        String type = entry.slot.shim.type;
        if (ShimSpec.TYPE_LIGHT_RING.equals(type)) {
            lightRingEngine.deactivate();
        } else if (TYPE_INK_CHECKLIST_MODAL.equals(type)) {
            StylusChecklistOverlay.dismiss();
        } else if (ShimSpec.TYPE_OVERLAY_BAR.equals(type)) {
            overlayBarEngine.deactivate();
        } else if (ShimSpec.TYPE_FLOATING_DRAWER.equals(type)) {
            floatingDrawerEngine.deactivate();
        } else if (ShimSpec.TYPE_FOCUS_MASK.equals(type)) {
            focusMaskEngine.deactivate();
        } else if (ShimSpec.TYPE_AUTOMATION.equals(type)) {
            rollbackAutomation(entry);
        }
    }

    public void deactivateForPackage(String packageName) {
        List<ActiveEntry> matching = new ArrayList<>();
        synchronized (activeEntries) {
            for (ActiveEntry e : activeEntries.values()) {
                if (packageName.equals(e.packageName)) {
                    matching.add(e);
                }
            }
        }
        for (ActiveEntry e : matching) {
            deactivateEntry(e.packageName, e.slot.id);
            ShimEventBus.getInstance().publishShimStateChanged(e.packageName, e.slot.id, false);
        }
        notifyActiveCount();
    }

    public void deactivateAll() {
        List<ActiveEntry> all;
        synchronized (activeEntries) {
            all = new ArrayList<>(activeEntries.values());
            activeEntries.clear();
        }
        for (ActiveEntry e : all) {
            String type = e.slot.shim.type;
            if (ShimSpec.TYPE_LIGHT_RING.equals(type)) lightRingEngine.deactivate(true);
            else if (TYPE_INK_CHECKLIST_MODAL.equals(type)) StylusChecklistOverlay.dismiss();
            else if (ShimSpec.TYPE_OVERLAY_BAR.equals(type)) overlayBarEngine.deactivate();
            else if (ShimSpec.TYPE_FLOATING_DRAWER.equals(type)) floatingDrawerEngine.deactivate();
            else if (ShimSpec.TYPE_FOCUS_MASK.equals(type)) focusMaskEngine.deactivate();
            else if (ShimSpec.TYPE_AUTOMATION.equals(type)) rollbackAutomation(e);
            ShimEventBus.getInstance().publishShimStateChanged(e.packageName, e.slot.id, false);
        }
        notifyActiveCount();
    }

    private void notifyActiveCount() {
        ActiveCountListener l = activeCountListener;
        if (l != null) {
            l.onActiveCountChanged(getActiveShimCount());
        }
    }

    private static String entryKey(String pkg, String slotId) {
        return pkg + "::" + slotId;
    }

    private void runOnMain(Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            r.run();
        } else {
            mainHandler.post(r);
        }
    }

    private void runOnMainSync(Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            r.run();
            return;
        }
        final Object doneLock = new Object();
        final boolean[] finished = new boolean[] { false };
        mainHandler.post(() -> {
            try {
                r.run();
            } finally {
                synchronized (doneLock) {
                    finished[0] = true;
                    doneLock.notifyAll();
                }
            }
        });
        synchronized (doneLock) {
            long deadline = System.currentTimeMillis() + IPC_SYNC_TIMEOUT_MS;
            while (!finished[0]) {
                long waitMs = deadline - System.currentTimeMillis();
                if (waitMs <= 0) break;
                try {
                    doneLock.wait(waitMs);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }
}

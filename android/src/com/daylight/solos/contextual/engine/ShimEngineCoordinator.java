package com.daylight.solos.contextual.engine;

import android.content.Context;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.daylight.solos.contextual.ai.SolShimVerifier;
import com.daylight.solos.contextual.artifact.CapturedArtifact;
import com.daylight.solos.contextual.artifact.DocAnchorResolver;
import com.daylight.solos.contextual.artifact.ExecutionReceipt;
import com.daylight.solos.contextual.artifact.PrivacyModeController;
import com.daylight.solos.contextual.core.ShimEventBus;
import com.daylight.solos.contextual.ink.StylusChecklistOverlay;
import com.daylight.solos.contextual.io.CrossAppPipeEngine;
import com.daylight.solos.contextual.io.InputModalityEngine;
import com.daylight.solos.contextual.io.MemoryVaultStore;
import com.daylight.solos.contextual.io.MicroAppletRuntime;
import com.daylight.solos.contextual.io.SemanticScreenReader;
import com.daylight.solos.contextual.io.ViewTransformEngine;
import com.daylight.solos.contextual.ipc.ContextualSlotContract;
import com.daylight.solos.contextual.model.ActiveAppState;
import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.model.ShortcutSlot;
import com.daylight.solos.contextual.shade.SolTheme;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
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

    /** Explicit async operation outcome returned to IPC callers instead of bare booleans. */
    public static final class ToggleOutcome {
        public final boolean isActive;
        public final String opStatus;
        public final ExecutionReceipt receipt;

        public ToggleOutcome(boolean isActive, String opStatus, ExecutionReceipt receipt) {
            this.isActive = isActive;
            this.opStatus = opStatus != null ? opStatus : ContextualSlotContract.OP_STATUS_COMPLETED;
            this.receipt = receipt;
        }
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
    // Wave 3 Universal App I/O Pillar Engines
    private final InputModalityEngine inputModalityEngine;
    private final ViewTransformEngine viewTransformEngine;
    private final MicroAppletRuntime microAppletRuntime;
    private final MemoryVaultStore memoryVaultStore;
    private final CrossAppPipeEngine crossAppPipeEngine;
    private final PrivacyModeController privacyModeController;

    // Keyed by "packageName::slotId"
    private final Map<String, ActiveEntry> activeEntries = new LinkedHashMap<>();
    private String lastForegroundPackage = "";
    private volatile boolean pinActiveShimsAcrossApps = false;
    private volatile CrossAppPipeEngine.StagedPipePayload pendingStagedPipe;
    private View pipeStagingOverlayView;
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
        this.memoryVaultStore = MemoryVaultStore.getInstance(this.context);
        this.privacyModeController = PrivacyModeController.getInstance(this.context);
        this.crossAppPipeEngine = new CrossAppPipeEngine(this.context, this.memoryVaultStore);
        this.crossAppPipeEngine.setPrivacyModeController(this.privacyModeController);
        this.inputModalityEngine = new InputModalityEngine(this.context);
        this.viewTransformEngine = new ViewTransformEngine(this.context);
        this.microAppletRuntime = new MicroAppletRuntime(this.context);
        this.microAppletRuntime.setBridgeHandler((appletId, emission) -> {
            if (emission == null) return;
            String intent = emission.intent;
            JSONObject payload = emission.getPayload();
            if ("host.toast".equals(intent) && payload != null) {
                quickActionEngine.showSolToast(payload.optString("message", appletId));
            } else if ("media.play_pause".equals(intent)) {
                dispatchMediaTransportKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Media play/pause dispatched");
            } else if ("media.seek".equals(intent)) {
                // Astra V3 Fix: read BOTH positionSec (from Spotify A-B loop wrap) AND deltaSec!
                if (payload != null && payload.has("positionSec")) {
                    double positionSec = payload.optDouble("positionSec", 0.0);
                    double deltaSec = payload.optDouble("deltaSec", -1.0);
                    int keyCode = deltaSec > 0 ? KeyEvent.KEYCODE_MEDIA_FAST_FORWARD : KeyEvent.KEYCODE_MEDIA_REWIND;
                    dispatchMediaTransportKey(keyCode,
                            "A-B loop seek to " + String.format(java.util.Locale.US, "%.1fs", positionSec));
                } else {
                    double deltaSec = payload != null ? payload.optDouble("deltaSec", 0.0) : 0.0;
                    int keyCode = deltaSec < 0 ? KeyEvent.KEYCODE_MEDIA_REWIND : KeyEvent.KEYCODE_MEDIA_FAST_FORWARD;
                    dispatchMediaTransportKey(keyCode, "A-B loop seek dispatched");
                }
            } else if ("media.set_tempo".equals(intent)) {
                double tempo = payload != null ? payload.optDouble("tempo", 1.0) : 1.0;
                quickActionEngine.showSolToast("Tempo target " + tempo + "x (requires host app playback speed support)");
            } else if ("anki.next_card".equals(intent)) {
                // Astra V3 Fix: wire anki.next_card bridge intent cleanly
                android.content.Intent nextCardIntent = new android.content.Intent("com.ichi2.anki.ACTION_NEXT_CARD");
                nextCardIntent.setPackage(CrossAppPipeEngine.ANKI_PACKAGE);
                try {
                    this.context.sendBroadcast(nextCardIntent);
                } catch (Throwable ignored) {}
                quickActionEngine.showSolToast("Anki: advanced to next card (timer reset)");
            } else if ("anki.synthesize_mnemonic".equals(intent)) {
                // Astra V3 Fix: wire anki.synthesize_mnemonic respecting PrivacyModeController
                String elapsed = payload != null ? payload.optString("elapsedSec", "") : "";
                if (privacyModeController.isLocalStrict()) {
                    quickActionEngine.showSolToast(
                            "Local-First Strict: deterministic mnemonic cue queued (elapsed " + elapsed + "s, zero cloud call)");
                } else {
                    PrivacyModeController.CloudGateDecision gate = privacyModeController.evaluateCloudAction(
                            "", "gemini_mnemonic", Collections.singletonList("card_prompt"), false);
                    quickActionEngine.showSolToast(gate.receiptStatus.displayLabel + ": " + gate.reason);
                }
            } else if ("pipe.capture_todoist".equals(intent)) {
                // Stage visually and mount interactive Android confirmation sheet calling confirmPendingStagedPipe()
                CrossAppPipeEngine.StagedPipePayload staged = crossAppPipeEngine.stagePipeById(
                        CrossAppPipeEngine.PIPE_ZOOM_TO_TODOIST_MEMORY,
                        payload != null ? payload : new JSONObject());
                this.pendingStagedPipe = staged;
                if (staged.blocked) {
                    quickActionEngine.showSolToast("Blocked: " + staged.blockReason);
                } else {
                    showPipeStagingOverlay(staged);
                }
            } else if ("pipe.append_memory".equals(intent) && payload != null) {
                String entryId = payload.optString("entryId", "mem_person_rachel");
                String note = payload.optString("note", payload.optString("text", "Session note"));
                memoryVaultStore.appendNoteToEntry(entryId, note, appletId);
                quickActionEngine.showSolToast("Saved note to Personal Memory Vault");
            }
        });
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
        inputModalityEngine.destroy();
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

    public InputModalityEngine getInputModalityEngine() {
        return inputModalityEngine;
    }

    public ViewTransformEngine getViewTransformEngine() {
        return viewTransformEngine;
    }

    public MicroAppletRuntime getMicroAppletRuntime() {
        return microAppletRuntime;
    }

    public MemoryVaultStore getMemoryVaultStore() {
        return memoryVaultStore;
    }

    public CrossAppPipeEngine getCrossAppPipeEngine() {
        return crossAppPipeEngine;
    }

    public PrivacyModeController getPrivacyModeController() {
        return privacyModeController;
    }

    public DocAnchorResolver.ValidationResult resolveDocAnchor(String uri) {
        return DocAnchorResolver.validate(uri);
    }

    public CrossAppPipeEngine.StagedPipePayload getPendingStagedPipe() {
        return pendingStagedPipe;
    }

    /** Commits a previously visually-staged Cross-App Pipe after explicit user confirmation. */
    public CrossAppPipeEngine.PipeExecutionResult confirmPendingStagedPipe() {
        CrossAppPipeEngine.StagedPipePayload staged = pendingStagedPipe;
        pendingStagedPipe = null;
        if (staged == null) {
            return null;
        }
        CrossAppPipeEngine.PipeExecutionResult res = crossAppPipeEngine.executeStaged(staged, true);
        quickActionEngine.showSolToast(res.message != null ? res.message : "Cross-App Pipe committed");
        return res;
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
        // [P0-SEC-4] Immediately pause/hide overlays when PermissionController, PackageInstaller, or Keyguard appears
        if (SolShimVerifier.isSystemSecurityDialog(nextPkg)) {
            runOnMain(this::deactivateAll);
            return;
        }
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
        return onToggleShimWithStatus(packageName, slot, requestedActive).isActive;
    }

    /**
     * Explicit async-aware toggle returning {@code completed} / {@code queued_async} / {@code timed_out}
     * alongside a truthful {@link ExecutionReceipt}.
     */
    public ToggleOutcome onToggleShimWithStatus(String packageName, ShortcutSlot slot, boolean requestedActive) {
        if (slot == null || slot.shim == null) {
            return new ToggleOutcome(false, ContextualSlotContract.OP_STATUS_COMPLETED,
                    ExecutionReceipt.unavailable("toggle_shim", "Slot or ShimSpec is null", ""));
        }
        String type = slot.shim.type;
        // Fast-path overlay permission check on Binder thread to avoid blocking SystemUI unnecessarily
        if (requestedActive && requiresOverlayPermission(type) && !Settings.canDrawOverlays(context)) {
            String msg = "Grant 'Display over other apps' to enable " + slot.label;
            quickActionEngine.showSolToast(msg);
            return new ToggleOutcome(false, ContextualSlotContract.OP_STATUS_COMPLETED,
                    ExecutionReceipt.needsUserAction(slot.id, msg, ""));
        }
        final String pkg = packageName != null ? packageName : "";
        final boolean[] result = new boolean[] { false };
        String opStatus = runOnMainSyncWithStatus(() -> result[0] = toggleInternal(pkg, slot, requestedActive));
        if (ContextualSlotContract.OP_STATUS_TIMED_OUT.equals(opStatus)) {
            return new ToggleOutcome(false, ContextualSlotContract.OP_STATUS_TIMED_OUT,
                    ExecutionReceipt.queued(slot.id, "Toggle queued on main thread (IPC deadline reached)", ""));
        }
        ExecutionReceipt receipt = result[0]
                ? ExecutionReceipt.applied(slot.id, slot.label + " active", "",
                        ExecutionReceipt.UndoScope.FULL_LOCAL, "")
                : (requestedActive
                        ? ExecutionReceipt.needsUserAction(slot.id, slot.label + " requires user confirmation or input", "")
                        : ExecutionReceipt.applied(slot.id, slot.label + " disabled", "",
                                ExecutionReceipt.UndoScope.FULL_LOCAL, ""));
        return new ToggleOutcome(result[0], opStatus, receipt);
    }

    private static boolean requiresOverlayPermission(String type) {
        return ShimSpec.TYPE_LIGHT_RING.equals(type)
                || TYPE_INK_CHECKLIST_MODAL.equals(type)
                || ShimSpec.TYPE_OVERLAY_BAR.equals(type)
                || ShimSpec.TYPE_FLOATING_DRAWER.equals(type)
                || ShimSpec.TYPE_FOCUS_MASK.equals(type)
                || ShimSpec.TYPE_VOICE_COMMANDER.equals(type)
                || ShimSpec.TYPE_VIEW_TRANSFORM.equals(type)
                || ShimSpec.TYPE_MICRO_APPLET.equals(type);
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
            } else if (ShimSpec.TYPE_VIEW_TRANSFORM.equals(type)
                    && updatedSlot.id.equals(viewTransformEngine.getActiveSlotId())) {
                if (("boundsDp".equals(key) || "boundsPct".equals(key)) && value instanceof JSONObject) {
                    DisplayMetrics dm = context.getResources().getDisplayMetrics();
                    float density = dm != null && dm.density > 0f ? dm.density : 1.6875f;
                    float screenWidthDp = dm != null && dm.widthPixels > 0 ? (dm.widthPixels / density) : 701.6f;
                    float screenHeightDp = dm != null && dm.heightPixels > 0 ? (dm.heightPixels / density) : 938.7f;
                    ViewTransformEngine.BoundsDp b = "boundsPct".equals(key)
                            ? ViewTransformEngine.BoundsDp.fromBoundsPct((JSONObject) value, screenWidthDp, screenHeightDp)
                            : ViewTransformEngine.BoundsDp.fromJson((JSONObject) value);
                    if (b != null) {
                        viewTransformEngine.updateBoundsDp(b);
                    }
                }
            }
        });
    }

    private boolean toggleInternal(String pkg, ShortcutSlot slot, boolean requestedActive) {
        String key = entryKey(pkg, slot.id);
        ShimSpec spec = slot.shim;
        String type = spec.type;

        if (ShimSpec.TYPE_CROSS_APP_PIPE.equals(type)) {
            if (onShadeDismissRequested != null) {
                onShadeDismissRequested.run();
            }
            if (SolShimVerifier.isPackageHardExcluded(pkg)) {
                quickActionEngine.showSolToast("Blocked: Cross-App Pipes disabled on protected app");
                return false;
            }
            // Ensure targetSinks (archetype schema) -> sinks parity before staging pipe
            JSONObject pipeCfg = spec.getConfig();
            if (!pipeCfg.has("sinks") && pipeCfg.optJSONArray("targetSinks") != null) {
                try { pipeCfg.put("sinks", pipeCfg.optJSONArray("targetSinks")); } catch (JSONException ignored) {}
            }
            JSONObject srcCtx = new JSONObject();
            try {
                srcCtx.put("sourcePackage", pkg);
                srcCtx.put("slotId", slot.id);
                srcCtx.put("title", slot.label);
                if (pipeCfg.has("saveToMemory")) {
                    srcCtx.put("saveToMemory", pipeCfg.optBoolean("saveToMemory", true));
                }
            } catch (JSONException ignored) {}
            // Astra V3 Fix: ALWAYS parse full customized PipeSpec from pipeCfg (preserving saveToMemory: false & custom sinks!)
            CrossAppPipeEngine.PipeSpec pipeSpec = CrossAppPipeEngine.PipeSpec.fromJson(pipeCfg);
            // [P0-6] Never silently commit consent-requiring pipes without interactive Visual Staging Sheet!
            CrossAppPipeEngine.StagedPipePayload staged = crossAppPipeEngine.stagePipe(pipeSpec, srcCtx);
            this.pendingStagedPipe = staged;
            if (staged.blocked) {
                quickActionEngine.showSolToast("Pipe blocked: " + staged.blockReason);
            } else if (staged.consentRequired) {
                showPipeStagingOverlay(staged);
            } else {
                CrossAppPipeEngine.PipeExecutionResult res = crossAppPipeEngine.executeStaged(staged, true);
                this.pendingStagedPipe = null;
                quickActionEngine.showSolToast(res.message != null ? res.message : (slot.label + " executed"));
            }
            return false;
        }

        if (ShimSpec.TYPE_VOICE_COMMANDER.equals(type)) {
            if (!requestedActive) {
                deactivateEntry(pkg, slot.id);
                notifyActiveCount();
                return false;
            }
            if (onShadeDismissRequested != null) {
                onShadeDismissRequested.run();
            }
            String modality = spec.getString("modality", "voice_commander");
            boolean opened = inputModalityEngine.openModality(
                    modality, slot.id, pkg, spec, dismissedSlotId -> {
                        synchronized (activeEntries) {
                            activeEntries.remove(entryKey(pkg, dismissedSlotId));
                        }
                        notifyActiveCount();
                        ShimEventBus.getInstance().publishShimStateChanged(pkg, dismissedSlotId, false);
                    });
            if (opened) {
                synchronized (activeEntries) {
                    activeEntries.put(key, new ActiveEntry(pkg, slot));
                }
                notifyActiveCount();
            }
            return opened;
        }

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
        } else if (ShimSpec.TYPE_VIEW_TRANSFORM.equals(type)) {
            if (onShadeDismissRequested != null) {
                onShadeDismissRequested.run();
            }
            // Route redline_diff / redline_diff_lens directly to first-class ViewTransformEngine.LENS_REDLINE_DIFF!
            ShimSpec effectiveSpec = spec;
            String rawLens = spec.getString("lensKind", ViewTransformEngine.LENS_DECISION_CARD);
            if (ViewTransformEngine.LENS_REDLINE_DIFF.equals(rawLens)
                    || ViewTransformEngine.LENS_REDLINE_DIFF_ALIAS.equals(rawLens)) {
                effectiveSpec = spec.withParam("lensKind", ViewTransformEngine.LENS_REDLINE_DIFF)
                        .withParam("chromaRemap", "redline_monochrome");
            }
            JSONObject memCtx = buildMemoryContextForLens(pkg, effectiveSpec);
            SemanticScreenReader.ScreenSnapshot snap = SemanticScreenReader.captureFromSynthetic(
                    pkg, false,
                    Collections.singletonList(slot.label),
                    Collections.emptyList(),
                    effectiveSpec.hasParam("contactHint")
                            ? Collections.singletonList(effectiveSpec.getString("contactHint", ""))
                            : Collections.emptyList(),
                    Collections.emptyList());
            activated = viewTransformEngine.activate(slot.id, effectiveSpec, snap, memCtx,
                    new ViewTransformEngine.ActionCallback() {
                        @Override
                        public void onLensDismissed(String dismissedSlotId, String lensKind) {
                            synchronized (activeEntries) {
                                activeEntries.remove(entryKey(pkg, dismissedSlotId));
                            }
                            notifyActiveCount();
                            ShimEventBus.getInstance().publishShimStateChanged(pkg, dismissedSlotId, false);
                        }

                        @Override
                        public void onLensAction(String actionSlotId, String lensKind, String actionId, JSONObject payload) {
                            if ("pipe_to_anki".equals(actionId)) {
                                CrossAppPipeEngine.StagedPipePayload staged = crossAppPipeEngine.stagePipeById(
                                        CrossAppPipeEngine.PIPE_KINDLE_TO_ANKI,
                                        payload != null ? payload : new JSONObject());
                                pendingStagedPipe = staged;
                                if (staged.blocked) {
                                    quickActionEngine.showSolToast("Blocked: " + staged.blockReason);
                                } else {
                                    showPipeStagingOverlay(staged);
                                }
                            } else if ("pipe_to_todoist".equals(actionId)) {
                                CrossAppPipeEngine.StagedPipePayload staged = crossAppPipeEngine.stagePipeById(
                                        CrossAppPipeEngine.PIPE_EMAIL_TO_CALENDAR_TODOIST,
                                        payload != null ? payload : new JSONObject());
                                pendingStagedPipe = staged;
                                if (staged.blocked) {
                                    quickActionEngine.showSolToast("Blocked: " + staged.blockReason);
                                } else {
                                    showPipeStagingOverlay(staged);
                                }
                            } else {
                                quickActionEngine.showSolToast(lensKind + ": " + actionId);
                            }
                        }
                    });
        } else if (ShimSpec.TYPE_MICRO_APPLET.equals(type)) {
            if (onShadeDismissRequested != null) {
                onShadeDismissRequested.run();
            }
            String reqAppletId = spec.getString("appletId", "");
            if ("anki_hesitation_sparkline".equals(reqAppletId)) {
                reqAppletId = MicroAppletRuntime.PRESET_ANKI_HESITATION_COACH;
            }
            MicroAppletRuntime.MicroAppletSpec resolvedApplet =
                    !reqAppletId.isEmpty() ? MicroAppletRuntime.createPreset(reqAppletId) : null;
            if (resolvedApplet != null) {
                activated = microAppletRuntime.activateSpec(slot.id, resolvedApplet, (dismissedSlotId, appletId) -> {
                    synchronized (activeEntries) {
                        activeEntries.remove(entryKey(pkg, dismissedSlotId));
                    }
                    notifyActiveCount();
                    ShimEventBus.getInstance().publishShimStateChanged(pkg, dismissedSlotId, false);
                });
            } else if (spec.getConfig().has("widgets")) {
                activated = microAppletRuntime.activate(slot.id, spec, (dismissedSlotId, appletId) -> {
                    synchronized (activeEntries) {
                        activeEntries.remove(entryKey(pkg, dismissedSlotId));
                    }
                    notifyActiveCount();
                    ShimEventBus.getInstance().publishShimStateChanged(pkg, dismissedSlotId, false);
                });
            } else {
                MicroAppletRuntime.MicroAppletSpec synthSpec = MicroAppletRuntime.synthesizeFromPrompt(
                        slot.label + " " + slot.subtitle + " " + slot.description, pkg);
                activated = microAppletRuntime.activateSpec(slot.id, synthSpec, (dismissedSlotId, appletId) -> {
                    synchronized (activeEntries) {
                        activeEntries.remove(entryKey(pkg, dismissedSlotId));
                    }
                    notifyActiveCount();
                    ShimEventBus.getInstance().publishShimStateChanged(pkg, dismissedSlotId, false);
                });
            }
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
        } else if (ShimSpec.TYPE_VOICE_COMMANDER.equals(type)) {
            inputModalityEngine.deactivate();
        } else if (ShimSpec.TYPE_VIEW_TRANSFORM.equals(type)) {
            viewTransformEngine.deactivate();
        } else if (ShimSpec.TYPE_MICRO_APPLET.equals(type)) {
            microAppletRuntime.deactivate();
        } else if (ShimSpec.TYPE_AUTOMATION.equals(type)) {
            rollbackAutomation(entry);
        }
    }

    private JSONObject buildMemoryContextForLens(String pkg, ShimSpec spec) {
        JSONObject ctx = new JSONObject();
        try {
            String hint = spec.getString("contactHint", "");
            List<MemoryVaultStore.MemoryEntry> matches = memoryVaultStore.query(hint, pkg);
            JSONArray entries = new JSONArray();
            for (MemoryVaultStore.MemoryEntry e : matches) {
                entries.put(e.toJson());
            }
            ctx.put("entries", entries);
            if (!matches.isEmpty()) {
                MemoryVaultStore.MemoryEntry first = matches.get(0);
                ctx.put("contact", first.title);
                ctx.put("summary", first.summary);
                JSONArray notes = new JSONArray();
                for (String n : first.notes) notes.put(n);
                ctx.put("notes", notes);
            }
        } catch (JSONException ignored) {
        }
        return ctx;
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
        dismissPipeStagingOverlay();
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
            else if (ShimSpec.TYPE_VOICE_COMMANDER.equals(type)) inputModalityEngine.deactivate();
            else if (ShimSpec.TYPE_VIEW_TRANSFORM.equals(type)) viewTransformEngine.deactivate();
            else if (ShimSpec.TYPE_MICRO_APPLET.equals(type)) microAppletRuntime.deactivate();
            else if (ShimSpec.TYPE_AUTOMATION.equals(type)) rollbackAutomation(e);
            ShimEventBus.getInstance().publishShimStateChanged(e.packageName, e.slot.id, false);
        }
        notifyActiveCount();
    }

    private void dispatchMediaTransportKey(int keyCode, String feedback) {
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                long now = SystemClock.uptimeMillis();
                am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
                am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
                quickActionEngine.showSolToast(feedback);
                return;
            }
        } catch (Throwable ignored) {
        }
        quickActionEngine.showSolToast("No active media session for transport control");
    }

    /**
     * Mounts an interactive strict-monochrome Sol:OS Visual Staging confirmation card
     * so users inspect Source -> Entities -> Sinks before invoking {@link #confirmPendingStagedPipe()}.
     */
    private void showPipeStagingOverlay(CrossAppPipeEngine.StagedPipePayload staged) {
        runOnMain(() -> {
            dismissPipeStagingOverlay();
            if (staged == null) return;
            if (!Settings.canDrawOverlays(context)) {
                quickActionEngine.showSolToast("Staged " + staged.spec.title + " (grant overlay permission to confirm)");
                return;
            }
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) return;

            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(SolTheme.roundedBox(context, SolTheme.OS_0, SolTheme.OS_900, 1.5f, 14f));
            int pad = SolTheme.dp(context, 16);
            card.setPadding(pad, pad, pad, pad);

            TextView eyebrow = new TextView(context);
            eyebrow.setText("CROSS-APP PIPE · VISUAL STAGING");
            eyebrow.setTypeface(SolTheme.FONT_MONO);
            eyebrow.setTextColor(SolTheme.OS_400);
            eyebrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            card.addView(eyebrow);

            TextView heading = new TextView(context);
            heading.setText(staged.spec.title + "  →  " + staged.plannedSinks);
            heading.setTypeface(SolTheme.FONT_SANS_MEDIUM);
            heading.setTextColor(SolTheme.OS_900);
            heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            heading.setPadding(0, SolTheme.dp(context, 4), 0, SolTheme.dp(context, 8));
            card.addView(heading);

            TextView preview = new TextView(context);
            String entityStr = staged.extractedEntities != null ? staged.extractedEntities.toString() : "{}";
            if (entityStr.length() > 260) entityStr = entityStr.substring(0, 260) + "...";
            preview.setText(entityStr);
            preview.setTypeface(SolTheme.FONT_MONO);
            preview.setTextColor(SolTheme.OS_800);
            preview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            preview.setBackground(SolTheme.roundedBox(context, SolTheme.OS_50, SolTheme.OS_100, 1f, 8f));
            preview.setPadding(SolTheme.dp(context, 10), SolTheme.dp(context, 8),
                    SolTheme.dp(context, 10), SolTheme.dp(context, 8));
            card.addView(preview);

            LinearLayout btnRow = new LinearLayout(context);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            brLp.topMargin = SolTheme.dp(context, 12);

            TextView cancelBtn = new TextView(context);
            cancelBtn.setText("Cancel");
            cancelBtn.setTypeface(SolTheme.FONT_SANS_MEDIUM);
            cancelBtn.setGravity(Gravity.CENTER);
            cancelBtn.setTextColor(SolTheme.OS_900);
            cancelBtn.setBackground(SolTheme.roundedBox(context, SolTheme.OS_0, SolTheme.OS_900, 1f, 10f));
            cancelBtn.setPadding(SolTheme.dp(context, 12), SolTheme.dp(context, 9),
                    SolTheme.dp(context, 12), SolTheme.dp(context, 9));
            cancelBtn.setOnClickListener(v -> {
                pendingStagedPipe = null;
                dismissPipeStagingOverlay();
                quickActionEngine.showSolToast("Pipe cancelled");
            });
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            cLp.rightMargin = SolTheme.dp(context, 8);
            btnRow.addView(cancelBtn, cLp);

            TextView confirmBtn = new TextView(context);
            confirmBtn.setText("Confirm & Send →");
            confirmBtn.setTypeface(SolTheme.FONT_SANS_MEDIUM);
            confirmBtn.setGravity(Gravity.CENTER);
            confirmBtn.setTextColor(SolTheme.OS_0);
            confirmBtn.setBackground(SolTheme.roundedBox(context, SolTheme.OS_900, SolTheme.OS_900, 1f, 10f));
            confirmBtn.setPadding(SolTheme.dp(context, 12), SolTheme.dp(context, 9),
                    SolTheme.dp(context, 12), SolTheme.dp(context, 9));
            confirmBtn.setOnClickListener(v -> {
                dismissPipeStagingOverlay();
                confirmPendingStagedPipe();
            });
            btnRow.addView(confirmBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f));
            card.addView(btnRow, brLp);

            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    SolTheme.dp(context, 340),
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            lp.y = SolTheme.dp(context, 36);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lp.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            }
            try {
                wm.addView(card, lp);
                pipeStagingOverlayView = card;
            } catch (Throwable t) {
                quickActionEngine.showSolToast("Staged " + staged.spec.title + " -> " + staged.plannedSinks);
            }
        });
    }

    private void dismissPipeStagingOverlay() {
        View v = pipeStagingOverlayView;
        pipeStagingOverlayView = null;
        if (v != null) {
            try {
                WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
                if (wm != null) wm.removeViewImmediate(v);
            } catch (Throwable ignored) {}
        }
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

    private String runOnMainSyncWithStatus(Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            r.run();
            return ContextualSlotContract.OP_STATUS_COMPLETED;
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
            return finished[0]
                    ? ContextualSlotContract.OP_STATUS_COMPLETED
                    : ContextualSlotContract.OP_STATUS_TIMED_OUT;
        }
    }
}

package com.daylight.solos.contextual.ipc;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.UriMatcher;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;

import com.daylight.solos.contextual.ai.AiShimSynthesizer;
import com.daylight.solos.contextual.ai.SolShimVerifier;
import com.daylight.solos.contextual.artifact.CapturedArtifact;
import com.daylight.solos.contextual.artifact.DocAnchorResolver;
import com.daylight.solos.contextual.artifact.ExecutionReceipt;
import com.daylight.solos.contextual.artifact.PrivacyModeController;
import com.daylight.solos.contextual.core.ForegroundAppObserverService;
import com.daylight.solos.contextual.core.ForegroundAppPoller;
import com.daylight.solos.contextual.core.ShimEventBus;
import com.daylight.solos.contextual.engine.ShimEngineCoordinator;
import com.daylight.solos.contextual.engine.ShimRuntimeHost;
import com.daylight.solos.contextual.io.CrossAppPipeEngine;
import com.daylight.solos.contextual.io.MemoryVaultStore;
import com.daylight.solos.contextual.io.MicroAppletRuntime;
import com.daylight.solos.contextual.io.SemanticScreenReader;
import com.daylight.solos.contextual.io.ViewTransformEngine;
import com.daylight.solos.contextual.model.ActiveAppState;
import com.daylight.solos.contextual.model.AppContextualProfile;
import com.daylight.solos.contextual.model.PinnedApp;
import com.daylight.solos.contextual.model.ShortcutSlot;
import com.daylight.solos.contextual.model.SolShimCodec;
import com.daylight.solos.contextual.model.SystemSettingSlot;
import com.daylight.solos.contextual.store.ShimRegistryStore;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Secured Android ContentProvider exposing Sol:OS Contextual Quick Settings plumbing
 * to BOTH the standalone DC1 overlay shade AND native AOSP SystemUI Quick Settings.
 *
 * Wave 2 Security & Reliability Guarantees:
 * 1. Caller UID & signature authorization ({@link #enforceAuthorizedCaller()}): permits ONLY
 *    self UID, SYSTEM_UID (1000), SHELL_UID (2000 for adb tests), root (0), same-signature apps,
 *    or privileged platform-signed com.android.systemui holding ACCESS_CONTEXTUAL_SLOTS.
 * 2. Headless Runtime Bootstrap: calls {@link ShimEventBus#ensureRuntimeAttached(Context)} in
 *    {@link #onCreate()} and before TOGGLE_SHIM / UPDATE_SHIM_PARAM so headless AOSP SystemUI IPC
 *    mounts real overlays (and NEVER fakes is_active=true if no runtime host is attached).
 * 3. Non-mutating {@code EXTRA_DRY_RUN} preview on SYNTHESIZE_AI_SHIM and REFINE_AI_SHIM, plus
 *    {@link SolShimVerifier} sanitization on all SWAP_SLOT / IMPORT_BUNDLE inputs.
 */
public class ContextualSlotProvider extends ContentProvider {

    private static final int CODE_ACTIVE_APP = 1;
    private static final int CODE_SLOTS = 2;
    private static final int CODE_SLOTS_FOR_PKG = 3;
    private static final int CODE_ACTIVE_SHIMS = 4;
    private static final int CODE_CATALOG = 5;
    private static final int CODE_MEMORY_VAULT = 6;

    private static final UriMatcher URI_MATCHER = new UriMatcher(UriMatcher.NO_MATCH);
    static {
        URI_MATCHER.addURI(ContextualSlotContract.AUTHORITY, "active_app", CODE_ACTIVE_APP);
        URI_MATCHER.addURI(ContextualSlotContract.AUTHORITY, "slots", CODE_SLOTS);
        URI_MATCHER.addURI(ContextualSlotContract.AUTHORITY, "slots/*", CODE_SLOTS_FOR_PKG);
        URI_MATCHER.addURI(ContextualSlotContract.AUTHORITY, "active_shims", CODE_ACTIVE_SHIMS);
        URI_MATCHER.addURI(ContextualSlotContract.AUTHORITY, "catalog", CODE_CATALOG);
        URI_MATCHER.addURI(ContextualSlotContract.AUTHORITY, "memory_vault", CODE_MEMORY_VAULT);
    }

    private ShimRegistryStore store;
    private AiShimSynthesizer synthesizer;
    private PrivacyModeController privacyModeController;
    // In-memory frozen staging ledger keyed by stageId & artifactId to prevent commit-time recomputation!
    private final Map<String, CrossAppPipeEngine.StagedPipePayload> stagedPipeLedger =
            Collections.synchronizedMap(new java.util.LinkedHashMap<String, CrossAppPipeEngine.StagedPipePayload>(32, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CrossAppPipeEngine.StagedPipePayload> eldest) {
                    return size() > 32;
                }
            });

    @Override
    public boolean onCreate() {
        Context ctx = getContext();
        if (ctx != null) {
            ShimEventBus bus = ShimEventBus.getInstance();
            bus.attachContext(ctx);
            this.store = ShimRegistryStore.getInstance(ctx);
            this.synthesizer = new AiShimSynthesizer(this.store);
            this.privacyModeController = PrivacyModeController.getInstance(ctx);
            // Headless AOSP bootstrap: attach ShimRuntimeHost & replay any orphaned display lease
            bus.ensureRuntimeAttached(ctx);
        }
        return true;
    }

    private synchronized PrivacyModeController requirePrivacyController() {
        if (privacyModeController == null) {
            Context ctx = getContext();
            privacyModeController = ctx != null
                    ? PrivacyModeController.getInstance(ctx)
                    : PrivacyModeController.createForTest();
        }
        return privacyModeController;
    }

    private synchronized ShimRegistryStore requireStore() {
        if (store == null) {
            Context ctx = getContext();
            if (ctx == null) {
                throw new IllegalStateException("ContextualSlotProvider has no Context");
            }
            ShimEventBus bus = ShimEventBus.getInstance();
            bus.attachContext(ctx);
            store = ShimRegistryStore.getInstance(ctx);
            synthesizer = new AiShimSynthesizer(store);
            bus.ensureRuntimeAttached(ctx);
        }
        return store;
    }

    private synchronized AiShimSynthesizer requireSynthesizer() {
        requireStore();
        return synthesizer;
    }

    /**
     * Authorizes Binder callers. Exposed as a static helper for deterministic JVM/unit tests.
     */
    public static boolean isCallerAuthorized(Context context, int callingUid, int myUid) {
        if (callingUid == myUid
                || callingUid == Process.SYSTEM_UID
                || callingUid == Process.SHELL_UID
                || callingUid == Process.ROOT_UID) {
            return true;
        }
        if (context == null) {
            return false;
        }
        try {
            PackageManager pm = context.getPackageManager();
            if (pm == null) return false;
            if (pm.checkSignatures(myUid, callingUid) == PackageManager.SIGNATURE_MATCH) {
                return true;
            }
            String[] pkgs = pm.getPackagesForUid(callingUid);
            if (pkgs != null) {
                for (String pkg : pkgs) {
                    if (ShimEventBus.SYSTEMUI_PACKAGE.equals(pkg)) {
                        ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                        boolean isSystemApp = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                        boolean hasPerm = context.checkCallingPermission(
                                ContextualSlotContract.PERMISSION_ACCESS_CONTEXTUAL_SLOTS)
                                == PackageManager.PERMISSION_GRANTED;
                        if (isSystemApp && hasPerm) {
                            return true;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private void enforceAuthorizedCaller() {
        int callingUid = Binder.getCallingUid();
        int myUid = Process.myUid();
        if (!isCallerAuthorized(getContext(), callingUid, myUid)) {
            throw new SecurityException(
                    "Unauthorized caller UID " + callingUid + " for " + ContextualSlotContract.AUTHORITY);
        }
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        enforceAuthorizedCaller();
        Bundle req = extras != null ? extras : Bundle.EMPTY;
        try {
            if (ContextualSlotContract.METHOD_GET_ACTIVE_SLOTS.equals(method)) {
                return handleGetActiveSlots(arg, req);
            }
            if (ContextualSlotContract.METHOD_TOGGLE_SHIM.equals(method)) {
                return handleToggleShim(arg, req);
            }
            if (ContextualSlotContract.METHOD_UPDATE_SHIM_PARAM.equals(method)) {
                return handleUpdateShimParam(arg, req);
            }
            if (ContextualSlotContract.METHOD_SWAP_SLOT.equals(method)) {
                return handleSwapSlot(arg, req);
            }
            if (ContextualSlotContract.METHOD_SYNTHESIZE_AI_SHIM.equals(method)) {
                return handleSynthesizeAiShim(arg, req);
            }
            if (ContextualSlotContract.METHOD_REFINE_AI_SHIM.equals(method)) {
                return handleRefineAiShim(arg, req);
            }
            if (ContextualSlotContract.METHOD_LIST_CATALOG.equals(method)) {
                return handleListCatalog();
            }
            if (ContextualSlotContract.METHOD_SET_SIMULATED_APP.equals(method)) {
                return handleSetSimulatedApp(arg, req);
            }
            if (ContextualSlotContract.METHOD_GET_ACTIVE_SHIMS.equals(method)) {
                return handleGetActiveShims(arg, req);
            }
            if (ContextualSlotContract.METHOD_RESET_APP.equals(method)) {
                return handleResetApp(arg, req);
            }
            if (ContextualSlotContract.METHOD_EXPORT_BUNDLE.equals(method)) {
                return handleExportBundle();
            }
            if (ContextualSlotContract.METHOD_IMPORT_BUNDLE.equals(method)) {
                return handleImportBundle(arg, req);
            }
            if (ContextualSlotContract.METHOD_RUN_CROSS_APP_PIPE.equals(method)) {
                return handleRunCrossAppPipe(arg, req);
            }
            if (ContextualSlotContract.METHOD_EVAL_VIEW_TRANSFORM.equals(method)) {
                return handleEvalViewTransform(arg, req);
            }
            if (ContextualSlotContract.METHOD_RUN_MICRO_APPLET.equals(method)) {
                return handleRunMicroApplet(arg, req);
            }
            if (ContextualSlotContract.METHOD_QUERY_MEMORY_VAULT.equals(method)) {
                return handleQueryMemoryVault(arg, req);
            }
            if (ContextualSlotContract.METHOD_GET_PRIVACY_MODE.equals(method)) {
                return handleGetPrivacyMode();
            }
            if (ContextualSlotContract.METHOD_SET_PRIVACY_MODE.equals(method)) {
                return handleSetPrivacyMode(arg, req);
            }
            if (ContextualSlotContract.METHOD_RESOLVE_DOC_ANCHOR.equals(method)) {
                return handleResolveDocAnchor(arg, req);
            }
            return errorBundle("Unsupported method: " + method);
        } catch (Throwable t) {
            return errorBundle(t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName());
        }
    }

    private Bundle handleGetActiveSlots(String arg, Bundle req) throws JSONException {
        ShimRegistryStore s = requireStore();
        ActiveAppState activeApp = ForegroundAppPoller.resolveCurrentActiveApp(getContext(), s);
        String targetPkg = req.getString(ContextualSlotContract.EXTRA_PACKAGE, arg);
        if (targetPkg == null || targetPkg.trim().isEmpty()) {
            targetPkg = activeApp.packageName;
        }
        AppContextualProfile profile = s.getProfileForPackage(targetPkg);

        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_ACTIVE_APP_JSON, activeApp.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_PROFILE_JSON, profile.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_SLOTS_JSON, slotsToJsonArray(profile.activeSlots).toString());
        out.putString(ContextualSlotContract.RESULT_PINNED_APPS_JSON, pinnedAppsToJsonArray(s.getPinnedApps()).toString());
        out.putString(ContextualSlotContract.RESULT_SYSTEM_SETTINGS_JSON, systemSettingsToJsonArray(s.getSystemSettings()).toString());
        out.putString(ContextualSlotContract.RESULT_ACTIVE_SHIMS_JSON, activeShimsToJson(profile.packageName).toString());
        return out;
    }

    private Bundle handleToggleShim(String arg, Bundle req) throws JSONException {
        ShimRegistryStore s = requireStore();
        String pkg = resolvePackageOrActive(req, null, s);
        String slotId = req.getString(ContextualSlotContract.EXTRA_SLOT_ID, arg);
        if (slotId == null || slotId.isEmpty()) {
            return errorBundle("Missing slot_id");
        }
        AppContextualProfile profile = s.getProfileForPackage(pkg);
        ShortcutSlot slot = profile.findSlotById(slotId);
        if (slot == null) {
            return errorBundle("Unknown slot_id '" + slotId + "' for " + profile.packageName);
        }

        ShimEventBus bus = ShimEventBus.getInstance();
        // Guarantee headless runtime engine host is bootstrapped before executing toggle
        bus.ensureRuntimeAttached(getContext());
        ShimEventBus.ShimExecutionDelegate delegate = bus.getExecutionDelegate();
        if (delegate == null) {
            return errorBundle("Shim runtime host unavailable; cannot execute overlay toggle");
        }

        boolean currentlyActive = bus.isShimActive(profile.packageName, slot.id);
        boolean requestedActive = req.containsKey(ContextualSlotContract.EXTRA_ACTIVE)
                ? req.getBoolean(ContextualSlotContract.EXTRA_ACTIVE)
                : (!slot.toggleable || !currentlyActive);

        boolean resultingActive;
        String opStatus;
        ExecutionReceipt receipt;
        if (delegate instanceof ShimEngineCoordinator) {
            ShimEngineCoordinator.ToggleOutcome outcome =
                    ((ShimEngineCoordinator) delegate).onToggleShimWithStatus(profile.packageName, slot, requestedActive);
            resultingActive = outcome.isActive;
            opStatus = outcome.opStatus;
            receipt = outcome.receipt;
        } else {
            resultingActive = delegate.onToggleShim(profile.packageName, slot, requestedActive);
            opStatus = ContextualSlotContract.OP_STATUS_COMPLETED;
            receipt = resultingActive
                    ? ExecutionReceipt.applied(slot.id, slot.label + " active", "",
                            ExecutionReceipt.UndoScope.FULL_LOCAL, "")
                    : ExecutionReceipt.needsUserAction(slot.id, slot.label + " inactive or awaiting confirmation", "");
        }

        if (ContextualSlotContract.OP_STATUS_COMPLETED.equals(opStatus)) {
            bus.publishShimStateChanged(profile.packageName, slot.id, resultingActive);
            notifyUri(ContextualSlotContract.URI_ACTIVE_SHIMS);
        }

        Bundle out = ContextualSlotContract.OP_STATUS_TIMED_OUT.equals(opStatus)
                ? errorBundle("Toggle timed out on main looper; queued asynchronously")
                : okBundle();
        out.putBoolean(ContextualSlotContract.RESULT_IS_ACTIVE, resultingActive);
        out.putString(ContextualSlotContract.RESULT_OP_STATUS, opStatus);
        if (receipt != null) {
            out.putString(ContextualSlotContract.RESULT_RECEIPT_JSON, receipt.toJsonString());
        }
        out.putString(ContextualSlotContract.RESULT_SLOT_JSON, slot.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_ACTIVE_SHIMS_JSON, activeShimsToJson(profile.packageName).toString());
        return out;
    }

    private Bundle handleUpdateShimParam(String arg, Bundle req) throws JSONException {
        ShimRegistryStore s = requireStore();
        String pkg = resolvePackageOrActive(req, null, s);
        String slotId = req.getString(ContextualSlotContract.EXTRA_SLOT_ID, arg);
        String key = req.getString(ContextualSlotContract.EXTRA_PARAM_KEY);
        if (slotId == null || slotId.isEmpty() || key == null || key.isEmpty()) {
            return errorBundle("Missing slot_id or param_key");
        }
        Object value = extractBundleParamValue(req);
        ShortcutSlot updated = s.updateShimParam(pkg, slotId, key, value);
        String resolvedPkg = s.resolvePackageName(pkg);

        ShimEventBus bus = ShimEventBus.getInstance();
        bus.ensureRuntimeAttached(getContext());
        ShimEventBus.ShimExecutionDelegate delegate = bus.getExecutionDelegate();
        if (delegate != null) {
            delegate.onUpdateShimParam(resolvedPkg, updated, key, value);
        }

        notifyUri(ContextualSlotContract.URI_SLOTS);
        notifyUri(ContextualSlotContract.slotsUriForPackage(resolvedPkg));

        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_SLOT_JSON, updated.toJson().toString());
        return out;
    }

    private Bundle handleSwapSlot(String arg, Bundle req) throws JSONException {
        ShimRegistryStore s = requireStore();
        String pkg = resolvePackageOrActive(req, null, s);
        int slotIndex = req.getInt(ContextualSlotContract.EXTRA_SLOT_INDEX, -1);
        if (slotIndex < 0 || slotIndex >= AppContextualProfile.SLOT_COUNT) {
            return errorBundle("Invalid slot_index (expected 0..5): " + slotIndex);
        }

        ShortcutSlot newSlot = null;
        String slotJson = req.getString(ContextualSlotContract.EXTRA_SLOT_JSON);
        if (slotJson != null && !slotJson.trim().isEmpty()) {
            newSlot = SolShimCodec.fromSolShimV1(new JSONObject(slotJson));
        } else {
            String slotId = req.getString(ContextualSlotContract.EXTRA_SLOT_ID, arg);
            if (slotId != null && !slotId.isEmpty()) {
                newSlot = s.findSlot(pkg, slotId);
            }
        }
        if (newSlot == null) {
            return errorBundle("Provide either slot_json or a valid slot_id to swap");
        }

        // Enforce SolShimVerifier sanitization before storing any caller-supplied slot
        SolShimVerifier.VerificationReport report = SolShimVerifier.verify(newSlot);
        if (!report.passed) {
            return errorBundle("Slot rejected by SolShimVerifier: " + String.join("; ", report.errors));
        }
        ShortcutSlot safeSlot = SolShimVerifier.verifyAndSanitize(SolShimCodec.normalizeSlot(newSlot));

        AppContextualProfile updated = s.swapSlot(pkg, slotIndex, safeSlot);
        notifyUri(ContextualSlotContract.URI_SLOTS);
        notifyUri(ContextualSlotContract.slotsUriForPackage(updated.packageName));

        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_PROFILE_JSON, updated.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_SLOTS_JSON, slotsToJsonArray(updated.activeSlots).toString());
        return out;
    }

    private Bundle handleSynthesizeAiShim(String arg, Bundle req) throws JSONException {
        ShimRegistryStore s = requireStore();
        String pkg = resolvePackageOrActive(req, null, s);
        String prompt = req.getString(ContextualSlotContract.EXTRA_PROMPT, arg);
        if (prompt == null || prompt.trim().isEmpty()) {
            prompt = req.getString(ContextualSlotContract.EXTRA_VOICE_TRANSCRIPT, "");
        }
        if (prompt == null || prompt.trim().isEmpty()) {
            return errorBundle("Missing prompt");
        }
        boolean dryRun = req.getBoolean(ContextualSlotContract.EXTRA_DRY_RUN, false);
        int bindIndex = req.getInt(ContextualSlotContract.EXTRA_BIND_SLOT_INDEX, -1);

        AiShimSynthesizer.SynthesisResult result = requireSynthesizer().synthesize(prompt, pkg);
        AppContextualProfile profile = dryRun
                ? s.getProfileForPackage(pkg)
                : s.addCustomAiShim(pkg, result.slot, bindIndex);

        if (!dryRun) {
            notifyUri(ContextualSlotContract.URI_SLOTS);
            notifyUri(ContextualSlotContract.slotsUriForPackage(profile.packageName));
            notifyUri(ContextualSlotContract.URI_CATALOG);
        }

        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_SLOT_JSON, result.slot.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_SOLSHIM_V1_JSON,
                SolShimCodec.toSolShimV1(result.slot, profile).toString());
        out.putString(ContextualSlotContract.RESULT_SOLSHIM_V2_JSON,
                SolShimCodec.toSolShimV2(result.slot, profile).toString());
        out.putString(ContextualSlotContract.RESULT_VERIFICATION_JSON, result.verification.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_LIVE_CONTROLS_JSON, result.liveControls.toString());
        out.putString(ContextualSlotContract.RESULT_DIFF_SUMMARY, result.diffSummary);
        out.putString(ContextualSlotContract.RESULT_PROFILE_JSON, profile.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_SLOTS_JSON, slotsToJsonArray(profile.activeSlots).toString());
        out.putBoolean(ContextualSlotContract.EXTRA_DRY_RUN, dryRun);
        out.putString("summary", result.summary);
        out.putString("matched_recipe_id", result.matchedRecipeId);
        return out;
    }

    private Bundle handleRefineAiShim(String arg, Bundle req) throws JSONException {
        ShimRegistryStore s = requireStore();
        String pkg = resolvePackageOrActive(req, null, s);
        String prompt = req.getString(ContextualSlotContract.EXTRA_PROMPT, arg);
        if (prompt == null || prompt.trim().isEmpty()) {
            return errorBundle("Missing refinement prompt");
        }
        boolean dryRun = req.getBoolean(ContextualSlotContract.EXTRA_DRY_RUN, false);
        int bindIndex = req.getInt(ContextualSlotContract.EXTRA_BIND_SLOT_INDEX, -1);

        ShortcutSlot baseDraft = null;
        String baseJson = req.getString(ContextualSlotContract.EXTRA_BASE_SLOT_JSON);
        if (baseJson != null && !baseJson.trim().isEmpty()) {
            baseDraft = SolShimCodec.fromSolShimV1(new JSONObject(baseJson));
        } else {
            String slotId = req.getString(ContextualSlotContract.EXTRA_SLOT_ID);
            if (slotId != null && !slotId.isEmpty()) {
                baseDraft = s.findSlot(pkg, slotId);
            }
        }

        Set<String> locked = parseLockedParams(req);
        AiShimSynthesizer.SynthesisResult result = requireSynthesizer().refine(baseDraft, prompt, locked, pkg);
        AppContextualProfile profile = dryRun
                ? s.getProfileForPackage(pkg)
                : s.addCustomAiShim(pkg, result.slot, bindIndex);

        if (!dryRun) {
            notifyUri(ContextualSlotContract.URI_SLOTS);
            notifyUri(ContextualSlotContract.slotsUriForPackage(profile.packageName));
            notifyUri(ContextualSlotContract.URI_CATALOG);
        }

        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_SLOT_JSON, result.slot.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_SOLSHIM_V1_JSON,
                SolShimCodec.toSolShimV1(result.slot, profile).toString());
        out.putString(ContextualSlotContract.RESULT_SOLSHIM_V2_JSON,
                SolShimCodec.toSolShimV2(result.slot, profile).toString());
        out.putString(ContextualSlotContract.RESULT_VERIFICATION_JSON, result.verification.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_LIVE_CONTROLS_JSON, result.liveControls.toString());
        out.putString(ContextualSlotContract.RESULT_DIFF_SUMMARY, result.diffSummary);
        out.putString(ContextualSlotContract.RESULT_PROFILE_JSON, profile.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_SLOTS_JSON, slotsToJsonArray(profile.activeSlots).toString());
        out.putBoolean(ContextualSlotContract.EXTRA_DRY_RUN, dryRun);
        out.putString("summary", result.summary);
        return out;
    }

    private Bundle handleListCatalog() throws JSONException {
        ShimRegistryStore s = requireStore();
        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_CATALOG_JSON, s.getCatalogSummaryJson().toString());
        return out;
    }

    private Bundle handleSetSimulatedApp(String arg, Bundle req) throws JSONException {
        ShimRegistryStore s = requireStore();
        String pkg = req.containsKey(ContextualSlotContract.EXTRA_PACKAGE)
                ? req.getString(ContextualSlotContract.EXTRA_PACKAGE)
                : arg;
        ActiveAppState state = ForegroundAppObserverService.setSimulatedPackage(getContext(), pkg);
        AppContextualProfile profile = s.getProfileForPackage(state.packageName);

        notifyUri(ContextualSlotContract.URI_ACTIVE_APP);
        notifyUri(ContextualSlotContract.URI_SLOTS);

        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_ACTIVE_APP_JSON, state.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_PROFILE_JSON, profile.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_SLOTS_JSON, slotsToJsonArray(profile.activeSlots).toString());
        return out;
    }

    private Bundle handleGetActiveShims(String arg, Bundle req) throws JSONException {
        String pkgFilter = req.getString(ContextualSlotContract.EXTRA_PACKAGE, arg);
        String resolved = (pkgFilter != null && !pkgFilter.trim().isEmpty())
                ? requireStore().resolvePackageName(pkgFilter)
                : null;
        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_ACTIVE_SHIMS_JSON, activeShimsToJson(resolved).toString());
        return out;
    }

    private Bundle handleResetApp(String arg, Bundle req) throws JSONException {
        ShimRegistryStore s = requireStore();
        String pkg = resolvePackageOrActive(req, arg, s);
        AppContextualProfile updated = s.resetApp(pkg);
        notifyUri(ContextualSlotContract.URI_SLOTS);
        notifyUri(ContextualSlotContract.slotsUriForPackage(updated.packageName));
        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_PROFILE_JSON, updated.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_SLOTS_JSON, slotsToJsonArray(updated.activeSlots).toString());
        return out;
    }

    private Bundle handleExportBundle() {
        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_BUNDLE_JSON, requireStore().exportBundleJson());
        return out;
    }

    private Bundle handleImportBundle(String arg, Bundle req) {
        String json = req.getString(ContextualSlotContract.EXTRA_BUNDLE_JSON, arg);
        requireStore().importBundleJson(json);
        notifyUri(ContextualSlotContract.URI_SLOTS);
        notifyUri(ContextualSlotContract.URI_CATALOG);
        return okBundle();
    }

    // ---- Wave 3 Universal App I/O Pillar IPC Handlers ----

    private Bundle handleRunCrossAppPipe(String arg, Bundle req) throws JSONException {
        Context ctx = getContext();
        ShimRegistryStore s = requireStore();
        String pkg = resolvePackageOrActive(req, null, s);
        if (SolShimVerifier.isPackageHardExcluded(pkg) || CrossAppPipeEngine.isSourcePackageBlocked(pkg)) {
            Bundle err = errorBundle("CrossAppPipe blocked: hard-excluded sensitive package " + pkg);
            err.putString(ContextualSlotContract.RESULT_TAINT_DECISION_JSON,
                    new JSONObject().put("allowed", false).put("reason", "hard_excluded_package").put("package", pkg).toString());
            return err;
        }

        MemoryVaultStore vault = MemoryVaultStore.getInstance(ctx);
        CrossAppPipeEngine pipeEngine = new CrossAppPipeEngine(ctx, vault);
        pipeEngine.setPrivacyModeController(requirePrivacyController());

        String pipeId = req.getString(ContextualSlotContract.EXTRA_PIPE_ID, arg);
        String pipeSpecJson = req.getString(ContextualSlotContract.EXTRA_PIPE_SPEC_JSON);
        String payloadJson = req.getString(ContextualSlotContract.EXTRA_PAYLOAD_JSON);
        String stagedArtifactJson = req.getString(ContextualSlotContract.EXTRA_STAGED_ARTIFACT_JSON);
        String artifactId = req.getString(ContextualSlotContract.EXTRA_ARTIFACT_ID);
        String stageId = req.getString(ContextualSlotContract.EXTRA_STAGE_ID);
        boolean dryRun = req.getBoolean(ContextualSlotContract.EXTRA_DRY_RUN, false);
        boolean userConfirmed = req.getBoolean(ContextualSlotContract.EXTRA_USER_CONFIRMED, false);

        JSONObject sourceContext = (payloadJson != null && !payloadJson.trim().isEmpty())
                ? new JSONObject(payloadJson)
                : new JSONObject();
        if (!sourceContext.has("sourcePackage")) {
            sourceContext.put("sourcePackage", pkg);
        }

        CapturedArtifact explicitArtifact = null;
        if (stagedArtifactJson != null && !stagedArtifactJson.trim().isEmpty()) {
            explicitArtifact = CapturedArtifact.fromJsonString(stagedArtifactJson);
            if (!explicitArtifact.verifyIntegrity()) {
                Bundle err = errorBundle("CapturedArtifact failed SHA-256 integrity check");
                err.putString(ContextualSlotContract.RESULT_RECEIPT_JSON,
                        ExecutionReceipt.unavailable("cross_app_pipe", "Tampered CapturedArtifact rejected", explicitArtifact.artifactId).toJsonString());
                err.putString(ContextualSlotContract.RESULT_OP_STATUS, ContextualSlotContract.OP_STATUS_COMPLETED);
                return err;
            }
            sourceContext.put("artifact", explicitArtifact.toJson());
        }

        CrossAppPipeEngine.PipeSpec spec;
        if (pipeSpecJson != null && !pipeSpecJson.trim().isEmpty()) {
            JSONObject rawPipe = new JSONObject(pipeSpecJson);
            if (!rawPipe.has("sinks") && rawPipe.optJSONArray("targetSinks") != null) {
                rawPipe.put("sinks", rawPipe.optJSONArray("targetSinks"));
            }
            spec = CrossAppPipeEngine.PipeSpec.fromJson(rawPipe);
        } else {
            spec = CrossAppPipeEngine.PipeSpec.builtin(
                    pipeId != null && !pipeId.trim().isEmpty()
                            ? pipeId.trim()
                            : CrossAppPipeEngine.PIPE_KINDLE_TO_ANKI);
        }

        if (SolShimVerifier.isPackageHardExcluded(spec.sourcePackage)) {
            Bundle err = errorBundle("CrossAppPipe blocked: hard-excluded spec source package " + spec.sourcePackage);
            err.putString(ContextualSlotContract.RESULT_TAINT_DECISION_JSON,
                    new JSONObject().put("allowed", false).put("reason", "hard_excluded_source").toString());
            err.putString(ContextualSlotContract.RESULT_RECEIPT_JSON,
                    ExecutionReceipt.unavailable(spec.pipeId, "Hard-excluded source package", "").toJsonString());
            err.putString(ContextualSlotContract.RESULT_OP_STATUS, ContextualSlotContract.OP_STATUS_COMPLETED);
            return err;
        }
        for (String sink : spec.sinks) {
            if (!SolShimVerifier.isPipeSinkAllowed(sink)) {
                Bundle err = errorBundle("CrossAppPipe taint violation: disallowed sink " + sink);
                err.putString(ContextualSlotContract.RESULT_TAINT_DECISION_JSON,
                        new JSONObject().put("allowed", false).put("reason", "disallowed_sink").put("sink", sink).toString());
                err.putString(ContextualSlotContract.RESULT_RECEIPT_JSON,
                        ExecutionReceipt.unavailable(spec.pipeId, "Disallowed sink: " + sink, "").toJsonString());
                err.putString(ContextualSlotContract.RESULT_OP_STATUS, ContextualSlotContract.OP_STATUS_COMPLETED);
                return err;
            }
        }

        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_TAINT_DECISION_JSON,
                new JSONObject().put("allowed", true).put("sourcePackage", spec.sourcePackage).toString());
        if (dryRun || (!userConfirmed && spec.requireConsent)) {
            CrossAppPipeEngine.StagedPipePayload staged = explicitArtifact != null
                    ? pipeEngine.stagePipe(spec, explicitArtifact, sourceContext)
                    : pipeEngine.stagePipe(spec, sourceContext);
            // Freeze staged payload in ledger so commit executes the EXACT reviewed payload without recomputing!
            stagedPipeLedger.put(staged.stageId, staged);
            if (staged.artifact != null && !staged.artifact.artifactId.isEmpty()) {
                stagedPipeLedger.put(staged.artifact.artifactId, staged);
                out.putString(ContextualSlotContract.EXTRA_ARTIFACT_ID, staged.artifact.artifactId);
            }
            out.putString(ContextualSlotContract.EXTRA_STAGE_ID, staged.stageId);
            out.putString(ContextualSlotContract.RESULT_PIPE_RESULT_JSON, staged.toJson().toString());
            ExecutionReceipt stageReceipt = staged.blocked
                    ? ExecutionReceipt.unavailable(spec.pipeId, staged.blockReason, staged.artifact != null ? staged.artifact.artifactId : "")
                    : (spec.requireConsent && !userConfirmed
                            ? ExecutionReceipt.needsUserAction(spec.pipeId, "Staged for review — confirm with stage_id or artifact_id", staged.artifact != null ? staged.artifact.artifactId : "")
                            : ExecutionReceipt.previewed(spec.pipeId, "Previewed " + spec.title, staged.artifact != null ? staged.artifact.artifactId : ""));
            out.putString(ContextualSlotContract.RESULT_RECEIPT_JSON, stageReceipt.toJsonString());
            out.putString(ContextualSlotContract.RESULT_OP_STATUS, ContextualSlotContract.OP_STATUS_COMPLETED);
            out.putBoolean(ContextualSlotContract.EXTRA_DRY_RUN, dryRun);
            out.putBoolean("staged", true);
            out.putBoolean("requires_user_confirmed", spec.requireConsent && !userConfirmed);
        } else {
            // Astra V3 Fix: NO commit-time recomputation! Resolve frozen staged payload by stage_id or artifact_id.
            CrossAppPipeEngine.StagedPipePayload frozenStaged = null;
            if (stageId != null && !stageId.trim().isEmpty()) {
                frozenStaged = stagedPipeLedger.remove(stageId.trim());
            }
            if (frozenStaged == null && artifactId != null && !artifactId.trim().isEmpty()) {
                frozenStaged = stagedPipeLedger.remove(artifactId.trim());
            }
            if (frozenStaged == null && explicitArtifact != null) {
                frozenStaged = stagedPipeLedger.remove(explicitArtifact.artifactId);
                if (frozenStaged == null) {
                    frozenStaged = pipeEngine.stagePipe(spec, explicitArtifact, sourceContext);
                }
            }
            if (frozenStaged == null) {
                // Single-shot explicit artifact/payload staging only when caller supplied live payload inline
                frozenStaged = pipeEngine.stagePipe(spec, sourceContext);
            }
            CrossAppPipeEngine.PipeExecutionResult res = pipeEngine.executeStaged(frozenStaged, true);
            out.putBoolean(ContextualSlotContract.RESULT_OK, res.success && !res.blocked);
            if (res.blocked || !res.success) {
                out.putString(ContextualSlotContract.RESULT_ERROR, res.message);
            }
            out.putString(ContextualSlotContract.RESULT_PIPE_RESULT_JSON, res.toJson().toString());
            if (res.executionReceipt != null) {
                out.putString(ContextualSlotContract.RESULT_RECEIPT_JSON, res.executionReceipt.toJsonString());
            }
            String opStatus = "queued_async".equals(res.status)
                    ? ContextualSlotContract.OP_STATUS_QUEUED_ASYNC
                    : ContextualSlotContract.OP_STATUS_COMPLETED;
            out.putString(ContextualSlotContract.RESULT_OP_STATUS, opStatus);
            if (frozenStaged.saveToMemory) {
                notifyUri(ContextualSlotContract.URI_MEMORY_VAULT);
            }
        }
        return out;
    }

    private Bundle handleEvalViewTransform(String arg, Bundle req) throws JSONException {
        Context ctx = getContext();
        ShimRegistryStore s = requireStore();
        String pkg = resolvePackageOrActive(req, null, s);
        if (SolShimVerifier.isPackageHardExcluded(pkg) || SemanticScreenReader.isPackageBlocked(pkg)) {
            Bundle err = errorBundle("ViewTransform blocked: hard-excluded sensitive package " + pkg);
            err.putString(ContextualSlotContract.RESULT_TAINT_DECISION_JSON,
                    new JSONObject().put("allowed", false).put("reason", "hard_excluded_package").put("package", pkg).toString());
            return err;
        }

        String rawLensKind = req.getString(ContextualSlotContract.EXTRA_LENS_KIND, arg);
        boolean isRedlineDiff = ViewTransformEngine.LENS_REDLINE_DIFF.equals(rawLensKind)
                || ViewTransformEngine.LENS_REDLINE_DIFF_ALIAS.equals(rawLensKind);
        String lensKind = isRedlineDiff
                ? ViewTransformEngine.LENS_REDLINE_DIFF
                : ((rawLensKind != null && !rawLensKind.trim().isEmpty()
                        && ViewTransformEngine.isValidLensKind(rawLensKind))
                        ? rawLensKind.trim()
                        : ViewTransformEngine.LENS_DECISION_CARD);

        String stagedArtifactJson = req.getString(ContextualSlotContract.EXTRA_STAGED_ARTIFACT_JSON);
        String snapJson = req.getString(ContextualSlotContract.EXTRA_SCREEN_SNAPSHOT_JSON);
        JSONObject config = new JSONObject();
        config.put("lensKind", lensKind);
        String boundsJson = req.getString(ContextualSlotContract.EXTRA_BOUNDS_JSON);
        if (boundsJson != null && !boundsJson.trim().isEmpty()) {
            config.put("boundsDp", new JSONObject(boundsJson));
        }

        MemoryVaultStore vault = MemoryVaultStore.getInstance(ctx);
        ViewTransformEngine.LensProjection projection;
        int redactedCount = 0;

        if (stagedArtifactJson != null && !stagedArtifactJson.trim().isEmpty()) {
            CapturedArtifact artifact = CapturedArtifact.fromJsonString(stagedArtifactJson);
            JSONObject memCtx = new JSONObject();
            projection = ViewTransformEngine.evaluateLens(lensKind, artifact, config, memCtx);
        } else {
            // Astra V3 Fix: NEVER fabricate "Rachel" or "Active Session" when no live snapshot was supplied!
            SemanticScreenReader.ScreenSnapshot snapshot = (snapJson != null && !snapJson.trim().isEmpty())
                    ? SemanticScreenReader.ScreenSnapshot.fromJson(new JSONObject(snapJson))
                    : SemanticScreenReader.captureFromSynthetic(
                            pkg, false,
                            Collections.emptyList(),
                            Collections.emptyList(),
                            Collections.emptyList(),
                            Collections.emptyList());

            if (snapshot.blocked) {
                Bundle err = errorBundle("ViewTransform blocked by SemanticScreenReader: " + snapshot.blockReason);
                err.putString(ContextualSlotContract.RESULT_TAINT_DECISION_JSON,
                        new JSONObject().put("allowed", false).put("reason", snapshot.blockReason).toString());
                err.putString(ContextualSlotContract.RESULT_RECEIPT_JSON,
                        ExecutionReceipt.unavailable(lensKind, snapshot.blockReason, "").toJsonString());
                err.putString(ContextualSlotContract.RESULT_OP_STATUS, ContextualSlotContract.OP_STATUS_COMPLETED);
                return err;
            }
            redactedCount = snapshot.redactedCount;
            JSONObject memCtx = new JSONObject();
            if (!snapshot.primaryContact().isEmpty()) {
                List<MemoryVaultStore.MemoryEntry> entries = vault.query(snapshot.primaryContact(), pkg);
                JSONArray entriesArr = new JSONArray();
                for (MemoryVaultStore.MemoryEntry e : entries) entriesArr.put(e.toJson());
                memCtx.put("entries", entriesArr);
                if (!entries.isEmpty()) {
                    memCtx.put("contact", entries.get(0).title);
                    memCtx.put("summary", entries.get(0).summary);
                }
            }
            projection = ViewTransformEngine.evaluateLens(lensKind, snapshot, config, memCtx);
        }

        JSONObject projJson = projection.toJson();
        if (isRedlineDiff) {
            projJson.put("originalLensKind", "redline_diff");
            projJson.put("chromaRemap", "redline_monochrome");
        }

        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_VIEW_TRANSFORM_JSON, projJson.toString());
        out.putString(ContextualSlotContract.RESULT_RECEIPT_JSON, projection.receipt.toJsonString());
        out.putString(ContextualSlotContract.RESULT_OP_STATUS, ContextualSlotContract.OP_STATUS_COMPLETED);
        out.putString(ContextualSlotContract.RESULT_TAINT_DECISION_JSON,
                new JSONObject().put("allowed", !projection.blocked).put("redactedCount", redactedCount).toString());
        return out;
    }

    private Bundle handleRunMicroApplet(String arg, Bundle req) throws JSONException {
        String appletId = req.getString(ContextualSlotContract.EXTRA_APPLET_ID, arg);
        String specJson = req.getString(ContextualSlotContract.EXTRA_APPLET_SPEC_JSON);
        String actionId = req.getString(ContextualSlotContract.EXTRA_APPLET_ACTION);
        String payloadJson = req.getString(ContextualSlotContract.EXTRA_PAYLOAD_JSON);

        MicroAppletRuntime.MicroAppletSpec spec;
        if (specJson != null && !specJson.trim().isEmpty()) {
            JSONObject raw = new JSONObject(specJson);
            MicroAppletRuntime.ValidationResult pre = MicroAppletRuntime.validateJson(raw);
            if (!pre.valid) {
                return errorBundle("MicroApplet sandbox rejected spec: " + String.join("; ", pre.errors));
            }
            spec = MicroAppletRuntime.parseSpec(raw);
        } else {
            String targetId = (appletId != null && !appletId.trim().isEmpty())
                    ? appletId.trim()
                    : MicroAppletRuntime.PRESET_SPOTIFY_AB_LOOPER;
            if ("anki_hesitation_sparkline".equals(targetId)) {
                targetId = MicroAppletRuntime.PRESET_ANKI_HESITATION_COACH;
            }
            spec = MicroAppletRuntime.createPreset(targetId);
            if (spec == null) {
                String pkg = req.getString(ContextualSlotContract.EXTRA_PACKAGE, "");
                spec = MicroAppletRuntime.synthesizeFromPrompt(targetId.replace('_', ' '), pkg);
            }
        }

        MicroAppletRuntime.ValidationResult validation = MicroAppletRuntime.validate(spec);
        if (!validation.valid) {
            return errorBundle("MicroApplet sandbox rejected spec: " + String.join("; ", validation.errors));
        }

        MicroAppletRuntime.AppletInstance instance = new MicroAppletRuntime.AppletInstance(spec);
        MicroAppletRuntime.ReducerResult reducerResult = null;
        if (actionId != null && !actionId.trim().isEmpty()) {
            JSONObject payload = (payloadJson != null && !payloadJson.trim().isEmpty())
                    ? new JSONObject(payloadJson)
                    : new JSONObject();
            reducerResult = instance.dispatch(actionId.trim(), payload);
        }

        JSONObject resultObj = instance.toSnapshotJson();
        if (reducerResult != null) {
            resultObj.put("lastReducerResult", reducerResult.toJson());
        }

        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_APPLET_STATE_JSON, resultObj.toString());
        return out;
    }

    private Bundle handleQueryMemoryVault(String arg, Bundle req) throws JSONException {
        Context ctx = getContext();
        MemoryVaultStore vault = MemoryVaultStore.getInstance(ctx);
        String op = req.getString(ContextualSlotContract.EXTRA_MEMORY_OP, "query");
        String query = req.getString(ContextualSlotContract.EXTRA_MEMORY_QUERY, arg);
        String pkg = req.getString(ContextualSlotContract.EXTRA_PACKAGE, "");

        JSONObject payload = new JSONObject();
        if ("add".equals(op) || "upsert".equals(op)) {
            String entryJson = req.getString(ContextualSlotContract.EXTRA_MEMORY_ENTRY_JSON);
            if (entryJson == null || entryJson.trim().isEmpty()) {
                return errorBundle("Missing memory_entry_json for " + op + " op");
            }
            MemoryVaultStore.MemoryEntry saved = vault.upsertEntry(
                    MemoryVaultStore.MemoryEntry.fromJson(new JSONObject(entryJson)));
            payload.put("op", op);
            payload.put("entry", saved.toJson());
            notifyUri(ContextualSlotContract.URI_MEMORY_VAULT);
        } else if ("append_note".equals(op)) {
            String entryId = req.getString("entry_id",
                    req.getString(ContextualSlotContract.EXTRA_SLOT_ID, "mem_person_rachel"));
            String noteText = req.getString("note",
                    req.getString(ContextualSlotContract.EXTRA_PROMPT, arg));
            if (noteText == null || noteText.trim().isEmpty()) {
                return errorBundle("Missing note text for append_note op");
            }
            MemoryVaultStore.MemoryEntry updated = vault.appendNoteToEntry(
                    entryId, noteText.trim(), pkg != null && !pkg.isEmpty() ? pkg : "ipc");
            payload.put("op", "append_note");
            payload.put("entry", updated != null ? updated.toJson() : JSONObject.NULL);
            notifyUri(ContextualSlotContract.URI_MEMORY_VAULT);
        } else if ("undo_last".equals(op) || "undo_last_pipe".equals(op)) {
            MemoryVaultStore.PipeExecutionRecord undone = vault.undoLastPipe();
            payload.put("op", op);
            payload.put("undone", undone != null ? undone.toJson() : JSONObject.NULL);
            notifyUri(ContextualSlotContract.URI_MEMORY_VAULT);
        } else if ("list_history".equals(op) || "history".equals(op)) {
            JSONArray hist = new JSONArray();
            for (MemoryVaultStore.PipeExecutionRecord r : vault.getPipeHistory()) {
                hist.put(r.toJson());
            }
            payload.put("op", op);
            payload.put("pipeHistory", hist);
        } else if ("purge".equals(op)) {
            vault.purgeAll();
            payload.put("op", "purge");
            payload.put("purged", true);
            notifyUri(ContextualSlotContract.URI_MEMORY_VAULT);
        } else {
            List<MemoryVaultStore.MemoryEntry> matches = (query != null && !query.trim().isEmpty())
                    || (pkg != null && !pkg.trim().isEmpty())
                    ? vault.query(query, pkg)
                    : vault.getAllEntries();
            JSONArray entries = new JSONArray();
            for (MemoryVaultStore.MemoryEntry e : matches) entries.put(e.toJson());
            JSONArray hist = new JSONArray();
            for (MemoryVaultStore.PipeExecutionRecord r : vault.getPipeHistory()) hist.put(r.toJson());
            payload.put("op", "query");
            payload.put("count", matches.size());
            payload.put("entries", entries);
            payload.put("pipeHistoryCount", hist.length());
            payload.put("pipeHistory", hist);
        }

        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_MEMORY_JSON, payload.toString());
        out.putString(ContextualSlotContract.RESULT_OP_STATUS, ContextualSlotContract.OP_STATUS_COMPLETED);
        return out;
    }

    // ---- V3 Astra Council Narrow Capability Broker IPC Handlers ----

    private Bundle handleGetPrivacyMode() {
        PrivacyModeController ctrl = requirePrivacyController();
        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_PRIVACY_MODE_JSON, ctrl.toStatusJson().toString());
        out.putString(ContextualSlotContract.RESULT_OP_STATUS, ContextualSlotContract.OP_STATUS_COMPLETED);
        return out;
    }

    private Bundle handleSetPrivacyMode(String arg, Bundle req) {
        PrivacyModeController ctrl = requirePrivacyController();
        String requested = req.getString(ContextualSlotContract.EXTRA_PRIVACY_MODE, arg);
        if (requested == null || requested.trim().isEmpty()) {
            return errorBundle("Missing privacy_mode ('local_strict' or 'cloud_consent')");
        }
        String appliedMode = ctrl.setMode(requested);
        notifyUri(ContextualSlotContract.URI_PRIVACY_MODE);
        ExecutionReceipt receipt = ExecutionReceipt.applied(
                "privacy_mode",
                "Privacy stance switched to " + ctrl.getDisplayLabel(),
                appliedMode,
                ExecutionReceipt.UndoScope.FULL_LOCAL,
                "");
        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_PRIVACY_MODE_JSON, ctrl.toStatusJson().toString());
        out.putString(ContextualSlotContract.RESULT_RECEIPT_JSON, receipt.toJsonString());
        out.putString(ContextualSlotContract.RESULT_OP_STATUS, ContextualSlotContract.OP_STATUS_COMPLETED);
        return out;
    }

    private Bundle handleResolveDocAnchor(String arg, Bundle req) {
        String uri = req.getString(ContextualSlotContract.EXTRA_DOC_ANCHOR_URI, arg);
        DocAnchorResolver.ValidationResult vr = DocAnchorResolver.validate(uri);
        if (!vr.valid || vr.anchor == null) {
            Bundle err = errorBundle("Invalid solos://doc-anchor/v1 URI: " + vr.reason);
            err.putString(ContextualSlotContract.RESULT_DOC_ANCHOR_JSON, vr.toJson().toString());
            err.putString(ContextualSlotContract.RESULT_RECEIPT_JSON,
                    ExecutionReceipt.unavailable("doc_anchor", vr.reason, "").toJsonString());
            err.putString(ContextualSlotContract.RESULT_OP_STATUS, ContextualSlotContract.OP_STATUS_COMPLETED);
            return err;
        }
        ExecutionReceipt receipt = ExecutionReceipt.previewed(
                "doc_anchor",
                "Resolved " + vr.anchor.describe() + " -> " + DocAnchorResolver.resolveTargetPackage(vr.anchor),
                "");
        Bundle out = okBundle();
        out.putString(ContextualSlotContract.RESULT_DOC_ANCHOR_JSON, vr.anchor.toJson().toString());
        out.putString(ContextualSlotContract.RESULT_RECEIPT_JSON, receipt.toJsonString());
        out.putString(ContextualSlotContract.RESULT_OP_STATUS, ContextualSlotContract.OP_STATUS_COMPLETED);
        return out;
    }

    // ---- Standard ContentProvider query() for Cursor-based SystemUI consumers ----

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        enforceAuthorizedCaller();
        ShimRegistryStore s = requireStore();
        int match = URI_MATCHER.match(uri);
        try {
            if (match == CODE_ACTIVE_APP) {
                ActiveAppState state = ForegroundAppPoller.resolveCurrentActiveApp(getContext(), s);
                MatrixCursor c = new MatrixCursor(new String[]{
                        "packageName", "appId", "appName", "accentTag", "source", "simulated", "timestampMs"});
                c.addRow(new Object[]{
                        state.packageName, state.appId, state.appName, state.accentTag,
                        state.source, state.simulated ? 1 : 0, state.timestampMs});
                setNotificationUri(c, ContextualSlotContract.URI_ACTIVE_APP);
                return c;
            }
            if (match == CODE_SLOTS || match == CODE_SLOTS_FOR_PKG) {
                String pkg = (match == CODE_SLOTS_FOR_PKG)
                        ? uri.getLastPathSegment()
                        : ForegroundAppPoller.resolveCurrentActiveApp(getContext(), s).packageName;
                AppContextualProfile profile = s.getProfileForPackage(pkg);
                MatrixCursor c = new MatrixCursor(new String[]{
                        "slotIndex", "id", "label", "subtitle", "icon", "shimType", "toggleable", "active", "json"});
                ShimEventBus bus = ShimEventBus.getInstance();
                for (int i = 0; i < profile.activeSlots.size(); i++) {
                    ShortcutSlot slot = profile.activeSlots.get(i);
                    boolean active = bus.isShimActive(profile.packageName, slot.id);
                    c.addRow(new Object[]{
                            i, slot.id, slot.label, slot.subtitle, slot.icon,
                            slot.shim.type, slot.toggleable ? 1 : 0, active ? 1 : 0, slot.toJson().toString()});
                }
                setNotificationUri(c, ContextualSlotContract.slotsUriForPackage(profile.packageName));
                return c;
            }
            if (match == CODE_ACTIVE_SHIMS) {
                MatrixCursor c = new MatrixCursor(new String[]{"packageName", "slotId"});
                Map<String, Set<String>> snap = ShimEventBus.getInstance().getActiveShimsSnapshot(null);
                for (Map.Entry<String, Set<String>> e : snap.entrySet()) {
                    for (String id : e.getValue()) {
                        c.addRow(new Object[]{e.getKey(), id});
                    }
                }
                setNotificationUri(c, ContextualSlotContract.URI_ACTIVE_SHIMS);
                return c;
            }
            if (match == CODE_CATALOG) {
                MatrixCursor c = new MatrixCursor(new String[]{"catalogJson"});
                c.addRow(new Object[]{s.getCatalogSummaryJson().toString()});
                setNotificationUri(c, ContextualSlotContract.URI_CATALOG);
                return c;
            }
            if (match == CODE_MEMORY_VAULT) {
                MemoryVaultStore vault = MemoryVaultStore.getInstance(getContext());
                MatrixCursor c = new MatrixCursor(new String[]{
                        "id", "type", "title", "summary", "sourceApp", "contactKey", "updatedAtMs", "json"});
                for (MemoryVaultStore.MemoryEntry e : vault.getAllEntries()) {
                    c.addRow(new Object[]{
                            e.id, e.type, e.title, e.summary, e.sourceApp, e.contactKey,
                            e.updatedAtMs, e.toJson().toString()});
                }
                setNotificationUri(c, ContextualSlotContract.URI_MEMORY_VAULT);
                return c;
            }
        } catch (JSONException ignored) {
        }
        return new MatrixCursor(new String[]{"empty"});
    }

    @Override
    public String getType(Uri uri) {
        enforceAuthorizedCaller();
        int match = URI_MATCHER.match(uri);
        if (match == CODE_ACTIVE_APP) return "vnd.android.cursor.item/vnd.daylight.solos.active_app";
        if (match == CODE_SLOTS || match == CODE_SLOTS_FOR_PKG) {
            return "vnd.android.cursor.dir/vnd.daylight.solos.slots";
        }
        if (match == CODE_ACTIVE_SHIMS) return "vnd.android.cursor.dir/vnd.daylight.solos.active_shims";
        if (match == CODE_CATALOG) return "vnd.android.cursor.item/vnd.daylight.solos.catalog";
        if (match == CODE_MEMORY_VAULT) return "vnd.android.cursor.dir/vnd.daylight.solos.memory_vault";
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        enforceAuthorizedCaller();
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        enforceAuthorizedCaller();
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        enforceAuthorizedCaller();
        return 0;
    }

    // ---- Helpers ----

    private static Set<String> parseLockedParams(Bundle req) {
        Set<String> out = new HashSet<>();
        List<String> list = req.getStringArrayList(ContextualSlotContract.EXTRA_LOCKED_PARAMS);
        if (list != null) {
            out.addAll(list);
            return out;
        }
        String csv = req.getString(ContextualSlotContract.EXTRA_LOCKED_PARAMS);
        if (csv != null && !csv.trim().isEmpty()) {
            for (String part : csv.split(",")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) out.add(trimmed);
            }
        }
        return out;
    }

    private String resolvePackageOrActive(Bundle req, String argFallback, ShimRegistryStore s) {
        String pkg = req.getString(ContextualSlotContract.EXTRA_PACKAGE, argFallback);
        if (pkg != null && !pkg.trim().isEmpty()) {
            return pkg.trim();
        }
        return ForegroundAppPoller.resolveCurrentActiveApp(getContext(), s).packageName;
    }

    private Object extractBundleParamValue(Bundle req) {
        if (!req.containsKey(ContextualSlotContract.EXTRA_PARAM_VALUE)) {
            return null;
        }
        Object raw = req.get(ContextualSlotContract.EXTRA_PARAM_VALUE);
        if (raw instanceof Number || raw instanceof Boolean) {
            return raw;
        }
        if (raw instanceof String) {
            String str = ((String) raw).trim();
            String typeHint = req.getString(ContextualSlotContract.EXTRA_PARAM_TYPE, "");
            if ("int".equals(typeHint)) {
                try { return Integer.parseInt(str); } catch (NumberFormatException ignored) {}
            } else if ("double".equals(typeHint) || "float".equals(typeHint)) {
                try { return Double.parseDouble(str); } catch (NumberFormatException ignored) {}
            } else if ("boolean".equals(typeHint)) {
                return Boolean.parseBoolean(str);
            }
            if ("true".equalsIgnoreCase(str)) return Boolean.TRUE;
            if ("false".equalsIgnoreCase(str)) return Boolean.FALSE;
            try {
                if (str.matches("-?\\d+")) return Integer.parseInt(str);
                if (str.matches("-?\\d+\\.\\d+")) return Double.parseDouble(str);
            } catch (NumberFormatException ignored) {
            }
            return str;
        }
        return raw;
    }

    private JSONObject activeShimsToJson(String packageFilter) throws JSONException {
        JSONObject root = new JSONObject();
        Map<String, Set<String>> snap = ShimEventBus.getInstance().getActiveShimsSnapshot(packageFilter);
        for (Map.Entry<String, Set<String>> entry : snap.entrySet()) {
            JSONArray ids = new JSONArray();
            for (String id : entry.getValue()) ids.put(id);
            root.put(entry.getKey(), ids);
        }
        return root;
    }

    private static JSONArray slotsToJsonArray(List<ShortcutSlot> slots) throws JSONException {
        JSONArray arr = new JSONArray();
        for (ShortcutSlot s : slots) arr.put(s.toJson());
        return arr;
    }

    private static JSONArray pinnedAppsToJsonArray(List<PinnedApp> apps) throws JSONException {
        JSONArray arr = new JSONArray();
        for (PinnedApp p : apps) arr.put(p.toJson());
        return arr;
    }

    private static JSONArray systemSettingsToJsonArray(List<SystemSettingSlot> settings) throws JSONException {
        JSONArray arr = new JSONArray();
        for (SystemSettingSlot s : settings) arr.put(s.toJson());
        return arr;
    }

    private void notifyUri(Uri uri) {
        Context ctx = getContext();
        if (ctx != null && uri != null) {
            try {
                ctx.getContentResolver().notifyChange(uri, null);
            } catch (Throwable ignored) {
            }
        }
    }

    private void setNotificationUri(MatrixCursor cursor, Uri uri) {
        Context ctx = getContext();
        if (ctx != null && uri != null) {
            cursor.setNotificationUri(ctx.getContentResolver(), uri);
        }
    }

    private static Bundle okBundle() {
        Bundle b = new Bundle();
        b.putBoolean(ContextualSlotContract.RESULT_OK, true);
        return b;
    }

    private static Bundle errorBundle(String message) {
        Bundle b = new Bundle();
        b.putBoolean(ContextualSlotContract.RESULT_OK, false);
        b.putString(ContextualSlotContract.RESULT_ERROR, message != null ? message : "Unknown error");
        return b;
    }
}

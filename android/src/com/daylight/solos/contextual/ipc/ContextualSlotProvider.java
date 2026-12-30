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
import com.daylight.solos.contextual.core.ForegroundAppObserverService;
import com.daylight.solos.contextual.core.ForegroundAppPoller;
import com.daylight.solos.contextual.core.ShimEventBus;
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

    private static final UriMatcher URI_MATCHER = new UriMatcher(UriMatcher.NO_MATCH);
    static {
        URI_MATCHER.addURI(ContextualSlotContract.AUTHORITY, "active_app", CODE_ACTIVE_APP);
        URI_MATCHER.addURI(ContextualSlotContract.AUTHORITY, "slots", CODE_SLOTS);
        URI_MATCHER.addURI(ContextualSlotContract.AUTHORITY, "slots/*", CODE_SLOTS_FOR_PKG);
        URI_MATCHER.addURI(ContextualSlotContract.AUTHORITY, "active_shims", CODE_ACTIVE_SHIMS);
        URI_MATCHER.addURI(ContextualSlotContract.AUTHORITY, "catalog", CODE_CATALOG);
    }

    private ShimRegistryStore store;
    private AiShimSynthesizer synthesizer;

    @Override
    public boolean onCreate() {
        Context ctx = getContext();
        if (ctx != null) {
            ShimEventBus bus = ShimEventBus.getInstance();
            bus.attachContext(ctx);
            this.store = ShimRegistryStore.getInstance(ctx);
            this.synthesizer = new AiShimSynthesizer(this.store);
            // Headless AOSP bootstrap: attach ShimRuntimeHost & replay any orphaned display lease
            bus.ensureRuntimeAttached(ctx);
        }
        return true;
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

        boolean resultingActive = delegate.onToggleShim(profile.packageName, slot, requestedActive);
        bus.publishShimStateChanged(profile.packageName, slot.id, resultingActive);
        notifyUri(ContextualSlotContract.URI_ACTIVE_SHIMS);

        Bundle out = okBundle();
        out.putBoolean(ContextualSlotContract.RESULT_IS_ACTIVE, resultingActive);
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

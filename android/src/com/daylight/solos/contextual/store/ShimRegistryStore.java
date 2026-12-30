package com.daylight.solos.contextual.store;

import android.content.Context;

import com.daylight.solos.contextual.ai.SolShimVerifier;
import com.daylight.solos.contextual.core.ShimEventBus;
import com.daylight.solos.contextual.model.AppContextualProfile;
import com.daylight.solos.contextual.model.PinnedApp;
import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.model.ShortcutSlot;
import com.daylight.solos.contextual.model.SolShimCodec;
import com.daylight.solos.contextual.model.SystemSettingSlot;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Singleton store backed by bundled assets/contextual-shortcuts.json plus atomic
 * per-user overrides persisted in filesDir/user_shims_v1.json.
 *
 * Also supports pure-Java instantiation via {@link #createForTest(String, File)} for JVM smoke tests.
 */
public final class ShimRegistryStore {

    public static final String ASSET_CATALOG_PATH = "contextual-shortcuts.json";
    public static final String USER_OVERRIDES_FILENAME = "user_shims_v1.json";
    public static final String SCHEMA_VERSION = "1.0.0";

    private static volatile ShimRegistryStore instance;

    private final Object lock = new Object();
    private final Object ioLock = new Object();
    private final File overridesFile;
    private volatile boolean asyncPersistEnabled;
    private static final long PERSIST_DEBOUNCE_MS = 250L;
    private ScheduledExecutorService persistExecutor;
    private ScheduledFuture<?> pendingPersistTask;

    private String schemaVersion = SCHEMA_VERSION;
    private String hardwareJson = "{}";
    private String aiRecipesJson = "[]";
    private final List<PinnedApp> pinnedApps = new ArrayList<>();
    private final List<SystemSettingSlot> systemSettings = new ArrayList<>();

    // Baseline profiles keyed by appId (e.g. "zoom") and packageName (e.g. "us.zoom.videomeetings")
    private final Map<String, AppContextualProfile> baselineByAppId = new LinkedHashMap<>();
    private final Map<String, String> packageToAppId = new LinkedHashMap<>();

    // Mutable user override tables persisted atomically to user_shims_v1.json
    // Keyed by canonical app key (appId for known apps, packageName for unknown 3rd-party apps)
    private final Map<String, List<String>> slotOverrides = new LinkedHashMap<>();
    private final Map<String, List<ShortcutSlot>> customShims = new LinkedHashMap<>();
    // Keyed by "appKey::slotId" -> JSONObject of overridden shim config params
    private final Map<String, JSONObject> shimConfigOverrides = new LinkedHashMap<>();
    // Keyed by persistKey -> notes text
    private final Map<String, String> drawerNotes = new LinkedHashMap<>();

    private ShimRegistryStore(String catalogJson, File overridesFile, boolean asyncPersistEnabled) {
        this.overridesFile = overridesFile;
        this.asyncPersistEnabled = asyncPersistEnabled;
        loadCatalogJson(catalogJson);
        loadOverridesFromDisk();
    }

    public static ShimRegistryStore getInstance(Context context) {
        ShimRegistryStore local = instance;
        if (local == null) {
            synchronized (ShimRegistryStore.class) {
                local = instance;
                if (local == null) {
                    Context appCtx = context.getApplicationContext();
                    ShimEventBus.getInstance().attachContext(appCtx);
                    String catalog = readAssetText(appCtx, ASSET_CATALOG_PATH);
                    File file = new File(appCtx.getFilesDir(), USER_OVERRIDES_FILENAME);
                    local = new ShimRegistryStore(catalog, file, true);
                    instance = local;
                }
            }
        }
        return local;
    }

    /** Creates an isolated store instance without requiring Android Context (for JVM tests). */
    public static ShimRegistryStore createForTest(String catalogJson, File overridesFile) {
        return new ShimRegistryStore(catalogJson, overridesFile, false);
    }

    /** Enables or disables 250ms debounced background persistence (enabled on Android, disabled in unit tests). */
    public void setAsyncPersistEnabled(boolean enabled) {
        this.asyncPersistEnabled = enabled;
    }

    /** Synchronously flushes any pending debounced override write to disk. */
    public void flushSync() {
        byte[] snapshot;
        synchronized (lock) {
            if (pendingPersistTask != null) {
                pendingPersistTask.cancel(false);
                pendingPersistTask = null;
            }
            snapshot = serializeOverridesBytesLocked();
        }
        if (snapshot != null) {
            writeBytesAtomically(snapshot);
        }
    }

    public List<PinnedApp> getPinnedApps() {
        synchronized (lock) {
            return Collections.unmodifiableList(new ArrayList<>(pinnedApps));
        }
    }

    public List<SystemSettingSlot> getSystemSettings() {
        synchronized (lock) {
            return Collections.unmodifiableList(new ArrayList<>(systemSettings));
        }
    }

    public List<AppContextualProfile> getAllAppProfiles() {
        synchronized (lock) {
            List<AppContextualProfile> result = new ArrayList<>(baselineByAppId.size());
            for (AppContextualProfile baseline : baselineByAppId.values()) {
                result.add(applyOverridesLocked(baseline));
            }
            return Collections.unmodifiableList(result);
        }
    }

    /**
     * Resolves an Android package name OR short appId (e.g. "zoom" or "us.zoom.videomeetings")
     * to its effective {@link AppContextualProfile}, synthesizing a smart fallback profile
     * for any unknown 3rd-party package.
     */
    public AppContextualProfile getProfileForPackage(String pkg) {
        synchronized (lock) {
            String appKey = canonicalKeyLocked(pkg);
            AppContextualProfile baseline = baselineByAppId.get(appKey);
            if (baseline == null) {
                baseline = buildFallbackProfile(pkg != null && !pkg.trim().isEmpty() ? pkg.trim() : "unknown.app");
            }
            return applyOverridesLocked(baseline);
        }
    }

    public ShortcutSlot findSlot(String pkg, String slotId) {
        if (slotId == null || slotId.isEmpty()) return null;
        return getProfileForPackage(pkg).findSlotById(slotId);
    }

    public String resolvePackageName(String pkgOrAppId) {
        if (pkgOrAppId == null || pkgOrAppId.trim().isEmpty()) {
            return "us.zoom.videomeetings";
        }
        String trimmed = pkgOrAppId.trim();
        synchronized (lock) {
            AppContextualProfile byId = baselineByAppId.get(trimmed.toLowerCase(Locale.US));
            if (byId != null) return byId.packageName;
            if (packageToAppId.containsKey(trimmed)) return trimmed;
            return trimmed;
        }
    }

    public String resolveAppId(String pkgOrAppId) {
        synchronized (lock) {
            return canonicalKeyLocked(pkgOrAppId);
        }
    }

    /**
     * Swaps slot at {@code slotIndex} (0..5) on Page 1 for {@code pkg} with {@code newSlot}.
     * Persists atomically and broadcasts {@link ShimEventBus#ACTION_SLOTS_UPDATED}.
     */
    public AppContextualProfile swapSlot(String pkg, int slotIndex, ShortcutSlot newSlot) {
        if (newSlot == null) {
            throw new IllegalArgumentException("newSlot must not be null");
        }
        if (slotIndex < 0 || slotIndex >= AppContextualProfile.SLOT_COUNT) {
            throw new IllegalArgumentException("slotIndex out of range (0..5): " + slotIndex);
        }
        AppContextualProfile updated;
        String resolvedPkg;
        synchronized (lock) {
            String appKey = canonicalKeyLocked(pkg);
            AppContextualProfile current = getProfileForPackage(pkg);
            resolvedPkg = current.packageName;

            // If newSlot is not in baseline defaults/alternates, ensure it is stored in customShims so it resolves
            if (!existsInBaselineLocked(appKey, newSlot.id)) {
                upsertCustomShimLocked(appKey, newSlot);
            }

            List<String> ids = new ArrayList<>(AppContextualProfile.SLOT_COUNT);
            for (ShortcutSlot s : current.activeSlots) {
                ids.add(s.id);
            }
            while (ids.size() < AppContextualProfile.SLOT_COUNT) {
                ids.add(newSlot.id);
            }
            // Avoid duplicate slot ids if swapping an already-present slot to another position
            int existingIdx = ids.indexOf(newSlot.id);
            if (existingIdx >= 0 && existingIdx != slotIndex) {
                String displaced = ids.get(slotIndex);
                ids.set(existingIdx, displaced);
            }
            ids.set(slotIndex, newSlot.id);
            slotOverrides.put(appKey, ids);

            persistOverridesLocked();
            updated = getProfileForPackage(pkg);
        }
        ShimEventBus.getInstance().publishSlotsUpdated(resolvedPkg);
        return updated;
    }

    /**
     * Adds or updates a custom AI shim on Page 2 for {@code pkg}.
     * If {@code optionalSlotIndex} is in 0..5, also binds the AI shim directly into that Page 1 slot.
     */
    public AppContextualProfile addCustomAiShim(String pkg, ShortcutSlot aiSlot, int optionalSlotIndex) {
        if (aiSlot == null) {
            throw new IllegalArgumentException("aiSlot must not be null");
        }
        ShortcutSlot normalized = ShortcutSlot.SOURCE_AI.equals(aiSlot.source)
                ? aiSlot
                : aiSlot.withSource(ShortcutSlot.SOURCE_AI);

        AppContextualProfile updated;
        String resolvedPkg;
        synchronized (lock) {
            String appKey = canonicalKeyLocked(pkg);
            AppContextualProfile current = getProfileForPackage(pkg);
            resolvedPkg = current.packageName;

            upsertCustomShimLocked(appKey, normalized);

            if (optionalSlotIndex >= 0 && optionalSlotIndex < AppContextualProfile.SLOT_COUNT) {
                List<String> ids = new ArrayList<>(AppContextualProfile.SLOT_COUNT);
                for (ShortcutSlot s : current.activeSlots) {
                    ids.add(s.id);
                }
                while (ids.size() < AppContextualProfile.SLOT_COUNT) {
                    ids.add(normalized.id);
                }
                int existingIdx = ids.indexOf(normalized.id);
                if (existingIdx >= 0 && existingIdx != optionalSlotIndex) {
                    ids.set(existingIdx, ids.get(optionalSlotIndex));
                }
                ids.set(optionalSlotIndex, normalized.id);
                slotOverrides.put(appKey, ids);
            }

            persistOverridesLocked();
            updated = getProfileForPackage(pkg);
        }
        ShimEventBus.getInstance().publishSlotsUpdated(resolvedPkg);
        return updated;
    }

    /**
     * Updates a live shim parameter (e.g. Light Ring thicknessDp, targetBrightness, durationMinutes),
     * persists atomically, and returns the updated immutable {@link ShortcutSlot}.
     */
    public ShortcutSlot updateShimParam(String pkg, String slotId, String key, Object value) {
        if (slotId == null || slotId.isEmpty()) {
            throw new IllegalArgumentException("slotId must not be null or empty");
        }
        if (key == null || key.isEmpty()) {
            throw new IllegalArgumentException("key must not be null or empty");
        }
        ShortcutSlot updatedSlot;
        String resolvedPkg;
        synchronized (lock) {
            String appKey = canonicalKeyLocked(pkg);
            AppContextualProfile profile = getProfileForPackage(pkg);
            resolvedPkg = profile.packageName;
            ShortcutSlot target = profile.findSlotById(slotId);
            if (target == null) {
                throw new IllegalArgumentException("Unknown slotId '" + slotId + "' for " + pkg);
            }

            String overrideKey = makeConfigOverrideKey(appKey, slotId);
            JSONObject existing = shimConfigOverrides.get(overrideKey);
            if (existing == null) {
                existing = new JSONObject();
                shimConfigOverrides.put(overrideKey, existing);
            }
            try {
                if (value == null) {
                    existing.remove(key);
                } else {
                    existing.put(key, value);
                }
            } catch (JSONException e) {
                throw new IllegalArgumentException("Invalid param value for " + key, e);
            }

            // If this is a custom AI shim, also keep its persisted definition synced
            List<ShortcutSlot> customList = customShims.get(appKey);
            if (customList != null) {
                for (int i = 0; i < customList.size(); i++) {
                    if (slotId.equals(customList.get(i).id)) {
                        customList.set(i, customList.get(i).withParam(key, value));
                        break;
                    }
                }
            }

            schedulePersistLocked();
            updatedSlot = getProfileForPackage(pkg).findSlotById(slotId);
        }
        ShimEventBus.getInstance().publishSlotsUpdated(resolvedPkg);
        return updatedSlot;
    }

    /** Clears all user slot swaps, custom AI shims, and parameter tweaks for {@code pkg}. */
    public AppContextualProfile resetApp(String pkg) {
        AppContextualProfile updated;
        String resolvedPkg;
        synchronized (lock) {
            String appKey = canonicalKeyLocked(pkg);
            resolvedPkg = resolvePackageName(pkg);
            slotOverrides.remove(appKey);
            customShims.remove(appKey);
            String prefix = appKey + "::";
            Iterator<String> it = shimConfigOverrides.keySet().iterator();
            while (it.hasNext()) {
                if (it.next().startsWith(prefix)) {
                    it.remove();
                }
            }
            persistOverridesLocked();
            updated = getProfileForPackage(pkg);
        }
        ShimEventBus.getInstance().publishSlotsUpdated(resolvedPkg);
        return updated;
    }

    public String getDrawerNotes(String persistKey) {
        if (persistKey == null || persistKey.isEmpty()) return "";
        synchronized (lock) {
            String val = drawerNotes.get(persistKey);
            return val != null ? val : "";
        }
    }

    public void saveDrawerNotes(String persistKey, String text) {
        if (persistKey == null || persistKey.isEmpty()) return;
        synchronized (lock) {
            drawerNotes.put(persistKey, text != null ? text : "");
            schedulePersistLocked();
        }
    }

    /** Exports user customizations as a portable JSON bundle (compatible with Web Simulator import/export). */
    public String exportBundleJson() {
        flushSync();
        synchronized (lock) {
            try {
                return serializeOverridesLocked().toString(2);
            } catch (JSONException e) {
                return "{}";
            }
        }
    }

    /** Validates and atomically imports a user customization bundle JSON. */
    public void importBundleJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            throw new IllegalArgumentException("Bundle JSON is empty");
        }
        synchronized (lock) {
            try {
                JSONObject obj = new JSONObject(json);
                parseOverridesLocked(obj);
                persistOverridesLocked();
            } catch (JSONException e) {
                throw new IllegalArgumentException("Invalid bundle JSON: " + e.getMessage(), e);
            }
        }
        ShimEventBus.getInstance().publishSlotsUpdated("*");
    }

    public JSONArray getAiRecipesJson() {
        synchronized (lock) {
            try {
                return new JSONArray(aiRecipesJson);
            } catch (JSONException e) {
                return new JSONArray();
            }
        }
    }

    public JSONObject getHardwareJson() {
        synchronized (lock) {
            try {
                return new JSONObject(hardwareJson);
            } catch (JSONException e) {
                return new JSONObject();
            }
        }
    }

    /** Builds a full JSON snapshot of pinned apps, system settings, and all effective app profiles. */
    public JSONObject getCatalogSummaryJson() throws JSONException {
        synchronized (lock) {
            JSONObject out = new JSONObject();
            out.put("schemaVersion", schemaVersion);
            out.put("hardware", getHardwareJson());

            JSONArray pinnedArr = new JSONArray();
            for (PinnedApp p : pinnedApps) pinnedArr.put(p.toJson());
            out.put("pinnedApps", pinnedArr);

            JSONArray sysArr = new JSONArray();
            for (SystemSettingSlot s : systemSettings) sysArr.put(s.toJson());
            out.put("systemSettings", sysArr);

            JSONObject appsObj = new JSONObject();
            for (AppContextualProfile baseline : baselineByAppId.values()) {
                AppContextualProfile effective = applyOverridesLocked(baseline);
                appsObj.put(effective.id, effective.toJson());
            }
            out.put("apps", appsObj);
            out.put("aiRecipes", getAiRecipesJson());
            return out;
        }
    }

    // ---- Internal loading, override application, and fallback synthesis ----

    private void loadCatalogJson(String catalogJson) {
        if (catalogJson == null || catalogJson.trim().isEmpty()) {
            return;
        }
        try {
            JSONObject root = new JSONObject(catalogJson);
            this.schemaVersion = root.optString("schemaVersion", SCHEMA_VERSION);
            JSONObject hw = root.optJSONObject("hardware");
            this.hardwareJson = hw != null ? hw.toString() : "{}";
            JSONArray recipes = root.optJSONArray("aiRecipes");
            this.aiRecipesJson = recipes != null ? recipes.toString() : "[]";

            pinnedApps.clear();
            JSONArray pinnedArr = root.optJSONArray("pinnedApps");
            if (pinnedArr != null) {
                for (int i = 0; i < pinnedArr.length(); i++) {
                    JSONObject item = pinnedArr.optJSONObject(i);
                    if (item != null) {
                        pinnedApps.add(PinnedApp.fromJson(item));
                    }
                }
            }

            systemSettings.clear();
            JSONArray sysArr = root.optJSONArray("systemSettings");
            if (sysArr != null) {
                for (int i = 0; i < sysArr.length(); i++) {
                    JSONObject item = sysArr.optJSONObject(i);
                    if (item != null) {
                        systemSettings.add(SystemSettingSlot.fromJson(item));
                    }
                }
            }

            baselineByAppId.clear();
            packageToAppId.clear();
            JSONObject appsObj = root.optJSONObject("apps");
            if (appsObj != null) {
                Iterator<String> keys = appsObj.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    JSONObject appJson = appsObj.optJSONObject(key);
                    if (appJson != null) {
                        AppContextualProfile profile = AppContextualProfile.fromJson(appJson);
                        String normId = profile.id.toLowerCase(Locale.US);
                        baselineByAppId.put(normId, profile);
                        if (!profile.packageName.isEmpty()) {
                            packageToAppId.put(profile.packageName, normId);
                        }
                    }
                }
            }
        } catch (JSONException e) {
            throw new IllegalStateException("Failed to parse contextual-shortcuts.json", e);
        }
    }

    private String canonicalKeyLocked(String pkgOrAppId) {
        if (pkgOrAppId == null || pkgOrAppId.trim().isEmpty()) {
            return "zoom";
        }
        String trimmed = pkgOrAppId.trim();
        String mapped = packageToAppId.get(trimmed);
        if (mapped != null) {
            return mapped;
        }
        String lower = trimmed.toLowerCase(Locale.US);
        if (baselineByAppId.containsKey(lower)) {
            return lower;
        }
        return trimmed;
    }

    private boolean existsInBaselineLocked(String appKey, String slotId) {
        AppContextualProfile baseline = baselineByAppId.get(appKey);
        return baseline != null && baseline.findSlotById(slotId) != null;
    }

    private void upsertCustomShimLocked(String appKey, ShortcutSlot slot) {
        List<ShortcutSlot> list = customShims.get(appKey);
        if (list == null) {
            list = new ArrayList<>();
            customShims.put(appKey, list);
        }
        for (int i = 0; i < list.size(); i++) {
            if (slot.id.equals(list.get(i).id)) {
                list.set(i, slot);
                return;
            }
        }
        list.add(slot);
    }

    private AppContextualProfile applyOverridesLocked(AppContextualProfile baseline) {
        String appKey = canonicalKeyLocked(baseline.packageName.isEmpty() ? baseline.id : baseline.packageName);

        // Apply param overrides to baseline defaults, alternates, and custom shims
        List<ShortcutSlot> defaultsWithParams = applyParamOverridesListLocked(appKey, baseline.defaults);
        List<ShortcutSlot> alternatesWithParams = applyParamOverridesListLocked(appKey, baseline.alternates);
        List<ShortcutSlot> rawCustom = customShims.get(appKey);
        List<ShortcutSlot> customWithParams = rawCustom != null
                ? applyParamOverridesListLocked(appKey, rawCustom)
                : Collections.emptyList();

        // Index all available slots by id
        Map<String, ShortcutSlot> lookup = new LinkedHashMap<>();
        for (ShortcutSlot s : defaultsWithParams) lookup.put(s.id, s);
        for (ShortcutSlot s : alternatesWithParams) lookup.put(s.id, s);
        for (ShortcutSlot s : customWithParams) lookup.put(s.id, s);

        List<String> overriddenIds = slotOverrides.get(appKey);
        List<ShortcutSlot> activeSlots;
        if (overriddenIds != null && !overriddenIds.isEmpty()) {
            activeSlots = new ArrayList<>(AppContextualProfile.SLOT_COUNT);
            for (int i = 0; i < AppContextualProfile.SLOT_COUNT; i++) {
                ShortcutSlot resolved = null;
                if (i < overriddenIds.size()) {
                    resolved = lookup.get(overriddenIds.get(i));
                }
                if (resolved == null && i < defaultsWithParams.size()) {
                    resolved = defaultsWithParams.get(i);
                }
                if (resolved != null) {
                    activeSlots.add(resolved);
                }
            }
        } else {
            activeSlots = defaultsWithParams;
        }

        return new AppContextualProfile(
                baseline.id,
                baseline.name,
                baseline.packageName,
                baseline.category,
                baseline.icon,
                baseline.accentTag,
                baseline.aiPromptChips,
                activeSlots,
                defaultsWithParams,
                alternatesWithParams,
                customWithParams,
                baseline.isFallback);
    }

    private List<ShortcutSlot> applyParamOverridesListLocked(String appKey, List<ShortcutSlot> slots) {
        List<ShortcutSlot> out = new ArrayList<>(slots.size());
        for (ShortcutSlot s : slots) {
            JSONObject overrides = shimConfigOverrides.get(makeConfigOverrideKey(appKey, s.id));
            out.add(overrides != null && overrides.length() > 0 ? s.withParams(overrides) : s);
        }
        return out;
    }

    private static String makeConfigOverrideKey(String appKey, String slotId) {
        return appKey + "::" + slotId;
    }

    private AppContextualProfile buildFallbackProfile(String packageName) {
        String friendlyName = deriveFriendlyAppName(packageName);
        String slug = packageName.replaceAll("[^a-zA-Z0-9_]", "_").toLowerCase(Locale.US);

        List<String> chips = new ArrayList<>();
        chips.add("44dp light ring around " + friendlyName);
        chips.add("25 min focus sprint bar");
        chips.add("Quick scratchpad for " + friendlyName);

        List<ShortcutSlot> defaults = new ArrayList<>(6);
        try {
            defaults.add(new ShortcutSlot(
                    slug + "_light_ring", "Light Ring", "Face fill · 36dp", "light_ring",
                    "Pure-white 4-edge illumination frame with touch-passthrough over " + friendlyName + ".",
                    true, true, false, ShortcutSlot.SOURCE_PRESET,
                    new ShimSpec(ShimSpec.TYPE_LIGHT_RING, ShimSpec.SURFACE_OVERLAY_WINDOW, true,
                            new JSONObject()
                                    .put("thicknessDp", 36)
                                    .put("minThicknessDp", 16)
                                    .put("maxThicknessDp", 96)
                                    .put("innerCornerRadiusDp", 24)
                                    .put("color", "#FFFFFF")
                                    .put("opacity", 1.0)
                                    .put("boostBrightness", true)
                                    .put("targetBrightness", 1.0)
                                    .put("preferPaperWhiteFrontlight", true)
                                    .put("amberRateTarget", 256)
                                    .put("restoreOnDisable", true))));

            defaults.add(new ShortcutSlot(
                    slug + "_focus_timer", "Focus Timer", "25m sprint", "timer",
                    "Floating 25-minute countdown pill while working in " + friendlyName + ".",
                    false, true, false, ShortcutSlot.SOURCE_PRESET,
                    new ShimSpec(ShimSpec.TYPE_OVERLAY_BAR, ShimSpec.SURFACE_OVERLAY_PILL, false,
                            new JSONObject()
                                    .put("position", "top_pill")
                                    .put("mode", "pomodoro")
                                    .put("durationMinutes", 25)
                                    .put("labelPrefix", friendlyName)
                                    .put("showControls", true))));

            defaults.add(new ShortcutSlot(
                    slug + "_scratchpad", "Quick Notes", "Slide-over pad", "note_pad",
                    "Floating monochrome scratchpad persisted for " + friendlyName + ".",
                    false, true, false, ShortcutSlot.SOURCE_PRESET,
                    new ShimSpec(ShimSpec.TYPE_FLOATING_DRAWER, ShimSpec.SURFACE_OVERLAY_SHEET, false,
                            new JSONObject()
                                    .put("drawerKind", "meeting_notes")
                                    .put("title", friendlyName + " Notes")
                                    .put("placeholder", "Capture notes while using " + friendlyName + "...")
                                    .put("presets", new JSONArray().put("Note: ").put("Todo: ").put("Follow-up: "))
                                    .put("persistKey", "notes_" + slug)
                                    .put("allowDraw", false))));

            defaults.add(new ShortcutSlot(
                    slug + "_reading_ruler", "Reading Ruler", "Line guide", "align_left",
                    "Draggable grayscale reading band for crisp line focus.",
                    false, true, false, ShortcutSlot.SOURCE_PRESET,
                    new ShimSpec(ShimSpec.TYPE_FOCUS_MASK, ShimSpec.SURFACE_OVERLAY_WINDOW, true,
                            new JSONObject()
                                    .put("maskKind", "reading_ruler")
                                    .put("color", "#1A1A1A")
                                    .put("opacity", 0.24)
                                    .put("windowHeightDp", 96)
                                    .put("draggable", true)
                                    .put("touchPassthrough", true))));

            defaults.add(new ShortcutSlot(
                    slug + "_calm_mode", "Calm Focus", "Quiet + warm", "sparkles",
                    "Enables Quiet DND and warms the LivePaper frontlight for distraction-free focus.",
                    false, true, false, ShortcutSlot.SOURCE_PRESET,
                    new ShimSpec(ShimSpec.TYPE_AUTOMATION, ShimSpec.SURFACE_SERVICE_MACRO, true,
                            new JSONObject()
                                    .put("summaryBadge", "Calm Focus")
                                    .put("rollbackOnDisable", true)
                                    .put("steps", new JSONArray()
                                            .put(new JSONObject().put("op", "set_system_setting")
                                                    .put("params", new JSONObject().put("key", "quiet").put("value", true)))
                                            .put(new JSONObject().put("op", "set_display")
                                                    .put("params", new JSONObject().put("brightness", 0.45).put("warmth", 0.8)))))));

            defaults.add(new ShortcutSlot(
                    slug + "_voice_note", "Voice Capture", "Quick dictate", "mic",
                    "Instant voice capture while staying inside " + friendlyName + ".",
                    false, false, false, ShortcutSlot.SOURCE_PRESET,
                    new ShimSpec(ShimSpec.TYPE_QUICK_ACTION, ShimSpec.SURFACE_ACTION_DISPATCH, true,
                            new JSONObject()
                                    .put("actionKind", "voice_capture")
                                    .put("intentAction", "android.speech.action.RECOGNIZE_SPEECH")
                                    .put("feedbackToast", "Voice capture ready for " + friendlyName))));
        } catch (JSONException ignored) {
        }

        List<ShortcutSlot> alternates = new ArrayList<>(2);
        try {
            alternates.add(new ShortcutSlot(
                    slug + "_dim_veil", "Dim Veil", "45% shade", "shield",
                    "Soft full-screen grayscale dimming veil with full touch-passthrough.",
                    false, true, false, ShortcutSlot.SOURCE_ALTERNATE,
                    new ShimSpec(ShimSpec.TYPE_FOCUS_MASK, ShimSpec.SURFACE_OVERLAY_WINDOW, true,
                            new JSONObject()
                                    .put("maskKind", "dim_veil")
                                    .put("color", "#1A1A1A")
                                    .put("opacity", 0.45)
                                    .put("maskRegion", "full")
                                    .put("touchPassthrough", true))));

            alternates.add(new ShortcutSlot(
                    slug + "_recap_mark", "Bookmark", "Pin timestamp", "bookmark",
                    "Saves a timestamped bookmark to " + friendlyName + " notes.",
                    false, false, false, ShortcutSlot.SOURCE_ALTERNATE,
                    new ShimSpec(ShimSpec.TYPE_QUICK_ACTION, ShimSpec.SURFACE_ACTION_DISPATCH, true,
                            new JSONObject()
                                    .put("actionKind", "timestamp_bookmark")
                                    .put("persistKey", "notes_" + slug)
                                    .put("prefix", friendlyName + " Mark")
                                    .put("feedbackToast", "Timestamped mark saved"))));
        } catch (JSONException ignored) {
        }

        return new AppContextualProfile(
                packageName,
                friendlyName,
                packageName,
                "3rd-Party App",
                "sparkles",
                friendlyName + " · Universal Shims",
                chips,
                defaults,
                defaults,
                alternates,
                Collections.emptyList(),
                true);
    }

    private static String deriveFriendlyAppName(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) {
            return "App";
        }
        String[] parts = packageName.trim().split("\\.");
        String candidate = parts[parts.length - 1];
        if (("android".equalsIgnoreCase(candidate) || "app".equalsIgnoreCase(candidate)) && parts.length >= 2) {
            candidate = parts[parts.length - 2];
        }
        if (candidate.isEmpty()) return "App";
        return Character.toUpperCase(candidate.charAt(0)) + candidate.substring(1);
    }

    // ---- Atomic Disk Persistence ----

    private void loadOverridesFromDisk() {
        if (overridesFile == null || !overridesFile.exists()) {
            return;
        }
        try {
            String raw = readFileText(overridesFile);
            if (raw != null && !raw.trim().isEmpty()) {
                parseOverridesLocked(new JSONObject(raw));
            }
        } catch (Throwable ignored) {
            // Corrupt user override file should never brick the Quick Settings shade.
        }
    }

    private void parseOverridesLocked(JSONObject root) throws JSONException {
        slotOverrides.clear();
        customShims.clear();
        shimConfigOverrides.clear();
        drawerNotes.clear();

        JSONObject slotsObj = root.optJSONObject("slotOverrides");
        if (slotsObj != null) {
            Iterator<String> keys = slotsObj.keys();
            while (keys.hasNext()) {
                String appKey = keys.next();
                JSONArray arr = slotsObj.optJSONArray(appKey);
                if (arr != null) {
                    List<String> ids = new ArrayList<>(arr.length());
                    for (int i = 0; i < arr.length(); i++) {
                        String id = arr.optString(i, null);
                        if (id != null && !id.isEmpty()) ids.add(id);
                    }
                    slotOverrides.put(appKey, ids);
                }
            }
        }

        JSONObject customObj = root.optJSONObject("customShims");
        if (customObj != null) {
            Iterator<String> keys = customObj.keys();
            while (keys.hasNext()) {
                String appKey = keys.next();
                JSONArray arr = customObj.optJSONArray(appKey);
                if (arr != null) {
                    List<ShortcutSlot> list = new ArrayList<>(arr.length());
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject item = arr.optJSONObject(i);
                        if (item != null) {
                            ShortcutSlot parsed = ShortcutSlot.fromJson(item, ShortcutSlot.SOURCE_AI);
                            list.add(SolShimVerifier.verifyAndSanitize(SolShimCodec.normalizeSlot(parsed)));
                        }
                    }
                    customShims.put(appKey, list);
                }
            }
        }

        JSONObject cfgObj = root.optJSONObject("shimConfigOverrides");
        if (cfgObj != null) {
            Iterator<String> keys = cfgObj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                JSONObject params = cfgObj.optJSONObject(k);
                if (params != null) {
                    shimConfigOverrides.put(k, new JSONObject(params.toString()));
                }
            }
        }

        JSONObject notesObj = root.optJSONObject("drawerNotes");
        if (notesObj != null) {
            Iterator<String> keys = notesObj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                drawerNotes.put(k, notesObj.optString(k, ""));
            }
        }
    }

    private JSONObject serializeOverridesLocked() throws JSONException {
        JSONObject root = new JSONObject();
        root.put("schemaVersion", schemaVersion);
        root.put("exportedAtMs", System.currentTimeMillis());

        JSONObject slotsObj = new JSONObject();
        for (Map.Entry<String, List<String>> e : slotOverrides.entrySet()) {
            JSONArray arr = new JSONArray();
            for (String id : e.getValue()) arr.put(id);
            slotsObj.put(e.getKey(), arr);
        }
        root.put("slotOverrides", slotsObj);

        JSONObject customObj = new JSONObject();
        for (Map.Entry<String, List<ShortcutSlot>> e : customShims.entrySet()) {
            JSONArray arr = new JSONArray();
            for (ShortcutSlot s : e.getValue()) arr.put(s.toJson());
            customObj.put(e.getKey(), arr);
        }
        root.put("customShims", customObj);

        JSONObject cfgObj = new JSONObject();
        for (Map.Entry<String, JSONObject> e : shimConfigOverrides.entrySet()) {
            cfgObj.put(e.getKey(), new JSONObject(e.getValue().toString()));
        }
        root.put("shimConfigOverrides", cfgObj);

        JSONObject notesObj = new JSONObject();
        for (Map.Entry<String, String> e : drawerNotes.entrySet()) {
            notesObj.put(e.getKey(), e.getValue());
        }
        root.put("drawerNotes", notesObj);
        return root;
    }

    /** Schedules a coalesced 250ms background disk fsync so 120Hz LivePaper slider scrubbing never janks. */
    private void schedulePersistLocked() {
        if (overridesFile == null) return;
        if (!asyncPersistEnabled) {
            persistOverridesLocked();
            return;
        }
        if (persistExecutor == null) {
            persistExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "SolosStorePersist");
                t.setDaemon(true);
                return t;
            });
        }
        if (pendingPersistTask != null) {
            pendingPersistTask.cancel(false);
        }
        pendingPersistTask = persistExecutor.schedule(() -> {
            byte[] bytes;
            synchronized (lock) {
                pendingPersistTask = null;
                bytes = serializeOverridesBytesLocked();
            }
            if (bytes != null) {
                writeBytesAtomically(bytes);
            }
        }, PERSIST_DEBOUNCE_MS, TimeUnit.MILLISECONDS);
    }

    private byte[] serializeOverridesBytesLocked() {
        try {
            return serializeOverridesLocked().toString(2).getBytes(StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void persistOverridesLocked() {
        if (overridesFile == null) return;
        if (pendingPersistTask != null) {
            pendingPersistTask.cancel(false);
            pendingPersistTask = null;
        }
        byte[] bytes = serializeOverridesBytesLocked();
        if (bytes != null) {
            writeBytesAtomically(bytes);
        }
    }

    private void writeBytesAtomically(byte[] bytes) {
        if (overridesFile == null || bytes == null) return;
        synchronized (ioLock) {
            File parent = overridesFile.getParentFile();
            if (parent != null && !parent.exists()) {
                //noinspection ResultOfMethodCallIgnored
                parent.mkdirs();
            }
            File tmpFile = new File(overridesFile.getParentFile(), overridesFile.getName() + ".tmp");
            try {
                try (FileOutputStream fos = new FileOutputStream(tmpFile)) {
                    fos.write(bytes);
                    fos.flush();
                    try {
                        fos.getFD().sync();
                    } catch (IOException ignored) {
                    }
                }
                if (!tmpFile.renameTo(overridesFile)) {
                    try (FileOutputStream fos = new FileOutputStream(overridesFile)) {
                        fos.write(bytes);
                        fos.flush();
                    }
                    //noinspection ResultOfMethodCallIgnored
                    tmpFile.delete();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static String readAssetText(Context context, String assetPath) {
        try (InputStream is = context.getAssets().open(assetPath)) {
            return readStreamText(is);
        } catch (IOException e) {
            return "{}";
        }
    }

    private static String readFileText(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            return readStreamText(fis);
        }
    }

    private static String readStreamText(InputStream is) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) != -1) {
            baos.write(buf, 0, n);
        }
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }
}

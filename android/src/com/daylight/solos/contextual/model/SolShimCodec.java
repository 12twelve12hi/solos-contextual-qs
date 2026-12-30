package com.daylight.solos.contextual.model;

import com.daylight.solos.contextual.ai.SolShimVerifier;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.Locale;

/**
 * Bidirectional 1:1 codec between internal {@link ShortcutSlot} / {@link ShimSpec}
 * and canonical {@code spec/solshim-v1.schema.json} ({@code schemaVersion: "solshim/1.0"}).
 *
 * Emits strictly schema-valid documents passing additionalProperties:false across all 7 UI
 * primitives, while decoding both flat schema ui objects and legacy ui.config / ContextualTile JSON.
 */
public final class SolShimCodec {

    public static final String SCHEMA_VERSION = "solshim/1.0";

    private SolShimCodec() {}

    /**
     * Normalizes legacy/alias config keys in-place so Android engines, PWA runtime,
     * and solshim/1.0 schema agree on every enum and key name.
     */
    public static ShortcutSlot normalizeSlot(ShortcutSlot slot) {
        if (slot == null || slot.shim == null) return slot;
        ShimSpec spec = slot.shim;
        JSONObject cfg = spec.getConfig();
        String type = "action_macro".equals(spec.type) ? ShimSpec.TYPE_AUTOMATION : spec.type;
        boolean passthrough = ShimSpec.TYPE_INK_CHECKLIST_MODAL.equals(type)
                ? false
                : (ShimSpec.TYPE_LIGHT_RING.equals(type) ? true : spec.touchPassthrough);

        try {
            if (ShimSpec.TYPE_LIGHT_RING.equals(type)) {
                int feather = cfg.has("innerFeatherDp")
                        ? cfg.optInt("innerFeatherDp", 6)
                        : cfg.optInt("featherDp", 6);
                cfg.put("innerFeatherDp", feather);
                cfg.put("featherDp", feather);

                JSONObject mults = cfg.optJSONObject("edgeMultipliers");
                if (mults == null) {
                    mults = new JSONObject();
                    mults.put("top", 1.0);
                    mults.put("right", 1.0);
                    mults.put("bottom", 1.0);
                    mults.put("left", 1.0);
                    cfg.put("edgeMultipliers", mults);
                } else {
                    if (!mults.has("top")) mults.put("top", 1.0);
                    if (!mults.has("right")) mults.put("right", 1.0);
                    if (!mults.has("bottom")) mults.put("bottom", 1.0);
                    if (!mults.has("left")) mults.put("left", 1.0);
                }
                if (!cfg.has("archCutoutDp")) {
                    cfg.put("archCutoutDp", 0);
                }
            } else if (ShimSpec.TYPE_OVERLAY_BAR.equals(type)) {
                String pos = cfg.optString("position", "top_pill");
                if ("bottom_bar".equals(pos)) {
                    cfg.put("position", "bottom_pill");
                }
                String mode = cfg.optString("mode", "pomodoro");
                if ("sleep_timer".equals(mode)) {
                    cfg.put("mode", "sleep_fade");
                }
            } else if (ShimSpec.TYPE_FOCUS_MASK.equals(type)) {
                String region = cfg.optString("maskRegion", "");
                if ("peripheral_vignette".equals(region)) {
                    cfg.put("maskRegion", "peripheral_edges");
                }
                String kind = cfg.optString("maskKind", "");
                if ("peripheral_vignette".equals(kind)) {
                    cfg.put("maskKind", "peripheral_dim");
                }
                if ("answer_mask".equals(kind)) {
                    cfg.put("maskKind", "answer_reveal_mask");
                }
            } else if (ShimSpec.TYPE_FLOATING_DRAWER.equals(type)) {
                if (!cfg.has("anchor")) {
                    cfg.put("anchor", "bottom");
                }
                if (cfg.has("allowStylusInk") && !cfg.has("allowDraw")) {
                    cfg.put("allowDraw", cfg.optBoolean("allowStylusInk", false));
                } else if (cfg.has("allowDraw") && !cfg.has("allowStylusInk")) {
                    cfg.put("allowStylusInk", cfg.optBoolean("allowDraw", false));
                }
            } else if (ShimSpec.TYPE_AUTOMATION.equals(type)) {
                JSONArray steps = cfg.optJSONArray("steps");
                if (steps != null) {
                    for (int i = 0; i < steps.length(); i++) {
                        JSONObject step = steps.optJSONObject(i);
                        if (step != null && "activate_ui".equals(step.optString("op"))) {
                            step.put("op", "activate_shim");
                        }
                    }
                }
            }
        } catch (JSONException ignored) {
        }

        ShimSpec normalizedSpec = new ShimSpec(type, spec.androidSurface, passthrough, cfg);
        return slot.withShim(normalizedSpec);
    }

    /** Encodes a ShortcutSlot into a canonical spec/solshim-v1.schema.json (solshim/1.0) document. */
    public static JSONObject toSolShimV1(ShortcutSlot rawSlot, AppContextualProfile profile) throws JSONException {
        String pkg = profile != null && !profile.packageName.isEmpty()
                ? profile.packageName : "us.zoom.videomeetings";
        String appName = profile != null ? profile.name : "App";
        return toSolShimV1(rawSlot, pkg, appName, false);
    }

    public static JSONObject toSolShimV1(ShortcutSlot rawSlot, String packageName, String appName)
            throws JSONException {
        return toSolShimV1(rawSlot, packageName, appName, false);
    }

    /** Exports a de-personalized "Fork-and-Feel" .solshim v1 card with liveControls unlocked on import. */
    public static JSONObject toShareableSolShimV1(ShortcutSlot rawSlot, String packageName, String appName)
            throws JSONException {
        return toSolShimV1(rawSlot, packageName, appName, true);
    }

    private static JSONObject toSolShimV1(
            ShortcutSlot rawSlot, String packageName, String appName, boolean depersonalize)
            throws JSONException {
        ShortcutSlot slot = SolShimVerifier.verifyAndSanitize(normalizeSlot(rawSlot));
        ShimSpec spec = slot.shim;
        String pkg = packageName != null && !packageName.isEmpty()
                ? packageName : "us.zoom.videomeetings";

        JSONObject root = new JSONObject();
        root.put("schemaVersion", SCHEMA_VERSION);

        // metadata (exact solshim-v1.schema.json fields)
        JSONObject meta = new JSONObject();
        meta.put("id", sanitizeSchemaId(slot.id));
        meta.put("name", slot.label);
        meta.put("shortLabel", truncate(slot.label, 18));
        meta.put("subtitle", slot.subtitle.isEmpty() ? slot.label : truncate(slot.subtitle, 40));
        meta.put("description", depersonalize
                ? ("Shareable Sol:OS shim for " + appName)
                : (slot.description.isEmpty() ? slot.label : slot.description));
        meta.put("icon", sanitizeIconKey(slot.icon));
        meta.put("version", "1.0.0");
        String provenance = ShortcutSlot.SOURCE_AI.equals(slot.source)
                ? "ai_synthesized"
                : (ShortcutSlot.SOURCE_ALTERNATE.equals(slot.source) ? "alternate" : "preset");
        meta.put("provenance", provenance);
        root.put("metadata", meta);

        // target
        JSONObject target = new JSONObject();
        target.put("matchMode", "exact");
        target.put("packages", new JSONArray().put(pkg));
        root.put("target", target);

        // lifecycle
        JSONObject lifecycle = new JSONObject();
        lifecycle.put("toggleable", slot.toggleable);
        lifecycle.put("scope", slot.toggleable ? "app_session" : "one_shot");
        lifecycle.put("triggers", new JSONArray().put(new JSONObject().put("kind", "manual_qs_tap")));
        root.put("lifecycle", lifecycle);

        // capabilities (schema CapabilityDeclaration[])
        List<SolShimVerifier.CapabilityBadge> badges = SolShimVerifier.inferCapabilities(slot);
        JSONArray capArr = new JSONArray();
        for (SolShimVerifier.CapabilityBadge b : badges) {
            JSONObject c = new JSONObject();
            c.put("capability", b.id);
            c.put("tier", b.tier);
            c.put("rationale", b.detail);
            capArr.put(c);
        }
        root.put("capabilities", capArr);

        // appearance (strict Sol:OS LivePaper 8-bit grayscale invariants)
        JSONObject appearance = new JSONObject();
        appearance.put("displayProfile", "dc1_livepaper_grayscale");
        appearance.put("forbidEpdWorkarounds", true);
        appearance.put("tokens", new JSONObject()
                .put("surface", "--os-0")
                .put("ink", "--os-900")
                .put("border", "--os-100"));
        root.put("appearance", appearance);

        // typed ui primitive (strictly matching $defs/Ui* with additionalProperties: false)
        JSONArray schemaControls = inferLiveControls(slot, depersonalize);
        root.put("ui", buildTypedUiObject(slot, schemaControls));

        // teardown (crash-safe hardware restoration contract)
        boolean touchesDisplay = ShimSpec.TYPE_LIGHT_RING.equals(spec.type)
                || ShimSpec.TYPE_AUTOMATION.equals(spec.type);
        JSONObject teardown = new JSONObject();
        teardown.put("restoreDisplayBrightness", touchesDisplay);
        teardown.put("restoreAmberWarmth", touchesDisplay);
        teardown.put("dismissOverlaysOnExit", true);
        teardown.put("onProcessDeathRestore", true);
        teardown.put("onAppBackgroundAction", "restore_and_pause");
        root.put("teardown", teardown);

        return root;
    }

    private static JSONObject buildTypedUiObject(ShortcutSlot slot, JSONArray liveControls) throws JSONException {
        ShimSpec spec = slot.shim;
        JSONObject cfg = spec.getConfig();
        String type = spec.type;
        JSONObject ui = new JSONObject();

        if (ShimSpec.TYPE_LIGHT_RING.equals(type)) {
            ui.put("primitive", "light_ring");
            ui.put("touchPassthrough", true);
            ui.put("thicknessDp", cfg.optInt("thicknessDp", 36));
            ui.put("minThicknessDp", cfg.optInt("minThicknessDp", 16));
            ui.put("maxThicknessDp", cfg.optInt("maxThicknessDp", 96));
            JSONObject mults = cfg.optJSONObject("edgeMultipliers");
            if (mults != null) {
                ui.put("edgeMultipliers", new JSONObject()
                        .put("top", mults.optDouble("top", 1.0))
                        .put("right", mults.optDouble("right", 1.0))
                        .put("bottom", mults.optDouble("bottom", 1.0))
                        .put("left", mults.optDouble("left", 1.0)));
            }
            ui.put("archCutoutDp", cfg.optInt("archCutoutDp", 0));
            ui.put("innerCornerRadiusDp", cfg.optInt("innerCornerRadiusDp", 24));
            ui.put("innerFeatherDp", cfg.optInt("innerFeatherDp", cfg.optInt("featherDp", 6)));
            ui.put("fillToken", "--os-0");
            ui.put("opacity", cfg.optDouble("opacity", 1.0));
            ui.put("opticalRampMs", cfg.optInt("opticalRampMs", 280));
            ui.put("frontlight", new JSONObject()
                    .put("boostBrightness", cfg.optBoolean("boostBrightness", true))
                    .put("targetBrightness", cfg.optDouble("targetBrightness", 1.0))
                    .put("preferPaperWhiteFrontlight", cfg.optBoolean("preferPaperWhiteFrontlight", true))
                    .put("amberRateTarget", cfg.optInt("amberRateTarget", 256)));
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else if (ShimSpec.TYPE_OVERLAY_BAR.equals(type)) {
            ui.put("primitive", "overlay_bar");
            ui.put("position", cfg.optString("position", "top_pill"));
            ui.put("mode", cfg.optString("mode", "pomodoro"));
            ui.put("labelPrefix", cfg.optString("labelPrefix", slot.label));
            if (cfg.has("durationMinutes")) ui.put("durationMinutes", cfg.optInt("durationMinutes", 25));
            if (cfg.has("warnRemainingMinutes")) ui.put("warnRemainingMinutes", cfg.optInt("warnRemainingMinutes", 5));
            if (cfg.has("targetWpm")) ui.put("targetWpm", cfg.optInt("targetWpm", 280));
            if (cfg.has("targetSecondsPerCard")) ui.put("targetSecondsPerCard", cfg.optInt("targetSecondsPerCard", 8));
            ui.put("showControls", cfg.optBoolean("showControls", true));
            ui.put("touchPassthroughOutside", true);
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else if (ShimSpec.TYPE_FLOATING_DRAWER.equals(type)) {
            ui.put("primitive", "floating_drawer");
            ui.put("drawerKind", cfg.optString("drawerKind", "meeting_notes"));
            ui.put("anchor", cfg.optString("anchor", "bottom"));
            ui.put("title", cfg.optString("title", slot.label));
            if (cfg.has("placeholder")) ui.put("placeholder", cfg.optString("placeholder", ""));
            if (cfg.optJSONArray("presets") != null) ui.put("presets", cfg.optJSONArray("presets"));
            ui.put("persistKey", sanitizeKey(cfg.optString("persistKey", "solos_drawer_" + slot.id)));
            ui.put("allowStylusInk", cfg.optBoolean("allowStylusInk", cfg.optBoolean("allowDraw", false)));
            ui.put("allowDraw", cfg.optBoolean("allowDraw", cfg.optBoolean("allowStylusInk", false)));
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else if (ShimSpec.TYPE_FOCUS_MASK.equals(type)) {
            ui.put("primitive", "focus_mask");
            ui.put("maskKind", cfg.optString("maskKind", "dim_veil"));
            ui.put("maskRegion", cfg.optString("maskRegion", "full"));
            ui.put("fillToken", mapHexToToken(cfg.optString("color", "#1A1A1A")));
            ui.put("opacity", cfg.optDouble("opacity", 0.55));
            if (cfg.has("windowHeightDp")) ui.put("windowHeightDp", cfg.optInt("windowHeightDp", 96));
            if (cfg.has("headline")) ui.put("headline", cfg.optString("headline", ""));
            if (cfg.has("subtext")) ui.put("subtext", cfg.optString("subtext", ""));
            ui.put("draggable", cfg.optBoolean("draggable", false));
            ui.put("touchPassthrough", spec.touchPassthrough);
            ui.put("tapToDismiss", cfg.optBoolean("tapToDismiss", true));
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else if (ShimSpec.TYPE_INK_CHECKLIST_MODAL.equals(type)) {
            ui.put("primitive", "ink_checklist_modal");
            ui.put("touchPassthrough", false);
            ui.put("title", truncate(cfg.optString("title", slot.label), 48));
            ui.put("paperStyle", new JSONObject()
                    .put("ruling", "lined_checklist")
                    .put("lineSpacingDp", cfg.optInt("lineSpacingDp", 38)));
            ui.put("stylus", new JSONObject()
                    .put("palmRejection", cfg.optBoolean("palmRejection", true))
                    .put("pressureSensitive", cfg.optBoolean("enablePressureWidth", true))
                    .put("eraserToolSupport", true)
                    .put("slipRollPersist", true));
            ui.put("pipeline", new JSONObject()
                    .put("classifyStrokes", new JSONObject()
                            .put("textVsDiagram", true)
                            .put("allowManualLassoOverride", true))
                    .put("ocrBackend", "gemini_vision_hybrid")
                    .put("spatialDiagramAttachment", new JSONObject()
                            .put("enabled", cfg.optBoolean("autoAttachDiagrams", true))
                            .put("distanceMetric", "bbox_euclidean_weighted_y")
                            .put("cropFormat", "png_grayscale_8bit")
                            .put("cropPaddingDp", 16)));
            ui.put("dispatch", new JSONObject()
                    .put("targetAdapter", "todoist_api_v1")
                    .put("fallbackMode", "local_outbox_and_share")
                    .put("persistOutboxKey", sanitizeKey(cfg.optString("persistKey", "todoist_ink_outbox"))));
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else if (ShimSpec.TYPE_AUTOMATION.equals(type)) {
            ui.put("primitive", "automation");
            ui.put("summaryBadge", cfg.optString("summaryBadge", slot.label));
            ui.put("rollbackOnDisable", cfg.optBoolean("rollbackOnDisable", true));
            JSONArray steps = cfg.optJSONArray("steps");
            if (steps == null || steps.length() == 0) {
                steps = new JSONArray().put(new JSONObject()
                        .put("op", "toast")
                        .put("params", new JSONObject().put("message", slot.label + " activated")));
            }
            ui.put("steps", steps);
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else {
            // quick_action
            ui.put("primitive", "quick_action");
            ui.put("actionKind", cfg.optString("actionKind", "android_intent"));
            if (cfg.has("intentAction")) ui.put("intentAction", cfg.optString("intentAction", ""));
            String uri = cfg.optString("intentUri", "");
            if (!uri.isEmpty() && SolShimVerifier.isUriAllowed(uri)) {
                ui.put("intentUri", uri);
            }
            if (cfg.has("feedbackToast")) ui.put("feedbackToast", cfg.optString("feedbackToast", ""));
            if (cfg.has("persistKey")) ui.put("persistKey", cfg.optString("persistKey", ""));
            if (cfg.has("prefix")) ui.put("prefix", cfg.optString("prefix", ""));
        }
        return ui;
    }

    /** Decodes a canonical solshim/1.0 JSON document (or legacy ContextualTile JSON) into a ShortcutSlot. */
    public static ShortcutSlot fromSolShimV1(JSONObject solshim) throws JSONException {
        if (solshim == null) {
            throw new JSONException("solshim JSON is null");
        }
        if (solshim.has("shim") && !solshim.has("ui")) {
            return SolShimVerifier.verifyAndSanitize(normalizeSlot(ShortcutSlot.fromJson(solshim)));
        }
        JSONObject meta = solshim.getJSONObject("metadata");
        JSONObject ui = solshim.getJSONObject("ui");
        JSONObject lifecycle = solshim.optJSONObject("lifecycle");

        String primitive = ui.getString("primitive");
        String type = "action_macro".equals(primitive) ? ShimSpec.TYPE_AUTOMATION : primitive;
        String surface = ui.optString("androidSurface", ShimSpec.defaultSurfaceForType(type));
        boolean passthrough = ui.optBoolean("touchPassthrough",
                ShimSpec.TYPE_LIGHT_RING.equals(type) || ShimSpec.TYPE_QUICK_ACTION.equals(type));

        JSONObject cfg = ui.optJSONObject("config");
        if (cfg == null) {
            cfg = extractFlatUiToConfig(type, ui);
        }

        String provenance = meta.optString("provenance", "ai_synthesized");
        String source = ("ai_synthesized".equals(provenance) || "ai".equals(provenance))
                ? ShortcutSlot.SOURCE_AI
                : ("alternate".equals(provenance) ? ShortcutSlot.SOURCE_ALTERNATE : ShortcutSlot.SOURCE_PRESET);
        String label = meta.optString("shortLabel", meta.optString("name", meta.optString("label", "AI Shim")));
        boolean toggleable = lifecycle != null
                ? lifecycle.optBoolean("toggleable", true)
                : meta.optBoolean("toggleable", true);

        ShimSpec spec = new ShimSpec(type, surface, passthrough, cfg);
        ShortcutSlot slot = new ShortcutSlot(
                meta.getString("id"),
                label,
                meta.optString("subtitle", ""),
                meta.optString("icon", "sparkles"),
                meta.optString("description", ""),
                meta.optBoolean("featured", false),
                toggleable,
                false,
                source,
                spec);
        return SolShimVerifier.verifyAndSanitize(normalizeSlot(slot));
    }

    private static JSONObject extractFlatUiToConfig(String type, JSONObject ui) throws JSONException {
        JSONObject cfg = new JSONObject();
        if (ShimSpec.TYPE_LIGHT_RING.equals(type)) {
            cfg.put("thicknessDp", ui.optInt("thicknessDp", 36));
            cfg.put("minThicknessDp", ui.optInt("minThicknessDp", 16));
            cfg.put("maxThicknessDp", ui.optInt("maxThicknessDp", 96));
            cfg.put("innerCornerRadiusDp", ui.optInt("innerCornerRadiusDp", 24));
            cfg.put("innerFeatherDp", ui.optInt("innerFeatherDp", 6));
            cfg.put("featherDp", ui.optInt("innerFeatherDp", 6));
            cfg.put("archCutoutDp", ui.optInt("archCutoutDp", 0));
            cfg.put("opacity", ui.optDouble("opacity", 1.0));
            cfg.put("color", "#FFFFFF");
            cfg.put("restoreOnDisable", true);
            if (ui.optJSONObject("edgeMultipliers") != null) {
                cfg.put("edgeMultipliers", ui.optJSONObject("edgeMultipliers"));
            }
            JSONObject fl = ui.optJSONObject("frontlight");
            if (fl != null) {
                cfg.put("boostBrightness", fl.optBoolean("boostBrightness", true));
                cfg.put("targetBrightness", fl.optDouble("targetBrightness", 1.0));
                cfg.put("preferPaperWhiteFrontlight", fl.optBoolean("preferPaperWhiteFrontlight", true));
                cfg.put("amberRateTarget", fl.optInt("amberRateTarget", 256));
            }
        } else if (ShimSpec.TYPE_OVERLAY_BAR.equals(type)) {
            cfg.put("position", ui.optString("position", "top_pill"));
            cfg.put("mode", ui.optString("mode", "pomodoro"));
            cfg.put("labelPrefix", ui.optString("labelPrefix", "Timer"));
            if (ui.has("durationMinutes")) cfg.put("durationMinutes", ui.optInt("durationMinutes", 25));
            if (ui.has("targetWpm")) cfg.put("targetWpm", ui.optInt("targetWpm", 280));
            if (ui.has("targetSecondsPerCard")) cfg.put("targetSecondsPerCard", ui.optInt("targetSecondsPerCard", 8));
            cfg.put("showControls", ui.optBoolean("showControls", true));
        } else if (ShimSpec.TYPE_FLOATING_DRAWER.equals(type)) {
            cfg.put("drawerKind", ui.optString("drawerKind", "meeting_notes"));
            cfg.put("anchor", ui.optString("anchor", "bottom"));
            cfg.put("title", ui.optString("title", "Notes"));
            cfg.put("placeholder", ui.optString("placeholder", ""));
            if (ui.optJSONArray("presets") != null) cfg.put("presets", ui.optJSONArray("presets"));
            cfg.put("persistKey", ui.optString("persistKey", "solos_notes"));
            boolean draw = ui.optBoolean("allowStylusInk", ui.optBoolean("allowDraw", false));
            cfg.put("allowDraw", draw);
            cfg.put("allowStylusInk", draw);
        } else if (ShimSpec.TYPE_FOCUS_MASK.equals(type)) {
            cfg.put("maskKind", ui.optString("maskKind", "dim_veil"));
            cfg.put("maskRegion", ui.optString("maskRegion", "full"));
            cfg.put("color", mapTokenToHex(ui.optString("fillToken", "--os-900")));
            cfg.put("opacity", ui.optDouble("opacity", 0.55));
            if (ui.has("windowHeightDp")) cfg.put("windowHeightDp", ui.optInt("windowHeightDp", 96));
            if (ui.has("headline")) cfg.put("headline", ui.optString("headline", ""));
            cfg.put("draggable", ui.optBoolean("draggable", false));
            cfg.put("tapToDismiss", ui.optBoolean("tapToDismiss", true));
        } else if (ShimSpec.TYPE_INK_CHECKLIST_MODAL.equals(type)) {
            cfg.put("title", ui.optString("title", "Ink Checklist"));
            JSONObject ps = ui.optJSONObject("paperStyle");
            cfg.put("lineSpacingDp", ps != null ? ps.optInt("lineSpacingDp", 38) : 38);
            JSONObject st = ui.optJSONObject("stylus");
            cfg.put("palmRejection", st == null || st.optBoolean("palmRejection", true));
            cfg.put("enablePressureWidth", st == null || st.optBoolean("pressureSensitive", true));
            JSONObject disp = ui.optJSONObject("dispatch");
            cfg.put("persistKey", disp != null ? disp.optString("persistOutboxKey", "todoist_ink_outbox") : "todoist_ink_outbox");
            cfg.put("autoAttachDiagrams", true);
        } else if (ShimSpec.TYPE_AUTOMATION.equals(type)) {
            cfg.put("summaryBadge", ui.optString("summaryBadge", "Macro"));
            cfg.put("rollbackOnDisable", ui.optBoolean("rollbackOnDisable", true));
            if (ui.optJSONArray("steps") != null) cfg.put("steps", ui.optJSONArray("steps"));
        } else {
            cfg.put("actionKind", ui.optString("actionKind", "android_intent"));
            if (ui.has("intentAction")) cfg.put("intentAction", ui.optString("intentAction", ""));
            if (ui.has("intentUri")) cfg.put("intentUri", ui.optString("intentUri", ""));
            if (ui.has("feedbackToast")) cfg.put("feedbackToast", ui.optString("feedbackToast", ""));
        }
        return cfg;
    }

    /** Generates 2-3 schema-valid LiveControl definitions (no disallowed "value" field). */
    public static JSONArray inferLiveControls(ShortcutSlot slot) {
        return inferLiveControls(slot, false);
    }

    public static JSONArray inferLiveControls(ShortcutSlot slot, boolean unlockedOnImport) {
        JSONArray controls = new JSONArray();
        if (slot == null || slot.shim == null) return controls;
        ShimSpec spec = slot.shim;
        String type = spec.type;
        try {
            if (ShimSpec.TYPE_LIGHT_RING.equals(type)) {
                controls.put(makeRangeControl("ui.thicknessDp", "Ring Width", 16, 96, 4, "dp", unlockedOnImport));
                controls.put(makeRangeControl("ui.innerFeatherDp", "Inner Softness", 0, 36, 2, "dp", unlockedOnImport));
                controls.put(makeRangeControl("ui.frontlight.amberRateTarget", "Warmth", 256, 480, 16, "", unlockedOnImport));
            } else if (ShimSpec.TYPE_OVERLAY_BAR.equals(type)) {
                controls.put(makeRangeControl("ui.durationMinutes", "Duration", 1, 120, 5, "m", unlockedOnImport));
                if (spec.hasParam("targetWpm")) {
                    controls.put(makeRangeControl("ui.targetWpm", "Reading Pace", 120, 600, 20, "wpm", unlockedOnImport));
                }
                controls.put(makeToggleControl("ui.position", "Bottom Dock", unlockedOnImport));
            } else if (ShimSpec.TYPE_FOCUS_MASK.equals(type)) {
                controls.put(makeRangeControl("ui.opacity", "Veil Opacity", 15, 98, 5, "%", unlockedOnImport));
                if (spec.hasParam("windowHeightDp")) {
                    controls.put(makeRangeControl("ui.windowHeightDp", "Aperture Height", 48, 240, 8, "dp", unlockedOnImport));
                }
            } else if (ShimSpec.TYPE_INK_CHECKLIST_MODAL.equals(type)) {
                controls.put(makeRangeControl("ui.paperStyle.lineSpacingDp", "Line Spacing", 28, 56, 2, "dp", unlockedOnImport));
                controls.put(makeToggleControl("ui.stylus.palmRejection", "Palm Reject", unlockedOnImport));
            } else if (ShimSpec.TYPE_FLOATING_DRAWER.equals(type)) {
                controls.put(makeToggleControl("ui.allowStylusInk", "Stylus Sketch", unlockedOnImport));
            }
        } catch (JSONException ignored) {
        }
        return controls;
    }

    private static JSONObject makeRangeControl(
            String paramPath, String label, int min, int max, int step, String unit, boolean unlockedOnImport)
            throws JSONException {
        JSONObject c = new JSONObject();
        c.put("paramPath", paramPath);
        c.put("label", label);
        c.put("controlType", "slider");
        c.put("min", min);
        c.put("max", max);
        c.put("step", step);
        if (unit != null && !unit.isEmpty()) c.put("unit", unit);
        if (unlockedOnImport) c.put("unlockedOnImport", true);
        return c;
    }

    private static JSONObject makeToggleControl(String paramPath, String label, boolean unlockedOnImport)
            throws JSONException {
        JSONObject c = new JSONObject();
        c.put("paramPath", paramPath);
        c.put("label", label);
        c.put("controlType", "toggle");
        if (unlockedOnImport) c.put("unlockedOnImport", true);
        return c;
    }

    private static String mapHexToToken(String hex) {
        String upper = hex != null ? hex.trim().toUpperCase(Locale.US) : "#1A1A1A";
        if ("#FFFFFF".equals(upper)) return "--os-0";
        if ("#F7F7F7".equals(upper)) return "--os-50";
        if ("#F5F5F5".equals(upper)) return "--os-150";
        if ("#000000".equals(upper)) return "--os-1000";
        return "--os-900";
    }

    private static String mapTokenToHex(String token) {
        if ("--os-0".equals(token)) return "#FFFFFF";
        if ("--os-50".equals(token)) return "#F7F7F7";
        if ("--os-150".equals(token)) return "#F5F5F5";
        if ("--os-1000".equals(token)) return "#000000";
        return "#1A1A1A";
    }

    private static String sanitizeSchemaId(String raw) {
        String s = raw != null ? raw.toLowerCase(Locale.US).replaceAll("[^a-z0-9_.-]+", "_") : "solos_shim";
        if (s.isEmpty() || !Character.isLetter(s.charAt(0))) s = "s_" + s;
        if (s.length() < 3) s = s + "_v1";
        return s.length() > 64 ? s.substring(0, 64) : s;
    }

    private static String sanitizeKey(String raw) {
        String s = raw != null ? raw.toLowerCase(Locale.US).replaceAll("[^a-z0-9_.-]+", "_") : "solos_key";
        if (s.isEmpty() || !Character.isLetter(s.charAt(0))) s = "k_" + s;
        if (s.length() < 2) s = s + "_1";
        return s.length() > 48 ? s.substring(0, 48) : s;
    }

    private static String sanitizeIconKey(String raw) {
        String s = raw != null ? raw.toLowerCase(Locale.US).replaceAll("[^a-z0-9_]+", "_") : "sparkles";
        if (s.isEmpty() || !Character.isLetter(s.charAt(0))) s = "sparkles";
        return s.length() > 32 ? s.substring(0, 32) : s;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        String t = s.trim();
        return t.length() <= max ? t : t.substring(0, max).trim();
    }
}

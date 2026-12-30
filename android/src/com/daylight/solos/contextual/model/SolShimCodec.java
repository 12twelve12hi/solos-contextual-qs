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
    public static final String SCHEMA_VERSION_V2 = "solshim/2.0";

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

        String pillar = spec.pillar != null && !spec.pillar.isEmpty()
                ? spec.pillar : ShimSpec.defaultPillarForType(type);
        if (ShimSpec.TYPE_VOICE_COMMANDER.equals(type)
                || ShimSpec.TYPE_MICRO_APPLET.equals(type)
                || ShimSpec.TYPE_CROSS_APP_PIPE.equals(type)) {
            passthrough = false;
        }
        try {
            if (ShimSpec.TYPE_CROSS_APP_PIPE.equals(type)) {
                // Normalize targetSinks (app-archetypes.json) -> sinks (CrossAppPipeEngine)
                if (!cfg.has("sinks") && cfg.optJSONArray("targetSinks") != null) {
                    cfg.put("sinks", cfg.optJSONArray("targetSinks"));
                }
            } else if (ShimSpec.TYPE_MICRO_APPLET.equals(type)) {
                // Canonicalize known preset aliases (e.g. anki_hesitation_sparkline -> anki_hesitation_coach)
                String appletId = cfg.optString("appletId", "");
                if ("anki_hesitation_sparkline".equals(appletId)) {
                    cfg.put("appletId", "anki_hesitation_coach");
                }
            } else if (ShimSpec.TYPE_VIEW_TRANSFORM.equals(type)) {
                // Harmonize redline_diff / redline_diff_lens monochrome diff lens metadata
                String lk = cfg.optString("lensKind", "");
                if ("redline_diff".equals(lk) || "redline_diff_lens".equals(lk)) {
                    cfg.put("lensKind", "redline_diff");
                    cfg.put("chromaRemap", "redline_monochrome");
                }
            }
        } catch (JSONException ignored) {
        }
        ShimSpec normalizedSpec = new ShimSpec(type, pillar, spec.androidSurface, passthrough, cfg);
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

    /** Encodes a ShortcutSlot into a strictly schema-valid spec/solshim-v2.schema.json (solshim/2.0) document. */
    public static JSONObject toSolShimV2(ShortcutSlot rawSlot, AppContextualProfile profile) throws JSONException {
        String pkg = profile != null && !profile.packageName.isEmpty()
                ? profile.packageName : "us.zoom.videomeetings";
        String appName = profile != null ? profile.name : "App";
        return toSolShimV2(rawSlot, pkg, appName);
    }

    public static JSONObject toSolShimV2(ShortcutSlot rawSlot, String packageName, String appName)
            throws JSONException {
        ShortcutSlot slot = SolShimVerifier.verifyAndSanitize(normalizeSlot(rawSlot));
        ShimSpec spec = slot.shim;
        String pkg = packageName != null && !packageName.isEmpty()
                ? packageName : "us.zoom.videomeetings";
        JSONObject cfg = spec.getConfig();

        // Build base v1 envelope, then elevate strictly to solshim/2.0 schema
        JSONObject v2 = toSolShimV1(slot, pkg, appName, false);
        v2.put("schemaVersion", SCHEMA_VERSION_V2);

        // [P0-1] Put pillar inside metadata.pillar (never illegal root "pillar")
        JSONObject meta = v2.getJSONObject("metadata");
        meta.put("pillar", spec.pillar);
        v2.put("metadata", meta);

        // [P0-1] Schema-valid DataFlowPolicy with all 9 required properties
        v2.put("dataFlowPolicy", buildV2DataFlowPolicy(slot, pkg));

        // [P0-1] Schema-valid SpatialPlacement when boundsPct is present (0.0..1.0 normalized)
        JSONObject rawBounds = cfg.optJSONObject("boundsPct");
        if (rawBounds != null) {
            v2.put("spatialPlacement", buildV2SpatialPlacement(rawBounds, cfg.optString("semanticRegionLabel", "Custom Region")));
        }

        // [P0-1] For Wave-3 Universal I/O types, emit canonical v2 pillar arrays/objects and omit dummy v1 "ui"
        emitV2PillarIntoDoc(v2, slot, pkg, true);

        // V3 Astra Fix: Re-export any preserved secondaryPillars so multi-pillar recipes
        // (e.g., Word Redline View Lens + Obligations Pipe) round-trip without losing secondary pillars!
        JSONArray secondary = cfg.optJSONArray("secondaryPillars");
        if (secondary != null) {
            for (int i = 0; i < secondary.length(); i++) {
                JSONObject secObj = secondary.optJSONObject(i);
                if (secObj == null) continue;
                try {
                    ShortcutSlot secSlot = SolShimVerifier.verifyAndSanitize(normalizeSlot(ShortcutSlot.fromJson(secObj)));
                    emitV2PillarIntoDoc(v2, secSlot, pkg, false);
                } catch (JSONException ignored) {}
            }
        }
        return v2;
    }

    /**
     * Multi-pillar V2 exporter: serializes a list of decoded pillars (e.g. from {@link #fromSolShimV2All})
     * back into a single unified {@code solshim/2.0} document preserving all views, inputs, applets, and outputPipes.
     */
    public static JSONObject toSolShimV2(List<ShortcutSlot> slots, String packageName, String appName)
            throws JSONException {
        if (slots == null || slots.isEmpty()) {
            throw new JSONException("slots list is null or empty");
        }
        String pkg = packageName != null && !packageName.isEmpty()
                ? packageName : "us.zoom.videomeetings";
        JSONObject v2 = toSolShimV2(slots.get(0), pkg, appName);
        for (int i = 1; i < slots.size(); i++) {
            ShortcutSlot sec = slots.get(i);
            if (sec == null) continue;
            ShortcutSlot cleanSec = SolShimVerifier.verifyAndSanitize(normalizeSlot(sec));
            emitV2PillarIntoDoc(v2, cleanSec, pkg, false);
        }
        return v2;
    }

    private static void emitV2PillarIntoDoc(JSONObject v2, ShortcutSlot slot, String pkg, boolean isPrimary)
            throws JSONException {
        if (v2 == null || slot == null || slot.shim == null) return;
        String type = slot.shim.type;
        if (ShimSpec.TYPE_VOICE_COMMANDER.equals(type)) {
            if (isPrimary) v2.remove("ui");
            JSONArray inputs = v2.optJSONArray("inputs");
            if (inputs == null) {
                inputs = new JSONArray();
                v2.put("inputs", inputs);
            }
            inputs.put(buildV2InputModality(slot));
        } else if (ShimSpec.TYPE_VIEW_TRANSFORM.equals(type)) {
            if (isPrimary) v2.remove("ui");
            JSONArray views = v2.optJSONArray("views");
            if (views == null) {
                views = new JSONArray();
                v2.put("views", views);
            }
            views.put(buildV2ViewTransform(slot));
        } else if (ShimSpec.TYPE_MICRO_APPLET.equals(type)) {
            if (isPrimary) v2.remove("ui");
            v2.put("microApplet", buildV2MicroApplet(slot));
        } else if (ShimSpec.TYPE_CROSS_APP_PIPE.equals(type)) {
            if (isPrimary) v2.remove("ui");
            JSONArray pipes = v2.optJSONArray("outputPipes");
            if (pipes == null) {
                pipes = new JSONArray();
                v2.put("outputPipes", pipes);
            }
            pipes.put(buildV2OutputPipe(slot, pkg));
            mergePipeSinksIntoPolicy(v2, slot);
        }
    }

    private static void mergePipeSinksIntoPolicy(JSONObject v2, ShortcutSlot pipeSlot) throws JSONException {
        JSONObject policy = v2.optJSONObject("dataFlowPolicy");
        if (policy == null) return;
        JSONArray rules = policy.optJSONArray("taintRules");
        if (rules == null || rules.length() == 0) return;
        JSONObject rule0 = rules.optJSONObject(0);
        if (rule0 == null) return;
        JSONArray allowed = rule0.optJSONArray("allowedSinks");
        if (allowed == null) {
            allowed = new JSONArray();
            rule0.put("allowedSinks", allowed);
        }
        JSONArray rawSinks = pipeSlot.shim.getConfig().optJSONArray("sinks");
        if (rawSinks == null) rawSinks = pipeSlot.shim.getConfig().optJSONArray("targetSinks");
        if (rawSinks != null) {
            for (int i = 0; i < rawSinks.length(); i++) {
                String mapped = mapToV2SinkKind(rawSinks.optString(i, ""));
                if (!jsonArrayHasString(allowed, mapped)) {
                    allowed.put(mapped);
                }
            }
        }
        rule0.put("requireUserConfirm", true);
    }

    private static JSONObject buildV2DataFlowPolicy(ShortcutSlot slot, String pkg) throws JSONException {
        ShimSpec spec = slot.shim;
        String type = spec.type;
        boolean readsScreen = ShimSpec.TYPE_VIEW_TRANSFORM.equals(type) || ShimSpec.TYPE_CROSS_APP_PIPE.equals(type);
        boolean isInkModal = ShimSpec.TYPE_INK_CHECKLIST_MODAL.equals(type);
        boolean writesExternal = ShimSpec.TYPE_CROSS_APP_PIPE.equals(type)
                || ShimSpec.TYPE_VOICE_COMMANDER.equals(type)
                || isInkModal;

        String taintLevel = (readsScreen || isInkModal) ? "SENSITIVE_PERSONAL"
                : (ShimSpec.TYPE_VOICE_COMMANDER.equals(type) || ShimSpec.TYPE_MICRO_APPLET.equals(type)
                ? "APP_CONTEXT" : "PUBLIC");

        String taintSource = ShimSpec.TYPE_VOICE_COMMANDER.equals(type) ? "voice_transcript"
                : (isInkModal ? "stylus_ink_ocr"
                : (readsScreen ? "screen_a11y_text" : "memory_vault_entry"));

        JSONArray allowedSinks = new JSONArray();
        if (ShimSpec.TYPE_CROSS_APP_PIPE.equals(type)) {
            JSONArray rawSinks = spec.getConfig().optJSONArray("sinks");
            if (rawSinks == null) rawSinks = spec.getConfig().optJSONArray("targetSinks");
            if (rawSinks != null) {
                for (int i = 0; i < rawSinks.length(); i++) {
                    String mapped = mapToV2SinkKind(rawSinks.optString(i, ""));
                    if (!jsonArrayHasString(allowedSinks, mapped)) allowedSinks.put(mapped);
                }
            }
            if (allowedSinks.length() == 0) allowedSinks.put("memory_vault");
        } else if (isInkModal) {
            allowedSinks.put("todoist_api_v1").put("android_share_intent");
        } else if (ShimSpec.TYPE_VOICE_COMMANDER.equals(type)) {
            allowedSinks.put("calendar_contract_intent").put("todoist_api_v1").put("in_app_draft_reply");
        } else {
            allowedSinks.put("in_app_overlay_only");
        }

        JSONObject rule = new JSONObject();
        rule.put("source", taintSource);
        rule.put("taintLevel", taintLevel);
        rule.put("allowedSinks", allowedSinks);
        rule.put("requireUserConfirm", writesExternal);

        JSONObject nutrition = new JSONObject();
        if (isInkModal) {
            nutrition.put("reads", "Wacom EMR handwriting & cropped sketches");
            nutrition.put("writes", "Todoist API / Local Outbox (local undo only)");
            nutrition.put("network", "Gemini Vision OCR & Todoist API (when keys set)");
            nutrition.put("undoable", false);
        } else {
            nutrition.put("reads", readsScreen ? ("Scoped screen text (" + pkg + ")")
                    : (ShimSpec.TYPE_VOICE_COMMANDER.equals(type) ? "User voice transcript" : "None (local overlay)"));
            nutrition.put("writes", writesExternal ? "Staged app/vault write (local undo)" : "Local overlay only");
            nutrition.put("network", ShimSpec.TYPE_CROSS_APP_PIPE.equals(type) ? "Allowlisted API bridge or Local" : "None (local on-device)");
            nutrition.put("undoable", !ShimSpec.TYPE_CROSS_APP_PIPE.equals(type));
        }

        JSONObject policy = new JSONObject();
        policy.put("taintLevel", taintLevel);
        policy.put("allowExternalExfiltration", false);
        policy.put("excludeBankingAndAuth", true);
        policy.put("forbidFlagSecureCapture", true);
        policy.put("forbidLockscreenRead", true);
        policy.put("stripPasswordAndOtpFields", true);
        policy.put("requireVisualStagingForExternalWrites", true);
        policy.put("taintRules", new JSONArray().put(rule));
        policy.put("nutritionLabel", nutrition);
        return policy;
    }

    private static JSONObject buildV2SpatialPlacement(JSONObject rawBounds, String regionLabel) throws JSONException {
        double x = rawBounds.optDouble("x", 0.06);
        double y = rawBounds.optDouble("y", 0.14);
        double w = rawBounds.has("w") ? rawBounds.optDouble("w", 0.88) : rawBounds.optDouble("width", 0.88);
        double h = rawBounds.has("h") ? rawBounds.optDouble("h", 0.34) : rawBounds.optDouble("height", 0.34);
        if (x > 1.0 || y > 1.0 || w > 1.0 || h > 1.0) {
            x /= 100.0;
            y /= 100.0;
            w /= 100.0;
            h /= 100.0;
        }
        x = Math.max(0.0, Math.min(0.95, x));
        y = Math.max(0.0, Math.min(0.95, y));
        w = Math.max(0.05, Math.min(1.0, w));
        h = Math.max(0.04, Math.min(1.0, h));

        JSONObject sp = new JSONObject();
        sp.put("layoutMode", "floating_card");
        sp.put("boundsPct", new JSONObject().put("x", x).put("y", y).put("w", w).put("h", h));
        sp.put("semanticRegionLabel", regionLabel != null && !regionLabel.isEmpty() ? regionLabel : "Custom Region");
        sp.put("lockedByUserGesture", true);
        return sp;
    }

    private static JSONObject buildV2InputModality(ShortcutSlot slot) throws JSONException {
        JSONObject cfg = slot.shim.getConfig();
        String mod = cfg.optString("modality", "voice");
        JSONObject inp = new JSONObject();
        if ("spatial_lasso".equals(mod)) {
            inp.put("modality", "spatial_lasso");
            inp.put("title", truncate(cfg.optString("title", slot.label), 48));
            inp.put("selectionGesture", "stylus_lasso");
            inp.put("maxSelectedItems", 20);
            inp.put("requireVisualStaging", true);
            JSONObject batchStep = new JSONObject()
                    .put("op", "toast")
                    .put("params", new JSONObject().put("message", "Batch lasso staged"));
            JSONObject batchAct = new JSONObject()
                    .put("id", "defer_tomorrow")
                    .put("label", "Defer Tomorrow")
                    .put("undoable", true)
                    .put("steps", new JSONArray().put(batchStep));
            inp.put("batchActions", new JSONArray().put(batchAct));
        } else {
            inp.put("modality", "voice_commander");
            inp.put("title", truncate(cfg.optString("title", slot.label), 48));
            inp.put("speechBackend", "android_speech_recognizer");
            inp.put("requireVisualStaging", true);
            inp.put("allowOneTapUndo", true);
            inp.put("allowedMutationOps", new JSONArray()
                    .put("reschedule_event").put("create_task").put("defer_task").put("draft_reply"));
        }
        return inp;
    }

    private static JSONObject buildV2ViewTransform(ShortcutSlot slot) throws JSONException {
        JSONObject cfg = slot.shim.getConfig();
        String lk = cfg.optString("lensKind", "decision_card");
        JSONObject v = new JSONObject();
        String title = truncate(cfg.optString("title", slot.label), 48);
        if ("context_briefing".equals(lk)) {
            v.put("viewKind", "context_briefing");
            v.put("title", title);
            v.put("entityMatchStrategy", "participant_name");
            v.put("memoryEntityTypes", new JSONArray().put("person").put("project"));
            v.put("touchPassthroughOutside", true);
        } else if ("concept_map".equals(lk)) {
            v.put("viewKind", "concept_map");
            v.put("title", title);
            v.put("sourceKind", "active_page_text");
            v.put("maxNodes", 8);
            v.put("layoutAlgorithm", "hierarchical_mono");
            v.put("touchPassthroughOutside", true);
        } else if ("free_blocks".equals(lk)) {
            v.put("viewKind", "free_blocks");
            v.put("title", title);
            v.put("workdayStartLocal", "09:00");
            v.put("workdayEndLocal", "18:00");
            v.put("minBlockMinutes", 45);
            v.put("touchPassthroughOutside", true);
        } else if ("redline_diff".equals(lk) || "redline_diff_lens".equals(lk)) {
            v.put("viewKind", "redline_diff_lens");
            v.put("title", title);
            v.put("semanticMode", "word_track_changes");
            v.put("insertionStyle", "double_underline_bold");
            v.put("deletionStyle", "strikethrough_os400");
            v.put("touchPassthroughOutside", true);
        } else {
            v.put("viewKind", "decision_card");
            v.put("title", title);
            v.put("maxBullets", Math.max(2, Math.min(5, cfg.optInt("maxBullets", 3))));
            v.put("extractDecisionAsk", true);
            v.put("suggestDraftReplies", true);
            v.put("touchPassthroughOutside", true);
        }
        return v;
    }

    private static JSONObject buildV2MicroApplet(ShortcutSlot slot) throws JSONException {
        JSONObject cfg = slot.shim.getConfig();
        JSONObject app = new JSONObject();
        app.put("appletId", sanitizeSchemaId(cfg.optString("appletId", slot.id)));
        app.put("title", truncate(cfg.optString("title", slot.label), 48));
        app.put("runtimeGate", "v2_bounded_card");
        app.put("touchPassthroughOutside", true);
        app.put("sandboxBudget", new JSONObject()
                .put("forbidEval", true)
                .put("forbidBytecodeAndWebView", true)
                .put("forbidFullScreenTouchHijack", true)
                .put("forbidDirectNetwork", true)
                .put("humanTriggeredWritesOnly", true)
                .put("maxStateVars", SolShimVerifier.MAX_APPLET_STATE_VARS)
                .put("maxWidgets", SolShimVerifier.MAX_APPLET_WIDGETS)
                .put("maxReducerDurationMs", SolShimVerifier.MAX_APPLET_STEP_MS)
                .put("maxCardWidthDp", Math.min(340, cfg.optInt("maxWidthDp", 336)))
                .put("maxCardHeightDp", Math.min(280, cfg.optInt("maxHeightDp", 268))));

        JSONObject state = cfg.optJSONObject("state");
        if (state == null || state.length() == 0) {
            state = new JSONObject().put("count", 0).put("active", false);
        }
        app.put("state", state);

        JSONObject defaultReducer = new JSONObject().put("op", "toggle").put("targetVar", "active");
        JSONObject defaultAction = new JSONObject()
                .put("id", "toggle_state")
                .put("label", "Toggle")
                .put("reducers", new JSONArray().put(defaultReducer));
        app.put("actions", new JSONArray().put(defaultAction));

        JSONObject defaultWidget = new JSONObject()
                .put("id", "main_metric")
                .put("type", "metric")
                .put("label", truncate(slot.label, 32));
        app.put("widgets", new JSONArray().put(defaultWidget));
        return app;
    }

    private static JSONObject buildV2OutputPipe(ShortcutSlot slot, String pkg) throws JSONException {
        JSONObject cfg = slot.shim.getConfig();
        String pipeId = sanitizeSchemaId(cfg.optString("pipeId", slot.id));
        JSONObject pipe = new JSONObject();
        pipe.put("pipeId", pipeId);
        pipe.put("name", truncate(cfg.optString("title", slot.label), 64));
        pipe.put("sourceAdapter", new JSONObject()
                .put("kind", "semantic_screen_reader")
                .put("taintLabel", "screen_a11y_text")
                .put("sourcePackages", new JSONArray().put(pkg)));

        String entitySchema = pipeId.contains("anki") ? "cloze_flashcard"
                : (pipeId.contains("calendar") ? "calendar_event_block" : "todoist_task_batch");
        JSONObject field = new JSONObject()
                .put("key", "content")
                .put("label", "Extracted Text")
                .put("required", true)
                .put("editableInStaging", true);
        pipe.put("entityExtractor", new JSONObject()
                .put("mode", "hybrid_with_consent")
                .put("entitySchema", entitySchema)
                .put("redactPiiBeforeCloud", true)
                .put("fields", new JSONArray().put(field)));

        pipe.put("consentPolicy", new JSONObject()
                .put("mode", "visual_staging_preview")
                .put("allowFieldEditBeforeSend", true)
                .put("requireUndoHandle", true)
                .put("recordInPipeHistory", true));

        JSONArray rawSinks = cfg.optJSONArray("sinks");
        if (rawSinks == null) rawSinks = cfg.optJSONArray("targetSinks");
        JSONArray sinkObjects = new JSONArray();
        if (rawSinks != null) {
            for (int i = 0; i < rawSinks.length() && sinkObjects.length() < 4; i++) {
                String raw = rawSinks.optString(i, "");
                if (!raw.isEmpty()) {
                    sinkObjects.put(makeV2SinkObject(raw));
                }
            }
        }
        if (sinkObjects.length() == 0) {
            sinkObjects.put(makeV2SinkObject("memory_vault"));
        }
        pipe.put("sinks", sinkObjects);
        return pipe;
    }

    private static JSONObject makeV2SinkObject(String rawSink) throws JSONException {
        String kind = mapToV2SinkKind(rawSink);
        String sinkId = sanitizeKey("sink_" + rawSink);
        String rollback = "memory_vault".equals(kind) ? "revert_memory_revision"
                : ("todoist_api_v1".equals(kind) ? "delete_created_record" : "archive_local_entry");
        return new JSONObject()
                .put("sinkId", sinkId)
                .put("kind", kind)
                .put("payloadMapping", new JSONObject().put("text", "{{content}}"))
                .put("fallbackKind", "local_outbox_and_share")
                .put("rollbackStrategy", rollback);
    }

    private static String mapToV2SinkKind(String rawSink) {
        String s = rawSink != null ? rawSink.trim().toLowerCase(Locale.US) : "";
        if ("anki".equals(s) || "anki_intent".equals(s)) return "anki_intent";
        if ("todoist".equals(s) || "todoist_api_v1".equals(s)) return "todoist_api_v1";
        if ("calendar".equals(s) || "calendar_contract_intent".equals(s)) return "calendar_contract_intent";
        if ("markdown_vault".equals(s)) return "markdown_vault";
        if ("clipboard".equals(s) || "clipboard_ttl".equals(s)) return "clipboard_ttl";
        return "memory_vault";
    }

    private static boolean jsonArrayHasString(JSONArray arr, String val) {
        for (int i = 0; i < arr.length(); i++) {
            if (val.equals(arr.optString(i, ""))) return true;
        }
        return false;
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
            ui.put("position", canonicalOverlayPosition(cfg.optString("position", "top_pill")));
            ui.put("mode", canonicalOverlayMode(cfg.optString("mode", "pomodoro")));
            ui.put("labelPrefix", truncate(cfg.optString("labelPrefix", slot.label), 32));
            if (cfg.has("durationMinutes")) {
                ui.put("durationMinutes", Math.max(1, Math.min(240, cfg.optInt("durationMinutes", 25))));
            }
            if (cfg.has("warnRemainingMinutes")) {
                ui.put("warnRemainingMinutes", Math.max(1, Math.min(60, cfg.optInt("warnRemainingMinutes", 5))));
            }
            ui.put("showControls", cfg.optBoolean("showControls", true));
            ui.put("touchPassthroughOutside", true);
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else if (ShimSpec.TYPE_FLOATING_DRAWER.equals(type)) {
            ui.put("primitive", "floating_drawer");
            ui.put("drawerKind", canonicalDrawerKind(cfg.optString("drawerKind", "meeting_notes")));
            ui.put("anchor", canonicalDrawerAnchor(cfg.optString("anchor", "bottom")));
            ui.put("title", truncate(cfg.optString("title", slot.label), 48));
            if (cfg.has("placeholder")) ui.put("placeholder", truncate(cfg.optString("placeholder", ""), 96));
            if (cfg.optJSONArray("presets") != null) ui.put("presets", cfg.optJSONArray("presets"));
            ui.put("persistKey", sanitizeKey(cfg.optString("persistKey", "solos_drawer_" + slot.id)));
            ui.put("allowStylusInk", cfg.optBoolean("allowStylusInk", cfg.optBoolean("allowDraw", false)));
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else if (ShimSpec.TYPE_FOCUS_MASK.equals(type)) {
            ui.put("primitive", "focus_mask");
            ui.put("maskKind", canonicalMaskKind(cfg.optString("maskKind", "dim_veil")));
            ui.put("maskRegion", canonicalMaskRegion(cfg.optString("maskRegion", "full")));
            ui.put("fillToken", mapHexToToken(cfg.optString("color", "#1A1A1A")));
            ui.put("opacity", Math.max(0.05, Math.min(1.0, cfg.optDouble("opacity", 0.55))));
            if (cfg.has("headline")) ui.put("headline", truncate(cfg.optString("headline", ""), 64));
            if (cfg.has("subtext")) ui.put("subtext", truncate(cfg.optString("subtext", ""), 96));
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
            ui.put("summaryBadge", truncate(cfg.optString("summaryBadge", slot.label), 32));
            ui.put("rollbackOnDisable", cfg.optBoolean("rollbackOnDisable", true));
            JSONArray rawSteps = cfg.optJSONArray("steps");
            JSONArray safeSteps = new JSONArray();
            if (rawSteps != null) {
                for (int i = 0; i < rawSteps.length(); i++) {
                    JSONObject st = rawSteps.optJSONObject(i);
                    if (st == null) continue;
                    String op = canonicalMacroOp(st.optString("op", "toast"));
                    JSONObject params = st.optJSONObject("params");
                    safeSteps.put(new JSONObject()
                            .put("op", op)
                            .put("params", params != null ? new JSONObject(params.toString()) : new JSONObject()));
                }
            }
            if (safeSteps.length() == 0) {
                safeSteps.put(new JSONObject()
                        .put("op", "toast")
                        .put("params", new JSONObject().put("message", slot.label + " activated")));
            }
            ui.put("steps", safeSteps);
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else if (ShimSpec.TYPE_VOICE_COMMANDER.equals(type)) {
            ui.put("primitive", "voice_commander");
            ui.put("pillar", ShimSpec.PILLAR_INPUT);
            ui.put("modality", cfg.optString("modality", "voice"));
            ui.put("title", truncate(cfg.optString("title", slot.label), 48));
            if (cfg.has("presetTranscript")) ui.put("presetTranscript", cfg.optString("presetTranscript", ""));
            ui.put("visualStaging", cfg.optBoolean("visualStaging", true));
            ui.put("allowUndo", cfg.optBoolean("allowUndo", true));
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else if (ShimSpec.TYPE_VIEW_TRANSFORM.equals(type)) {
            ui.put("primitive", "view_transform");
            ui.put("pillar", ShimSpec.PILLAR_VIEW);
            ui.put("lensKind", cfg.optString("lensKind", "decision_card"));
            ui.put("title", truncate(cfg.optString("title", slot.label), 48));
            if (cfg.has("maxBullets")) ui.put("maxBullets", cfg.optInt("maxBullets", 3));
            if (cfg.has("contactHint")) ui.put("contactHint", cfg.optString("contactHint", ""));
            if (cfg.optJSONObject("boundsPct") != null) ui.put("boundsPct", cfg.optJSONObject("boundsPct"));
            ui.put("respectFlagSecure", true);
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else if (ShimSpec.TYPE_MICRO_APPLET.equals(type)) {
            ui.put("primitive", "micro_applet");
            ui.put("pillar", ShimSpec.PILLAR_APPLET);
            ui.put("appletId", cfg.optString("appletId", sanitizeKey(slot.id)));
            ui.put("title", truncate(cfg.optString("title", slot.label), 48));
            ui.put("sandboxBudget", new JSONObject()
                    .put("allowEval", false)
                    .put("maxStateVars", SolShimVerifier.MAX_APPLET_STATE_VARS)
                    .put("maxWidgets", SolShimVerifier.MAX_APPLET_WIDGETS)
                    .put("maxStepMs", SolShimVerifier.MAX_APPLET_STEP_MS));
            if (cfg.optJSONObject("state") != null) ui.put("state", cfg.optJSONObject("state"));
            if (cfg.optJSONArray("widgets") != null) ui.put("widgets", cfg.optJSONArray("widgets"));
            if (cfg.optJSONObject("boundsPct") != null) ui.put("boundsPct", cfg.optJSONObject("boundsPct"));
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else if (ShimSpec.TYPE_CROSS_APP_PIPE.equals(type)) {
            ui.put("primitive", "cross_app_pipe");
            ui.put("pillar", ShimSpec.PILLAR_PIPE);
            ui.put("pipeId", cfg.optString("pipeId", sanitizeKey(slot.id)));
            ui.put("title", truncate(cfg.optString("title", slot.label), 48));
            if (cfg.has("sourceApp")) ui.put("sourceApp", cfg.optString("sourceApp", ""));
            if (cfg.has("sourcePackage")) ui.put("sourcePackage", cfg.optString("sourcePackage", ""));
            if (cfg.optJSONArray("sinks") != null) ui.put("sinks", cfg.optJSONArray("sinks"));
            ui.put("requiresConsent", cfg.optBoolean("requiresConsent", true));
            ui.put("visualStaging", cfg.optBoolean("visualStaging", true));
            if (liveControls.length() > 0) ui.put("liveControls", liveControls);

        } else {
            // quick_action
            ui.put("primitive", "quick_action");
            ui.put("actionKind", canonicalActionKind(cfg.optString("actionKind", "android_intent")));
            if (cfg.has("intentAction")) ui.put("intentAction", cfg.optString("intentAction", ""));
            String uri = cfg.optString("intentUri", "");
            if (!uri.isEmpty() && SolShimVerifier.isUriAllowed(uri)) {
                ui.put("intentUri", uri);
            }
            if (cfg.has("feedbackToast")) ui.put("feedbackToast", truncate(cfg.optString("feedbackToast", ""), 96));
            if (cfg.has("persistKey")) ui.put("persistKey", sanitizeKey(cfg.optString("persistKey", "")));
        }
        return ui;
    }

    /** Decodes a canonical solshim/2.0 document into a ShortcutSlot. */
    public static ShortcutSlot fromSolShimV2(JSONObject solshim) throws JSONException {
        return fromSolShimV1(solshim);
    }

    /** Decodes a canonical solshim/1.0 OR solshim/2.0 JSON document (or legacy ContextualTile JSON) into a ShortcutSlot. */
    public static ShortcutSlot fromSolShimV1(JSONObject solshim) throws JSONException {
        if (solshim == null) {
            throw new JSONException("solshim JSON is null");
        }
        if (solshim.has("shim") && !solshim.has("ui") && !solshim.has("inputs")
                && !solshim.has("views") && !solshim.has("microApplet") && !solshim.has("outputPipes")) {
            return SolShimVerifier.verifyAndSanitize(normalizeSlot(ShortcutSlot.fromJson(solshim)));
        }
        JSONObject meta = solshim.getJSONObject("metadata");
        JSONObject lifecycle = solshim.optJSONObject("lifecycle");

        // Handle canonical solshim/2.0 pillar payloads when top-level "ui" is omitted
        if (!solshim.has("ui")) {
            return decodeV2PillarPayload(solshim, meta, lifecycle);
        }

        JSONObject ui = solshim.getJSONObject("ui");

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

        String pillar = meta.optString("pillar", solshim.optString("pillar",
                ui.optString("pillar", ShimSpec.defaultPillarForType(type))));
        ShimSpec spec = new ShimSpec(type, pillar, surface, passthrough, cfg);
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

    /**
     * Decodes ALL pillars present in a multi-pillar solshim/2.0 document (e.g., Word Redline View Lens
     * paired with a Contract Obligations Cross-App Pipe) so secondary pillars are never dropped!
     */
    public static List<ShortcutSlot> fromSolShimV2All(JSONObject solshim) throws JSONException {
        if (solshim == null) {
            throw new JSONException("solshim JSON is null");
        }
        java.util.ArrayList<ShortcutSlot> out = new java.util.ArrayList<>();
        if (solshim.has("ui")) {
            out.add(fromSolShimV1(solshim));
            // Do NOT short-circuit when v2 pillar keys (views/inputs/microApplet/outputPipes) also exist!
            if (!solshim.has("views") && !solshim.has("inputs")
                    && !solshim.has("microApplet") && !solshim.has("outputPipes")) {
                return out;
            }
        }
        JSONObject meta = solshim.getJSONObject("metadata");
        JSONObject lifecycle = solshim.optJSONObject("lifecycle");
        JSONObject sp = solshim.optJSONObject("spatialPlacement");
        JSONObject boundsPct = sp != null ? sp.optJSONObject("boundsPct") : null;

        JSONArray views = solshim.optJSONArray("views");
        if (views != null) {
            for (int i = 0; i < views.length(); i++) {
                out.add(decodeSingleV2View(views.getJSONObject(i), meta, lifecycle, boundsPct, i));
            }
        }
        JSONArray inputs = solshim.optJSONArray("inputs");
        if (inputs != null) {
            for (int i = 0; i < inputs.length(); i++) {
                out.add(decodeSingleV2Input(inputs.getJSONObject(i), meta, lifecycle, boundsPct, i));
            }
        }
        JSONObject ma = solshim.optJSONObject("microApplet");
        if (ma != null) {
            out.add(decodeSingleV2Applet(ma, meta, lifecycle, boundsPct));
        }
        JSONArray pipes = solshim.optJSONArray("outputPipes");
        if (pipes != null) {
            for (int i = 0; i < pipes.length(); i++) {
                out.add(decodeSingleV2Pipe(pipes.getJSONObject(i), meta, lifecycle, boundsPct, i));
            }
        }
        if (out.isEmpty()) {
            throw new JSONException("solshim/2.0 document has no ui, inputs, views, microApplet, or outputPipes");
        }
        return out;
    }

    private static ShortcutSlot decodeV2PillarPayload(
            JSONObject solshim, JSONObject meta, JSONObject lifecycle) throws JSONException {
        List<ShortcutSlot> all = fromSolShimV2All(solshim);
        ShortcutSlot primary = all.get(0);
        if (all.size() > 1) {
            JSONArray secondary = new JSONArray();
            for (int i = 1; i < all.size(); i++) {
                secondary.put(all.get(i).toJson());
            }
            primary = primary.withParam("secondaryPillars", secondary);
        }
        return primary;
    }

    private static ShortcutSlot decodeSingleV2Input(
            JSONObject inp, JSONObject meta, JSONObject lifecycle, JSONObject boundsPct, int idx)
            throws JSONException {
        String mod = inp.optString("modality", "voice_commander");
        String type = "ink_checklist_modal".equals(mod) ? ShimSpec.TYPE_INK_CHECKLIST_MODAL : ShimSpec.TYPE_VOICE_COMMANDER;
        JSONObject cfg = new JSONObject();
        if (boundsPct != null) cfg.put("boundsPct", boundsPct);
        cfg.put("modality", "spatial_lasso".equals(mod) ? "spatial_lasso" : "voice");
        cfg.put("title", inp.optString("title", meta.optString("name", "Voice Commander")));
        cfg.put("visualStaging", true);
        cfg.put("allowUndo", true);
        return buildDecodedV2Slot(meta, lifecycle, type, ShimSpec.PILLAR_INPUT, cfg, idx == 0 ? "" : "_in" + idx);
    }

    private static ShortcutSlot decodeSingleV2View(
            JSONObject vw, JSONObject meta, JSONObject lifecycle, JSONObject boundsPct, int idx)
            throws JSONException {
        JSONObject cfg = new JSONObject();
        if (boundsPct != null) cfg.put("boundsPct", boundsPct);
        cfg.put("lensKind", vw.optString("viewKind", "decision_card"));
        cfg.put("title", vw.optString("title", meta.optString("name", "View Lens")));
        if (vw.has("maxBullets")) cfg.put("maxBullets", vw.optInt("maxBullets", 3));
        cfg.put("respectFlagSecure", true);
        return buildDecodedV2Slot(meta, lifecycle, ShimSpec.TYPE_VIEW_TRANSFORM, ShimSpec.PILLAR_VIEW, cfg,
                idx == 0 ? "" : "_view" + idx);
    }

    private static ShortcutSlot decodeSingleV2Applet(
            JSONObject ma, JSONObject meta, JSONObject lifecycle, JSONObject boundsPct)
            throws JSONException {
        JSONObject cfg = new JSONObject();
        if (boundsPct != null) cfg.put("boundsPct", boundsPct);
        cfg.put("appletId", ma.optString("appletId", meta.optString("id", "custom_applet")));
        cfg.put("title", ma.optString("title", meta.optString("name", "MicroApplet")));
        cfg.put("allowEval", false);
        if (ma.optJSONObject("state") != null) cfg.put("state", ma.optJSONObject("state"));
        if (ma.optJSONArray("widgets") != null) cfg.put("widgets", ma.optJSONArray("widgets"));
        if (ma.optJSONArray("actions") != null) cfg.put("actions", ma.optJSONArray("actions"));
        return buildDecodedV2Slot(meta, lifecycle, ShimSpec.TYPE_MICRO_APPLET, ShimSpec.PILLAR_APPLET, cfg, "");
    }

    private static ShortcutSlot decodeSingleV2Pipe(
            JSONObject op, JSONObject meta, JSONObject lifecycle, JSONObject boundsPct, int idx)
            throws JSONException {
        JSONObject cfg = new JSONObject();
        if (boundsPct != null) cfg.put("boundsPct", boundsPct);
        cfg.put("pipeId", op.optString("pipeId", meta.optString("id", "custom_pipe")));
        cfg.put("title", op.optString("name", meta.optString("name", "Cross-App Pipe")));
        cfg.put("requiresConsent", true);
        cfg.put("visualStaging", true);
        JSONArray sinksArr = op.optJSONArray("sinks");
        JSONArray simpleSinks = new JSONArray();
        if (sinksArr != null) {
            for (int i = 0; i < sinksArr.length(); i++) {
                JSONObject sObj = sinksArr.optJSONObject(i);
                String k = sObj != null ? sObj.optString("kind", "") : sinksArr.optString(i, "");
                if (k.startsWith("anki")) simpleSinks.put("anki");
                else if (k.startsWith("todoist")) simpleSinks.put("todoist");
                else if (k.startsWith("calendar")) simpleSinks.put("calendar");
                else if (k.startsWith("markdown")) simpleSinks.put("markdown_vault");
                else if (k.startsWith("clipboard")) simpleSinks.put("clipboard");
                else if (!k.isEmpty()) simpleSinks.put("memory_vault");
            }
        }
        cfg.put("sinks", simpleSinks);
        return buildDecodedV2Slot(meta, lifecycle, ShimSpec.TYPE_CROSS_APP_PIPE, ShimSpec.PILLAR_PIPE, cfg,
                idx == 0 ? "" : "_pipe" + idx);
    }

    private static ShortcutSlot buildDecodedV2Slot(
            JSONObject meta, JSONObject lifecycle, String type, String pillar, JSONObject cfg, String idSuffix)
            throws JSONException {
        String provenance = meta.optString("provenance", "ai_synthesized");
        String source = ("ai_synthesized".equals(provenance) || "ai".equals(provenance))
                ? ShortcutSlot.SOURCE_AI
                : ("alternate".equals(provenance) ? ShortcutSlot.SOURCE_ALTERNATE : ShortcutSlot.SOURCE_PRESET);
        String label = meta.optString("shortLabel", meta.optString("name", "AI Shim"));
        boolean toggleable = lifecycle != null
                ? lifecycle.optBoolean("toggleable", !ShimSpec.TYPE_CROSS_APP_PIPE.equals(type))
                : !ShimSpec.TYPE_CROSS_APP_PIPE.equals(type);
        ShimSpec spec = new ShimSpec(type, pillar, ShimSpec.defaultSurfaceForType(type), false, cfg);
        ShortcutSlot slot = new ShortcutSlot(
                meta.getString("id") + idSuffix, label, meta.optString("subtitle", ""),
                meta.optString("icon", "sparkles"), meta.optString("description", ""),
                meta.optBoolean("featured", false), toggleable, false, source, spec);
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
        } else if (ShimSpec.TYPE_VOICE_COMMANDER.equals(type)) {
            cfg.put("modality", ui.optString("modality", "voice"));
            cfg.put("title", ui.optString("title", "Voice Commander"));
            if (ui.has("presetTranscript")) cfg.put("presetTranscript", ui.optString("presetTranscript", ""));
            cfg.put("visualStaging", ui.optBoolean("visualStaging", true));
            cfg.put("allowUndo", ui.optBoolean("allowUndo", true));
        } else if (ShimSpec.TYPE_VIEW_TRANSFORM.equals(type)) {
            cfg.put("lensKind", ui.optString("lensKind", "decision_card"));
            cfg.put("title", ui.optString("title", "View Lens"));
            if (ui.has("maxBullets")) cfg.put("maxBullets", ui.optInt("maxBullets", 3));
            if (ui.has("contactHint")) cfg.put("contactHint", ui.optString("contactHint", ""));
            if (ui.optJSONObject("boundsPct") != null) cfg.put("boundsPct", ui.optJSONObject("boundsPct"));
            cfg.put("respectFlagSecure", true);
        } else if (ShimSpec.TYPE_MICRO_APPLET.equals(type)) {
            cfg.put("appletId", ui.optString("appletId", "custom_applet"));
            cfg.put("title", ui.optString("title", "MicroApplet"));
            cfg.put("allowEval", false);
            if (ui.optJSONObject("state") != null) cfg.put("state", ui.optJSONObject("state"));
            if (ui.optJSONArray("widgets") != null) cfg.put("widgets", ui.optJSONArray("widgets"));
            if (ui.optJSONObject("boundsPct") != null) cfg.put("boundsPct", ui.optJSONObject("boundsPct"));
        } else if (ShimSpec.TYPE_CROSS_APP_PIPE.equals(type)) {
            cfg.put("pipeId", ui.optString("pipeId", "custom_pipe"));
            cfg.put("title", ui.optString("title", "Cross-App Pipe"));
            if (ui.has("sourceApp")) cfg.put("sourceApp", ui.optString("sourceApp", ""));
            if (ui.has("sourcePackage")) cfg.put("sourcePackage", ui.optString("sourcePackage", ""));
            if (ui.optJSONArray("sinks") != null) cfg.put("sinks", ui.optJSONArray("sinks"));
            cfg.put("requiresConsent", ui.optBoolean("requiresConsent", true));
            cfg.put("visualStaging", ui.optBoolean("visualStaging", true));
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
            } else if (ShimSpec.TYPE_VOICE_COMMANDER.equals(type)) {
                controls.put(makeToggleControl("ui.allowUndo", "1-Tap Undo", unlockedOnImport));
            } else if (ShimSpec.TYPE_VIEW_TRANSFORM.equals(type)) {
                if ("decision_card".equals(spec.getString("lensKind", ""))) {
                    controls.put(makeRangeControl("ui.maxBullets", "Bullet Count", 2, 5, 1, "", unlockedOnImport));
                }
            } else if (ShimSpec.TYPE_MICRO_APPLET.equals(type)) {
                controls.put(makeRangeControl("ui.maxWidthDp", "Card Width", 220, 340, 20, "dp", unlockedOnImport));
                controls.put(makeRangeControl("ui.maxHeightDp", "Card Height", 160, 280, 20, "dp", unlockedOnImport));
            } else if (ShimSpec.TYPE_CROSS_APP_PIPE.equals(type)) {
                // [P1-SEC-8] Security invariants (visualStaging, requiresConsent, respectFlagSecure) are non-disableable!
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

    private static String canonicalOverlayPosition(String raw) {
        if ("bottom_pill".equals(raw) || "bottom_bar".equals(raw)) return "bottom_pill";
        if ("top_left_pill".equals(raw) || "top_right_pill".equals(raw) || "top_pill".equals(raw)) return raw;
        return "top_pill";
    }

    private static String canonicalOverlayMode(String raw) {
        if ("call_timer".equals(raw) || "pomodoro".equals(raw) || "reading_pacer".equals(raw)
                || "meeting_countdown".equals(raw) || "card_pace".equals(raw)
                || "sleep_fade".equals(raw) || "sleep_timer".equals(raw)
                || "daily_goal".equals(raw) || "podcast_controls".equals(raw)
                || "custom_hud".equals(raw)) {
            return raw;
        }
        return "pomodoro";
    }

    private static String canonicalDrawerKind(String raw) {
        if ("meeting_notes".equals(raw) || "quick_task".equals(raw) || "quick_reply".equals(raw)
                || "quote_clipper".equals(raw) || "prompt_library".equals(raw)
                || "prompt_templates".equals(raw) || "agenda_peek".equals(raw)
                || "anki_cloze_builder".equals(raw) || "card_scratchpad".equals(raw)
                || "scratchpad".equals(raw)) {
            return raw;
        }
        if ("inbox_reply_snippets".equals(raw)) return "quick_reply";
        if ("ink_recall_scratchpad".equals(raw)) return "card_scratchpad";
        return "scratchpad";
    }

    private static String canonicalDrawerAnchor(String raw) {
        if ("bottom".equals(raw) || "right".equals(raw) || "left".equals(raw) || "top".equals(raw)) return raw;
        return "bottom";
    }

    private static String canonicalMaskKind(String raw) {
        if ("dim_veil".equals(raw) || "peripheral_dim".equals(raw) || "reading_ruler".equals(raw)
                || "distraction_blinder".equals(raw) || "privacy_curtain".equals(raw)
                || "hide_self_view".equals(raw) || "hide_sidebar".equals(raw)
                || "answer_reveal_mask".equals(raw) || "paper_mat".equals(raw)) {
            return raw;
        }
        return "dim_veil";
    }

    private static String canonicalMaskRegion(String raw) {
        if ("full".equals(raw) || "top_half".equals(raw) || "bottom_half".equals(raw)
                || "bottom_third".equals(raw) || "center_band".equals(raw)
                || "bottom_right_pip".equals(raw) || "peripheral_vignette".equals(raw)
                || "peripheral_edges".equals(raw) || "top_and_bottom_chrome".equals(raw)
                || "top_toolbar".equals(raw) || "bottom_nav_bar".equals(raw)
                || "feed_below_fold".equals(raw) || "custom_rect".equals(raw)) {
            return raw;
        }
        if ("top_bottom_chrome".equals(raw)) return "top_and_bottom_chrome";
        if ("top_ribbon".equals(raw)) return "top_toolbar";
        if ("lower_backlog".equals(raw)) return "bottom_half";
        if ("recommendations_feed".equals(raw)) return "feed_below_fold";
        return "custom_rect";
    }

    private static String canonicalMacroOp(String raw) {
        if ("set_system_setting".equals(raw) || "set_display".equals(raw) || "activate_ui".equals(raw)
                || "activate_shim".equals(raw) || "deactivate_ui".equals(raw)
                || "read_a11y_node".equals(raw) || "read_semantic_screen".equals(raw)
                || "dispatch_a11y_action".equals(raw) || "clipboard_copy".equals(raw)
                || "clipboard_read".equals(raw) || "media_control".equals(raw)
                || "volume_fade".equals(raw) || "notification_filter".equals(raw)
                || "launch_intent".equals(raw) || "store_kv_append".equals(raw)
                || "memory_vault_query".equals(raw) || "memory_vault_append".equals(raw)
                || "run_output_pipe".equals(raw) || "transform_template".equals(raw)
                || "delay_ms".equals(raw) || "toast".equals(raw)) {
            return raw;
        }
        if ("set_media_volume".equals(raw)) return "volume_fade";
        return "toast";
    }

    private static String canonicalActionKind(String raw) {
        if ("android_intent".equals(raw) || "voice_capture".equals(raw) || "media_action".equals(raw)
                || "timestamp_bookmark".equals(raw) || "clipboard_capture".equals(raw)) {
            return raw;
        }
        if ("media_control".equals(raw) || "media_seek_delta".equals(raw)) return "media_action";
        return "android_intent";
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        String t = s.trim();
        return t.length() <= max ? t : t.substring(0, max).trim();
    }
}

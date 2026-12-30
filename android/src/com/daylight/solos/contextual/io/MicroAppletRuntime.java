package com.daylight.solos.contextual.io;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.shade.SolTheme;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pillar 3: Bounded-Card MicroApplet Sandbox Runtime for Sol:OS (Daylight DC1).
 *
 * Breaks through the Malleability Ceiling by letting Daylight AI compile plain-English user
 * requests into genuinely new, stateful, interactive functionality over any 3rd-party app —
 * strictly confined to a deterministic declarative state machine with:
 *   - ZERO raw eval() / script / WebView / DexClassLoader execution
 *   - ZERO full-screen touch hijack (strictly bounded card <= 340dp x 280dp, FLAG_NOT_TOUCH_MODAL)
 *   - ZERO raw network or arbitrary Android Intent access (strict allowlisted Host Bridge Intents)
 *   - Hard resource budgets: max 20 state vars, max 32 widgets, max 32 actions, max 8 ops/action,
 *     max 32 history points, max 100ms reducer execution time
 *   - Strict Sol:OS 8-bit grayscale tokens (--os-0..--os-1000) for DC1 LivePaper 60-120Hz LCD
 *     with ZERO EPD / E-Ink workarounds
 *
 * Ships 4 flagship built-in presets:
 *   1. spotify_ab_looper       — Spotify A-B Practice Section Looper & Tempo Trainer
 *   2. anki_hesitation_coach   — Anki Hesitation-Time Sparkline & Leech Coach
 *   3. zoom_coaching_agenda    — Zoom Live Coaching Agenda & Action-Item Card
 *   4. chatgpt_framing_board   — ChatGPT Framing Comparator & Prompt Pinboard
 *
 * Pure-Java model classes (MicroAppletSpec, SandboxBudget, ValidationResult, ActionReducer,
 * AppletInstance) work headlessly on host JVM without Android Framework views for unit testing.
 */
public final class MicroAppletRuntime {

    private static final String TAG = "SolMicroApplet";

    // Flagship built-in preset IDs
    public static final String PRESET_SPOTIFY_AB_LOOPER = "spotify_ab_looper";
    public static final String PRESET_ANKI_HESITATION_COACH = "anki_hesitation_coach";
    public static final String PRESET_ZOOM_COACHING_AGENDA = "zoom_coaching_agenda";
    public static final String PRESET_CHATGPT_FRAMING_BOARD = "chatgpt_framing_board";

    // Hard Sandbox Ceilings (non-negotiable)
    public static final int MAX_STATE_VARS = 20;
    public static final int MAX_WIDGETS = 32;
    public static final int MAX_ACTIONS = 32;
    public static final int MAX_OPS_PER_ACTION = 8;
    public static final int MAX_HISTORY_LENGTH = 32;
    public static final int MAX_CHECKLIST_ITEMS = 12;
    public static final int MAX_STRING_LENGTH = 280;
    public static final long MAX_REDUCER_MS = 100L;
    public static final int MAX_CARD_WIDTH_DP = 340;
    public static final int MAX_CARD_HEIGHT_DP = 280;
    public static final int MIN_CARD_WIDTH_DP = 200;
    public static final int MIN_CARD_HEIGHT_DP = 120;
    public static final int MIN_TICK_INTERVAL_MS = 500;

    public static final Set<String> ALLOWED_WIDGET_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "metric", "sparkline", "stepper", "slider",
                    "checklist", "segment_bar", "button_row")));

    public static final Set<String> ALLOWED_REDUCER_OPS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "set", "increment", "decrement", "toggle", "clamp",
                    "append_history", "reset", "emit_bridge")));

    public static final Set<String> ALLOWED_BRIDGE_INTENTS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "media.seek", "media.set_tempo", "media.play_pause",
                    "anki.synthesize_mnemonic", "anki.next_card",
                    "pipe.capture_todoist", "pipe.append_memory",
                    "chat.inject_prompt", "host.toast", "host.clipboard")));

    private static final Set<String> FORBIDDEN_TOKENS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "eval(", "new function", "javascript:", "<script",
                    "action_refresh_screen", "actionrefreshscreen", "epdwaveform",
                    "einkflash", "httpurlconnection", "runtime.getruntime",
                    "dexclassloader", "processbuilder")));

    public interface DismissCallback {
        void onAppletDismissed(String slotId, String appletId);
    }

    public interface BridgeHandler {
        void onBridgeIntent(String appletId, BridgeEmission emission);
    }

    // -------------------------------------------------------------------------
    // SandboxBudget
    // -------------------------------------------------------------------------

    public static final class SandboxBudget {
        public static final SandboxBudget DEFAULT = new SandboxBudget(
                MAX_STATE_VARS, MAX_WIDGETS, MAX_ACTIONS, MAX_OPS_PER_ACTION,
                MAX_HISTORY_LENGTH, MAX_REDUCER_MS, MAX_CARD_WIDTH_DP, MAX_CARD_HEIGHT_DP);

        public final int maxStateVars;
        public final int maxWidgets;
        public final int maxActions;
        public final int maxOpsPerAction;
        public final int maxHistoryLength;
        public final long maxReducerMs;
        public final int maxCardWidthDp;
        public final int maxCardHeightDp;
        public final boolean allowEval = false;
        public final boolean allowRawNetwork = false;
        public final boolean forbidExternalBridgesInTimers = true;
        public final String colorTokenPolicy = "solos_grayscale_strict";

        public SandboxBudget(
                int maxStateVars, int maxWidgets, int maxActions, int maxOpsPerAction,
                int maxHistoryLength, long maxReducerMs, int maxCardWidthDp, int maxCardHeightDp) {
            this.maxStateVars = Math.max(1, Math.min(MAX_STATE_VARS, maxStateVars));
            this.maxWidgets = Math.max(1, Math.min(MAX_WIDGETS, maxWidgets));
            this.maxActions = Math.max(1, Math.min(MAX_ACTIONS, maxActions));
            this.maxOpsPerAction = Math.max(1, Math.min(MAX_OPS_PER_ACTION, maxOpsPerAction));
            this.maxHistoryLength = Math.max(1, Math.min(MAX_HISTORY_LENGTH, maxHistoryLength));
            this.maxReducerMs = Math.max(5L, Math.min(MAX_REDUCER_MS, maxReducerMs));
            this.maxCardWidthDp = Math.max(MIN_CARD_WIDTH_DP, Math.min(MAX_CARD_WIDTH_DP, maxCardWidthDp));
            this.maxCardHeightDp = Math.max(MIN_CARD_HEIGHT_DP, Math.min(MAX_CARD_HEIGHT_DP, maxCardHeightDp));
        }

        public static SandboxBudget fromJson(JSONObject obj) {
            if (obj == null) return DEFAULT;
            return new SandboxBudget(
                    obj.optInt("maxStateVars", MAX_STATE_VARS),
                    obj.optInt("maxWidgets", MAX_WIDGETS),
                    obj.optInt("maxActions", MAX_ACTIONS),
                    obj.optInt("maxOpsPerAction", MAX_OPS_PER_ACTION),
                    obj.optInt("maxHistoryLength", MAX_HISTORY_LENGTH),
                    obj.optLong("maxReducerMs", MAX_REDUCER_MS),
                    obj.optInt("maxCardWidthDp", MAX_CARD_WIDTH_DP),
                    obj.optInt("maxCardHeightDp", MAX_CARD_HEIGHT_DP));
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("maxStateVars", maxStateVars);
            o.put("maxWidgets", maxWidgets);
            o.put("maxActions", maxActions);
            o.put("maxOpsPerAction", maxOpsPerAction);
            o.put("maxHistoryLength", maxHistoryLength);
            o.put("maxReducerMs", maxReducerMs);
            o.put("maxCardWidthDp", maxCardWidthDp);
            o.put("maxCardHeightDp", maxCardHeightDp);
            o.put("allowEval", false);
            o.put("allowRawNetwork", false);
            o.put("forbidExternalBridgesInTimers", true);
            o.put("colorTokenPolicy", colorTokenPolicy);
            return o;
        }
    }

    // -------------------------------------------------------------------------
    // ValidationResult & BridgeEmission & ReducerResult
    // -------------------------------------------------------------------------

    public static final class ValidationResult {
        public final boolean valid;
        public final List<String> errors;
        public final List<String> warnings;

        public ValidationResult(boolean valid, List<String> errors, List<String> warnings) {
            this.valid = valid;
            this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
            this.warnings = Collections.unmodifiableList(new ArrayList<>(warnings));
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("valid", valid);
            JSONArray eArr = new JSONArray();
            for (String e : errors) eArr.put(e);
            JSONArray wArr = new JSONArray();
            for (String w : warnings) wArr.put(w);
            o.put("errors", eArr);
            o.put("warnings", wArr);
            return o;
        }
    }

    public static final class BridgeEmission {
        public final String intent;
        private final String payloadJson;

        public BridgeEmission(String intent, JSONObject payload) {
            this.intent = intent;
            this.payloadJson = payload != null ? payload.toString() : "{}";
        }

        public JSONObject getPayload() {
            try {
                return new JSONObject(payloadJson);
            } catch (JSONException e) {
                return new JSONObject();
            }
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("intent", intent);
            o.put("payload", getPayload());
            return o;
        }
    }

    public static final class ReducerResult {
        public final boolean ok;
        public final String error;
        public final long elapsedMicros;
        private final String nextStateJson;
        public final List<BridgeEmission> bridgeEmissions;

        public ReducerResult(
                boolean ok, String error, long elapsedMicros,
                JSONObject nextState, List<BridgeEmission> bridgeEmissions) {
            this.ok = ok;
            this.error = error;
            this.elapsedMicros = elapsedMicros;
            this.nextStateJson = nextState != null ? nextState.toString() : "{}";
            this.bridgeEmissions = bridgeEmissions != null
                    ? Collections.unmodifiableList(new ArrayList<>(bridgeEmissions))
                    : Collections.emptyList();
        }

        public JSONObject getNextState() {
            try {
                return new JSONObject(nextStateJson);
            } catch (JSONException e) {
                return new JSONObject();
            }
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("ok", ok);
            if (error != null) o.put("error", error);
            o.put("elapsedMicros", elapsedMicros);
            o.put("state", getNextState());
            JSONArray bArr = new JSONArray();
            for (BridgeEmission b : bridgeEmissions) bArr.put(b.toJson());
            o.put("bridgeEmissions", bArr);
            return o;
        }
    }

    // -------------------------------------------------------------------------
    // MicroAppletSpec (Immutable Declarative IR)
    // -------------------------------------------------------------------------

    public static final class MicroAppletSpec {
        public final String id;
        public final String appId;
        public final String packageName;
        public final String title;
        public final String subtitle;
        public final int cardWidthDp;
        public final int cardHeightDp;
        public final int tickIntervalMs;
        public final String tickAction;
        public final SandboxBudget budget;
        public final List<String> bridgeIntents;
        private final String stateSchemaJson;
        private final String computedJson;
        private final String widgetsJson;
        private final String actionsJson;

        public MicroAppletSpec(
                String id, String appId, String packageName,
                String title, String subtitle,
                int cardWidthDp, int cardHeightDp,
                int tickIntervalMs, String tickAction,
                SandboxBudget budget,
                JSONObject stateSchema,
                JSONObject computed,
                JSONArray widgets,
                JSONObject actions,
                List<String> bridgeIntents) {
            this.id = id != null && !id.trim().isEmpty() ? id.trim() : "custom_applet";
            this.appId = appId != null ? appId.trim() : "universal";
            this.packageName = packageName != null ? packageName.trim() : "";
            this.title = title != null && !title.trim().isEmpty() ? title.trim() : "Sol:OS Applet";
            this.subtitle = subtitle != null ? subtitle.trim() : "";
            this.budget = budget != null ? budget : SandboxBudget.DEFAULT;
            this.cardWidthDp = Math.max(MIN_CARD_WIDTH_DP,
                    Math.min(this.budget.maxCardWidthDp, cardWidthDp > 0 ? cardWidthDp : 320));
            this.cardHeightDp = Math.max(MIN_CARD_HEIGHT_DP,
                    Math.min(this.budget.maxCardHeightDp, cardHeightDp > 0 ? cardHeightDp : 256));
            this.tickIntervalMs = tickIntervalMs > 0 ? Math.max(MIN_TICK_INTERVAL_MS, tickIntervalMs) : 0;
            this.tickAction = tickAction != null ? tickAction.trim() : "";
            this.stateSchemaJson = stateSchema != null ? stateSchema.toString() : "{}";
            this.computedJson = computed != null ? computed.toString() : "{}";
            this.widgetsJson = widgets != null ? widgets.toString() : "[]";
            this.actionsJson = actions != null ? actions.toString() : "{}";
            this.bridgeIntents = bridgeIntents != null
                    ? Collections.unmodifiableList(new ArrayList<>(bridgeIntents))
                    : Collections.emptyList();
        }

        public JSONObject getStateSchema() {
            return parseObjectSafe(stateSchemaJson);
        }

        public JSONObject getComputedSchema() {
            return parseObjectSafe(computedJson);
        }

        public JSONArray getWidgets() {
            return parseArraySafe(widgetsJson);
        }

        public JSONObject getActions() {
            return parseObjectSafe(actionsJson);
        }

        public JSONObject createInitialState() {
            JSONObject schema = getStateSchema();
            JSONObject state = new JSONObject();
            Iterator<String> keys = schema.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                JSONObject def = schema.optJSONObject(k);
                if (def == null) continue;
                try {
                    String type = def.optString("type", "string");
                    Object init = def.opt("initial");
                    if ("number".equals(type)) {
                        double v = toDouble(init, 0.0);
                        state.put(k, clampNumber(v, def));
                    } else if ("boolean".equals(type)) {
                        state.put(k, toBoolean(init, false));
                    } else if ("history".equals(type)) {
                        JSONArray arr = new JSONArray();
                        if (init instanceof JSONArray) {
                            JSONArray src = (JSONArray) init;
                            int limit = Math.min(src.length(), budget.maxHistoryLength);
                            for (int i = 0; i < limit; i++) {
                                arr.put(toDouble(src.opt(i), 0.0));
                            }
                        }
                        state.put(k, arr);
                    } else if ("checklist".equals(type)) {
                        JSONArray arr = new JSONArray();
                        if (init instanceof JSONArray) {
                            JSONArray src = (JSONArray) init;
                            int limit = Math.min(src.length(), MAX_CHECKLIST_ITEMS);
                            for (int i = 0; i < limit; i++) {
                                JSONObject item = src.optJSONObject(i);
                                if (item != null) {
                                    arr.put(new JSONObject(item.toString()));
                                }
                            }
                        }
                        state.put(k, arr);
                    } else {
                        state.put(k, truncateString(init != null ? String.valueOf(init) : ""));
                    }
                } catch (JSONException ignored) {
                }
            }
            return state;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("schemaVersion", "solshim/2.0");
            o.put("id", id);
            o.put("appId", appId);
            o.put("packageName", packageName);
            o.put("title", title);
            o.put("subtitle", subtitle);
            o.put("sandboxBudget", budget.toJson());
            JSONObject bDp = new JSONObject();
            bDp.put("width", cardWidthDp);
            bDp.put("height", cardHeightDp);
            o.put("boundsDp", bDp);
            if (tickIntervalMs > 0 && !tickAction.isEmpty()) {
                o.put("tickIntervalMs", tickIntervalMs);
                o.put("tickAction", tickAction);
            }
            o.put("state", getStateSchema());
            o.put("computed", getComputedSchema());
            o.put("widgets", getWidgets());
            o.put("actions", getActions());
            JSONArray bi = new JSONArray();
            for (String intent : bridgeIntents) bi.put(intent);
            o.put("bridgeIntents", bi);
            return o;
        }

        public static MicroAppletSpec fromJson(JSONObject obj) throws JSONException {
            if (obj == null) throw new JSONException("MicroAppletSpec JSON is null");
            JSONObject root = obj.has("microApplet") && obj.optJSONObject("microApplet") != null
                    ? obj.optJSONObject("microApplet")
                    : obj;
            SandboxBudget budget = SandboxBudget.fromJson(root.optJSONObject("sandboxBudget"));
            JSONObject bounds = root.optJSONObject("boundsDp");
            int w = bounds != null ? bounds.optInt("width", 320) : root.optInt("cardWidthDp", 320);
            int h = bounds != null ? bounds.optInt("height", 256) : root.optInt("cardHeightDp", 256);
            List<String> bridges = new ArrayList<>();
            JSONArray bi = root.optJSONArray("bridgeIntents");
            if (bi != null) {
                for (int i = 0; i < bi.length(); i++) {
                    String s = bi.optString(i, "").trim();
                    if (!s.isEmpty()) bridges.add(s);
                }
            }
            return new MicroAppletSpec(
                    root.optString("id", "custom_applet"),
                    root.optString("appId", "universal"),
                    root.optString("packageName", ""),
                    root.optString("title", "Sol:OS Applet"),
                    root.optString("subtitle", ""),
                    w, h,
                    root.optInt("tickIntervalMs", 0),
                    root.optString("tickAction", ""),
                    budget,
                    root.optJSONObject("state"),
                    root.optJSONObject("computed"),
                    root.optJSONArray("widgets"),
                    root.optJSONObject("actions"),
                    bridges);
        }

        public static MicroAppletSpec fromShimSpec(ShimSpec shimSpec) throws JSONException {
            if (shimSpec == null) throw new JSONException("ShimSpec is null");
            JSONObject cfg = shimSpec.getConfig();
            if (cfg.has("microApplet") && cfg.optJSONObject("microApplet") != null) {
                return fromJson(cfg.optJSONObject("microApplet"));
            }
            if (cfg.has("widgets") && cfg.has("state")) {
                return fromJson(cfg);
            }
            String presetId = cfg.optString("presetId", cfg.optString("appletId", ""));
            if (!presetId.isEmpty()) {
                MicroAppletSpec preset = createPreset(presetId);
                if (preset != null) return preset;
            }
            String prompt = cfg.optString("prompt", "");
            if (!prompt.isEmpty()) {
                return synthesizeFromPrompt(prompt, cfg.optString("appId", ""));
            }
            return createPreset(PRESET_SPOTIFY_AB_LOOPER);
        }
    }

    // -------------------------------------------------------------------------
    // Static Validator (<5ms budget & safety gate)
    // -------------------------------------------------------------------------

    public static ValidationResult validateJson(JSONObject raw) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if (raw == null) {
            errors.add("MicroApplet JSON is null");
            return new ValidationResult(false, errors, warnings);
        }
        String rawLower = raw.toString().toLowerCase(Locale.US);
        for (String forbidden : FORBIDDEN_TOKENS) {
            if (rawLower.contains(forbidden)) {
                errors.add("Forbidden unsafe/EPD token detected: " + forbidden);
            }
        }
        JSONObject root = raw.has("microApplet") && raw.optJSONObject("microApplet") != null
                ? raw.optJSONObject("microApplet")
                : raw;
        JSONObject budgetObj = root.optJSONObject("sandboxBudget");
        if (budgetObj != null) {
            if (budgetObj.optBoolean("allowEval", false)) {
                errors.add("sandboxBudget.allowEval MUST be false");
            }
            if (budgetObj.optBoolean("allowRawNetwork", false)) {
                errors.add("sandboxBudget.allowRawNetwork MUST be false");
            }
            if (budgetObj.has("forbidExternalBridgesInTimers")
                    && !budgetObj.optBoolean("forbidExternalBridgesInTimers", true)) {
                errors.add("sandboxBudget.forbidExternalBridgesInTimers MUST be true");
            }
        }
        JSONObject bounds = root.optJSONObject("boundsDp");
        if (bounds != null) {
            int w = bounds.optInt("width", 320);
            int h = bounds.optInt("height", 256);
            if (w > MAX_CARD_WIDTH_DP || h > MAX_CARD_HEIGHT_DP) {
                warnings.add("Card bounds " + w + "x" + h + "dp exceed ceiling and will be clamped to <= "
                        + MAX_CARD_WIDTH_DP + "x" + MAX_CARD_HEIGHT_DP + "dp");
            }
        }
        try {
            MicroAppletSpec spec = MicroAppletSpec.fromJson(root);
            ValidationResult inner = validate(spec);
            errors.addAll(inner.errors);
            warnings.addAll(inner.warnings);
        } catch (JSONException e) {
            errors.add("Invalid MicroApplet JSON: " + e.getMessage());
        }
        return new ValidationResult(errors.isEmpty(), errors, warnings);
    }

    public static ValidationResult validate(MicroAppletSpec spec) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if (spec == null) {
            errors.add("MicroAppletSpec is null");
            return new ValidationResult(false, errors, warnings);
        }

        // 1. State variable count & types
        JSONObject stateSchema = spec.getStateSchema();
        int stateCount = stateSchema.length();
        if (stateCount > spec.budget.maxStateVars || stateCount > MAX_STATE_VARS) {
            errors.add("State variable budget exceeded: " + stateCount + " > " + MAX_STATE_VARS);
        }
        Set<String> declaredStateKeys = new HashSet<>();
        Iterator<String> sKeys = stateSchema.keys();
        while (sKeys.hasNext()) {
            String k = sKeys.next();
            declaredStateKeys.add(k);
            JSONObject def = stateSchema.optJSONObject(k);
            if (def == null) {
                errors.add("State variable '" + k + "' must be an object descriptor");
                continue;
            }
            String type = def.optString("type", "");
            if (!("number".equals(type) || "boolean".equals(type) || "string".equals(type)
                    || "history".equals(type) || "checklist".equals(type))) {
                errors.add("Unsupported state type '" + type + "' for variable '" + k + "'");
            }
            if ("history".equals(type)) {
                JSONArray init = def.optJSONArray("initial");
                if (init != null && init.length() > MAX_HISTORY_LENGTH) {
                    errors.add("History '" + k + "' exceeds max length " + MAX_HISTORY_LENGTH);
                }
            }
        }

        // 2. Declared bridge intents allowlist
        Set<String> declaredBridges = new HashSet<>();
        for (String intent : spec.bridgeIntents) {
            if (!ALLOWED_BRIDGE_INTENTS.contains(intent)) {
                errors.add("Disallowed host bridge intent: " + intent);
            } else {
                declaredBridges.add(intent);
            }
        }

        // 3. Widgets budget & closed primitive set
        JSONArray widgets = spec.getWidgets();
        if (widgets.length() == 0) {
            errors.add("MicroApplet must declare at least 1 widget");
        }
        if (widgets.length() > spec.budget.maxWidgets || widgets.length() > MAX_WIDGETS) {
            errors.add("Widget budget exceeded: " + widgets.length() + " > " + MAX_WIDGETS);
        }
        for (int i = 0; i < widgets.length(); i++) {
            JSONObject w = widgets.optJSONObject(i);
            if (w == null) {
                errors.add("Widget at index " + i + " is not an object");
                continue;
            }
            String wType = w.optString("type", "");
            if (!ALLOWED_WIDGET_TYPES.contains(wType)) {
                errors.add("Unsupported widget primitive '" + wType + "' at index " + i);
            }
            String stateKey = w.optString("stateKey", "");
            if (!stateKey.isEmpty() && !declaredStateKeys.contains(stateKey)) {
                errors.add("Widget[" + i + "] references undeclared stateKey '" + stateKey + "'");
            }
            String colorHex = w.optString("color", "");
            if (!colorHex.isEmpty() && !isGrayscaleHex(colorHex)) {
                errors.add("Widget[" + i + "] violates Sol:OS strict grayscale token policy: " + colorHex);
            }
        }

        // 4. Actions & deterministic reducer opcodes
        JSONObject actions = spec.getActions();
        if (actions.length() > spec.budget.maxActions || actions.length() > MAX_ACTIONS) {
            errors.add("Action count exceeded: " + actions.length() + " > " + MAX_ACTIONS);
        }
        Iterator<String> aKeys = actions.keys();
        while (aKeys.hasNext()) {
            String actionId = aKeys.next();
            JSONArray ops = actions.optJSONArray(actionId);
            if (ops == null) {
                errors.add("Action '" + actionId + "' must be a JSONArray of reducer ops");
                continue;
            }
            if (ops.length() > spec.budget.maxOpsPerAction || ops.length() > MAX_OPS_PER_ACTION) {
                errors.add("Action '" + actionId + "' exceeds max ops (" + ops.length() + " > " + MAX_OPS_PER_ACTION + ")");
            }
            for (int i = 0; i < ops.length(); i++) {
                JSONObject opObj = ops.optJSONObject(i);
                if (opObj == null) {
                    errors.add("Action '" + actionId + "' op[" + i + "] is not an object");
                    continue;
                }
                String op = opObj.optString("op", "");
                if (!ALLOWED_REDUCER_OPS.contains(op)) {
                    errors.add("Action '" + actionId + "' uses forbidden reducer op: " + op);
                }
                if ("emit_bridge".equals(op)) {
                    String intent = opObj.optString("intent", "");
                    if (!ALLOWED_BRIDGE_INTENTS.contains(intent)) {
                        errors.add("Action '" + actionId + "' emits disallowed bridge intent: " + intent);
                    } else if (!declaredBridges.contains(intent)) {
                        errors.add("Action '" + actionId + "' emits undeclared bridge intent '" + intent
                                + "' missing from spec.bridgeIntents[]");
                    }
                } else {
                    String wrapBridge = opObj.optString("onWrapBridge", "");
                    if (!wrapBridge.isEmpty()) {
                        if (!ALLOWED_BRIDGE_INTENTS.contains(wrapBridge)) {
                            errors.add("Action '" + actionId + "' uses disallowed onWrapBridge: " + wrapBridge);
                        } else if (!declaredBridges.contains(wrapBridge)) {
                            errors.add("Action '" + actionId + "' uses undeclared onWrapBridge '" + wrapBridge
                                    + "' missing from spec.bridgeIntents[]");
                        }
                    }
                    if (!"reset".equals(op)) {
                        String target = opObj.optString("target", opObj.optString("targetVar", ""));
                        if (!declaredStateKeys.contains(target)) {
                            errors.add("Action '" + actionId + "' op '" + op + "' targets undeclared state '" + target + "'");
                        }
                    }
                }
            }
        }

        if (!spec.tickAction.isEmpty()) {
            JSONArray tickOps = actions.optJSONArray(spec.tickAction);
            if (tickOps == null) {
                errors.add("tickAction '" + spec.tickAction + "' is not defined in actions");
            } else {
                for (int i = 0; i < tickOps.length(); i++) {
                    JSONObject tOp = tickOps.optJSONObject(i);
                    if (tOp == null) continue;
                    String opName = tOp.optString("op", "");
                    if ("emit_bridge".equals(opName)) {
                        errors.add("tickAction '" + spec.tickAction
                                + "' forbids emit_bridge (forbidExternalBridgesInTimers)");
                    }
                    String wrapBridge = tOp.optString("onWrapBridge", "");
                    if (!wrapBridge.isEmpty() && !"media.seek".equals(wrapBridge)) {
                        errors.add("tickAction '" + spec.tickAction
                                + "' forbids non-media.seek onWrapBridge: " + wrapBridge);
                    }
                }
            }
        }

        // 5. Raw forbidden scan across serialized IR
        try {
            String lower = spec.toJson().toString().toLowerCase(Locale.US);
            for (String forbidden : FORBIDDEN_TOKENS) {
                if (lower.contains(forbidden)) {
                    errors.add("Forbidden unsafe/EPD token in spec: " + forbidden);
                }
            }
        } catch (JSONException ignored) {
        }

        return new ValidationResult(errors.isEmpty(), errors, warnings);
    }

    // -------------------------------------------------------------------------
    // Deterministic ActionReducer (Zero eval, O(1) bounded, <= 100ms cap)
    // -------------------------------------------------------------------------

    public static final class ActionReducer {
        private ActionReducer() {}

        public static ReducerResult reduce(
                MicroAppletSpec spec, JSONObject currentState, String actionId, JSONObject payload) {
            long startNs = System.nanoTime();
            if (spec == null || actionId == null) {
                return new ReducerResult(false, "Spec or actionId is null", 0L, currentState, null);
            }
            JSONObject actions = spec.getActions();
            JSONArray ops = actions.optJSONArray(actionId);
            if (ops == null) {
                return new ReducerResult(false, "Unknown action: " + actionId,
                        elapsedMicros(startNs), currentState, null);
            }
            if (ops.length() > MAX_OPS_PER_ACTION) {
                return new ReducerResult(false, "Action exceeds maxOpsPerAction (" + MAX_OPS_PER_ACTION + ")",
                        elapsedMicros(startNs), currentState, null);
            }

            JSONObject stateSchema = spec.getStateSchema();
            JSONObject nextState = cloneJsonObject(currentState != null ? currentState : spec.createInitialState());
            JSONObject safePayload = payload != null ? payload : new JSONObject();
            List<BridgeEmission> emissions = new ArrayList<>();
            long maxNs = spec.budget.maxReducerMs * 1_000_000L;

            try {
                for (int i = 0; i < ops.length(); i++) {
                    if (System.nanoTime() - startNs > maxNs) {
                        return new ReducerResult(false,
                                "Reducer exceeded " + spec.budget.maxReducerMs + "ms budget",
                                elapsedMicros(startNs), currentState, null);
                    }
                    JSONObject opObj = ops.optJSONObject(i);
                    if (opObj == null) continue;

                    // Optional pure guard: when: { stateKey, equals?, gt?, lt? }
                    JSONObject when = opObj.optJSONObject("when");
                    if (when != null && !evaluateWhen(when, nextState)) {
                        continue;
                    }

                    String op = opObj.optString("op", "");
                    String target = opObj.optString("target", opObj.optString("targetVar", ""));
                    JSONObject varDef = stateSchema.optJSONObject(target);

                    if ("set".equals(op)) {
                        Object val = resolveValue(opObj, nextState, safePayload);
                        putTyped(nextState, target, val, varDef);
                    } else if ("increment".equals(op)) {
                        double cur = toDouble(nextState.opt(target), 0.0);
                        double delta = opObj.has("fromPayload")
                                ? toDouble(safePayload.opt(opObj.optString("fromPayload")), 1.0)
                                : toDouble(opObj.opt("delta"), 1.0);
                        double next = cur + delta;
                        String wrapIfGtKey = opObj.optString("wrapIfGtState", "");
                        String wrapToKey = opObj.optString("wrapToState", "");
                        boolean wrapped = false;
                        if (!wrapIfGtKey.isEmpty() && nextState.has(wrapIfGtKey)) {
                            double upper = toDouble(nextState.opt(wrapIfGtKey), Double.MAX_VALUE);
                            if (next > upper) {
                                next = !wrapToKey.isEmpty() ? toDouble(nextState.opt(wrapToKey), 0.0) : 0.0;
                                wrapped = true;
                            }
                        }
                        next = clampWithOpAndDef(next, opObj, varDef);
                        nextState.put(target, next);
                        if (wrapped) {
                            String wrapCounter = opObj.optString("onWrapIncrement", "");
                            if (!wrapCounter.isEmpty() && nextState.has(wrapCounter)) {
                                double c = toDouble(nextState.opt(wrapCounter), 0.0) + 1.0;
                                nextState.put(wrapCounter, clampNumber(c, stateSchema.optJSONObject(wrapCounter)));
                            }
                            String wrapBridge = opObj.optString("onWrapBridge", "");
                            boolean allowedWrap = !wrapBridge.isEmpty()
                                    && ALLOWED_BRIDGE_INTENTS.contains(wrapBridge)
                                    && (!actionId.equals(spec.tickAction) || "media.seek".equals(wrapBridge));
                            if (allowedWrap) {
                                JSONObject bp = new JSONObject();
                                bp.put("positionSec", next);
                                emissions.add(new BridgeEmission(wrapBridge, bp));
                            }
                        }
                    } else if ("decrement".equals(op)) {
                        double cur = toDouble(nextState.opt(target), 0.0);
                        double delta = toDouble(opObj.opt("delta"), 1.0);
                        double next = clampWithOpAndDef(cur - delta, opObj, varDef);
                        nextState.put(target, next);
                    } else if ("clamp".equals(op)) {
                        double cur = opObj.has("value") || opObj.has("fromState") || opObj.has("fromPayload")
                                ? toDouble(resolveValue(opObj, nextState, safePayload), toDouble(nextState.opt(target), 0.0))
                                : toDouble(nextState.opt(target), 0.0);
                        double clamped = clampWithOpAndDef(cur, opObj, varDef);
                        String minStateKey = opObj.optString("minState", "");
                        if (!minStateKey.isEmpty() && nextState.has(minStateKey)) {
                            clamped = Math.max(clamped, toDouble(nextState.opt(minStateKey), clamped));
                        }
                        String maxStateKey = opObj.optString("maxState", "");
                        if (!maxStateKey.isEmpty() && nextState.has(maxStateKey)) {
                            clamped = Math.min(clamped, toDouble(nextState.opt(maxStateKey), clamped));
                        }
                        nextState.put(target, clamped);
                    } else if ("toggle".equals(op)) {
                        String type = varDef != null ? varDef.optString("type", "boolean") : "boolean";
                        if ("checklist".equals(type)) {
                            JSONArray list = nextState.optJSONArray(target);
                            if (list != null) {
                                int idx = opObj.optBoolean("fromPayloadIndex", false)
                                        ? safePayload.optInt("index", -1)
                                        : opObj.optInt("itemIndex", safePayload.optInt("index", -1));
                                if (idx >= 0 && idx < list.length()) {
                                    JSONObject item = list.optJSONObject(idx);
                                    if (item != null) {
                                        item.put("done", !item.optBoolean("done", false));
                                    }
                                }
                            }
                        } else {
                            nextState.put(target, !toBoolean(nextState.opt(target), false));
                        }
                    } else if ("append_history".equals(op)) {
                        JSONArray hist = nextState.optJSONArray(target);
                        if (hist == null) {
                            hist = new JSONArray();
                            nextState.put(target, hist);
                        }
                        double val = toDouble(resolveValue(opObj, nextState, safePayload), 0.0);
                        if (!Double.isNaN(val) && !Double.isInfinite(val)) {
                            double rounded = Math.round(val * 10.0) / 10.0;
                            hist.put(rounded);
                            int maxLen = Math.max(1, Math.min(spec.budget.maxHistoryLength,
                                    opObj.optInt("maxLen", 10)));
                            while (hist.length() > maxLen) {
                                JSONArray trimmed = new JSONArray();
                                for (int k = 1; k < hist.length(); k++) {
                                    trimmed.put(hist.opt(k));
                                }
                                hist = trimmed;
                            }
                            nextState.put(target, hist);
                        }
                    } else if ("reset".equals(op)) {
                        JSONObject initial = spec.createInitialState();
                        if ("*".equals(target) || target.isEmpty()) {
                            nextState = initial;
                        } else if (initial.has(target)) {
                            nextState.put(target, initial.opt(target));
                        }
                    } else if ("emit_bridge".equals(op)) {
                        String intent = opObj.optString("intent", "");
                        if (actionId.equals(spec.tickAction)) {
                            return new ReducerResult(false,
                                    "Blocked emit_bridge inside tickAction (forbidExternalBridgesInTimers)",
                                    elapsedMicros(startNs), currentState, null);
                        }
                        if (!ALLOWED_BRIDGE_INTENTS.contains(intent)) {
                            return new ReducerResult(false, "Blocked disallowed bridge intent: " + intent,
                                    elapsedMicros(startNs), currentState, null);
                        }
                        JSONObject tpl = opObj.optJSONObject("payload");
                        JSONObject resolved = interpolatePayload(tpl, nextState, safePayload);
                        emissions.add(new BridgeEmission(intent, resolved));
                    } else {
                        return new ReducerResult(false, "Unsupported reducer op: " + op,
                                elapsedMicros(startNs), currentState, null);
                    }
                }
            } catch (JSONException e) {
                return new ReducerResult(false, "Reducer JSON error: " + e.getMessage(),
                        elapsedMicros(startNs), currentState, null);
            }

            return new ReducerResult(true, null, elapsedMicros(startNs), nextState, emissions);
        }

        public static JSONObject evaluateComputed(MicroAppletSpec spec, JSONObject state) {
            JSONObject out = new JSONObject();
            if (spec == null || state == null) return out;
            JSONObject defs = spec.getComputedSchema();
            Iterator<String> keys = defs.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                JSONObject def = defs.optJSONObject(k);
                if (def == null) continue;
                String op = def.optString("op", "");
                try {
                    if ("diff".equals(op)) {
                        double a = toDouble(state.opt(def.optString("a")), 0.0);
                        double b = toDouble(state.opt(def.optString("b")), 0.0);
                        out.put(k, Math.max(0.0, a - b));
                    } else if ("avg".equals(op)) {
                        JSONArray arr = state.optJSONArray(def.optString("source"));
                        double avg = 0.0;
                        if (arr != null && arr.length() > 0) {
                            double sum = 0.0;
                            for (int i = 0; i < arr.length(); i++) sum += toDouble(arr.opt(i), 0.0);
                            avg = Math.round((sum / arr.length()) * 10.0) / 10.0;
                        }
                        out.put(k, avg);
                    } else if ("max".equals(op)) {
                        JSONArray arr = state.optJSONArray(def.optString("source"));
                        double m = 0.0;
                        if (arr != null) {
                            for (int i = 0; i < arr.length(); i++) {
                                m = Math.max(m, toDouble(arr.opt(i), 0.0));
                            }
                        }
                        out.put(k, m);
                    } else if ("count_gt".equals(op)) {
                        JSONArray arr = state.optJSONArray(def.optString("source"));
                        double th = toDouble(def.opt("threshold"), 8.0);
                        int c = 0;
                        if (arr != null) {
                            for (int i = 0; i < arr.length(); i++) {
                                if (toDouble(arr.opt(i), 0.0) > th) c++;
                            }
                        }
                        out.put(k, c);
                    } else if ("count_done".equals(op)) {
                        JSONArray arr = state.optJSONArray(def.optString("source"));
                        int done = 0;
                        int total = arr != null ? arr.length() : 0;
                        if (arr != null) {
                            for (int i = 0; i < arr.length(); i++) {
                                JSONObject item = arr.optJSONObject(i);
                                if (item != null && item.optBoolean("done", false)) done++;
                            }
                        }
                        out.put(k, done + "/" + total);
                    } else if ("gt_flag".equals(op)) {
                        double v = toDouble(state.opt(def.optString("source")), 0.0);
                        double th = def.has("thresholdState")
                                ? toDouble(state.opt(def.optString("thresholdState")), 8.0)
                                : toDouble(def.opt("threshold"), 8.0);
                        out.put(k, v > th);
                    } else if ("ternary".equals(op)) {
                        String condKey = def.optString("cond", "");
                        boolean cond = out.has(condKey)
                                ? toBoolean(out.opt(condKey), false)
                                : toBoolean(state.opt(condKey), false);
                        out.put(k, cond ? def.optString("whenTrue", "ON") : def.optString("whenFalse", "OFF"));
                    } else if ("lookup".equals(op)) {
                        String val = String.valueOf(state.opt(def.optString("source")));
                        JSONObject map = def.optJSONObject("map");
                        String resolved = map != null ? map.optString(val, def.optString("fallback", val)) : val;
                        out.put(k, resolved);
                    }
                } catch (JSONException ignored) {
                }
            }
            return out;
        }

        private static boolean evaluateWhen(JSONObject when, JSONObject state) {
            String key = when.optString("stateKey", "");
            if (key.isEmpty()) return true;
            Object cur = state.opt(key);
            if (when.has("equals")) {
                Object eq = when.opt("equals");
                if (eq instanceof Boolean) return toBoolean(cur, false) == (Boolean) eq;
                if (eq instanceof Number) return Math.abs(toDouble(cur, 0.0) - ((Number) eq).doubleValue()) < 1e-6;
                return String.valueOf(cur).equals(String.valueOf(eq));
            }
            if (when.has("gt")) {
                return toDouble(cur, 0.0) > toDouble(when.opt("gt"), 0.0);
            }
            if (when.has("lt")) {
                return toDouble(cur, 0.0) < toDouble(when.opt("lt"), 0.0);
            }
            return true;
        }

        private static Object resolveValue(JSONObject opObj, JSONObject state, JSONObject payload) {
            if (opObj.has("fromState")) {
                return state.opt(opObj.optString("fromState"));
            }
            if (opObj.has("fromPayload")) {
                return payload.opt(opObj.optString("fromPayload"));
            }
            return opObj.opt("value");
        }

        private static void putTyped(JSONObject state, String key, Object val, JSONObject varDef) throws JSONException {
            String type = varDef != null ? varDef.optString("type", "string") : "string";
            if ("number".equals(type)) {
                state.put(key, clampNumber(toDouble(val, 0.0), varDef));
            } else if ("boolean".equals(type)) {
                state.put(key, toBoolean(val, false));
            } else if ("string".equals(type)) {
                state.put(key, truncateString(val != null ? String.valueOf(val) : ""));
            } else if (val != null) {
                state.put(key, val);
            }
        }

        private static double clampWithOpAndDef(double v, JSONObject opObj, JSONObject varDef) {
            double r = v;
            if (opObj.has("min")) r = Math.max(toDouble(opObj.opt("min"), r), r);
            if (opObj.has("max")) r = Math.min(toDouble(opObj.opt("max"), r), r);
            return clampNumber(r, varDef);
        }

        private static JSONObject interpolatePayload(JSONObject tpl, JSONObject state, JSONObject payload)
                throws JSONException {
            JSONObject out = new JSONObject();
            if (tpl == null) return out;
            Iterator<String> keys = tpl.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                Object raw = tpl.opt(k);
                if (raw instanceof String) {
                    String s = (String) raw;
                    if (s.startsWith("{{") && s.endsWith("}}")) {
                        String ref = s.substring(2, s.length() - 2).trim();
                        if (state.has(ref)) {
                            out.put(k, state.opt(ref));
                        } else if (payload.has(ref)) {
                            out.put(k, payload.opt(ref));
                        } else {
                            out.put(k, "");
                        }
                    } else {
                        String expanded = s;
                        Iterator<String> sk = state.keys();
                        while (sk.hasNext()) {
                            String stateKey = sk.next();
                            String token = "{{" + stateKey + "}}";
                            if (expanded.contains(token)) {
                                expanded = expanded.replace(token, String.valueOf(state.opt(stateKey)));
                            }
                        }
                        out.put(k, truncateString(expanded));
                    }
                } else {
                    out.put(k, raw);
                }
            }
            return out;
        }
    }

    // -------------------------------------------------------------------------
    // AppletInstance (Headless Stateful Runtime Instance)
    // -------------------------------------------------------------------------

    public static final class AppletInstance {
        private final MicroAppletSpec spec;
        private JSONObject state;
        private boolean minimized;
        private int dispatchCount;

        public AppletInstance(MicroAppletSpec spec) {
            ValidationResult vr = validate(spec);
            if (!vr.valid) {
                throw new IllegalArgumentException("Invalid MicroAppletSpec: " + vr.errors);
            }
            this.spec = spec;
            this.state = spec.createInitialState();
            this.minimized = false;
            this.dispatchCount = 0;
        }

        public MicroAppletSpec getSpec() {
            return spec;
        }

        public synchronized JSONObject getState() {
            return cloneJsonObject(state);
        }

        public synchronized JSONObject getComputed() {
            return ActionReducer.evaluateComputed(spec, state);
        }

        public synchronized ReducerResult dispatch(String actionId, JSONObject payload) {
            ReducerResult res = ActionReducer.reduce(spec, state, actionId, payload);
            if (res.ok) {
                state = res.getNextState();
                dispatchCount++;
            }
            return res;
        }

        public synchronized ReducerResult tick() {
            if (spec.tickAction == null || spec.tickAction.isEmpty()) {
                return new ReducerResult(true, null, 0L, state, null);
            }
            ReducerResult res = dispatch(spec.tickAction, null);
            if (!res.ok || res.bridgeEmissions.isEmpty()) {
                return res;
            }
            // Enforce forbidExternalBridgesInTimers at runtime: only media.seek loop wrap is permitted on tick
            List<BridgeEmission> safeTimerEmissions = new ArrayList<>();
            for (BridgeEmission em : res.bridgeEmissions) {
                if (em != null && "media.seek".equals(em.intent)) {
                    safeTimerEmissions.add(em);
                }
            }
            return new ReducerResult(true, null, res.elapsedMicros, res.getNextState(), safeTimerEmissions);
        }

        public synchronized boolean isMinimized() {
            return minimized;
        }

        public synchronized void setMinimized(boolean minimized) {
            this.minimized = minimized;
        }

        public synchronized int getDispatchCount() {
            return dispatchCount;
        }

        public synchronized JSONObject toSnapshotJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("appletId", spec.id);
            o.put("title", spec.title);
            o.put("appId", spec.appId);
            o.put("minimized", minimized);
            o.put("dispatchCount", dispatchCount);
            o.put("state", getState());
            o.put("computed", getComputed());
            return o;
        }
    }

    // -------------------------------------------------------------------------
    // 4 Flagship Built-In Presets + Plain-English Compiler
    // -------------------------------------------------------------------------

    public static List<String> getPresetIds() {
        return Collections.unmodifiableList(Arrays.asList(
                PRESET_SPOTIFY_AB_LOOPER,
                PRESET_ANKI_HESITATION_COACH,
                PRESET_ZOOM_COACHING_AGENDA,
                PRESET_CHATGPT_FRAMING_BOARD));
    }

    public static List<MicroAppletSpec> getAllPresets() {
        List<MicroAppletSpec> list = new ArrayList<>();
        for (String id : getPresetIds()) {
            MicroAppletSpec s = createPreset(id);
            if (s != null) list.add(s);
        }
        return Collections.unmodifiableList(list);
    }

    public static MicroAppletSpec parseSpec(JSONObject json) throws JSONException {
        return MicroAppletSpec.fromJson(json);
    }

    public static MicroAppletSpec getDefaultPresetForPackage(String packageName) {
        if (packageName == null) return createPreset(PRESET_SPOTIFY_AB_LOOPER);
        String p = packageName.toLowerCase(Locale.US);
        if (p.contains("spotify")) return createPreset(PRESET_SPOTIFY_AB_LOOPER);
        if (p.contains("anki")) return createPreset(PRESET_ANKI_HESITATION_COACH);
        if (p.contains("zoom")) return createPreset(PRESET_ZOOM_COACHING_AGENDA);
        if (p.contains("openai") || p.contains("chatgpt")) return createPreset(PRESET_CHATGPT_FRAMING_BOARD);
        return createPreset(PRESET_SPOTIFY_AB_LOOPER);
    }

    public static MicroAppletSpec createPreset(String presetId) {
        if (presetId == null) return null;
        try {
            switch (presetId.trim().toLowerCase(Locale.US)) {
                case PRESET_SPOTIFY_AB_LOOPER:
                    return buildSpotifyAbLooper();
                case PRESET_ANKI_HESITATION_COACH:
                    return buildAnkiHesitationCoach();
                case PRESET_ZOOM_COACHING_AGENDA:
                    return buildZoomCoachingAgenda();
                case PRESET_CHATGPT_FRAMING_BOARD:
                    return buildChatGptFramingBoard();
                default:
                    return null;
            }
        } catch (JSONException e) {
            throw new IllegalStateException("Built-in preset JSON error: " + presetId, e);
        }
    }

    /**
     * Deterministic prompt-to-MicroAppletSpec compiler for Daylight AI Forge.
     * Always produces a verified, budget-compliant declarative spec (zero eval()).
     */
    public static MicroAppletSpec synthesizeFromPrompt(String prompt, String packageOrAppId) {
        String p = prompt != null ? prompt.toLowerCase(Locale.US) : "";
        String app = packageOrAppId != null ? packageOrAppId.toLowerCase(Locale.US) : "";

        if (p.contains("a-b") || p.contains("a–b") || p.contains("looper") || p.contains("loop ")
                || p.contains("tempo") || (p.contains("practice") && app.contains("spotify"))) {
            return createPreset(PRESET_SPOTIFY_AB_LOOPER);
        }
        if (p.contains("anki") || p.contains("hesitation") || p.contains("sparkline")
                || p.contains("leech") || p.contains("mnemonic") || p.contains("how long each")) {
            return createPreset(PRESET_ANKI_HESITATION_COACH);
        }
        if (p.contains("agenda") || p.contains("coaching") || p.contains("talking time")
                || p.contains("talking-time") || (p.contains("rachel") && app.contains("zoom"))) {
            return createPreset(PRESET_ZOOM_COACHING_AGENDA);
        }
        if (p.contains("framing") || p.contains("pinboard") || p.contains("persona")
                || p.contains("socratic") || p.contains("prompt") && app.contains("chatgpt")) {
            return createPreset(PRESET_CHATGPT_FRAMING_BOARD);
        }
        if (p.contains("habit") || p.contains("counter") || p.contains("tally")
                || p.contains("water") || p.contains("rep")) {
            return buildCustomHabitCounter(prompt, app);
        }
        return buildCustomHabitCounter(
                prompt != null && !prompt.trim().isEmpty() ? prompt.trim() : "Quick Tracker", app);
    }

    private static MicroAppletSpec buildSpotifyAbLooper() throws JSONException {
        JSONObject state = new JSONObject();
        state.put("loopA", numVar(180, 0, 1039));
        state.put("loopB", numVar(240, 0, 1039));
        state.put("cursor", numVar(214, 0, 1039));
        state.put("loopActive", boolVar(true));
        state.put("tempo", strVar("1.0×"));
        state.put("reps", numVar(4, 0, 999));

        JSONObject computed = new JSONObject();
        computed.put("spanSec", new JSONObject().put("op", "diff").put("a", "loopB").put("b", "loopA"));
        computed.put("loopBadge", new JSONObject()
                .put("op", "ternary").put("cond", "loopActive")
                .put("whenTrue", "LOOPING A↔B").put("whenFalse", "PAUSED"));

        JSONArray widgets = new JSONArray();
        widgets.put(new JSONObject()
                .put("type", "metric").put("label", "Section Playhead")
                .put("stateKey", "cursor").put("format", "mmss")
                .put("badgeComputedKey", "loopBadge"));
        widgets.put(new JSONObject()
                .put("type", "slider").put("variant", "ab_waveform")
                .put("label", "A–B Waveform").put("stateKey", "cursor")
                .put("markerAKey", "loopA").put("markerBKey", "loopB")
                .put("min", 0).put("max", 1039).put("changeAction", "scrub_cursor"));
        widgets.put(new JSONObject()
                .put("type", "button_row")
                .put("buttons", new JSONArray()
                        .put(btn("Set A", "set_a", "secondary"))
                        .put(btn("Set B", "set_b", "secondary"))
                        .put(btn("Loop A↔B", "toggle_loop", "primary").put("activeStateKey", "loopActive"))));
        widgets.put(new JSONObject()
                .put("type", "segment_bar").put("label", "Practice Tempo")
                .put("stateKey", "tempo").put("selectAction", "set_tempo")
                .put("options", new JSONArray().put("0.75×").put("0.9×").put("1.0×").put("1.25×")));
        widgets.put(new JSONObject()
                .put("type", "stepper").put("label", "Practice Reps")
                .put("stateKey", "reps").put("decrementAction", "dec_reps").put("incrementAction", "inc_reps"));

        JSONObject actions = new JSONObject();
        actions.put("on_tick", new JSONArray().put(new JSONObject()
                .put("op", "increment").put("target", "cursor").put("delta", 1)
                .put("when", new JSONObject().put("stateKey", "loopActive").put("equals", true))
                .put("wrapIfGtState", "loopB").put("wrapToState", "loopA")
                .put("onWrapIncrement", "reps").put("onWrapBridge", "media.seek")));
        actions.put("scrub_cursor", new JSONArray()
                .put(new JSONObject().put("op", "set").put("target", "cursor").put("fromPayload", "value"))
                .put(new JSONObject().put("op", "emit_bridge").put("intent", "media.seek")
                        .put("payload", new JSONObject().put("positionSec", "{{cursor}}"))));
        actions.put("set_a", new JSONArray()
                .put(new JSONObject().put("op", "set").put("target", "loopA").put("fromState", "cursor"))
                .put(new JSONObject().put("op", "emit_bridge").put("intent", "host.toast")
                        .put("payload", new JSONObject().put("message", "Loop A pinned at {{loopA}}s"))));
        actions.put("set_b", new JSONArray()
                .put(new JSONObject().put("op", "set").put("target", "loopB").put("fromState", "cursor"))
                .put(new JSONObject().put("op", "emit_bridge").put("intent", "host.toast")
                        .put("payload", new JSONObject().put("message", "Loop B pinned at {{loopB}}s"))));
        actions.put("toggle_loop", new JSONArray()
                .put(new JSONObject().put("op", "toggle").put("target", "loopActive")));
        actions.put("set_tempo", new JSONArray()
                .put(new JSONObject().put("op", "set").put("target", "tempo").put("fromPayload", "value"))
                .put(new JSONObject().put("op", "emit_bridge").put("intent", "media.set_tempo")
                        .put("payload", new JSONObject().put("tempo", "{{tempo}}"))));
        actions.put("inc_reps", new JSONArray()
                .put(new JSONObject().put("op", "increment").put("target", "reps").put("delta", 1)));
        actions.put("dec_reps", new JSONArray()
                .put(new JSONObject().put("op", "decrement").put("target", "reps").put("delta", 1)));

        return new MicroAppletSpec(
                PRESET_SPOTIFY_AB_LOOPER, "spotify", "com.spotify.music",
                "A–B Practice Looper", "Section loop · Tempo · Reps",
                328, 266, 1000, "on_tick", SandboxBudget.DEFAULT,
                state, computed, widgets, actions,
                Arrays.asList("media.seek", "media.set_tempo", "host.toast"));
    }

    private static MicroAppletSpec buildAnkiHesitationCoach() throws JSONException {
        JSONObject state = new JSONObject();
        state.put("currentSec", numVar(0, 0, 120));
        state.put("thresholdSec", numVar(8, 2, 30));
        state.put("timerRunning", boolVar(true));
        state.put("revealedLogged", boolVar(false));
        state.put("cardStage", strVar("CARD_SHOWN"));
        state.put("history", new JSONObject()
                .put("type", "history")
                .put("initial", new JSONArray()));
        state.put("mnemonicText", strVar(""));
        state.put("leechesFixed", numVar(0, 0, 999));

        JSONObject computed = new JSONObject();
        computed.put("isSlowCard", new JSONObject()
                .put("op", "gt_flag").put("source", "currentSec").put("thresholdState", "thresholdSec"));
        computed.put("avgSec", new JSONObject().put("op", "avg").put("source", "history"));
        computed.put("leechCount", new JSONObject().put("op", "count_gt").put("source", "history").put("threshold", 8));
        computed.put("statusBadge", new JSONObject()
                .put("op", "ternary").put("cond", "isSlowCard")
                .put("whenTrue", "SLOW CARD / LEECH (>8s)").put("whenFalse", "CRISP RECALL"));

        JSONArray widgets = new JSONArray();
        widgets.put(new JSONObject()
                .put("type", "metric").put("label", "Time to Reveal")
                .put("stateKey", "currentSec").put("format", "sec")
                .put("badgeComputedKey", "statusBadge").put("alertComputedKey", "isSlowCard"));
        widgets.put(new JSONObject()
                .put("type", "sparkline").put("label", "Last 10 Cards (8s Leech Line)")
                .put("stateKey", "history").put("threshold", 8));
        widgets.put(new JSONObject()
                .put("type", "button_row")
                .put("buttons", new JSONArray()
                        .put(btn("Log Reveal", "log_reveal", "secondary"))
                        .put(btn("Synthesize Mnemonic", "synth_mnemonic", "primary"))
                        .put(btn("Next Card", "next_card", "ghost"))));
        widgets.put(new JSONObject()
                .put("type", "metric").put("label", "Mnemonic Cue")
                .put("stateKey", "mnemonicText").put("format", "plain"));

        JSONObject actions = new JSONObject();
        actions.put("on_tick", new JSONArray().put(new JSONObject()
                .put("op", "increment").put("target", "currentSec").put("delta", 1)
                .put("when", new JSONObject().put("stateKey", "timerRunning").put("equals", true))));
        // Single-log guarantee: log_reveal records latency ONCE and moves CARD_SHOWN -> ANSWER_REVEALED
        actions.put("log_reveal", new JSONArray()
                .put(new JSONObject().put("op", "append_history").put("target", "history")
                        .put("fromState", "currentSec").put("maxLen", 10)
                        .put("when", new JSONObject().put("stateKey", "revealedLogged").put("equals", false)))
                .put(new JSONObject().put("op", "set").put("target", "revealedLogged").put("value", true))
                .put(new JSONObject().put("op", "set").put("target", "cardStage").put("value", "ANSWER_REVEALED"))
                .put(new JSONObject().put("op", "set").put("target", "timerRunning").put("value", false))
                .put(new JSONObject().put("op", "emit_bridge").put("intent", "host.toast")
                        .put("payload", new JSONObject().put("message", "Logged recall latency once for card"))));
        actions.put("synth_mnemonic", new JSONArray()
                .put(new JSONObject().put("op", "set").put("target", "mnemonicText")
                        .put("value", "Mnemonic cue requested for current card"))
                .put(new JSONObject().put("op", "increment").put("target", "leechesFixed").put("delta", 1))
                .put(new JSONObject().put("op", "emit_bridge").put("intent", "anki.synthesize_mnemonic")
                        .put("payload", new JSONObject().put("elapsedSec", "{{currentSec}}"))));
        // Single-log guarantee: next_card ONLY logs if user skipped log_reveal, then resets cleanly for next card
        actions.put("next_card", new JSONArray()
                .put(new JSONObject().put("op", "append_history").put("target", "history")
                        .put("fromState", "currentSec").put("maxLen", 10)
                        .put("when", new JSONObject().put("stateKey", "revealedLogged").put("equals", false)))
                .put(new JSONObject().put("op", "set").put("target", "currentSec").put("value", 0))
                .put(new JSONObject().put("op", "set").put("target", "revealedLogged").put("value", false))
                .put(new JSONObject().put("op", "set").put("target", "cardStage").put("value", "CARD_SHOWN"))
                .put(new JSONObject().put("op", "set").put("target", "timerRunning").put("value", true))
                .put(new JSONObject().put("op", "set").put("target", "mnemonicText").put("value", ""))
                .put(new JSONObject().put("op", "emit_bridge").put("intent", "anki.next_card")
                        .put("payload", new JSONObject())));

        return new MicroAppletSpec(
                PRESET_ANKI_HESITATION_COACH, "anki", "com.ichi2.anki",
                "Hesitation Sparkline", "Leech detector (>8s) · Mnemonic",
                332, 272, 1000, "on_tick", SandboxBudget.DEFAULT,
                state, computed, widgets, actions,
                Arrays.asList("anki.synthesize_mnemonic", "anki.next_card", "host.toast"));
    }

    private static MicroAppletSpec buildZoomCoachingAgenda() throws JSONException {
        JSONObject state = new JSONObject();
        state.put("agenda", new JSONObject().put("type", "checklist").put("initial", new JSONArray()
                .put(new JSONObject().put("id", "a1").put("label", "Q3 Product Clarity & Decision")
                        .put("minutes", 15).put("done", true))
                .put(new JSONObject().put("id", "a2").put("label", "DC1 Light Ring & I/O Review")
                        .put("minutes", 15).put("done", false))
                .put(new JSONObject().put("id", "a3").put("label", "Commitments & Next Steps")
                        .put("minutes", 15).put("done", false))));
        state.put("talkBalance", strVar("Balanced"));
        state.put("capturedCount", numVar(0, 0, 99));
        state.put("actionTitle", strVar("Send Universal I/O demo recap to Rachel by Fri"));

        JSONObject computed = new JSONObject();
        computed.put("progress", new JSONObject().put("op", "count_done").put("source", "agenda"));

        JSONArray widgets = new JSONArray();
        widgets.put(new JSONObject()
                .put("type", "metric").put("label", "Rachel Session Progress")
                .put("computedKey", "progress").put("format", "plain")
                .put("badgeStateKey", "talkBalance"));
        widgets.put(new JSONObject()
                .put("type", "checklist").put("label", "Time-Boxed Agenda")
                .put("stateKey", "agenda").put("showTimeBox", true).put("toggleAction", "toggle_agenda"));
        widgets.put(new JSONObject()
                .put("type", "segment_bar").put("label", "Talking-Time Balance")
                .put("stateKey", "talkBalance").put("selectAction", "set_balance")
                .put("options", new JSONArray().put("Rachel").put("Balanced").put("You")));
        widgets.put(new JSONObject()
                .put("type", "button_row")
                .put("buttons", new JSONArray()
                        .put(btn("Capture Action → Todoist", "capture_todoist", "primary"))
                        .put(btn("Save Memory", "save_memory", "secondary"))));

        JSONObject actions = new JSONObject();
        actions.put("toggle_agenda", new JSONArray()
                .put(new JSONObject().put("op", "toggle").put("target", "agenda").put("fromPayloadIndex", true)));
        actions.put("set_balance", new JSONArray()
                .put(new JSONObject().put("op", "set").put("target", "talkBalance").put("fromPayload", "value")));
        actions.put("capture_todoist", new JSONArray()
                .put(new JSONObject().put("op", "increment").put("target", "capturedCount").put("delta", 1))
                .put(new JSONObject().put("op", "emit_bridge").put("intent", "pipe.capture_todoist")
                        .put("payload", new JSONObject()
                                .put("title", "{{actionTitle}}")
                                .put("sourceApp", "zoom")
                                .put("contact", "Rachel"))));
        actions.put("save_memory", new JSONArray()
                .put(new JSONObject().put("op", "emit_bridge").put("intent", "pipe.append_memory")
                        .put("payload", new JSONObject()
                                .put("entity", "Rachel")
                                .put("note", "Coaching talk balance: {{talkBalance}}; action: {{actionTitle}}"))));

        return new MicroAppletSpec(
                PRESET_ZOOM_COACHING_AGENDA, "zoom", "us.zoom.videomeetings",
                "Coaching Agenda", "Rachel · 45m Time-Box · Todoist Pipe",
                332, 276, 0, "", SandboxBudget.DEFAULT,
                state, computed, widgets, actions,
                Arrays.asList("pipe.capture_todoist", "pipe.append_memory", "host.toast"));
    }

    private static MicroAppletSpec buildChatGptFramingBoard() throws JSONException {
        JSONObject state = new JSONObject();
        state.put("activeLens", strVar("3-Bullet Exec"));
        state.put("compareMode", boolVar(false));
        state.put("injectedCount", numVar(0, 0, 99));

        JSONObject lensMap = new JSONObject();
        lensMap.put("3-Bullet Exec", "3 crisp bullets: Decision, Trade-off, Next Action (<=60 words).");
        lensMap.put("Socratic Coach", "Ask 3 probing questions exposing hidden assumptions before answering.");
        lensMap.put("First-Principles Crit", "Deconstruct from physics/constraints; steel-man the strongest counter-argument.");

        JSONObject computed = new JSONObject();
        computed.put("lensRubric", new JSONObject()
                .put("op", "lookup").put("source", "activeLens").put("map", lensMap));
        computed.put("modeBadge", new JSONObject()
                .put("op", "ternary").put("cond", "compareMode")
                .put("whenTrue", "COMPARE: 2 LENSES").put("whenFalse", "SINGLE LENS"));

        JSONArray widgets = new JSONArray();
        widgets.put(new JSONObject()
                .put("type", "segment_bar").put("label", "Saved Persona / Output Lens")
                .put("stateKey", "activeLens").put("selectAction", "select_lens")
                .put("options", new JSONArray()
                        .put("3-Bullet Exec").put("Socratic Coach").put("First-Principles Crit")));
        widgets.put(new JSONObject()
                .put("type", "metric").put("label", "Active Framing Rubric")
                .put("computedKey", "lensRubric").put("format", "plain")
                .put("badgeComputedKey", "modeBadge"));
        widgets.put(new JSONObject()
                .put("type", "button_row")
                .put("buttons", new JSONArray()
                        .put(btn("Compare Mode", "toggle_compare", "secondary").put("activeStateKey", "compareMode"))
                        .put(btn("Inject → Chat", "inject_prompt", "primary"))));

        JSONObject actions = new JSONObject();
        actions.put("select_lens", new JSONArray()
                .put(new JSONObject().put("op", "set").put("target", "activeLens").put("fromPayload", "value")));
        actions.put("toggle_compare", new JSONArray()
                .put(new JSONObject().put("op", "toggle").put("target", "compareMode")));
        actions.put("inject_prompt", new JSONArray()
                .put(new JSONObject().put("op", "increment").put("target", "injectedCount").put("delta", 1))
                .put(new JSONObject().put("op", "emit_bridge").put("intent", "chat.inject_prompt")
                        .put("payload", new JSONObject()
                                .put("lens", "{{activeLens}}")
                                .put("compareMode", "{{compareMode}}"))));

        return new MicroAppletSpec(
                PRESET_CHATGPT_FRAMING_BOARD, "chatgpt", "com.openai.chatgpt",
                "Framing Pinboard", "Compare personas · 1-Tap Inject",
                332, 232, 0, "", SandboxBudget.DEFAULT,
                state, computed, widgets, actions,
                Arrays.asList("chat.inject_prompt", "host.toast"));
    }

    private static MicroAppletSpec buildCustomHabitCounter(String prompt, String appId) {
        try {
            String title = prompt != null && prompt.toLowerCase(Locale.US).contains("water")
                    ? "Hydration Counter"
                    : "Habit Counter";
            JSONObject state = new JSONObject();
            state.put("count", numVar(3, 0, 999));
            state.put("goal", strVar("8"));
            state.put("history", new JSONObject().put("type", "history")
                    .put("initial", new JSONArray().put(5).put(6).put(8).put(7).put(4).put(3)));

            JSONObject computed = new JSONObject();
            computed.put("avgDaily", new JSONObject().put("op", "avg").put("source", "history"));

            JSONArray widgets = new JSONArray();
            widgets.put(new JSONObject()
                    .put("type", "metric").put("label", "Today's Tally")
                    .put("stateKey", "count").put("format", "plain").put("badgeStateKey", "goal"));
            widgets.put(new JSONObject()
                    .put("type", "stepper").put("label", "Tap to Log")
                    .put("stateKey", "count").put("decrementAction", "dec").put("incrementAction", "inc"));
            widgets.put(new JSONObject()
                    .put("type", "sparkline").put("label", "Recent Trend")
                    .put("stateKey", "history").put("threshold", 8));
            widgets.put(new JSONObject()
                    .put("type", "segment_bar").put("label", "Daily Target")
                    .put("stateKey", "goal").put("selectAction", "set_goal")
                    .put("options", new JSONArray().put("5").put("8").put("12")));
            widgets.put(new JSONObject()
                    .put("type", "button_row")
                    .put("buttons", new JSONArray()
                            .put(btn("Log Snapshot", "log_snap", "primary"))
                            .put(btn("Reset", "reset_all", "ghost"))));

            JSONObject actions = new JSONObject();
            actions.put("inc", new JSONArray()
                    .put(new JSONObject().put("op", "increment").put("target", "count").put("delta", 1)));
            actions.put("dec", new JSONArray()
                    .put(new JSONObject().put("op", "decrement").put("target", "count").put("delta", 1)));
            actions.put("set_goal", new JSONArray()
                    .put(new JSONObject().put("op", "set").put("target", "goal").put("fromPayload", "value")));
            actions.put("log_snap", new JSONArray()
                    .put(new JSONObject().put("op", "append_history").put("target", "history")
                            .put("fromState", "count").put("maxLen", 12))
                    .put(new JSONObject().put("op", "emit_bridge").put("intent", "host.toast")
                            .put("payload", new JSONObject().put("message", "Logged habit count: {{count}}"))));
            actions.put("reset_all", new JSONArray()
                    .put(new JSONObject().put("op", "reset").put("target", "count")));

            return new MicroAppletSpec(
                    "custom_habit_counter", appId != null && !appId.isEmpty() ? appId : "universal", "",
                    title, "AI-Synthesized Bounded MicroApplet",
                    316, 268, 0, "", SandboxBudget.DEFAULT,
                    state, computed, widgets, actions,
                    Collections.singletonList("host.toast"));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    // -------------------------------------------------------------------------
    // Live Android TYPE_APPLICATION_OVERLAY Runtime Instance
    // -------------------------------------------------------------------------

    private final Context context;
    private final WindowManager windowManager;
    private final Handler mainHandler;
    private final boolean headless;

    private View overlayRoot;
    private LinearLayout cardBodyContainer;
    private WindowManager.LayoutParams layoutParams;
    private AppletInstance activeInstance;
    private String activeSlotId;
    private DismissCallback dismissCallback;
    private BridgeHandler bridgeHandler;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            AppletInstance inst = activeInstance;
            if (inst == null) return;
            ReducerResult res = inst.tick();
            if (res.ok) {
                List<BridgeEmission> safeTimerEmissions = new ArrayList<>();
                for (BridgeEmission em : res.bridgeEmissions) {
                    if (em != null && "media.seek".equals(em.intent)) {
                        safeTimerEmissions.add(em);
                    }
                }
                deliverBridges(inst.getSpec().id, safeTimerEmissions);
                if (!headless && overlayRoot != null) {
                    rebuildCardView();
                }
            }
            int interval = inst.getSpec().tickIntervalMs;
            if (interval >= MIN_TICK_INTERVAL_MS && mainHandler != null) {
                mainHandler.postDelayed(this, interval);
            }
        }
    };

    public MicroAppletRuntime(Context context) {
        if (context == null) {
            this.context = null;
            this.windowManager = null;
            this.mainHandler = null;
            this.headless = true;
        } else {
            this.context = createOverlayWindowContext(context);
            this.windowManager = (WindowManager) this.context.getSystemService(Context.WINDOW_SERVICE);
            this.mainHandler = new Handler(Looper.getMainLooper());
            this.headless = false;
        }
    }

    /** Android 13 Display-0 WindowContext for TYPE_APPLICATION_OVERLAY (matching LightRingEngine). */
    static Context createOverlayWindowContext(Context context) {
        Context app = context.getApplicationContext();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                DisplayManager dm = (DisplayManager) app.getSystemService(Context.DISPLAY_SERVICE);
                Display display = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
                if (display != null) {
                    return app.createDisplayContext(display)
                            .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
                }
            } catch (Throwable ignored) {
            }
        }
        return app;
    }

    /** Creates a headless runtime instance suitable for JVM unit testing without Android Context. */
    public static MicroAppletRuntime createHeadlessForTest() {
        return new MicroAppletRuntime(null);
    }

    public void setBridgeHandler(BridgeHandler handler) {
        this.bridgeHandler = handler;
    }

    public boolean isActive() {
        return activeInstance != null;
    }

    public String getActiveSlotId() {
        return activeSlotId;
    }

    public String getActiveAppletId() {
        return activeInstance != null ? activeInstance.getSpec().id : null;
    }

    public AppletInstance getActiveInstance() {
        return activeInstance;
    }

    public boolean isMinimized() {
        return activeInstance != null && activeInstance.isMinimized();
    }

    public boolean activate(String slotId, ShimSpec shimSpec, DismissCallback callback) {
        if (shimSpec == null) return false;
        try {
            MicroAppletSpec spec = MicroAppletSpec.fromShimSpec(shimSpec);
            return activateSpec(slotId, spec, callback);
        } catch (JSONException e) {
            Log.e(TAG, "Failed to parse MicroApplet from ShimSpec", e);
            return false;
        }
    }

    public boolean activatePreset(String slotId, String presetId, DismissCallback callback) {
        MicroAppletSpec spec = createPreset(presetId);
        if (spec == null) return false;
        return activateSpec(slotId, spec, callback);
    }

    public boolean activateSpec(String slotId, MicroAppletSpec spec, DismissCallback callback) {
        ValidationResult vr = validate(spec);
        if (!vr.valid) {
            if (!headless) {
                Log.w(TAG, "Rejected MicroAppletSpec: " + vr.errors);
            }
            return false;
        }
        deactivate();

        if (!headless && !Settings.canDrawOverlays(context)) {
            Log.w(TAG, "Cannot attach MicroApplet card: SYSTEM_ALERT_WINDOW not granted");
            return false;
        }

        this.activeSlotId = slotId;
        this.dismissCallback = callback;
        this.activeInstance = new AppletInstance(spec);

        if (!headless) {
            overlayRoot = buildOverlayContainer();
            int widthPx = SolTheme.dp(context, spec.cardWidthDp);
            int maxHeightPx = SolTheme.dp(context, spec.cardHeightDp);
            layoutParams = new WindowManager.LayoutParams(
                    widthPx,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    PixelFormat.TRANSLUCENT);
            layoutParams.gravity = Gravity.TOP | Gravity.START;
            layoutParams.x = SolTheme.dp(context, 16);
            layoutParams.y = SolTheme.dp(context, 96);
            overlayRoot.setLayoutParams(new ViewGroup.LayoutParams(widthPx, maxHeightPx));
            try {
                windowManager.addView(overlayRoot, layoutParams);
            } catch (Throwable t) {
                Log.e(TAG, "Failed to attach MicroApplet overlay", t);
                overlayRoot = null;
                layoutParams = null;
                activeInstance = null;
                activeSlotId = null;
                return false;
            }
            rebuildCardView();
            if (spec.tickIntervalMs >= MIN_TICK_INTERVAL_MS && !spec.tickAction.isEmpty() && mainHandler != null) {
                mainHandler.removeCallbacks(tickRunnable);
                mainHandler.postDelayed(tickRunnable, spec.tickIntervalMs);
            }
        }
        return true;
    }

    public ReducerResult dispatchAction(String actionId, JSONObject payload) {
        AppletInstance inst = activeInstance;
        if (inst == null) {
            return new ReducerResult(false, "No active MicroApplet", 0L, null, null);
        }
        ReducerResult res = inst.dispatch(actionId, payload);
        if (res.ok) {
            deliverBridges(inst.getSpec().id, res.bridgeEmissions);
            if (!headless && overlayRoot != null) {
                rebuildCardView();
            }
        }
        return res;
    }

    public void setMinimized(boolean minimized) {
        if (activeInstance == null) return;
        activeInstance.setMinimized(minimized);
        if (!headless && overlayRoot != null) {
            rebuildCardView();
        }
    }

    public void deactivate() {
        if (mainHandler != null) {
            mainHandler.removeCallbacks(tickRunnable);
        }
        if (overlayRoot != null && windowManager != null) {
            try {
                windowManager.removeViewImmediate(overlayRoot);
            } catch (Throwable ignored) {
                try {
                    windowManager.removeView(overlayRoot);
                } catch (Throwable ignored2) {
                }
            }
        }
        overlayRoot = null;
        cardBodyContainer = null;
        layoutParams = null;
        activeInstance = null;
        activeSlotId = null;
        dismissCallback = null;
    }

    private void deliverBridges(String appletId, List<BridgeEmission> emissions) {
        if (bridgeHandler == null || emissions == null) return;
        for (BridgeEmission e : emissions) {
            try {
                bridgeHandler.onBridgeIntent(appletId, e);
            } catch (Throwable ignored) {
            }
        }
    }

    // -------------------------------------------------------------------------
    // Bounded Sol:OS Monochrome Card Renderer (<= 340dp x 280dp)
    // -------------------------------------------------------------------------

    private View buildOverlayContainer() {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(SolTheme.roundedBox(context, SolTheme.OS_0, SolTheme.OS_900, 1.5f, 16f));
        root.setElevation(SolTheme.dpf(context, 8f));
        cardBodyContainer = root;
        return root;
    }

    private void rebuildCardView() {
        if (cardBodyContainer == null || activeInstance == null) return;
        cardBodyContainer.removeAllViews();

        MicroAppletSpec spec = activeInstance.getSpec();
        JSONObject state = activeInstance.getState();
        JSONObject computed = activeInstance.getComputed();

        // Minimized slim floating pill
        if (activeInstance.isMinimized()) {
            cardBodyContainer.setBackground(SolTheme.pill(context, SolTheme.OS_900, SolTheme.OS_1000, 1f));
            LinearLayout pill = new LinearLayout(context);
            pill.setOrientation(LinearLayout.HORIZONTAL);
            pill.setGravity(Gravity.CENTER_VERTICAL);
            pill.setPadding(SolTheme.dp(context, 12), SolTheme.dp(context, 8),
                    SolTheme.dp(context, 10), SolTheme.dp(context, 8));

            TextView label = new TextView(context);
            label.setText("⋮ " + spec.title);
            label.setTypeface(SolTheme.FONT_SANS_MEDIUM);
            label.setTextColor(SolTheme.OS_0);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            pill.addView(label);

            TextView expandBtn = makeActionChip("⤢", true, v -> setMinimized(false));
            pill.addView(expandBtn);

            TextView closeBtn = makeActionChip("×", true, v -> dismissFromUi());
            pill.addView(closeBtn);

            attachDragHandler(pill);
            cardBodyContainer.addView(pill);

            if (layoutParams != null && windowManager != null) {
                layoutParams.width = WindowManager.LayoutParams.WRAP_CONTENT;
                layoutParams.height = WindowManager.LayoutParams.WRAP_CONTENT;
                try {
                    windowManager.updateViewLayout(overlayRoot, layoutParams);
                } catch (Throwable ignored) {
                }
            }
            return;
        }

        // Expanded bounded card (strictly <= 340dp x 280dp)
        cardBodyContainer.setBackground(SolTheme.roundedBox(context, SolTheme.OS_0, SolTheme.OS_900, 1.5f, 16f));
        if (layoutParams != null && windowManager != null) {
            layoutParams.width = SolTheme.dp(context, Math.min(MAX_CARD_WIDTH_DP, spec.cardWidthDp));
            layoutParams.height = WindowManager.LayoutParams.WRAP_CONTENT;
            try {
                windowManager.updateViewLayout(overlayRoot, layoutParams);
            } catch (Throwable ignored) {
            }
        }

        // Draggable header bar
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackground(SolTheme.roundedBox(context, SolTheme.OS_50, SolTheme.OS_200, 0.75f, 14f));
        header.setPadding(SolTheme.dp(context, 10), SolTheme.dp(context, 7),
                SolTheme.dp(context, 8), SolTheme.dp(context, 7));

        TextView grip = new TextView(context);
        grip.setText("⋮");
        grip.setTextColor(SolTheme.OS_400);
        grip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        grip.setPadding(0, 0, SolTheme.dp(context, 6), 0);
        header.addView(grip);

        LinearLayout titleCol = new LinearLayout(context);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleCol.setLayoutParams(titleLp);

        TextView titleView = new TextView(context);
        titleView.setText(spec.title);
        titleView.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        titleView.setTextColor(SolTheme.OS_900);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        titleCol.addView(titleView);

        if (!spec.subtitle.isEmpty()) {
            TextView subView = new TextView(context);
            subView.setText(spec.subtitle);
            subView.setTypeface(SolTheme.FONT_MONO);
            subView.setTextColor(SolTheme.OS_400);
            subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            titleCol.addView(subView);
        }
        header.addView(titleCol);
        header.addView(makeActionChip("–", false, v -> setMinimized(true)));
        header.addView(makeActionChip("×", false, v -> dismissFromUi()));
        attachDragHandler(header);
        cardBodyContainer.addView(header);

        // Scrollable body capped so total height stays <= MAX_CARD_HEIGHT_DP (280dp)
        ScrollView scroll = new ScrollView(context);
        int maxBodyHeightPx = SolTheme.dp(context, Math.min(MAX_CARD_HEIGHT_DP, spec.cardHeightDp) - 46);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, maxBodyHeightPx));

        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(SolTheme.dp(context, 10), SolTheme.dp(context, 8),
                SolTheme.dp(context, 10), SolTheme.dp(context, 10));

        JSONArray widgets = spec.getWidgets();
        for (int i = 0; i < widgets.length(); i++) {
            JSONObject w = widgets.optJSONObject(i);
            if (w == null) continue;
            View v = renderWidget(w, state, computed);
            if (v != null) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = SolTheme.dp(context, 7);
                v.setLayoutParams(lp);
                body.addView(v);
            }
        }
        scroll.addView(body);
        cardBodyContainer.addView(scroll);
    }

    private View renderWidget(JSONObject w, JSONObject state, JSONObject computed) {
        String type = w.optString("type", "");
        switch (type) {
            case "metric":
                return renderMetricWidget(w, state, computed);
            case "sparkline":
                return renderSparklineWidget(w, state);
            case "stepper":
                return renderStepperWidget(w, state);
            case "slider":
                return renderSliderWidget(w, state);
            case "checklist":
                return renderChecklistWidget(w, state);
            case "segment_bar":
                return renderSegmentBarWidget(w, state);
            case "button_row":
                return renderButtonRowWidget(w, state);
            default:
                return null;
        }
    }

    private View renderMetricWidget(JSONObject w, JSONObject state, JSONObject computed) {
        String valKey = w.optString("stateKey", "");
        String compKey = w.optString("computedKey", "");
        Object raw = !compKey.isEmpty() ? computed.opt(compKey) : state.opt(valKey);
        String formatted = formatMetricValue(raw, w.optString("format", "plain"));
        if (formatted.isEmpty() && !valKey.isEmpty()) return null;

        boolean alert = !w.optString("alertComputedKey", "").isEmpty()
                && toBoolean(computed.opt(w.optString("alertComputedKey")), false);

        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(SolTheme.roundedBox(
                context,
                alert ? SolTheme.OS_900 : SolTheme.OS_50,
                alert ? SolTheme.OS_1000 : SolTheme.OS_200,
                1f, 10f));
        box.setPadding(SolTheme.dp(context, 9), SolTheme.dp(context, 6),
                SolTheme.dp(context, 9), SolTheme.dp(context, 6));

        LinearLayout top = new LinearLayout(context);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView lbl = new TextView(context);
        lbl.setText(w.optString("label", ""));
        lbl.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        lbl.setTextColor(alert ? SolTheme.OS_200 : SolTheme.OS_400);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(lbl);

        String badgeText = "";
        if (!w.optString("badgeComputedKey", "").isEmpty()) {
            badgeText = String.valueOf(computed.opt(w.optString("badgeComputedKey")));
        } else if (!w.optString("badgeStateKey", "").isEmpty()) {
            badgeText = String.valueOf(state.opt(w.optString("badgeStateKey")));
        }
        if (!badgeText.isEmpty() && !"null".equals(badgeText)) {
            TextView badge = new TextView(context);
            badge.setText(badgeText);
            badge.setTypeface(SolTheme.FONT_MONO);
            badge.setTextColor(alert ? SolTheme.OS_900 : SolTheme.OS_0);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
            badge.setBackground(SolTheme.pill(context, alert ? SolTheme.OS_0 : SolTheme.OS_900, SolTheme.OS_900, 0f));
            badge.setPadding(SolTheme.dp(context, 6), SolTheme.dp(context, 2),
                    SolTheme.dp(context, 6), SolTheme.dp(context, 2));
            top.addView(badge);
        }
        box.addView(top);

        TextView valView = new TextView(context);
        valView.setText(formatted);
        valView.setTypeface(SolTheme.FONT_MONO);
        valView.setTextColor(alert ? SolTheme.OS_0 : SolTheme.OS_900);
        valView.setTextSize(TypedValue.COMPLEX_UNIT_SP, formatted.length() > 26 ? 11f : 14f);
        box.addView(valView);
        return box;
    }

    private View renderSparklineWidget(JSONObject w, JSONObject state) {
        LinearLayout wrap = new LinearLayout(context);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackground(SolTheme.roundedBox(context, SolTheme.OS_50, SolTheme.OS_200, 1f, 10f));
        wrap.setPadding(SolTheme.dp(context, 8), SolTheme.dp(context, 6),
                SolTheme.dp(context, 8), SolTheme.dp(context, 6));

        TextView lbl = new TextView(context);
        lbl.setText(w.optString("label", "Sparkline"));
        lbl.setTypeface(SolTheme.FONT_MONO);
        lbl.setTextColor(SolTheme.OS_400);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        wrap.addView(lbl);

        JSONArray arr = state.optJSONArray(w.optString("stateKey"));
        double[] pts = new double[arr != null ? arr.length() : 0];
        for (int i = 0; i < pts.length; i++) pts[i] = toDouble(arr.opt(i), 0.0);
        double threshold = toDouble(w.opt("threshold"), -1.0);

        SparklineView sv = new SparklineView(context, pts, threshold);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, SolTheme.dp(context, 48)));
        wrap.addView(sv);
        return wrap;
    }

    private View renderStepperWidget(JSONObject w, JSONObject state) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(SolTheme.roundedBox(context, SolTheme.OS_50, SolTheme.OS_200, 1f, 10f));
        row.setPadding(SolTheme.dp(context, 10), SolTheme.dp(context, 6),
                SolTheme.dp(context, 8), SolTheme.dp(context, 6));

        TextView lbl = new TextView(context);
        lbl.setText(w.optString("label", "Count"));
        lbl.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        lbl.setTextColor(SolTheme.OS_900);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(lbl);

        String decAct = w.optString("decrementAction", "");
        String incAct = w.optString("incrementAction", "");
        row.addView(makeActionChip("−", false, v -> dispatchAction(decAct, null)));

        TextView val = new TextView(context);
        val.setText(String.valueOf(Math.round(toDouble(state.opt(w.optString("stateKey")), 0.0))));
        val.setTypeface(SolTheme.FONT_MONO);
        val.setTextColor(SolTheme.OS_900);
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        val.setPadding(SolTheme.dp(context, 10), 0, SolTheme.dp(context, 10), 0);
        row.addView(val);

        row.addView(makeActionChip("+", false, v -> dispatchAction(incAct, null)));
        return row;
    }

    private View renderSliderWidget(JSONObject w, JSONObject state) {
        LinearLayout wrap = new LinearLayout(context);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackground(SolTheme.roundedBox(context, SolTheme.OS_50, SolTheme.OS_200, 1f, 10f));
        wrap.setPadding(SolTheme.dp(context, 8), SolTheme.dp(context, 6),
                SolTheme.dp(context, 8), SolTheme.dp(context, 6));

        double min = toDouble(w.opt("min"), 0.0);
        double max = Math.max(min + 1.0, toDouble(w.opt("max"), 100.0));
        double val = toDouble(state.opt(w.optString("stateKey")), min);
        double markerA = !w.optString("markerAKey", "").isEmpty()
                ? toDouble(state.opt(w.optString("markerAKey")), -1.0) : -1.0;
        double markerB = !w.optString("markerBKey", "").isEmpty()
                ? toDouble(state.opt(w.optString("markerBKey")), -1.0) : -1.0;
        String changeAct = w.optString("changeAction", "");

        WaveformSliderView bar = new WaveformSliderView(context, min, max, val, markerA, markerB, newVal -> {
            try {
                dispatchAction(changeAct, new JSONObject().put("value", Math.round(newVal)));
            } catch (JSONException ignored) {
            }
        });
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, SolTheme.dp(context, 38)));
        wrap.addView(bar);
        return wrap;
    }

    private View renderChecklistWidget(JSONObject w, JSONObject state) {
        LinearLayout col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        JSONArray items = state.optJSONArray(w.optString("stateKey"));
        if (items == null) return col;
        String toggleAct = w.optString("toggleAction", "");
        boolean showTimeBox = w.optBoolean("showTimeBox", false);

        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            final int idx = i;
            boolean done = item.optBoolean("done", false);
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(SolTheme.roundedBox(
                    context, done ? SolTheme.OS_150 : SolTheme.OS_0, SolTheme.OS_200, 1f, 8f));
            row.setPadding(SolTheme.dp(context, 8), SolTheme.dp(context, 6),
                    SolTheme.dp(context, 8), SolTheme.dp(context, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = SolTheme.dp(context, 4);
            row.setLayoutParams(lp);

            TextView check = new TextView(context);
            check.setText(done ? "☑" : "☐");
            check.setTextColor(SolTheme.OS_900);
            check.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            check.setPadding(0, 0, SolTheme.dp(context, 6), 0);
            row.addView(check);

            TextView txt = new TextView(context);
            txt.setText(item.optString("label", ""));
            txt.setTypeface(SolTheme.FONT_SANS_MEDIUM);
            txt.setTextColor(done ? SolTheme.OS_400 : SolTheme.OS_900);
            txt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            txt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(txt);

            if (showTimeBox && item.has("minutes")) {
                TextView mins = new TextView(context);
                mins.setText(item.optInt("minutes", 0) + "m");
                mins.setTypeface(SolTheme.FONT_MONO);
                mins.setTextColor(SolTheme.OS_400);
                mins.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
                row.addView(mins);
            }

            row.setOnClickListener(v -> {
                try {
                    dispatchAction(toggleAct, new JSONObject().put("index", idx));
                } catch (JSONException ignored) {
                }
            });
            col.addView(row);
        }
        return col;
    }

    private View renderSegmentBarWidget(JSONObject w, JSONObject state) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        JSONArray opts = w.optJSONArray("options");
        if (opts == null || opts.length() == 0) return row;
        String current = String.valueOf(state.opt(w.optString("stateKey")));
        String selectAct = w.optString("selectAction", "");

        for (int i = 0; i < opts.length(); i++) {
            final String opt = opts.optString(i, "");
            boolean active = opt.equals(current);
            TextView pill = new TextView(context);
            pill.setText(opt);
            pill.setGravity(Gravity.CENTER);
            pill.setTypeface(SolTheme.FONT_MONO);
            pill.setTextColor(active ? SolTheme.OS_0 : SolTheme.OS_900);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
            pill.setBackground(SolTheme.roundedBox(
                    context, active ? SolTheme.OS_900 : SolTheme.OS_50,
                    active ? SolTheme.OS_1000 : SolTheme.OS_200, 1f, 8f));
            pill.setPadding(SolTheme.dp(context, 4), SolTheme.dp(context, 6),
                    SolTheme.dp(context, 4), SolTheme.dp(context, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = SolTheme.dp(context, 4);
            pill.setLayoutParams(lp);
            pill.setOnClickListener(v -> {
                try {
                    dispatchAction(selectAct, new JSONObject().put("value", opt));
                } catch (JSONException ignored) {
                }
            });
            row.addView(pill);
        }
        return row;
    }

    private View renderButtonRowWidget(JSONObject w, JSONObject state) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        JSONArray btns = w.optJSONArray("buttons");
        if (btns == null) return row;

        for (int i = 0; i < btns.length(); i++) {
            JSONObject b = btns.optJSONObject(i);
            if (b == null) continue;
            String label = b.optString("label", "Action");
            String action = b.optString("action", "");
            String style = b.optString("style", "secondary");
            String activeKey = b.optString("activeStateKey", "");
            boolean isPrimary = "primary".equals(style)
                    || (!activeKey.isEmpty() && toBoolean(state.opt(activeKey), false));

            TextView tv = new TextView(context);
            tv.setText(label);
            tv.setGravity(Gravity.CENTER);
            tv.setTypeface(SolTheme.FONT_SANS_MEDIUM);
            tv.setTextColor(isPrimary ? SolTheme.OS_0 : SolTheme.OS_900);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            tv.setBackground(SolTheme.roundedBox(
                    context, isPrimary ? SolTheme.OS_900 : SolTheme.OS_0,
                    isPrimary ? SolTheme.OS_1000 : SolTheme.OS_900, 1f, 8f));
            tv.setPadding(SolTheme.dp(context, 6), SolTheme.dp(context, 7),
                    SolTheme.dp(context, 6), SolTheme.dp(context, 7));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = SolTheme.dp(context, 5);
            tv.setLayoutParams(lp);
            tv.setOnClickListener(v -> dispatchAction(action, null));
            row.addView(tv);
        }
        return row;
    }

    private TextView makeActionChip(String label, boolean inverted, View.OnClickListener listener) {
        TextView tv = new TextView(context);
        tv.setText(label);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(SolTheme.FONT_MONO);
        tv.setTextColor(inverted ? SolTheme.OS_900 : SolTheme.OS_900);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tv.setBackground(SolTheme.pill(
                context, inverted ? SolTheme.OS_0 : SolTheme.OS_150, SolTheme.OS_200, 1f));
        int hp = SolTheme.dp(context, 8);
        int vp = SolTheme.dp(context, 3);
        tv.setPadding(hp, vp, hp, vp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = SolTheme.dp(context, 5);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(listener);
        return tv;
    }

    private void attachDragHandler(View handle) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            private float startRawX, startRawY;
            private int startX, startY;
            private boolean dragging;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (layoutParams == null || windowManager == null) return false;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startRawX = e.getRawX();
                        startRawY = e.getRawY();
                        startX = layoutParams.x;
                        startY = layoutParams.y;
                        dragging = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = Math.round(e.getRawX() - startRawX);
                        int dy = Math.round(e.getRawY() - startRawY);
                        if (Math.abs(dx) > 4 || Math.abs(dy) > 4) dragging = true;
                        if (dragging) {
                            layoutParams.x = Math.max(0, startX + dx);
                            layoutParams.y = Math.max(0, startY + dy);
                            try {
                                windowManager.updateViewLayout(overlayRoot, layoutParams);
                            } catch (Throwable ignored) {
                            }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        return dragging;
                    default:
                        return false;
                }
            }
        });
    }

    private void dismissFromUi() {
        String slot = activeSlotId;
        String appId = getActiveAppletId();
        DismissCallback cb = dismissCallback;
        deactivate();
        if (cb != null) {
            cb.onAppletDismissed(slot, appId);
        }
    }

    // -------------------------------------------------------------------------
    // Custom Crisp Monochrome Views (60-120Hz LivePaper GPU Canvas)
    // -------------------------------------------------------------------------

    private static final class SparklineView extends View {
        private final double[] points;
        private final double threshold;
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        SparklineView(Context ctx, double[] points, double threshold) {
            super(ctx);
            this.points = points != null ? points : new double[0];
            this.threshold = threshold;
            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(SolTheme.dpf(ctx, 2f));
            linePaint.setColor(SolTheme.OS_900);
            dashPaint.setStyle(Paint.Style.STROKE);
            dashPaint.setStrokeWidth(SolTheme.dpf(ctx, 1f));
            dashPaint.setColor(SolTheme.OS_400);
            dashPaint.setPathEffect(new DashPathEffect(new float[]{6f, 4f}, 0f));
            dotPaint.setStyle(Paint.Style.FILL);
            dotPaint.setColor(SolTheme.OS_900);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(SolTheme.dpf(ctx, 1.5f));
            ringPaint.setColor(SolTheme.OS_0);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (points.length == 0) return;
            float pad = 8f;
            float w = Math.max(1f, getWidth() - pad * 2);
            float h = Math.max(1f, getHeight() - pad * 2);
            double maxVal = Math.max(threshold > 0 ? threshold * 1.25 : 1.0, 1.0);
            for (double p : points) maxVal = Math.max(maxVal, p);

            if (threshold > 0) {
                float ty = pad + h - (float) ((threshold / maxVal) * h);
                canvas.drawLine(pad, ty, pad + w, ty, dashPaint);
            }

            Path path = new Path();
            for (int i = 0; i < points.length; i++) {
                float x = points.length == 1 ? pad + w / 2f : pad + (w * i) / (points.length - 1);
                float y = pad + h - (float) ((points[i] / maxVal) * h);
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            canvas.drawPath(path, linePaint);

            for (int i = 0; i < points.length; i++) {
                float x = points.length == 1 ? pad + w / 2f : pad + (w * i) / (points.length - 1);
                float y = pad + h - (float) ((points[i] / maxVal) * h);
                float r = (threshold > 0 && points[i] > threshold) ? 5.5f : 3f;
                canvas.drawCircle(x, y, r, dotPaint);
                if (threshold > 0 && points[i] > threshold) {
                    canvas.drawCircle(x, y, r - 1.5f, ringPaint);
                }
            }
        }
    }

    private static final class WaveformSliderView extends View {
        interface OnSeek {
            void onSeek(double value);
        }

        private final double min, max, value, markerA, markerB;
        private final OnSeek onSeek;
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cursorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        WaveformSliderView(Context ctx, double min, double max, double value,
                           double markerA, double markerB, OnSeek onSeek) {
            super(ctx);
            this.min = min;
            this.max = max;
            this.value = value;
            this.markerA = markerA;
            this.markerB = markerB;
            this.onSeek = onSeek;
            barPaint.setColor(SolTheme.OS_200);
            activePaint.setColor(SolTheme.OS_900);
            cursorPaint.setColor(SolTheme.OS_1000);
            cursorPaint.setStrokeWidth(SolTheme.dpf(ctx, 2.5f));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int bars = 28;
            float w = getWidth();
            float h = getHeight();
            float step = w / bars;
            double lo = Math.min(markerA, markerB);
            double hi = Math.max(markerA, markerB);
            for (int i = 0; i < bars; i++) {
                double pos = min + ((max - min) * i) / (bars - 1);
                boolean inLoop = markerA >= 0 && markerB >= 0 && pos >= lo && pos <= hi;
                float amp = (float) (0.28 + 0.62 * Math.abs(Math.sin(i * 0.65 + 0.4)));
                float bh = h * amp;
                float left = i * step + 1.5f;
                canvas.drawRect(left, (h - bh) / 2f, left + Math.max(2f, step - 3f), (h + bh) / 2f,
                        inLoop ? activePaint : barPaint);
            }
            float cx = (float) (((value - min) / (max - min)) * w);
            canvas.drawLine(cx, 0, cx, h, cursorPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                    || event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                float frac = Math.max(0f, Math.min(1f, event.getX() / Math.max(1f, getWidth())));
                if (onSeek != null) onSeek.onSeek(min + frac * (max - min));
                return true;
            }
            return super.onTouchEvent(event);
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static JSONObject numVar(double init, double min, double max) throws JSONException {
        return new JSONObject().put("type", "number").put("initial", init).put("min", min).put("max", max);
    }

    private static JSONObject boolVar(boolean init) throws JSONException {
        return new JSONObject().put("type", "boolean").put("initial", init);
    }

    private static JSONObject strVar(String init) throws JSONException {
        return new JSONObject().put("type", "string").put("initial", init);
    }

    private static JSONObject btn(String label, String action, String style) throws JSONException {
        return new JSONObject().put("label", label).put("action", action).put("style", style);
    }

    private static String formatMetricValue(Object raw, String format) {
        if (raw == null) return "";
        if ("mmss".equals(format)) {
            int s = Math.max(0, (int) Math.round(toDouble(raw, 0.0)));
            return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
        }
        if ("sec".equals(format)) {
            return String.format(Locale.US, "%.1fs", toDouble(raw, 0.0));
        }
        return String.valueOf(raw);
    }

    private static double clampNumber(double v, JSONObject varDef) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return 0.0;
        double r = v;
        if (varDef != null) {
            if (varDef.has("min")) r = Math.max(toDouble(varDef.opt("min"), r), r);
            if (varDef.has("max")) r = Math.min(toDouble(varDef.opt("max"), r), r);
        }
        return r;
    }

    private static double toDouble(Object raw, double fallback) {
        if (raw instanceof Number) return ((Number) raw).doubleValue();
        if (raw == null) return fallback;
        try {
            return Double.parseDouble(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean toBoolean(Object raw, boolean fallback) {
        if (raw instanceof Boolean) return (Boolean) raw;
        if (raw == null) return fallback;
        String s = String.valueOf(raw).trim().toLowerCase(Locale.US);
        if ("true".equals(s) || "1".equals(s) || "yes".equals(s)) return true;
        if ("false".equals(s) || "0".equals(s) || "no".equals(s)) return false;
        return fallback;
    }

    private static String truncateString(String s) {
        if (s == null) return "";
        return s.length() > MAX_STRING_LENGTH ? s.substring(0, MAX_STRING_LENGTH) : s;
    }

    private static boolean isGrayscaleHex(String hex) {
        String u = hex.trim().toUpperCase(Locale.US);
        if ("#DCD5C9".equals(u)) return true;
        if (!u.matches("#[0-9A-F]{6}")) return false;
        int r = Integer.parseInt(u.substring(1, 3), 16);
        int g = Integer.parseInt(u.substring(3, 5), 16);
        int b = Integer.parseInt(u.substring(5, 7), 16);
        return Math.abs(r - g) <= 2 && Math.abs(g - b) <= 2;
    }

    private static long elapsedMicros(long startNs) {
        return Math.max(0L, (System.nanoTime() - startNs) / 1000L);
    }

    private static JSONObject cloneJsonObject(JSONObject src) {
        if (src == null) return new JSONObject();
        try {
            return new JSONObject(src.toString());
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    private static JSONObject parseObjectSafe(String raw) {
        try {
            return raw != null ? new JSONObject(raw) : new JSONObject();
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    private static JSONArray parseArraySafe(String raw) {
        try {
            return raw != null ? new JSONArray(raw) : new JSONArray();
        } catch (JSONException e) {
            return new JSONArray();
        }
    }
}

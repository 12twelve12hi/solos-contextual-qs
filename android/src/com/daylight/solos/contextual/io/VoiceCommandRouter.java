package com.daylight.solos.contextual.io;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java natural-language & batch intent router for Pillar 1: Universal New Input Layer.
 *
 * Parses spoken or typed utterances (plus Spatial Bulk-Lasso selections and named Multi-Step Macros)
 * into a deterministic, previewable, reversible {@link ParsedInputPlan} of typed {@link ActionStep}s
 * with confidence scores, Sol:OS capability tiers (0-3), and JSON serialization.
 *
 * Zero Android UI dependencies so JVM unit suites (SmokeTest) and headless services can invoke
 * {@link #parse(String, String)} directly.
 */
public final class VoiceCommandRouter {

    // Unified Input Modality identifiers (aligned with .solshim/2.0 inputs[])
    public static final String MODALITY_VOICE_COMMANDER = "voice_commander";
    public static final String MODALITY_SPATIAL_LASSO = "spatial_lasso";
    public static final String MODALITY_MACRO_SEQUENCE = "macro_sequence";
    public static final String MODALITY_INK_CHECKLIST = "ink_checklist_modal";
    public static final String MODALITY_MICRO_FORM = "micro_form";

    // Sol:OS Least-Privilege Capability Tiers
    public static final int TIER_LOCAL_OVERLAY = 0;
    public static final int TIER_HARDWARE_MEDIA = 1;
    public static final int TIER_INTENT_API = 2;
    public static final int TIER_A11Y_MUTATION = 3;

    // Canonical Android packages for flagship Sol:OS app packs
    public static final String PKG_ZOOM = "us.zoom.videomeetings";
    public static final String PKG_TODOIST = "com.todoist";
    public static final String PKG_CALENDAR = "com.google.android.calendar";
    public static final String PKG_EMAIL = "com.google.android.gm";
    public static final String PKG_SPOTIFY = "com.spotify.music";
    public static final String PKG_KINDLE = "com.amazon.kindle";
    public static final String PKG_CHATGPT = "com.openai.chatgpt";
    public static final String PKG_ANKI = "com.ichi2.anki";

    // Sensitive package fragments hard-blocked from automated input mutation.
    // Note: bare "bank" substring is NOT used so student exam-prep apps (e.g. com.uworld.qbank,
    // org.medschool.questionbank) are never falsely blocked; segment-bounded BANK_SEGMENT_PATTERN
    // plus explicit vendor tokens catch real banking/financial apps.
    private static final Pattern BANK_SEGMENT_PATTERN = Pattern.compile(
            "(^|[._-])(bank|mbank|ebank|mybank|usbank|citibank|firstbank|netbank|neobank)([._-]|$)|banking",
            Pattern.CASE_INSENSITIVE);
    private static final List<String> RESTRICTED_PACKAGE_TOKENS = Collections.unmodifiableList(Arrays.asList(
            "chase", "wellsfargo", "bofa", "bankofamerica", "citi", "citibank", "capitalone",
            "amex", "usbank", "allybank", "sofibank", "hsbc", "barclays", "truist", "mercury.bank",
            "venmo", "cashapp", "paypal", "robinhood", "coinbase", "schwab", "fidelity", "vanguard",
            "1password", "onepassword", "password", "passkey", "bitwarden", "lastpass", "dashlane",
            "keepass", "proton.android.pass", "authenticator", "authy", "duo.mobile", "yubico",
            "aegis", "totp", "2fa", "mychart", "healthconnect", "betterhelp", "talkspace",
            "permissioncontroller", "packageinstaller", "gms.auth", "systemui.keyguard",
            "wallet", "keychain", "settings.security"
    ));

    private static final Pattern QUOTED_TASK_PATTERN = Pattern.compile(
            "['\"\u2018\u2019\u201C\u201D]([^'\"\u2018\u2019\u201C\u201D]{2,96})['\"\u2018\u2019\u201C\u201D]\\s*([^,'\"&;]{0,42})?");
    private static final Pattern TIME_PATTERN = Pattern.compile(
            "\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DAY_PATTERN = Pattern.compile(
            "\\b(today|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday|next week)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern LATE_MINUTES_PATTERN = Pattern.compile(
            "\\b(\\d{1,2})\\s*(?:m|min|mins|minute|minutes)\\s*(?:late|behind)?\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SLEEP_MINUTES_PATTERN = Pattern.compile(
            "\\b(\\d{1,3})\\s*(?:m|min|mins|minute|minutes)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PRIORITY_PATTERN = Pattern.compile(
            "\\bp([1-4])\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PERSON_PING_PATTERN = Pattern.compile(
            "(?:let|ping|tell|notify|text|message|email|reply to)\\s+([A-Z][a-z]{1,24}|rachel|alex|sam|team)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SPEED_PATTERN = Pattern.compile(
            "\\b(0\\.8|1\\.0|1\\.2|1\\.25|1\\.5|1\\.75|2\\.0|2)\\s*[x\u00d7]\\b",
            Pattern.CASE_INSENSITIVE);

    private VoiceCommandRouter() {}

    /**
     * Single typed mutation or OS action inside a {@link ParsedInputPlan}.
     */
    public static final class ActionStep {
        public final String id;
        public final String action;
        public final String targetPackage;
        public final String targetAppId;
        public final String preview;
        public final double confidence;
        public final int capabilityTier;
        public final boolean reversible;
        public final boolean requiresConfirmation;
        public final Map<String, String> params;

        public ActionStep(
                String id,
                String action,
                String targetPackage,
                String targetAppId,
                String preview,
                double confidence,
                int capabilityTier,
                boolean reversible,
                boolean requiresConfirmation,
                Map<String, String> params) {
            this.id = id != null && !id.isEmpty() ? id : "step_1";
            this.action = action != null ? action : "generic_note";
            this.targetPackage = targetPackage != null ? targetPackage : "";
            this.targetAppId = targetAppId != null ? targetAppId : "generic";
            this.preview = preview != null ? preview : this.action;
            this.confidence = Math.max(0.0, Math.min(1.0, confidence));
            this.capabilityTier = Math.max(0, Math.min(3, capabilityTier));
            this.reversible = reversible;
            this.requiresConfirmation = requiresConfirmation;
            Map<String, String> copy = new LinkedHashMap<>();
            if (params != null) {
                for (Map.Entry<String, String> e : params.entrySet()) {
                    if (e.getKey() != null && e.getValue() != null) {
                        copy.put(e.getKey(), e.getValue());
                    }
                }
            }
            this.params = Collections.unmodifiableMap(copy);
        }

        public String getParam(String key, String fallback) {
            String v = params.get(key);
            return v != null ? v : fallback;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("id", id);
            obj.put("action", action);
            obj.put("targetPackage", targetPackage);
            obj.put("targetAppId", targetAppId);
            obj.put("preview", preview);
            obj.put("confidence", round2(confidence));
            obj.put("capabilityTier", capabilityTier);
            obj.put("reversible", reversible);
            obj.put("requiresConfirmation", requiresConfirmation);
            JSONObject pObj = new JSONObject();
            for (Map.Entry<String, String> e : params.entrySet()) {
                pObj.put(e.getKey(), e.getValue());
            }
            obj.put("params", pObj);
            return obj;
        }

        public static ActionStep fromJson(JSONObject obj) throws JSONException {
            if (obj == null) throw new JSONException("ActionStep JSON is null");
            Map<String, String> params = new LinkedHashMap<>();
            JSONObject pObj = obj.optJSONObject("params");
            if (pObj != null) {
                Iterator<String> keys = pObj.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    params.put(k, pObj.optString(k, ""));
                }
            }
            return new ActionStep(
                    obj.optString("id", "step_1"),
                    obj.optString("action", "generic_note"),
                    obj.optString("targetPackage", ""),
                    obj.optString("targetAppId", "generic"),
                    obj.optString("preview", ""),
                    obj.optDouble("confidence", 0.8),
                    obj.optInt("capabilityTier", TIER_LOCAL_OVERLAY),
                    obj.optBoolean("reversible", true),
                    obj.optBoolean("requiresConfirmation", false),
                    params
            );
        }
    }

    /**
     * Complete staged mutation plan produced by {@link VoiceCommandRouter}.
     */
    public static final class ParsedInputPlan {
        public final String planId;
        public final String modality;
        public final String transcript;
        public final String targetPackage;
        public final String targetAppId;
        public final String summary;
        public final double overallConfidence;
        public final int maxCapabilityTier;
        public final boolean blockedBySafetyPolicy;
        public final String safetyReason;
        public final long parsedAtMs;
        public final List<ActionStep> steps;

        public ParsedInputPlan(
                String planId,
                String modality,
                String transcript,
                String targetPackage,
                String targetAppId,
                String summary,
                double overallConfidence,
                int maxCapabilityTier,
                boolean blockedBySafetyPolicy,
                String safetyReason,
                long parsedAtMs,
                List<ActionStep> steps) {
            this.planId = planId != null ? planId : ("plan_" + UUID.randomUUID().toString().substring(0, 8));
            this.modality = modality != null ? modality : MODALITY_VOICE_COMMANDER;
            this.transcript = transcript != null ? transcript : "";
            this.targetPackage = targetPackage != null ? targetPackage : "";
            this.targetAppId = targetAppId != null ? targetAppId : "generic";
            this.summary = summary != null ? summary : "";
            this.overallConfidence = Math.max(0.0, Math.min(1.0, overallConfidence));
            this.maxCapabilityTier = Math.max(0, Math.min(3, maxCapabilityTier));
            this.blockedBySafetyPolicy = blockedBySafetyPolicy;
            this.safetyReason = safetyReason != null ? safetyReason : "";
            this.parsedAtMs = parsedAtMs > 0 ? parsedAtMs : System.currentTimeMillis();
            this.steps = Collections.unmodifiableList(
                    steps != null ? new ArrayList<>(steps) : Collections.emptyList());
        }

        public boolean isEmpty() {
            return steps.isEmpty();
        }

        public boolean hasReversibleSteps() {
            for (ActionStep s : steps) {
                if (s.reversible) return true;
            }
            return false;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("planId", planId);
            obj.put("modality", modality);
            obj.put("transcript", transcript);
            obj.put("targetPackage", targetPackage);
            obj.put("targetAppId", targetAppId);
            obj.put("summary", summary);
            obj.put("overallConfidence", round2(overallConfidence));
            obj.put("maxCapabilityTier", maxCapabilityTier);
            obj.put("blockedBySafetyPolicy", blockedBySafetyPolicy);
            obj.put("safetyReason", safetyReason);
            obj.put("parsedAtMs", parsedAtMs);
            JSONArray arr = new JSONArray();
            for (ActionStep s : steps) {
                arr.put(s.toJson());
            }
            obj.put("steps", arr);
            return obj;
        }

        public static ParsedInputPlan fromJson(JSONObject obj) throws JSONException {
            if (obj == null) throw new JSONException("ParsedInputPlan JSON is null");
            List<ActionStep> steps = new ArrayList<>();
            JSONArray arr = obj.optJSONArray("steps");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject item = arr.optJSONObject(i);
                    if (item != null) {
                        steps.add(ActionStep.fromJson(item));
                    }
                }
            }
            return new ParsedInputPlan(
                    obj.optString("planId", "plan_restored"),
                    obj.optString("modality", MODALITY_VOICE_COMMANDER),
                    obj.optString("transcript", ""),
                    obj.optString("targetPackage", ""),
                    obj.optString("targetAppId", "generic"),
                    obj.optString("summary", ""),
                    obj.optDouble("overallConfidence", 0.0),
                    obj.optInt("maxCapabilityTier", 0),
                    obj.optBoolean("blockedBySafetyPolicy", false),
                    obj.optString("safetyReason", ""),
                    obj.optLong("parsedAtMs", System.currentTimeMillis()),
                    steps
            );
        }
    }

    /**
     * Primary entry point: parse a natural-language voice or text command for a target Android package
     * (or canonical Sol:OS appId like "calendar", "todoist", "email", "spotify").
     */
    public static ParsedInputPlan parse(String transcript, String targetPackage) {
        String clean = transcript == null ? "" : transcript.trim();
        String pkg = resolvePackageName(targetPackage);
        String appId = resolveAppId(targetPackage);

        if (isSensitiveRestrictedPackage(pkg)) {
            return new ParsedInputPlan(
                    nextPlanId(),
                    MODALITY_VOICE_COMMANDER,
                    clean,
                    pkg,
                    appId,
                    "Blocked: automated input mutation disabled for sensitive banking/auth app",
                    1.0,
                    TIER_A11Y_MUTATION,
                    true,
                    "Package '" + pkg + "' matches Sol:OS banking/credential exclusion policy.",
                    System.currentTimeMillis(),
                    Collections.emptyList()
            );
        }

        if (clean.isEmpty()) {
            return new ParsedInputPlan(
                    nextPlanId(),
                    MODALITY_VOICE_COMMANDER,
                    "",
                    pkg,
                    appId,
                    "Speak or pick a command to stage actions",
                    0.0,
                    TIER_LOCAL_OVERLAY,
                    false,
                    "",
                    System.currentTimeMillis(),
                    Collections.emptyList()
            );
        }

        String lower = clean.toLowerCase(Locale.US);
        List<ActionStep> steps = new ArrayList<>();

        // Route based on app context + cross-app intent keywords
        boolean looksCalendar = "calendar".equals(appId)
                || lower.contains("after ")
                || lower.contains("block")
                || lower.contains("afternoon")
                || lower.contains("reschedule")
                || lower.contains("running") && lower.contains("late")
                || (lower.contains("push ") && (lower.contains("pm") || lower.contains("am") || lower.contains("thursday") || lower.contains("tomorrow")));

        boolean looksTodoist = "todoist".equals(appId)
                || lower.startsWith("add ")
                || lower.contains(" add ")
                || lower.contains("task")
                || lower.contains("overdue")
                || lower.contains("todo");

        boolean looksEmail = "email".equals(appId)
                || lower.contains("newsletter")
                || lower.contains("archive")
                || lower.contains("draft reply")
                || lower.contains("inbox")
                || lower.contains("unread");

        boolean looksSpotify = "spotify".equals(appId)
                || lower.contains("playlist")
                || lower.contains("sleep fade")
                || lower.contains("sleep timer")
                || lower.contains("queue ")
                || (lower.contains("speed") && SPEED_PATTERN.matcher(lower).find());

        boolean looksZoom = "zoom".equals(appId)
                || lower.contains("bookmark")
                || lower.contains("light ring")
                || lower.contains("mute mic");

        boolean looksKindle = "kindle".equals(appId)
                || lower.contains("highlight")
                || lower.contains("reading ruler");

        boolean looksAnki = "anki".equals(appId)
                || lower.contains("anki")
                || lower.contains("flashcard")
                || lower.contains("cloze")
                || lower.contains("hard card");

        boolean looksChatGpt = "chatgpt".equals(appId)
                || lower.contains("summarize")
                || lower.contains("prompt ");

        if (looksCalendar) {
            parseCalendarIntents(clean, lower, steps);
        }
        if (looksTodoist) {
            parseTodoistIntents(clean, lower, steps);
        }
        if (looksEmail) {
            parseEmailIntents(clean, lower, steps);
        }
        if (looksSpotify) {
            parseSpotifyIntents(clean, lower, steps);
        }
        if (looksZoom) {
            parseZoomIntents(clean, lower, steps);
        }
        if (looksKindle) {
            parseKindleIntents(clean, lower, steps);
        }
        if (looksAnki) {
            parseAnkiIntents(clean, lower, steps);
        }
        if (looksChatGpt) {
            parseChatGptIntents(clean, lower, steps);
        }

        // Cross-app "let X know / ping X" detection if not already emitted by calendar/email
        if (!hasAction(steps, "send_quick_ping") && !hasAction(steps, "draft_reply")) {
            Matcher pingM = PERSON_PING_PATTERN.matcher(clean);
            if (pingM.find() && (lower.contains("let ") || lower.contains("ping ") || lower.contains("tell ") || lower.contains("notify "))) {
                String recipient = capitalizeName(pingM.group(1));
                String msg = extractLateMessage(clean, lower);
                Map<String, String> params = new LinkedHashMap<>();
                params.put("recipient", recipient);
                params.put("message", msg);
                Matcher lateM = LATE_MINUTES_PATTERN.matcher(lower);
                if (lateM.find()) {
                    params.put("etaMinutes", lateM.group(1));
                }
                steps.add(new ActionStep(
                        nextStepId(steps),
                        "send_quick_ping",
                        PKG_EMAIL,
                        "email",
                        "Send quick ping to " + recipient + ": \"" + msg + "\"",
                        0.93,
                        TIER_INTENT_API,
                        true,
                        true,
                        params
                ));
            }
        }

        // Fallback: safe structured capture so every spoken utterance yields a previewable plan
        if (steps.isEmpty()) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("text", clean);
            params.put("persistKey", "voice_capture_" + appId);
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "generic_note",
                    pkg,
                    appId,
                    "Capture note in " + displayName(appId) + ": \"" + truncate(clean, 56) + "\"",
                    0.64,
                    TIER_LOCAL_OVERLAY,
                    true,
                    false,
                    params
            ));
        }

        return finalizePlan(MODALITY_VOICE_COMMANDER, clean, pkg, appId, steps);
    }

    public static ParsedInputPlan parseForAppId(String transcript, String appId) {
        return parse(transcript, resolvePackageName(appId));
    }

    /**
     * Builds a previewable, reversible batch mutation plan from a Spatial Bulk-Lasso selection.
     */
    public static ParsedInputPlan buildBatchLassoPlan(
            String targetPackage,
            List<String> itemIds,
            List<String> itemLabels,
            String batchAction) {
        String pkg = resolvePackageName(targetPackage);
        String appId = resolveAppId(targetPackage);

        if (isSensitiveRestrictedPackage(pkg)) {
            return new ParsedInputPlan(
                    nextPlanId(),
                    MODALITY_SPATIAL_LASSO,
                    "Lasso: " + batchAction,
                    pkg,
                    appId,
                    "Blocked: spatial lasso disabled for sensitive banking/auth app",
                    1.0,
                    TIER_A11Y_MUTATION,
                    true,
                    "Package '" + pkg + "' matches Sol:OS banking/credential exclusion policy.",
                    System.currentTimeMillis(),
                    Collections.emptyList()
            );
        }

        List<String> safeIds = itemIds != null ? itemIds : Collections.emptyList();
        List<String> safeLabels = itemLabels != null ? itemLabels : Collections.emptyList();
        int count = Math.max(safeIds.size(), safeLabels.size());
        String actionKey = batchAction != null ? batchAction.trim().toLowerCase(Locale.US) : "defer_tomorrow";

        List<ActionStep> steps = new ArrayList<>();
        if (count > 0) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("itemIds", joinCsv(safeIds));
            params.put("itemLabels", joinCsv(safeLabels));
            params.put("count", String.valueOf(count));
            params.put("batchAction", actionKey);

            String preview;
            String normalizedAction;
            int tier = TIER_INTENT_API;

            switch (actionKey) {
                case "defer_tomorrow":
                case "defer":
                    normalizedAction = "lasso_defer_tomorrow";
                    params.put("targetDay", "Tomorrow");
                    preview = "Defer " + count + " selected " + itemNoun(appId, count) + " → Tomorrow";
                    break;
                case "archive_selected":
                case "archive":
                    normalizedAction = "lasso_archive";
                    preview = "Archive " + count + " selected " + itemNoun(appId, count);
                    break;
                case "tag_vip":
                case "vip":
                case "priority":
                    normalizedAction = "lasso_tag_vip";
                    params.put("tag", "VIP");
                    preview = "Tag " + count + " selected " + itemNoun(appId, count) + " as VIP / P1";
                    break;
                case "pipe_to_notes":
                case "notes":
                    normalizedAction = "lasso_pipe_to_notes";
                    params.put("destination", "Sol:OS Session Notes");
                    tier = TIER_LOCAL_OVERLAY;
                    preview = "Pipe " + count + " selected " + itemNoun(appId, count) + " → Sol:OS Notes";
                    break;
                case "mark_done":
                case "complete":
                    normalizedAction = "lasso_mark_done";
                    preview = "Mark " + count + " selected " + itemNoun(appId, count) + " complete";
                    break;
                default:
                    normalizedAction = "lasso_" + actionKey;
                    preview = "Apply '" + actionKey + "' to " + count + " selected " + itemNoun(appId, count);
                    break;
            }

            steps.add(new ActionStep(
                    "step_1",
                    normalizedAction,
                    pkg,
                    appId,
                    preview,
                    0.97,
                    tier,
                    true,
                    tier >= TIER_INTENT_API,
                    params
            ));
        }

        return finalizePlan(
                MODALITY_SPATIAL_LASSO,
                "Spatial Lasso (" + count + " items): " + actionKey,
                pkg,
                appId,
                steps
        );
    }

    /**
     * Builds a named Multi-Step Macro plan (e.g. Calendar "running_5m_late").
     */
    public static ParsedInputPlan buildMacroPlan(String targetPackage, String macroId) {
        String pkg = resolvePackageName(targetPackage);
        String appId = resolveAppId(targetPackage);
        String key = macroId == null ? "" : macroId.trim().toLowerCase(Locale.US);
        List<ActionStep> steps = new ArrayList<>();

        if ("running_5m_late".equals(key)) {
            Map<String, String> p1 = new LinkedHashMap<>();
            p1.put("recipient", "Rachel");
            p1.put("message", "Running 5m late — joining right away!");
            p1.put("etaMinutes", "5");
            steps.add(new ActionStep("step_1", "send_quick_ping", PKG_EMAIL, "email",
                    "Send quick ping to Rachel: \"Running 5m late\"", 0.98, TIER_INTENT_API, true, true, p1));

            Map<String, String> p2 = new LinkedHashMap<>();
            p2.put("note", "+5m ETA update sent via Sol:OS Macro");
            p2.put("shiftMinutes", "5");
            steps.add(new ActionStep("step_2", "update_event_note", PKG_CALENDAR, "calendar",
                    "Update active Calendar event note (+5m ETA)", 0.96, TIER_INTENT_API, true, false, p2));

            Map<String, String> p3 = new LinkedHashMap<>();
            p3.put("minutes", "5");
            p3.put("label", "ETA · 5m Late");
            steps.add(new ActionStep("step_3", "start_countdown_pill", PKG_CALENDAR, "calendar",
                    "Pin 5:00 live countdown pill in top margin", 0.99, TIER_LOCAL_OVERLAY, true, false, p3));
        } else if ("inbox_calm".equals(key)) {
            Map<String, String> p1 = new LinkedHashMap<>();
            p1.put("filter", "newsletters");
            steps.add(new ActionStep("step_1", "archive_emails", PKG_EMAIL, "email",
                    "Archive non-VIP newsletters", 0.95, TIER_INTENT_API, true, true, p1));

            Map<String, String> p2 = new LinkedHashMap<>();
            p2.put("recipient", "Rachel");
            p2.put("template", "Thanks Rachel — confirmed for tonight, bringing Q2 focus decision.");
            steps.add(new ActionStep("step_2", "draft_reply", PKG_EMAIL, "email",
                    "Open calm draft reply to Rachel", 0.93, TIER_LOCAL_OVERLAY, true, false, p2));
        } else if ("deep_focus_audio".equals(key)) {
            Map<String, String> p1 = new LinkedHashMap<>();
            p1.put("playlist", "Calm Focus · Ambient Instrumental");
            steps.add(new ActionStep("step_1", "queue_playlist", PKG_SPOTIFY, "spotify",
                    "Queue 'Calm Focus · Ambient Instrumental'", 0.96, TIER_HARDWARE_MEDIA, true, false, p1));

            Map<String, String> p2 = new LinkedHashMap<>();
            p2.put("minutes", "20");
            steps.add(new ActionStep("step_2", "set_sleep_fade", PKG_SPOTIFY, "spotify",
                    "Set 20m smooth sleep fade timer", 0.97, TIER_HARDWARE_MEDIA, true, false, p2));
        } else {
            Map<String, String> p1 = new LinkedHashMap<>();
            p1.put("macroId", key);
            steps.add(new ActionStep("step_1", "macro_step", pkg, appId,
                    "Execute macro '" + key + "' in " + displayName(appId), 0.85, TIER_LOCAL_OVERLAY, true, false, p1));
        }

        return finalizePlan(MODALITY_MACRO_SEQUENCE, "Macro: " + key, pkg, appId, steps);
    }

    public static List<String> getExampleCommands(String packageOrAppId) {
        String appId = resolveAppId(packageOrAppId);
        switch (appId) {
            case "calendar":
                return Arrays.asList(
                        "Push everything non-urgent after 3pm to Thursday and let Rachel know I'm 5m late",
                        "Move afternoon non-urgent blocks to tomorrow & ping Rachel",
                        "Running 5m late — update note and start 5m countdown"
                );
            case "todoist":
                return Arrays.asList(
                        "Add 'buy oats' tomorrow p2 and 'review deck' Friday",
                        "Add 2 tasks and defer overdue to tomorrow",
                        "Defer low-priority tasks to Friday"
                );
            case "email":
                return Arrays.asList(
                        "Archive newsletters and draft reply to Rachel",
                        "Mark newsletters read and tag Daylight Systems VIP",
                        "Draft reply to Rachel confirming tonight's 8pm call"
                );
            case "spotify":
                return Arrays.asList(
                        "Queue focus playlist and set 20m sleep fade",
                        "Set playback speed to 1.5x and like current track",
                        "Set 15m sleep fade and pause after"
                );
            case "zoom":
                return Arrays.asList(
                        "Bookmark this moment and add 'send Q2 memo' tomorrow p1",
                        "Let Rachel know I'm 5m late and start 5m countdown"
                );
            case "kindle":
                return Arrays.asList(
                        "Save current highlight to Anki and set 20m reading timer"
                );
            case "anki":
                return Arrays.asList(
                        "Defer hard cards to tomorrow and set 15m session cap"
                );
            case "chatgpt":
                return Arrays.asList(
                        "Summarize thread into 3 concise decisions and pipe to notes"
                );
            default:
                return Arrays.asList(
                        "Push everything non-urgent after 3pm to Thursday and let Rachel know I'm 5m late",
                        "Add 'buy oats' tomorrow p2 and 'review deck' Friday",
                        "Archive newsletters and draft reply to Rachel"
                );
        }
    }

    public static boolean isSensitiveRestrictedPackage(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) return false;
        String lower = packageName.trim().toLowerCase(Locale.US);
        if (BANK_SEGMENT_PATTERN.matcher(lower).find()) return true;
        for (String token : RESTRICTED_PACKAGE_TOKENS) {
            if (lower.contains(token)) return true;
        }
        return false;
    }

    public static String resolveAppId(String packageOrAppId) {
        if (packageOrAppId == null) return "generic";
        String s = packageOrAppId.trim().toLowerCase(Locale.US);
        if (s.equals("zoom") || s.contains("zoom")) return "zoom";
        if (s.equals("todoist") || s.contains("todoist")) return "todoist";
        if (s.equals("calendar") || s.contains("calendar")) return "calendar";
        if (s.equals("email") || s.contains("android.gm") || s.contains("mail") || s.contains("outlook")) return "email";
        if (s.equals("spotify") || s.contains("spotify")) return "spotify";
        if (s.equals("kindle") || s.contains("kindle")) return "kindle";
        if (s.equals("chatgpt") || s.contains("openai") || s.contains("chatgpt")) return "chatgpt";
        if (s.equals("anki") || s.contains("anki")) return "anki";
        return "generic";
    }

    public static String resolvePackageName(String packageOrAppId) {
        if (packageOrAppId == null || packageOrAppId.trim().isEmpty()) return PKG_CALENDAR;
        String trimmed = packageOrAppId.trim();
        if (trimmed.contains(".")) return trimmed;
        switch (trimmed.toLowerCase(Locale.US)) {
            case "zoom": return PKG_ZOOM;
            case "todoist": return PKG_TODOIST;
            case "calendar": return PKG_CALENDAR;
            case "email": return PKG_EMAIL;
            case "spotify": return PKG_SPOTIFY;
            case "kindle": return PKG_KINDLE;
            case "chatgpt": return PKG_CHATGPT;
            case "anki": return PKG_ANKI;
            default: return trimmed;
        }
    }

    // -------------------------------------------------------------------------
    // Domain Intent Parsers
    // -------------------------------------------------------------------------

    private static void parseCalendarIntents(String raw, String lower, List<ActionStep> steps) {
        if (lower.contains("push") || lower.contains("move") || lower.contains("reschedule") || lower.contains("defer")) {
            if (lower.contains("after ") || lower.contains("afternoon") || lower.contains("block")
                    || lower.contains("non-urgent") || lower.contains("non urgent") || lower.contains("meeting")
                    || lower.contains("everything")) {
                String cutoff = extractTimeCutoff(lower);
                String targetDay = extractTargetDay(lower, "Tomorrow");
                boolean nonUrgentOnly = lower.contains("non-urgent") || lower.contains("non urgent") || lower.contains("optional");

                Map<String, String> params = new LinkedHashMap<>();
                params.put("cutoffTime", cutoff);
                params.put("targetDay", targetDay);
                params.put("filter", nonUrgentOnly ? "non_urgent" : "all_after_cutoff");

                String scopeDesc = nonUrgentOnly ? "non-urgent blocks" : "events";
                steps.add(new ActionStep(
                        nextStepId(steps),
                        "reschedule_events",
                        PKG_CALENDAR,
                        "calendar",
                        "Move " + scopeDesc + " after " + cutoff + " → " + targetDay,
                        0.95,
                        TIER_INTENT_API,
                        true,
                        true,
                        params
                ));
            }
        }

        Matcher pingM = PERSON_PING_PATTERN.matcher(raw);
        if (pingM.find() && (lower.contains("let ") || lower.contains("ping") || lower.contains("tell ") || lower.contains("late"))) {
            String recipient = capitalizeName(pingM.group(1));
            String msg = extractLateMessage(raw, lower);
            Matcher lateM = LATE_MINUTES_PATTERN.matcher(lower);
            String eta = lateM.find() ? lateM.group(1) : "5";

            Map<String, String> params = new LinkedHashMap<>();
            params.put("recipient", recipient);
            params.put("message", msg);
            params.put("etaMinutes", eta);

            steps.add(new ActionStep(
                    nextStepId(steps),
                    "send_quick_ping",
                    PKG_EMAIL,
                    "email",
                    "Ping " + recipient + ": \"" + msg + "\"",
                    0.94,
                    TIER_INTENT_API,
                    true,
                    true,
                    params
            ));
        }

        if (lower.contains("late") || lower.contains("countdown") || lower.contains("update note")) {
            Matcher lateM = LATE_MINUTES_PATTERN.matcher(lower);
            String mins = lateM.find() ? lateM.group(1) : "5";
            if (lower.contains("update note") || lower.contains("running")) {
                Map<String, String> noteParams = new LinkedHashMap<>();
                noteParams.put("note", "Running " + mins + "m late — ETA updated");
                noteParams.put("shiftMinutes", mins);
                steps.add(new ActionStep(
                        nextStepId(steps),
                        "update_event_note",
                        PKG_CALENDAR,
                        "calendar",
                        "Append '+" + mins + "m ETA' note to active Calendar block",
                        0.91,
                        TIER_INTENT_API,
                        true,
                        false,
                        noteParams
                ));
            }
            if (lower.contains("countdown") || lower.contains("late")) {
                Map<String, String> pillParams = new LinkedHashMap<>();
                pillParams.put("minutes", mins);
                pillParams.put("label", "ETA · " + mins + "m");
                steps.add(new ActionStep(
                        nextStepId(steps),
                        "start_countdown_pill",
                        PKG_CALENDAR,
                        "calendar",
                        "Pin " + mins + ":00 countdown pill in top status margin",
                        0.93,
                        TIER_LOCAL_OVERLAY,
                        true,
                        false,
                        pillParams
                ));
            }
        }
    }

    private static void parseTodoistIntents(String raw, String lower, List<ActionStep> steps) {
        // 1. Quoted multi-task extraction: e.g. add 'buy oats' tomorrow p2 and 'review deck' Friday
        Matcher qm = QUOTED_TASK_PATTERN.matcher(raw);
        int quotedCount = 0;
        while (qm.find()) {
            String title = qm.group(1).trim();
            String trailing = qm.group(2) != null ? qm.group(2).trim() : "";
            String due = extractTargetDay(trailing.toLowerCase(Locale.US), "Today");
            String priority = extractPriority(trailing, "4");

            Map<String, String> params = new LinkedHashMap<>();
            params.put("title", title);
            params.put("due", due);
            params.put("priority", priority);

            steps.add(new ActionStep(
                    nextStepId(steps),
                    "create_task",
                    PKG_TODOIST,
                    "todoist",
                    "Add Todoist task: \"" + title + "\" (" + due + " · P" + priority + ")",
                    0.96,
                    TIER_INTENT_API,
                    true,
                    false,
                    params
            ));
            quotedCount++;
        }

        // 2. Numeric shorthand: "add 2 tasks"
        if (quotedCount == 0 && (lower.contains("add 2 tasks") || lower.contains("add two tasks"))) {
            String[][] presets = {
                    { "Buy oats", "Tomorrow", "2" },
                    { "Review deck", "Friday", "3" }
            };
            for (String[] p : presets) {
                Map<String, String> params = new LinkedHashMap<>();
                params.put("title", p[0]);
                params.put("due", p[1]);
                params.put("priority", p[2]);
                steps.add(new ActionStep(
                        nextStepId(steps),
                        "create_task",
                        PKG_TODOIST,
                        "todoist",
                        "Add Todoist task: \"" + p[0] + "\" (" + p[1] + " · P" + p[2] + ")",
                        0.92,
                        TIER_INTENT_API,
                        true,
                        false,
                        params
                ));
            }
            quotedCount = 2;
        }

        // 3. Unquoted single task: "add buy coffee tomorrow p2"
        if (quotedCount == 0 && (lower.startsWith("add ") || lower.contains("add task "))) {
            String body = raw.replaceFirst("(?i)^.*?add(?:\\s+task)?\\s+", "").trim();
            int splitIdx = body.toLowerCase(Locale.US).indexOf(" and defer");
            if (splitIdx > 0) body = body.substring(0, splitIdx).trim();
            String due = extractTargetDay(body.toLowerCase(Locale.US), "Today");
            String priority = extractPriority(body, "2");
            String cleanTitle = body
                    .replaceAll("(?i)\\b(today|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\b", "")
                    .replaceAll("(?i)\\bp[1-4]\\b", "")
                    .replaceAll("\\s{2,}", " ")
                    .trim();
            if (!cleanTitle.isEmpty()) {
                Map<String, String> params = new LinkedHashMap<>();
                params.put("title", cleanTitle);
                params.put("due", due);
                params.put("priority", priority);
                steps.add(new ActionStep(
                        nextStepId(steps),
                        "create_task",
                        PKG_TODOIST,
                        "todoist",
                        "Add Todoist task: \"" + cleanTitle + "\" (" + due + " · P" + priority + ")",
                        0.89,
                        TIER_INTENT_API,
                        true,
                        false,
                        params
                ));
            }
        }

        // 4. Defer overdue / low-priority tasks
        if (lower.contains("defer") && (lower.contains("overdue") || lower.contains("task") || lower.contains("low-priority") || lower.contains("low priority"))) {
            String targetDay = extractTargetDay(lower.substring(lower.indexOf("defer")), "Tomorrow");
            String filter = lower.contains("overdue") ? "overdue" : "low_priority";
            Map<String, String> params = new LinkedHashMap<>();
            params.put("filter", filter);
            params.put("targetDay", targetDay);
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "defer_overdue_tasks",
                    PKG_TODOIST,
                    "todoist",
                    "Defer " + ("overdue".equals(filter) ? "overdue" : "low-priority") + " tasks → " + targetDay,
                    0.93,
                    TIER_INTENT_API,
                    true,
                    true,
                    params
            ));
        }
    }

    private static void parseEmailIntents(String raw, String lower, List<ActionStep> steps) {
        if (lower.contains("archive") && (lower.contains("newsletter") || lower.contains("promo") || lower.contains("non-vip") || lower.contains("read"))) {
            String filter = lower.contains("newsletter") ? "newsletters" : "non_vip";
            Map<String, String> params = new LinkedHashMap<>();
            params.put("filter", filter);
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "archive_emails",
                    PKG_EMAIL,
                    "email",
                    "Archive " + ("newsletters".equals(filter) ? "newsletter threads" : "non-VIP emails"),
                    0.95,
                    TIER_INTENT_API,
                    true,
                    true,
                    params
            ));
        } else if (lower.contains("mark") && lower.contains("read")) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("filter", lower.contains("newsletter") ? "newsletters" : "all_unread");
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "mark_emails_read",
                    PKG_EMAIL,
                    "email",
                    "Mark matching emails as read",
                    0.92,
                    TIER_INTENT_API,
                    true,
                    false,
                    params
            ));
        }

        if (lower.contains("tag") && lower.contains("vip")) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("sender", lower.contains("daylight") ? "Daylight Systems" : "Selected sender");
            params.put("tag", "VIP");
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "tag_vip",
                    PKG_EMAIL,
                    "email",
                    "Tag " + params.get("sender") + " as VIP ★",
                    0.91,
                    TIER_INTENT_API,
                    true,
                    false,
                    params
            ));
        }

        if (lower.contains("draft reply") || lower.contains("reply to")) {
            Matcher pm = PERSON_PING_PATTERN.matcher(raw);
            String recipient = pm.find() ? capitalizeName(pm.group(1)) : "Rachel";
            String body = "Hi " + recipient + ", thanks for the note — confirmed and looking forward to it!";
            if (lower.contains("8pm") || lower.contains("tonight")) {
                body = "Hi " + recipient + ", confirmed for tonight's 8pm session — bringing one clear Q2 focus decision.";
            }
            Map<String, String> params = new LinkedHashMap<>();
            params.put("recipient", recipient);
            params.put("body", body);
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "draft_reply",
                    PKG_EMAIL,
                    "email",
                    "Stage draft reply to " + recipient,
                    0.94,
                    TIER_LOCAL_OVERLAY,
                    true,
                    false,
                    params
            ));
        }
    }

    private static void parseSpotifyIntents(String raw, String lower, List<ActionStep> steps) {
        if (lower.contains("queue") || lower.contains("playlist") || lower.contains("focus")) {
            String playlist = lower.contains("ambient") ? "Ambient Deep Work" : "Calm Focus Playlist";
            Map<String, String> params = new LinkedHashMap<>();
            params.put("playlist", playlist);
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "queue_playlist",
                    PKG_SPOTIFY,
                    "spotify",
                    "Queue '" + playlist + "' in Spotify",
                    0.95,
                    TIER_HARDWARE_MEDIA,
                    true,
                    false,
                    params
            ));
        }

        if (lower.contains("sleep") || lower.contains("fade")) {
            Matcher sm = SLEEP_MINUTES_PATTERN.matcher(lower);
            String mins = sm.find() ? sm.group(1) : "20";
            Map<String, String> params = new LinkedHashMap<>();
            params.put("minutes", mins);
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "set_sleep_fade",
                    PKG_SPOTIFY,
                    "spotify",
                    "Set " + mins + "m gradual audio sleep fade",
                    0.96,
                    TIER_HARDWARE_MEDIA,
                    true,
                    false,
                    params
            ));
        }

        Matcher spd = SPEED_PATTERN.matcher(lower);
        if (spd.find()) {
            String speed = spd.group(1);
            Map<String, String> params = new LinkedHashMap<>();
            params.put("speed", speed);
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "set_playback_speed",
                    PKG_SPOTIFY,
                    "spotify",
                    "Set Spotify playback speed → " + speed + "x",
                    0.95,
                    TIER_HARDWARE_MEDIA,
                    true,
                    false,
                    params
            ));
        }

        if (lower.contains("like") && (lower.contains("track") || lower.contains("song"))) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("liked", "true");
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "like_current_track",
                    PKG_SPOTIFY,
                    "spotify",
                    "Save current track to Liked Songs",
                    0.94,
                    TIER_HARDWARE_MEDIA,
                    true,
                    false,
                    params
            ));
        }
    }

    private static void parseZoomIntents(String raw, String lower, List<ActionStep> steps) {
        if (lower.contains("bookmark")) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("label", "Voice Call Bookmark");
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "bookmark_call",
                    PKG_ZOOM,
                    "zoom",
                    "Drop timestamped Zoom call bookmark",
                    0.95,
                    TIER_LOCAL_OVERLAY,
                    true,
                    false,
                    params
            ));
        }
        if (lower.contains("mute")) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("muted", String.valueOf(!lower.contains("unmute")));
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "toggle_zoom_mute",
                    PKG_ZOOM,
                    "zoom",
                    lower.contains("unmute") ? "Unmute Zoom microphone" : "Mute Zoom microphone",
                    0.93,
                    TIER_A11Y_MUTATION,
                    true,
                    false,
                    params
            ));
        }
    }

    private static void parseKindleIntents(String raw, String lower, List<ActionStep> steps) {
        if (lower.contains("highlight") || lower.contains("anki")) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("source", "kindle_current_highlight");
            params.put("destination", "anki");
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "add_anki_card",
                    PKG_ANKI,
                    "anki",
                    "Pipe current Kindle highlight → Anki Cloze card",
                    0.94,
                    TIER_INTENT_API,
                    true,
                    false,
                    params
            ));
        }
        if (lower.contains("timer") || lower.contains("reading")) {
            Matcher sm = SLEEP_MINUTES_PATTERN.matcher(lower);
            String mins = sm.find() ? sm.group(1) : "20";
            Map<String, String> params = new LinkedHashMap<>();
            params.put("minutes", mins);
            params.put("label", "Reading · " + mins + "m");
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "start_countdown_pill",
                    PKG_KINDLE,
                    "kindle",
                    "Start " + mins + "m calm reading timer pill",
                    0.92,
                    TIER_LOCAL_OVERLAY,
                    true,
                    false,
                    params
            ));
        }
    }

    private static void parseAnkiIntents(String raw, String lower, List<ActionStep> steps) {
        if (lower.contains("defer") && lower.contains("card")) {
            String day = extractTargetDay(lower, "Tomorrow");
            Map<String, String> params = new LinkedHashMap<>();
            params.put("filter", "hard_cards");
            params.put("targetDay", day);
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "defer_anki_cards",
                    PKG_ANKI,
                    "anki",
                    "Defer hard Anki cards → " + day,
                    0.91,
                    TIER_INTENT_API,
                    true,
                    true,
                    params
            ));
        }
        if (lower.contains("cap") || lower.contains("timer") || lower.contains("session")) {
            Matcher sm = SLEEP_MINUTES_PATTERN.matcher(lower);
            String mins = sm.find() ? sm.group(1) : "15";
            Map<String, String> params = new LinkedHashMap<>();
            params.put("minutes", mins);
            params.put("label", "Anki Cap · " + mins + "m");
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "start_countdown_pill",
                    PKG_ANKI,
                    "anki",
                    "Set " + mins + "m Anki review session cap",
                    0.93,
                    TIER_LOCAL_OVERLAY,
                    true,
                    false,
                    params
            ));
        }
    }

    private static void parseChatGptIntents(String raw, String lower, List<ActionStep> steps) {
        if (lower.contains("summarize") || lower.contains("prompt")) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("prompt", raw);
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "send_chatgpt_prompt",
                    PKG_CHATGPT,
                    "chatgpt",
                    "Run structured ChatGPT prompt: \"" + truncate(raw, 48) + "\"",
                    0.92,
                    TIER_LOCAL_OVERLAY,
                    true,
                    false,
                    params
            ));
        }
        if (lower.contains("pipe to notes") || lower.contains("save to notes")) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("destination", "Sol:OS Session Notes");
            steps.add(new ActionStep(
                    nextStepId(steps),
                    "pipe_to_notes",
                    PKG_CHATGPT,
                    "chatgpt",
                    "Pipe summary output → Sol:OS Session Notes",
                    0.91,
                    TIER_LOCAL_OVERLAY,
                    true,
                    false,
                    params
            ));
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static ParsedInputPlan finalizePlan(
            String modality, String transcript, String pkg, String appId, List<ActionStep> steps) {
        double avgConf = 0.0;
        int maxTier = 0;
        for (ActionStep s : steps) {
            avgConf += s.confidence;
            if (s.capabilityTier > maxTier) maxTier = s.capabilityTier;
        }
        if (!steps.isEmpty()) avgConf /= steps.size();

        String summary;
        if (steps.isEmpty()) {
            summary = "No executable actions staged";
        } else if (steps.size() == 1) {
            summary = steps.get(0).preview;
        } else {
            summary = steps.size() + " staged actions across " + displayName(appId)
                    + " (" + steps.get(0).preview + " + " + (steps.size() - 1) + " more)";
        }

        return new ParsedInputPlan(
                nextPlanId(),
                modality,
                transcript,
                pkg,
                appId,
                summary,
                avgConf,
                maxTier,
                false,
                "",
                System.currentTimeMillis(),
                steps
        );
    }

    private static String extractTimeCutoff(String lower) {
        Matcher m = TIME_PATTERN.matcher(lower);
        if (m.find()) {
            int hour = Integer.parseInt(m.group(1));
            String mins = m.group(2) != null ? m.group(2) : "00";
            String ampm = m.group(3).toUpperCase(Locale.US);
            return hour + ":" + mins + " " + ampm;
        }
        if (lower.contains("afternoon")) return "12:00 PM";
        if (lower.contains("evening")) return "5:00 PM";
        return "3:00 PM";
    }

    private static String extractTargetDay(String lower, String fallback) {
        if (lower == null || lower.isEmpty()) return fallback;
        Matcher m = DAY_PATTERN.matcher(lower);
        if (m.find()) {
            return capitalizeWords(m.group(1));
        }
        return fallback;
    }

    private static String extractPriority(String text, String fallback) {
        if (text == null) return fallback;
        Matcher m = PRIORITY_PATTERN.matcher(text);
        if (m.find()) return m.group(1);
        if (text.toLowerCase(Locale.US).contains("urgent")) return "1";
        return fallback;
    }

    private static String extractLateMessage(String raw, String lower) {
        Matcher lateM = LATE_MINUTES_PATTERN.matcher(lower);
        if (lateM.find()) {
            return "Running " + lateM.group(1) + "m late — joining shortly!";
        }
        if (lower.contains("late")) {
            return "Running a few minutes late — joining shortly!";
        }
        if (lower.contains("reschedul") || lower.contains("move") || lower.contains("push")) {
            return "Shifted non-urgent afternoon blocks — still on for our session!";
        }
        return truncate(raw, 64);
    }

    private static boolean hasAction(List<ActionStep> steps, String action) {
        for (ActionStep s : steps) {
            if (action.equals(s.action)) return true;
        }
        return false;
    }

    private static String nextStepId(List<ActionStep> steps) {
        return "step_" + (steps.size() + 1);
    }

    private static String nextPlanId() {
        return "plan_" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String capitalizeName(String s) {
        if (s == null || s.isEmpty()) return "Contact";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase(Locale.US);
    }

    private static String capitalizeWords(String s) {
        String[] parts = s.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(' ');
            if (!parts[i].isEmpty()) {
                sb.append(Character.toUpperCase(parts[i].charAt(0)))
                        .append(parts[i].substring(1).toLowerCase(Locale.US));
            }
        }
        return sb.toString();
    }

    private static String displayName(String appId) {
        switch (appId) {
            case "zoom": return "Zoom";
            case "todoist": return "Todoist";
            case "calendar": return "Calendar";
            case "email": return "Email";
            case "spotify": return "Spotify";
            case "kindle": return "Kindle";
            case "chatgpt": return "ChatGPT";
            case "anki": return "Anki";
            default: return "App";
        }
    }

    private static String itemNoun(String appId, int count) {
        String singular;
        switch (appId) {
            case "todoist": singular = "task"; break;
            case "email": singular = "email"; break;
            case "calendar": singular = "event"; break;
            case "anki": singular = "card"; break;
            default: singular = "item"; break;
        }
        return count == 1 ? singular : singular + "s";
    }

    private static String joinCsv(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(list.get(i));
        }
        return sb.toString();
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "\u2026";
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}

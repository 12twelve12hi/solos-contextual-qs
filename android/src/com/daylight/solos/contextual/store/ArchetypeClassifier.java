package com.daylight.solos.contextual.store;

import com.daylight.solos.contextual.ai.SolShimVerifier;
import com.daylight.solos.contextual.model.AppContextualProfile;
import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.model.ShortcutSlot;
import com.daylight.solos.contextual.model.SolShimCodec;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Package-independent App Archetype classifier & profile generator.
 *
 * Loads bundled {@code assets/app-archetypes.json} (synced from {@code spec/app-archetypes.json})
 * when available and falls back to built-in heuristic rules so ANY unseen Android app
 * (Microsoft Word, Xodo/ReadEra/Adobe PDF readers, Slack, Obsidian, GitHub, Substack, etc.)
 * automatically receives rich 4-pillar Universal App I/O tools rather than a bland fallback.
 */
public final class ArchetypeClassifier {

    public static final String ASSET_ARCHETYPES_PATH = "app-archetypes.json";

    public static final String ARCH_PDF_TEXTBOOK = "pdf_textbook_reader";
    public static final String ARCH_WORD_DOC = "word_doc_editor";
    public static final String ARCH_VIDEO_MEETING = "video_meeting";
    public static final String ARCH_INBOX_MESSAGING = "inbox_messaging";
    public static final String ARCH_TASK_CALENDAR = "task_calendar_planner";
    public static final String ARCH_MEDIA_AUDIO = "media_audio_practice";
    public static final String ARCH_FLASHCARD = "flashcard_spaced_rep";
    public static final String ARCH_WEB_LONGFORM = "web_longform_browser";
    public static final String ARCH_AI_CHAT = "ai_chat_workbench";
    public static final String ARCH_CODE_ISSUES = "code_issue_tracker";
    public static final String ARCH_EXAM_QBANK = "exam_qbank";

    private static final class LoadedArchetype {
        final String id;
        final String name;
        final String category;
        final String icon;
        final List<String> packageHints;
        final List<String> tokenHints;
        final List<String> aiPromptChips;
        final List<ShortcutSlot> defaults;
        final List<ShortcutSlot> alternates;

        LoadedArchetype(
                String id,
                String name,
                String category,
                String icon,
                List<String> packageHints,
                List<String> tokenHints,
                List<String> aiPromptChips,
                List<ShortcutSlot> defaults,
                List<ShortcutSlot> alternates) {
            this.id = id;
            this.name = name;
            this.category = category;
            this.icon = icon;
            this.packageHints = packageHints;
            this.tokenHints = tokenHints;
            this.aiPromptChips = aiPromptChips;
            this.defaults = defaults;
            this.alternates = alternates;
        }
    }

    private final Map<String, LoadedArchetype> loadedArchetypes = new LinkedHashMap<>();

    public ArchetypeClassifier(String archetypesJson) {
        if (archetypesJson != null && !archetypesJson.trim().isEmpty()) {
            parseArchetypesJson(archetypesJson);
        }
    }

    public int getLoadedArchetypeCount() {
        return loadedArchetypes.size();
    }

    /** Classifies any Android package name into a canonical App Archetype ID. */
    public String classifyPackage(String packageName) {
        return classifyPackage(packageName, null, false, false);
    }

    /**
     * Multi-signal runtime archetype classification with Stage-0 HardExclusionPolicy and
     * Dynamic Sub-Mode promotion (e.g. Slack + active mic/cam -> video_meeting; Browser + PDF MIME -> pdf_textbook_reader).
     */
    public String classifyPackage(
            String packageName,
            String openMimeType,
            boolean activeCameraOrMic,
            boolean activeMediaSession) {
        if (packageName == null || packageName.trim().isEmpty()) {
            return ARCH_WEB_LONGFORM;
        }
        String lower = packageName.trim().toLowerCase(Locale.US);

        // Stage-0 Hard Exclusion Envelope runs BEFORE archetype matching (banking/auth/2FA/password)
        if (SolShimVerifier.isPackageHardExcluded(lower)) {
            return "blocked_security_exclusion";
        }

        // Dynamic Sub-Mode runtime promotion (hardware streams & open document MIME types)
        if (openMimeType != null && !openMimeType.trim().isEmpty()) {
            String mime = openMimeType.trim().toLowerCase(Locale.US);
            if (mime.contains("application/pdf") || mime.contains("application/epub")) {
                return ARCH_PDF_TEXTBOOK;
            }
            if (mime.contains("wordprocessingml") || mime.contains("msword")
                    || mime.contains("opendocument.text") || mime.contains("text/rtf")) {
                return ARCH_WORD_DOC;
            }
        }
        if (activeCameraOrMic) {
            return ARCH_VIDEO_MEETING;
        }

        // 1. Exact package hints from loaded app-archetypes.json
        for (LoadedArchetype a : loadedArchetypes.values()) {
            for (String hint : a.packageHints) {
                if (lower.equals(hint) || lower.startsWith(hint + ".")) {
                    return a.id;
                }
            }
        }
        if (activeMediaSession) {
            return ARCH_MEDIA_AUDIO;
        }
        // 2. Token hints from loaded app-archetypes.json
        for (LoadedArchetype a : loadedArchetypes.values()) {
            for (String tok : a.tokenHints) {
                if (!tok.isEmpty() && lower.contains(tok)) {
                    return a.id;
                }
            }
        }
        // 3. Built-in heuristic classification covering students, lawyers, researchers, builders
        if (containsAny(lower, "word", "docs", "writer", "collabora", "libreoffice", "wps.moffice", "hancom", "pages", "notion", "obsidian", "bear", "logseq")) {
            return ARCH_WORD_DOC;
        }
        if (containsAny(lower, "pdf", "xodo", "readera", "librera", "foxit", "adobe.reader", "vitalsource", "vitalbook", "libby", "overdrive", "moonreader", "koreader", "zotero", "mendeley", "kindle", "kobo", "epub")) {
            return ARCH_PDF_TEXTBOOK;
        }
        if (containsAny(lower, "zoom", "teams", "meet", "webex", "skype", "whereby", "jitsi", "facetime")) {
            return ARCH_VIDEO_MEETING;
        }
        if (containsAny(lower, "slack", "discord", "whatsapp", "telegram", "signal", "outlook", "superhuman", "protonmail", "fastmail", "mail", "gm", "messenger")) {
            return ARCH_INBOX_MESSAGING;
        }
        if (containsAny(lower, "todoist", "ticktick", "things", "omnifocus", "calendar", "fantastical", "anydo", "trello", "asana")) {
            return ARCH_TASK_CALENDAR;
        }
        if (containsAny(lower, "spotify", "podcast", "pocketcasts", "overcast", "audible", "soundcloud", "tidal", "music", "youtube", "forscore", "mobilesheets")) {
            return ARCH_MEDIA_AUDIO;
        }
        if (containsAny(lower, "anki", "quizlet", "remnote", "duolingo", "memrise", "flashcard")) {
            return ARCH_FLASHCARD;
        }
        if (containsAny(lower, "uworld", "amboss", "kaplan", "qbank", "questionbank", "nbme", "barbri", "themis")) {
            return ARCH_EXAM_QBANK;
        }
        if (containsAny(lower, "chatgpt", "openai", "claude", "anthropic", "perplexity", "gemini", "poe")) {
            return ARCH_AI_CHAT;
        }
        if (containsAny(lower, "github", "gitlab", "linear", "jira", "figma", "termux", "ssh", "code")) {
            return ARCH_CODE_ISSUES;
        }
        return ARCH_WEB_LONGFORM;
    }

    /**
     * Synthesizes a rich archetype-matched {@link AppContextualProfile} for an unseen 3rd-party package.
     * Preserves {@code isFallback = true} so callers know it was dynamically matched by archetype.
     */
    public AppContextualProfile buildProfileForUnseenPackage(String packageName, String friendlyName) {
        String archId = classifyPackage(packageName);
        String slug = packageName.replaceAll("[^a-zA-Z0-9_]", "_").toLowerCase(Locale.US);

        LoadedArchetype loaded = loadedArchetypes.get(archId);
        if (loaded != null && loaded.defaults.size() >= AppContextualProfile.SLOT_COUNT) {
            List<ShortcutSlot> defaults = loaded.defaults.subList(0, AppContextualProfile.SLOT_COUNT);
            return new AppContextualProfile(
                    packageName,
                    friendlyName,
                    packageName,
                    loaded.category,
                    loaded.icon,
                    friendlyName + " · " + loaded.name,
                    loaded.aiPromptChips,
                    defaults,
                    defaults,
                    loaded.alternates,
                    Collections.emptyList(),
                    true);
        }

        return buildBuiltinArchetypeProfile(archId, packageName, friendlyName, slug);
    }

    private AppContextualProfile buildBuiltinArchetypeProfile(
            String archId, String packageName, String friendlyName, String slug) {
        List<String> chips = new ArrayList<>();
        List<ShortcutSlot> defaults = new ArrayList<>(6);
        List<ShortcutSlot> alternates = new ArrayList<>(2);
        String category = "3rd-Party App";
        String icon = "sparkles";
        String archLabel = "Universal I/O";

        try {
            if ("blocked_security_exclusion".equals(archId)) {
                // Stage-0 Hard Exclusion Envelope: ONLY Tier-0 optical/display shims (zero screen reads, voice mutations, or pipes!)
                category = "Protected App (Hard Excluded)";
                icon = "shield";
                archLabel = "Optical-Only Safe Mode";
                chips.add("36dp touch-passthrough light ring");
                chips.add("Calm grayscale dim veil");

                defaults.add(makeSlot(slug + "_light_ring", "Light Ring", "Face fill · 36dp", "light_ring",
                        "Pure-white 4-edge illumination frame (zero data read, optical only).",
                        true, true, ShimSpec.TYPE_LIGHT_RING, ShimSpec.PILLAR_OPTIC,
                        new JSONObject().put("thicknessDp", 36).put("color", "#FFFFFF").put("opacity", 1.0)
                                .put("boostBrightness", true).put("amberRateTarget", 256).put("restoreOnDisable", true)));
                defaults.add(makeSlot(slug + "_privacy_veil", "Privacy Veil", "Quick cover", "shield",
                        "Instant opaque monochrome privacy curtain (zero data read).",
                        false, true, ShimSpec.TYPE_FOCUS_MASK, ShimSpec.PILLAR_VIEW,
                        new JSONObject().put("maskKind", "privacy_curtain").put("color", "#F7F7F7")
                                .put("opacity", 0.96).put("maskRegion", "full").put("tapToDismiss", true).put("touchPassthrough", false)));
                defaults.add(makeSlot(slug + "_dim_veil", "Dim Veil", "45% shade", "contrast",
                        "Soft grayscale dimming veil with full touch-passthrough.",
                        false, true, ShimSpec.TYPE_FOCUS_MASK, ShimSpec.PILLAR_VIEW,
                        new JSONObject().put("maskKind", "dim_veil").put("color", "#1A1A1A")
                                .put("opacity", 0.45).put("maskRegion", "full").put("touchPassthrough", true)));
                defaults.add(makeSlot(slug + "_reading_ruler", "Line Ruler", "Focus band", "align_left",
                        "Draggable local grayscale line guide (zero screen inspection).",
                        false, true, ShimSpec.TYPE_FOCUS_MASK, ShimSpec.PILLAR_VIEW,
                        new JSONObject().put("maskKind", "reading_ruler").put("color", "#1A1A1A")
                                .put("opacity", 0.22).put("windowHeightDp", 96).put("draggable", true).put("touchPassthrough", true)));
                defaults.add(makeSlot(slug + "_timer_pill", "Session Timer", "10m pill", "timer",
                        "Local 10-minute session timer pill (zero app access).",
                        false, true, ShimSpec.TYPE_OVERLAY_BAR, ShimSpec.PILLAR_APPLET,
                        new JSONObject().put("position", "top_pill").put("mode", "pomodoro")
                                .put("durationMinutes", 10).put("labelPrefix", "Timer").put("showControls", true)));
                defaults.add(makeSlot(slug + "_night_dim", "Night Dim", "60% veil", "moon_quiet",
                        "Calm evening dimming veil with zero network or screen read access.",
                        false, true, ShimSpec.TYPE_FOCUS_MASK, ShimSpec.PILLAR_VIEW,
                        new JSONObject().put("maskKind", "dim_veil").put("color", "#000000")
                                .put("opacity", 0.60).put("maskRegion", "full").put("touchPassthrough", true)));
            } else if (ARCH_WORD_DOC.equals(archId)) {
                category = "Document & Legal Editor";
                icon = "edit";
                archLabel = "Word / Doc Archetype";
                chips.add("Convert color Track Changes into monochrome redline lens");
                chips.add("Voice-dictated margin comment on current clause");
                chips.add("Extract contract obligations to Calendar + Todoist");

                defaults.add(makeSlot(slug + "_redline_lens", "Redline Diff", "Monochrome marks", "eye",
                        "Converts color-coded Word Track Changes / redlines into crisp monochrome double-underlines & margin author callouts.",
                        true, true, ShimSpec.TYPE_VIEW_TRANSFORM, ShimSpec.PILLAR_VIEW,
                        new JSONObject().put("lensKind", "decision_card").put("title", "Monochrome Redline Lens")
                                .put("sourcePackage", packageName).put("chromaRemap", "redline_monochrome").put("maxBullets", 4)));
                defaults.add(makeSlot(slug + "_voice_margin", "Voice Comment", "Dictate clause", "mic",
                        "Dictate structured margin comments or batch accept/reject edits with a 2s Visual Staging preview & Undo.",
                        false, false, ShimSpec.TYPE_VOICE_COMMANDER, ShimSpec.PILLAR_INPUT,
                        new JSONObject().put("modality", "voice").put("title", friendlyName + " Voice Comment")
                                .put("targetPackage", packageName).put("visualStaging", true).put("allowUndo", true)));
                defaults.add(makeSlot(slug + "_obligation_pipe", "Pipe -> Cal+Task", "Deadlines + vault", "send",
                        "Extracts contract deadlines & review actions into Calendar blocks, Todoist tasks, and Personal Memory Vault.",
                        false, false, ShimSpec.TYPE_CROSS_APP_PIPE, ShimSpec.PILLAR_PIPE,
                        new JSONObject().put("pipeId", "email_to_calendar_todoist").put("sourcePackage", packageName)
                                .put("sinks", new JSONArray().put("calendar").put("todoist").put("memory_vault"))));
                defaults.add(makeSlot(slug + "_clause_pad", "Margin Notes", "Stylus + text", "note_pad",
                        "Slide-over monochrome review scratchpad with stylus ink support for clause markups.",
                        false, true, ShimSpec.TYPE_FLOATING_DRAWER, ShimSpec.PILLAR_APPLET,
                        new JSONObject().put("drawerKind", "meeting_notes").put("title", friendlyName + " Review Notes")
                                .put("persistKey", "notes_" + slug).put("allowDraw", true).put("allowStylusInk", true)));
                defaults.add(makeSlot(slug + "_reading_ruler", "Clause Ruler", "Line focus", "align_left",
                        "Draggable monochrome focus band for line-by-line legal & editorial proofreading.",
                        false, true, ShimSpec.TYPE_FOCUS_MASK, ShimSpec.PILLAR_VIEW,
                        new JSONObject().put("maskKind", "reading_ruler").put("color", "#1A1A1A")
                                .put("opacity", 0.24).put("windowHeightDp", 96).put("draggable", true).put("touchPassthrough", true)));
                defaults.add(makeSlot(slug + "_focus_sprint", "Edit Sprint", "30m deep draft", "timer",
                        "Quiet 30-minute drafting countdown pill above " + friendlyName + ".",
                        false, true, ShimSpec.TYPE_OVERLAY_BAR, ShimSpec.PILLAR_APPLET,
                        new JSONObject().put("position", "top_pill").put("mode", "pomodoro")
                                .put("durationMinutes", 30).put("labelPrefix", "Draft").put("showControls", true)));
            } else if (ARCH_PDF_TEXTBOOK.equals(archId)) {
                category = "PDF & Textbook Reader";
                icon = "book";
                archLabel = "PDF / Textbook Archetype";
                chips.add("Pipe textbook highlight or diagram to Anki Cloze card");
                chips.add("Chapter concept map lens over current page");
                chips.add("Lasso equation or figure for study notes");

                defaults.add(makeSlot(slug + "_pipe_anki", "Crop -> Anki", "Cloze + diagram", "send",
                        "Extracts highlighted definitions or circled textbook diagrams into staged Anki Cloze cards + Memory Vault.",
                        true, false, ShimSpec.TYPE_CROSS_APP_PIPE, ShimSpec.PILLAR_PIPE,
                        new JSONObject().put("pipeId", "kindle_to_anki").put("sourcePackage", packageName)
                                .put("sinks", new JSONArray().put("anki").put("memory_vault"))));
                defaults.add(makeSlot(slug + "_concept_map", "Concept Map", "Claims + graph", "eye",
                        "Projects a monochrome concept diagram & key equations from the active textbook chapter.",
                        false, true, ShimSpec.TYPE_VIEW_TRANSFORM, ShimSpec.PILLAR_VIEW,
                        new JSONObject().put("lensKind", "concept_map").put("title", "Textbook Concept Map")
                                .put("sourcePackage", packageName).put("respectFlagSecure", true)));
                defaults.add(makeSlot(slug + "_ink_notes", "Margin Ink", "Stylus notes", "edit",
                        "Wacom EMR stylus lined study notebook synced to this textbook for derivations & questions.",
                        false, true, ShimSpec.TYPE_INK_CHECKLIST_MODAL, ShimSpec.PILLAR_INPUT,
                        new JSONObject().put("title", friendlyName + " Study Ink").put("lineSpacingDp", 38)
                                .put("palmRejection", true).put("targetPackage", packageName)));
                defaults.add(makeSlot(slug + "_reading_ruler", "Study Ruler", "Line guide", "align_left",
                        "Draggable 2-line grayscale reading band for dense academic PDFs.",
                        false, true, ShimSpec.TYPE_FOCUS_MASK, ShimSpec.PILLAR_VIEW,
                        new JSONObject().put("maskKind", "reading_ruler").put("color", "#1A1A1A")
                                .put("opacity", 0.24).put("windowHeightDp", 96).put("draggable", true).put("touchPassthrough", true)));
                defaults.add(makeSlot(slug + "_pacer", "Study Pacer", "25m + WPM", "timer",
                        "Reading pacer pill tracking chapter pace and session countdown.",
                        false, true, ShimSpec.TYPE_OVERLAY_BAR, ShimSpec.PILLAR_APPLET,
                        new JSONObject().put("position", "top_pill").put("mode", "reading_pacer")
                                .put("durationMinutes", 25).put("targetWpm", 240).put("labelPrefix", "Study").put("showControls", true)));
                defaults.add(makeSlot(slug + "_night_study", "Night Study", "Amber + Quiet", "moon_quiet",
                        "Warm amber frontlight, portrait lock, and Quiet DND for evening textbook review.",
                        false, true, ShimSpec.TYPE_AUTOMATION, ShimSpec.PILLAR_INPUT,
                        new JSONObject().put("summaryBadge", "Night Study").put("rollbackOnDisable", true)
                                .put("steps", new JSONArray()
                                        .put(new JSONObject().put("op", "set_system_setting")
                                                .put("params", new JSONObject().put("key", "quiet").put("value", true)))
                                        .put(new JSONObject().put("op", "set_display")
                                                .put("params", new JSONObject().put("brightness", 0.35).put("warmth", 0.9))))));
            } else {
                // Universal 4-pillar archetype fallback for any other unseen app (Slack, GitHub, Substack, etc.)
                category = friendlyCategoryForArchetype(archId);
                archLabel = friendlyLabelForArchetype(archId);
                chips.add("Summarize " + friendlyName + " into a 3-bullet decision card");
                chips.add("Pipe highlights from " + friendlyName + " to Todoist + Memory Vault");
                chips.add("Voice command batch action in " + friendlyName);

                defaults.add(makeSlot(slug + "_decision_lens", "Summary Lens", "3-bullet view", "eye",
                        "Projects a clean Sol:OS monochrome 3-bullet summary & decision lens over " + friendlyName + ".",
                        true, true, ShimSpec.TYPE_VIEW_TRANSFORM, ShimSpec.PILLAR_VIEW,
                        new JSONObject().put("lensKind", "decision_card").put("title", friendlyName + " Summary")
                                .put("maxBullets", 3).put("sourcePackage", packageName).put("respectFlagSecure", true)));
                defaults.add(makeSlot(slug + "_voice_cmd", "Voice Command", "Speak -> Plan", "mic",
                        "Voice-to-Action Commander with staged preview and 1-tap Undo for " + friendlyName + ".",
                        false, false, ShimSpec.TYPE_VOICE_COMMANDER, ShimSpec.PILLAR_INPUT,
                        new JSONObject().put("modality", "voice").put("title", friendlyName + " Voice Commander")
                                .put("targetPackage", packageName).put("visualStaging", true).put("allowUndo", true)));
                defaults.add(makeSlot(slug + "_pipe_vault", "Pipe -> Vault", "Tasks + Memory", "send",
                        "Extracts structured notes or tasks from " + friendlyName + " into Todoist and Personal Memory Vault.",
                        false, false, ShimSpec.TYPE_CROSS_APP_PIPE, ShimSpec.PILLAR_PIPE,
                        new JSONObject().put("pipeId", "chatgpt_to_vault").put("sourcePackage", packageName)
                                .put("sinks", new JSONArray().put("todoist").put("memory_vault"))));
                defaults.add(makeSlot(slug + "_focus_timer", "Focus Timer", "25m sprint", "timer",
                        "Floating 25-minute countdown pill while working in " + friendlyName + ".",
                        false, true, ShimSpec.TYPE_OVERLAY_BAR, ShimSpec.PILLAR_APPLET,
                        new JSONObject().put("position", "top_pill").put("mode", "pomodoro")
                                .put("durationMinutes", 25).put("labelPrefix", friendlyName).put("showControls", true)));
                defaults.add(makeSlot(slug + "_scratchpad", "Quick Notes", "Slide-over pad", "note_pad",
                        "Floating monochrome scratchpad persisted for " + friendlyName + ".",
                        false, true, ShimSpec.TYPE_FLOATING_DRAWER, ShimSpec.PILLAR_APPLET,
                        new JSONObject().put("drawerKind", "meeting_notes").put("title", friendlyName + " Notes")
                                .put("persistKey", "notes_" + slug).put("allowDraw", false)));
                defaults.add(makeSlot(slug + "_calm_mode", "Calm Focus", "Quiet + warm", "sparkles",
                        "Enables Quiet DND and warms the LivePaper frontlight for distraction-free focus.",
                        false, true, ShimSpec.TYPE_AUTOMATION, ShimSpec.PILLAR_INPUT,
                        new JSONObject().put("summaryBadge", "Calm Focus").put("rollbackOnDisable", true)
                                .put("steps", new JSONArray()
                                        .put(new JSONObject().put("op", "set_system_setting")
                                                .put("params", new JSONObject().put("key", "quiet").put("value", true)))
                                        .put(new JSONObject().put("op", "set_display")
                                                .put("params", new JSONObject().put("brightness", 0.45).put("warmth", 0.8))))));
            }

            alternates.add(makeSlot(slug + "_light_ring", "Light Ring", "Face fill · 36dp", "light_ring",
                    "Pure-white 4-edge illumination frame with touch-passthrough over " + friendlyName + ".",
                    false, true, ShimSpec.TYPE_LIGHT_RING, ShimSpec.PILLAR_OPTIC,
                    new JSONObject().put("thicknessDp", 36).put("color", "#FFFFFF").put("opacity", 1.0)
                            .put("boostBrightness", true).put("amberRateTarget", 256).put("restoreOnDisable", true)));
            alternates.add(makeSlot(slug + "_dim_veil", "Paper Mat", "Hide clutter", "shield",
                    "Clean monochrome distraction veil with touch-passthrough.",
                    false, true, ShimSpec.TYPE_FOCUS_MASK, ShimSpec.PILLAR_VIEW,
                    new JSONObject().put("maskKind", "dim_veil").put("color", "#1A1A1A")
                            .put("opacity", 0.45).put("maskRegion", "full").put("touchPassthrough", true)));
        } catch (JSONException ignored) {
        }

        return new AppContextualProfile(
                packageName,
                friendlyName,
                packageName,
                category,
                icon,
                friendlyName + " · " + archLabel,
                chips,
                defaults,
                defaults,
                alternates,
                Collections.emptyList(),
                true);
    }

    private static ShortcutSlot makeSlot(
            String id, String label, String subtitle, String icon, String desc,
            boolean featured, boolean toggleable, String shimType, String pillar, JSONObject cfg) {
        boolean passthrough = ShimSpec.TYPE_LIGHT_RING.equals(shimType)
                || ShimSpec.TYPE_AUTOMATION.equals(shimType)
                || (ShimSpec.TYPE_FOCUS_MASK.equals(shimType) && cfg.optBoolean("touchPassthrough", true));
        ShimSpec spec = new ShimSpec(shimType, pillar, ShimSpec.defaultSurfaceForType(shimType), passthrough, cfg);
        return new ShortcutSlot(id, label, subtitle, icon, desc, featured, toggleable, false, ShortcutSlot.SOURCE_PRESET, spec);
    }

    private void parseArchetypesJson(String json) {
        try {
            JSONObject root = new JSONObject(json);
            Object raw = root.opt("archetypes");
            if (raw instanceof JSONArray) {
                JSONArray arr = (JSONArray) raw;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.optJSONObject(i);
                    if (obj != null) ingestArchetypeObject(obj.optString("id", ""), obj);
                }
            } else if (raw instanceof JSONObject) {
                JSONObject map = (JSONObject) raw;
                Iterator<String> keys = map.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    JSONObject obj = map.optJSONObject(key);
                    if (obj != null) ingestArchetypeObject(obj.optString("id", key), obj);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void ingestArchetypeObject(String id, JSONObject obj) {
        if (id == null || id.trim().isEmpty()) return;
        String normId = id.trim().toLowerCase(Locale.US);
        String name = obj.optString("name", obj.optString("label", normId));
        String category = obj.optString("category", name);
        String icon = obj.optString("icon", "sparkles");

        List<String> pkgHints = new ArrayList<>();
        collectLowerStrings(obj.optJSONArray("packageHints"), pkgHints);
        collectLowerStrings(obj.optJSONArray("packages"), pkgHints);
        JSONObject signals = obj.optJSONObject("detectionSignals");
        if (signals == null) signals = obj.optJSONObject("signals");
        if (signals != null) {
            collectLowerStrings(signals.optJSONArray("packageHints"), pkgHints);
            collectLowerStrings(signals.optJSONArray("packages"), pkgHints);
        }

        List<String> tokenHints = new ArrayList<>();
        collectLowerStrings(obj.optJSONArray("packageKeywords"), tokenHints);
        if (signals != null) {
            collectLowerStrings(signals.optJSONArray("packageKeywords"), tokenHints);
            collectLowerStrings(signals.optJSONArray("keywords"), tokenHints);
        }

        List<String> chips = new ArrayList<>();
        collectStrings(obj.optJSONArray("aiPromptChips"), chips);

        List<ShortcutSlot> defaults = parseSlotList(obj.optJSONArray("defaultShims"), ShortcutSlot.SOURCE_PRESET);
        if (defaults.isEmpty()) {
            defaults = parseSlotList(obj.optJSONArray("defaults"), ShortcutSlot.SOURCE_PRESET);
        }
        List<ShortcutSlot> alternates = parseSlotList(obj.optJSONArray("alternates"), ShortcutSlot.SOURCE_ALTERNATE);

        loadedArchetypes.put(normId, new LoadedArchetype(
                normId, name, category, icon, pkgHints, tokenHints, chips, defaults, alternates));
    }

    private static List<ShortcutSlot> parseSlotList(JSONArray arr, String source) {
        if (arr == null) return Collections.emptyList();
        List<ShortcutSlot> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject item = arr.optJSONObject(i);
            if (item == null) continue;
            try {
                if (item.has("shim")) {
                    out.add(SolShimCodec.normalizeSlot(ShortcutSlot.fromJson(item, source)));
                }
            } catch (JSONException ignored) {
            }
        }
        return out;
    }

    private static void collectLowerStrings(JSONArray arr, List<String> out) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "").trim().toLowerCase(Locale.US);
            if (!s.isEmpty()) out.add(s);
        }
    }

    private static void collectStrings(JSONArray arr, List<String> out) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "").trim();
            if (!s.isEmpty()) out.add(s);
        }
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }

    private static String friendlyCategoryForArchetype(String archId) {
        if (ARCH_VIDEO_MEETING.equals(archId)) return "Video Conferencing";
        if (ARCH_INBOX_MESSAGING.equals(archId)) return "Messaging & Inbox";
        if (ARCH_TASK_CALENDAR.equals(archId)) return "Tasks & Calendar";
        if (ARCH_MEDIA_AUDIO.equals(archId)) return "Audio & Practice";
        if (ARCH_FLASHCARD.equals(archId)) return "Spaced Repetition";
        if (ARCH_AI_CHAT.equals(archId)) return "AI Workbench";
        if (ARCH_CODE_ISSUES.equals(archId)) return "Code & Issue Tracker";
        return "Longform & Web Reader";
    }

    private static String friendlyLabelForArchetype(String archId) {
        if (ARCH_VIDEO_MEETING.equals(archId)) return "Video Meeting Archetype";
        if (ARCH_INBOX_MESSAGING.equals(archId)) return "Messaging Archetype";
        if (ARCH_TASK_CALENDAR.equals(archId)) return "Planner Archetype";
        if (ARCH_MEDIA_AUDIO.equals(archId)) return "Audio Practice Archetype";
        if (ARCH_FLASHCARD.equals(archId)) return "Study Archetype";
        if (ARCH_AI_CHAT.equals(archId)) return "AI Workbench Archetype";
        if (ARCH_CODE_ISSUES.equals(archId)) return "Builder Archetype";
        return "Reader Archetype";
    }
}

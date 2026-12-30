package com.daylight.solos.contextual.ai;

import com.daylight.solos.contextual.model.AppContextualProfile;
import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.model.ShortcutSlot;
import com.daylight.solos.contextual.model.SolShimCodec;
import com.daylight.solos.contextual.store.ShimRegistryStore;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Compiles natural-language user requests AND multi-turn refinements into verified,
 * schema-normalized {@link ShortcutSlot} + {@link ShimSpec} objects.
 *
 * Wave 2 upgrades:
 * - Stateful {@link #refine(ShortcutSlot, String, Set, String)} preserving shim type, slot ID,
 *   and user-locked knobs ({@code lockedParams}) across conversational iterations.
 * - Full {@link SolShimVerifier} sanitization (URI scheme allowlist, amber [256..511], grayscale,
 *   touch-lockout immunity) + {@link SolShimCodec} normalization & auto-generated {@code liveControls}.
 * - Asymmetric {@code edgeMultipliers} (top/right/bottom/left), {@code archCutoutDp}, and
 *   {@code innerFeatherDp} without conflating "softer edge" with warm amber.
 */
public final class AiShimSynthesizer {

    /**
     * Pluggable interface for future Daylight AI cloud or on-device LLM synthesis & refinement.
     * Return a valid ShortcutSlot or solshim/1.0 JSON string, or null to fall back deterministically.
     */
    public interface LlmBackend {
        String synthesizeSlotJson(String prompt, AppContextualProfile appProfile) throws Exception;

        default String refineSlotJson(
                ShortcutSlot baseSlot,
                List<String> history,
                Set<String> lockedParamKeys,
                String deltaPrompt,
                AppContextualProfile appProfile) throws Exception {
            return null;
        }
    }

    public static final class SynthesisResult {
        public final ShortcutSlot slot;
        public final String matchedRecipeId;
        public final String matchedRecipeName;
        public final String summary;
        public final boolean usedLlmBackend;
        public final String diffSummary;
        public final SolShimVerifier.VerificationReport verification;
        public final JSONArray liveControls;

        public SynthesisResult(
                ShortcutSlot slot,
                String matchedRecipeId,
                String matchedRecipeName,
                String summary,
                boolean usedLlmBackend) {
            this(slot, matchedRecipeId, matchedRecipeName, summary, usedLlmBackend,
                    "", SolShimVerifier.verify(slot), SolShimCodec.inferLiveControls(slot));
        }

        public SynthesisResult(
                ShortcutSlot slot,
                String matchedRecipeId,
                String matchedRecipeName,
                String summary,
                boolean usedLlmBackend,
                String diffSummary,
                SolShimVerifier.VerificationReport verification,
                JSONArray liveControls) {
            this.slot = slot;
            this.matchedRecipeId = matchedRecipeId;
            this.matchedRecipeName = matchedRecipeName;
            this.summary = summary;
            this.usedLlmBackend = usedLlmBackend;
            this.diffSummary = diffSummary != null ? diffSummary : "";
            this.verification = verification != null ? verification : SolShimVerifier.verify(slot);
            this.liveControls = liveControls != null ? liveControls : SolShimCodec.inferLiveControls(slot);
        }
    }

    private static final Pattern DP_PATTERN = Pattern.compile("(\\d{2,3})\\s*(?:dp|px)");
    private static final Pattern MIN_PATTERN = Pattern.compile("(\\d{1,3})\\s*(?:m|min|mins|minute|minutes)\\b");
    private static final Pattern WPM_PATTERN = Pattern.compile("(\\d{2,3})\\s*wpm\\b");
    private static final Pattern SEC_CARD_PATTERN = Pattern.compile("(\\d{1,2})\\s*(?:s|sec|secs|second|seconds)\\s*(?:per|/)\\s*card");
    private static final Pattern PERCENT_PATTERN = Pattern.compile("(\\d{1,3})\\s*%");
    private static final Pattern URI_PATTERN = Pattern.compile("([a-zA-Z][a-zA-Z0-9+.-]*://\\S+)");

    private final ShimRegistryStore store;
    private volatile LlmBackend llmBackend;

    public AiShimSynthesizer(ShimRegistryStore store) {
        this(store, null);
    }

    public AiShimSynthesizer(ShimRegistryStore store, LlmBackend llmBackend) {
        this.store = store;
        this.llmBackend = llmBackend;
    }

    public void setLlmBackend(LlmBackend backend) {
        this.llmBackend = backend;
    }

    public ShortcutSlot synthesizeSlot(String prompt, String packageOrAppId) {
        return synthesize(prompt, packageOrAppId).slot;
    }

    public SynthesisResult synthesize(String rawPrompt, String packageOrAppId) {
        String prompt = rawPrompt != null ? rawPrompt.trim() : "";
        if (prompt.isEmpty()) {
            prompt = "44dp light ring";
        }
        AppContextualProfile profile = store.getProfileForPackage(packageOrAppId);

        // 1. Optional pluggable LLM backend with strict SolShimVerifier sanitization & fallback
        LlmBackend backend = this.llmBackend;
        if (backend != null) {
            try {
                String llmJson = backend.synthesizeSlotJson(prompt, profile);
                if (llmJson != null && !llmJson.trim().isEmpty()) {
                    ShortcutSlot parsed = SolShimCodec.fromSolShimV1(new JSONObject(llmJson));
                    ShortcutSlot normalized = SolShimVerifier.verifyAndSanitize(
                            SolShimCodec.normalizeSlot(parsed.withSource(ShortcutSlot.SOURCE_AI)));
                    if (ShimSpec.isValidType(normalized.shim.type)) {
                        SolShimVerifier.VerificationReport report = SolShimVerifier.verify(normalized);
                        return new SynthesisResult(
                                normalized,
                                "llm_backend",
                                "Daylight AI Model",
                                "Synthesized via LLM: " + normalized.label + " (" + normalized.shim.type + ")",
                                true,
                                "v1 initial",
                                report,
                                SolShimCodec.inferLiveControls(normalized));
                    }
                }
            } catch (Throwable ignored) {
                // Fall back deterministically to offline aiRecipes catalog
            }
        }

        // 2. Deterministic offline synthesis against aiRecipes + heuristic NLP extraction
        JSONArray recipes = store.getAiRecipesJson();
        JSONObject bestRecipe = selectBestRecipe(prompt, recipes);
        return buildFromRecipe(prompt, profile, bestRecipe);
    }

    /**
     * Stateful multi-turn refinement over an active {@code baseDraft}, patching only targeted
     * parameters while preserving {@code baseDraft.id}, {@code baseDraft.shim.type}, and any
     * user-pinned knobs in {@code lockedParams}.
     */
    public SynthesisResult refine(
            ShortcutSlot baseDraft,
            String deltaPrompt,
            Set<String> lockedParams) {
        return refine(baseDraft, deltaPrompt, lockedParams, "zoom");
    }

    public SynthesisResult refine(
            ShortcutSlot baseDraft,
            String rawDeltaPrompt,
            Set<String> lockedParams,
            String packageOrAppId) {
        if (baseDraft == null) {
            return synthesize(rawDeltaPrompt, packageOrAppId);
        }
        String delta = rawDeltaPrompt != null ? rawDeltaPrompt.trim() : "";
        if (delta.isEmpty()) {
            ShortcutSlot clean = SolShimVerifier.verifyAndSanitize(SolShimCodec.normalizeSlot(baseDraft));
            return new SynthesisResult(
                    clean, "refine_noop", "Multi-Turn Refine",
                    "No refinement prompt provided; kept " + clean.label + ".", false,
                    "no changes", SolShimVerifier.verify(clean), SolShimCodec.inferLiveControls(clean));
        }

        AppContextualProfile profile = store.getProfileForPackage(packageOrAppId);
        Set<String> locked = normalizeLockedSet(lockedParams);

        // Optional LLM refinement path
        LlmBackend backend = this.llmBackend;
        if (backend != null) {
            try {
                String llmJson = backend.refineSlotJson(
                        baseDraft, Collections.emptyList(), locked, delta, profile);
                if (llmJson != null && !llmJson.trim().isEmpty()) {
                    ShortcutSlot parsed = SolShimCodec.fromSolShimV1(new JSONObject(llmJson));
                    ShortcutSlot enforced = enforceLockedParams(baseDraft, parsed, locked);
                    ShortcutSlot verified = SolShimVerifier.verifyAndSanitize(SolShimCodec.normalizeSlot(enforced));
                    return new SynthesisResult(
                            verified, "llm_refine", "Daylight AI Refine",
                            "Refined " + verified.label + " via LLM.", true,
                            "refined via LLM", SolShimVerifier.verify(verified),
                            SolShimCodec.inferLiveControls(verified));
                }
            } catch (Throwable ignored) {
            }
        }

        String lower = delta.toLowerCase(Locale.US);
        ShortcutSlot normalizedBase = SolShimCodec.normalizeSlot(baseDraft);
        ShimSpec baseSpec = normalizedBase.shim;
        JSONObject cfg = baseSpec.getConfig();
        List<String> diffs = new ArrayList<>();
        String nextSubtitle = normalizedBase.subtitle;
        String nextType = baseSpec.type;
        String nextSurface = baseSpec.androidSurface;
        boolean nextPassthrough = baseSpec.touchPassthrough;

        try {
            // Additive composition: "also add a 10m timer" / "plus quiet"
            boolean wantsAdditive = (lower.contains("also ") || lower.contains("plus ") || lower.startsWith("and "))
                    && !ShimSpec.TYPE_AUTOMATION.equals(baseSpec.type)
                    && (MIN_PATTERN.matcher(lower).find() || lower.contains("timer") || lower.contains("quiet") || lower.contains("dnd"));
            if (wantsAdditive) {
                JSONArray steps = new JSONArray();
                steps.put(new JSONObject()
                        .put("op", "activate_shim")
                        .put("params", new JSONObject()
                                .put("shimType", baseSpec.type)
                                .put("config", cfg)));
                if (lower.contains("quiet") || lower.contains("dnd")) {
                    steps.put(new JSONObject()
                            .put("op", "set_system_setting")
                            .put("params", new JSONObject().put("key", "quiet").put("value", true)));
                    diffs.add("+ Quiet DND");
                }
                if (MIN_PATTERN.matcher(lower).find() || lower.contains("timer")) {
                    int mins = extractInt(MIN_PATTERN, lower, 10, 1, 180);
                    steps.put(new JSONObject()
                            .put("op", "activate_shim")
                            .put("params", new JSONObject()
                                    .put("shimType", ShimSpec.TYPE_OVERLAY_BAR)
                                    .put("config", new JSONObject()
                                            .put("position", "top_pill")
                                            .put("mode", "pomodoro")
                                            .put("durationMinutes", mins)
                                            .put("labelPrefix", "Timer")
                                            .put("showControls", true))));
                    diffs.add("+ " + mins + "m timer bar");
                }
                cfg = new JSONObject()
                        .put("summaryBadge", normalizedBase.label + " +")
                        .put("rollbackOnDisable", true)
                        .put("steps", steps);
                nextType = ShimSpec.TYPE_AUTOMATION;
                nextSurface = ShimSpec.SURFACE_SERVICE_MACRO;
                nextPassthrough = true;
                nextSubtitle = "Composed macro";

            } else if (ShimSpec.TYPE_LIGHT_RING.equals(baseSpec.type)) {
                int prevThickness = cfg.optInt("thicknessDp", 36);
                int prevFeather = cfg.optInt("innerFeatherDp", cfg.optInt("featherDp", 6));
                int prevAmber = cfg.optInt("amberRateTarget", 256);
                double prevBright = cfg.optDouble("targetBrightness", 1.0);
                JSONObject mults = cfg.optJSONObject("edgeMultipliers");
                if (mults == null) {
                    mults = new JSONObject().put("top", 1.0).put("right", 1.0).put("bottom", 1.0).put("left", 1.0);
                }

                // Per-edge / top-border thickness vs uniform thickness
                boolean mentionsTop = lower.contains("top");
                boolean mentionsBottom = lower.contains("bottom");
                boolean mentionsSides = lower.contains("side") || lower.contains("left") || lower.contains("right");
                boolean wantsThicker = lower.contains("thicker") || lower.contains("wider") || lower.contains("bigger") || lower.contains("more light");
                boolean wantsThinner = lower.contains("thinner") || lower.contains("slimmer") || lower.contains("narrower") || lower.contains("smaller");

                if (mentionsTop && (wantsThicker || wantsThinner)) {
                    if (!isLocked(locked, "edgeMultipliers.top") && !isLocked(locked, "edgeMultipliers")) {
                        double oldTop = mults.optDouble("top", 1.0);
                        double nextTop = wantsThicker ? Math.min(2.2, round1(oldTop + 0.6)) : Math.max(0.4, round1(oldTop - 0.4));
                        mults.put("top", nextTop);
                        cfg.put("edgeMultipliers", mults);
                        diffs.add("topEdge " + oldTop + "x -> " + nextTop + "x");
                    }
                } else if (mentionsBottom && (wantsThinner || lower.contains("cutout") || lower.contains("arch") || lower.contains("clear") || lower.contains("zoom"))) {
                    if (!isLocked(locked, "archCutoutDp")) {
                        int oldCut = cfg.optInt("archCutoutDp", 0);
                        int nextCut = 88;
                        cfg.put("archCutoutDp", nextCut);
                        mults.put("bottom", 0.4);
                        cfg.put("edgeMultipliers", mults);
                        diffs.add("archCutoutDp " + oldCut + "dp -> " + nextCut + "dp");
                    }
                } else if (mentionsBottom && lower.contains("move")) {
                    if (!isLocked(locked, "edgeMultipliers")) {
                        mults.put("top", 0.6).put("bottom", 1.6);
                        cfg.put("edgeMultipliers", mults);
                        diffs.add("edgeBias -> bottom-weighted");
                    }
                } else if (mentionsSides && (wantsThicker || wantsThinner)) {
                    if (!isLocked(locked, "edgeMultipliers")) {
                        double deltaM = wantsThicker ? 0.4 : -0.3;
                        double nextSide = clampDouble(round1(mults.optDouble("left", 1.0) + deltaM), 0.3, 2.0);
                        mults.put("left", nextSide).put("right", nextSide);
                        cfg.put("edgeMultipliers", mults);
                        diffs.add("sideEdges -> " + nextSide + "x");
                    }
                } else if (DP_PATTERN.matcher(lower).find() || wantsThicker || wantsThinner) {
                    if (!isLocked(locked, "thicknessDp")) {
                        int nextThickness = DP_PATTERN.matcher(lower).find()
                                ? extractInt(DP_PATTERN, lower, prevThickness, 16, 96)
                                : clamp(prevThickness + (wantsThicker ? 16 : -12), 16, 96);
                        if (nextThickness != prevThickness) {
                            cfg.put("thicknessDp", nextThickness);
                            diffs.add("thicknessDp " + prevThickness + "dp -> " + nextThickness + "dp");
                            nextSubtitle = "Face fill · " + nextThickness + "dp";
                        }
                    }
                }

                // Softness / feathering (NEVER hijacks amberRateTarget!)
                if (lower.contains("soft") || lower.contains("feather") || lower.contains("diffuse") || lower.contains("gentle")) {
                    if (!isLocked(locked, "innerFeatherDp") && !isLocked(locked, "featherDp")) {
                        int nextFeather = clamp(prevFeather + 12, 0, 40);
                        cfg.put("innerFeatherDp", nextFeather);
                        cfg.put("featherDp", nextFeather);
                        diffs.add("innerFeatherDp " + prevFeather + "dp -> " + nextFeather + "dp");
                    }
                } else if (lower.contains("crisp") || lower.contains("sharp") || lower.contains("hard")) {
                    if (!isLocked(locked, "innerFeatherDp") && !isLocked(locked, "featherDp")) {
                        cfg.put("innerFeatherDp", 0);
                        cfg.put("featherDp", 0);
                        diffs.add("innerFeatherDp " + prevFeather + "dp -> 0dp");
                    }
                }

                // Warmth / paper-white
                if (lower.contains("warm") || lower.contains("amber")) {
                    if (!isLocked(locked, "amberRateTarget")) {
                        int nextAmber = clamp(prevAmber + 80, SolShimVerifier.AMBER_MIN, 480);
                        cfg.put("amberRateTarget", nextAmber);
                        cfg.put("preferPaperWhiteFrontlight", false);
                        diffs.add("amberRate " + prevAmber + " -> " + nextAmber);
                    }
                } else if (lower.contains("cool") || lower.contains("paper white") || lower.contains("pure white") || lower.contains("whiter")) {
                    if (!isLocked(locked, "amberRateTarget")) {
                        cfg.put("amberRateTarget", 256);
                        cfg.put("preferPaperWhiteFrontlight", true);
                        diffs.add("amberRate " + prevAmber + " -> 256 (paper white)");
                    }
                }

                // Brightness
                if (lower.contains("brighter") || lower.contains("max bright") || lower.contains("boost")) {
                    if (!isLocked(locked, "targetBrightness")) {
                        double nextB = clampDouble(round2(prevBright + 0.15), 0.25, 1.0);
                        cfg.put("targetBrightness", nextB);
                        cfg.put("boostBrightness", true);
                        diffs.add("brightness " + Math.round(prevBright * 100) + "% -> " + Math.round(nextB * 100) + "%");
                    }
                } else if (lower.contains("dimmer") || lower.contains("darker") || lower.contains("less bright")) {
                    if (!isLocked(locked, "targetBrightness")) {
                        double nextB = clampDouble(round2(prevBright - 0.15), 0.25, 1.0);
                        cfg.put("targetBrightness", nextB);
                        diffs.add("brightness " + Math.round(prevBright * 100) + "% -> " + Math.round(nextB * 100) + "%");
                    }
                }

            } else if (ShimSpec.TYPE_OVERLAY_BAR.equals(baseSpec.type)) {
                if (lower.contains("bottom") && !isLocked(locked, "position")) {
                    String prev = cfg.optString("position", "top_pill");
                    cfg.put("position", "bottom_pill");
                    diffs.add("position " + prev + " -> bottom_pill");
                } else if (lower.contains("top") && !isLocked(locked, "position")) {
                    String prev = cfg.optString("position", "top_pill");
                    cfg.put("position", "top_pill");
                    diffs.add("position " + prev + " -> top_pill");
                }
                if ((MIN_PATTERN.matcher(lower).find() || lower.contains("longer") || lower.contains("shorter"))
                        && !isLocked(locked, "durationMinutes")) {
                    int prev = cfg.optInt("durationMinutes", 25);
                    int next = MIN_PATTERN.matcher(lower).find()
                            ? extractInt(MIN_PATTERN, lower, prev, 1, 180)
                            : clamp(prev + (lower.contains("longer") ? 10 : -5), 1, 180);
                    cfg.put("durationMinutes", next);
                    diffs.add("durationMinutes " + prev + "m -> " + next + "m");
                    nextSubtitle = next + "m countdown";
                }
                if ((WPM_PATTERN.matcher(lower).find() || lower.contains("faster") || lower.contains("slower"))
                        && !isLocked(locked, "targetWpm")) {
                    int prev = cfg.optInt("targetWpm", 280);
                    int next = WPM_PATTERN.matcher(lower).find()
                            ? extractInt(WPM_PATTERN, lower, prev, 120, 600)
                            : clamp(prev + (lower.contains("faster") ? 40 : -40), 120, 600);
                    cfg.put("targetWpm", next);
                    diffs.add("targetWpm " + prev + " -> " + next);
                    nextSubtitle = next + " wpm";
                }

            } else if (ShimSpec.TYPE_FOCUS_MASK.equals(baseSpec.type)) {
                if ((PERCENT_PATTERN.matcher(lower).find() || lower.contains("darker") || lower.contains("lighter")
                        || lower.contains("more") || lower.contains("less"))
                        && !isLocked(locked, "opacity")) {
                    double prev = cfg.optDouble("opacity", 0.55);
                    double next;
                    if (PERCENT_PATTERN.matcher(lower).find()) {
                        next = extractInt(PERCENT_PATTERN, lower, (int) Math.round(prev * 100), 15, 98) / 100.0;
                    } else {
                        boolean more = lower.contains("darker") || lower.contains("more") || lower.contains("stronger");
                        next = clampDouble(round2(prev + (more ? 0.15 : -0.15)), 0.15, 0.98);
                    }
                    cfg.put("opacity", next);
                    diffs.add("opacity " + Math.round(prev * 100) + "% -> " + Math.round(next * 100) + "%");
                    nextSubtitle = Math.round(next * 100) + "% veil";
                }
                if (lower.contains("peripheral") || lower.contains("edge")) {
                    if (!isLocked(locked, "maskRegion")) {
                        cfg.put("maskRegion", "peripheral_edges");
                        cfg.put("maskKind", "peripheral_dim");
                        diffs.add("maskRegion -> peripheral_edges");
                    }
                } else if (lower.contains("bottom") && !isLocked(locked, "maskRegion")) {
                    cfg.put("maskRegion", "bottom_half");
                    diffs.add("maskRegion -> bottom_half");
                } else if (lower.contains("top") && !isLocked(locked, "maskRegion")) {
                    cfg.put("maskRegion", "top_half");
                    diffs.add("maskRegion -> top_half");
                }
                if ((lower.contains("paper") || lower.contains("white")) && !isLocked(locked, "color")) {
                    cfg.put("color", "#FFFFFF");
                    cfg.put("maskKind", "paper_mat");
                    diffs.add("maskKind -> paper_mat (#FFFFFF)");
                }
                if (DP_PATTERN.matcher(lower).find() && !isLocked(locked, "windowHeightDp")) {
                    int prev = cfg.optInt("windowHeightDp", 96);
                    int next = extractInt(DP_PATTERN, lower, prev, 48, 240);
                    cfg.put("windowHeightDp", next);
                    diffs.add("windowHeightDp " + prev + "dp -> " + next + "dp");
                }

            } else if (ShimSpec.TYPE_FLOATING_DRAWER.equals(baseSpec.type)) {
                if (lower.contains("bottom") && !isLocked(locked, "anchor")) {
                    cfg.put("anchor", "bottom");
                    diffs.add("anchor -> bottom");
                } else if ((lower.contains("right") || lower.contains("side")) && !isLocked(locked, "anchor")) {
                    cfg.put("anchor", "right");
                    diffs.add("anchor -> right");
                }
                if ((lower.contains("stylus") || lower.contains("draw") || lower.contains("sketch"))
                        && !isLocked(locked, "allowDraw")) {
                    cfg.put("allowDraw", true);
                    cfg.put("allowStylusInk", true);
                    diffs.add("allowStylusInk -> true");
                }

            } else if (ShimSpec.TYPE_INK_CHECKLIST_MODAL.equals(baseSpec.type)) {
                if (DP_PATTERN.matcher(lower).find() && !isLocked(locked, "lineSpacingDp")) {
                    int prev = cfg.optInt("lineSpacingDp", 38);
                    int next = extractInt(DP_PATTERN, lower, prev, 28, 56);
                    cfg.put("lineSpacingDp", next);
                    diffs.add("lineSpacingDp " + prev + "dp -> " + next + "dp");
                }
            }
        } catch (JSONException ignored) {
        }

        ShimSpec refinedSpec = new ShimSpec(nextType, nextSurface, nextPassthrough, cfg);
        ShortcutSlot refined = new ShortcutSlot(
                normalizedBase.id,
                normalizedBase.label,
                nextSubtitle,
                normalizedBase.icon,
                normalizedBase.description + " | Refined: \"" + delta + "\"",
                normalizedBase.featured,
                normalizedBase.toggleable,
                normalizedBase.defaultActive,
                ShortcutSlot.SOURCE_AI,
                refinedSpec);

        ShortcutSlot verified = SolShimVerifier.verifyAndSanitize(SolShimCodec.normalizeSlot(refined));
        String diffText = diffs.isEmpty()
                ? "Preserved locked params on " + verified.label
                : String.join(" · ", diffs);
        SolShimVerifier.VerificationReport report = SolShimVerifier.verify(verified);

        return new SynthesisResult(
                verified,
                "refine_delta",
                "Multi-Turn Refine",
                "Updated " + verified.label + ": " + diffText,
                false,
                diffText,
                report,
                SolShimCodec.inferLiveControls(verified));
    }

    private JSONObject selectBestRecipe(String prompt, JSONArray recipes) {
        String lower = prompt.toLowerCase(Locale.US);
        JSONObject best = null;
        int bestScore = -1;

        for (int i = 0; i < recipes.length(); i++) {
            JSONObject recipe = recipes.optJSONObject(i);
            if (recipe == null) continue;
            int score = scoreRecipe(lower, recipe);
            if (score > bestScore) {
                bestScore = score;
                best = recipe;
            }
        }

        if (best != null && bestScore > 0) {
            return best;
        }
        if (PERCENT_PATTERN.matcher(lower).find()) {
            JSONObject dimmer = findRecipeById(recipes, "recipe_screen_dimmer_mask");
            if (dimmer != null) return dimmer;
        }
        if (MIN_PATTERN.matcher(lower).find()) {
            JSONObject timer = findRecipeById(recipes, "recipe_pomodoro_pill");
            if (timer != null) return timer;
        }
        if (DP_PATTERN.matcher(lower).find()) {
            JSONObject ring = findRecipeById(recipes, "recipe_light_ring");
            if (ring != null) return ring;
        }
        JSONObject pad = findRecipeById(recipes, "recipe_floating_scratchpad");
        return pad != null ? pad : (recipes.length() > 0 ? recipes.optJSONObject(0) : null);
    }

    private int scoreRecipe(String lowerPrompt, JSONObject recipe) {
        int score = 0;
        String recipeId = recipe.optString("id", "");
        JSONArray keywords = recipe.optJSONArray("keywords");
        if (keywords != null) {
            for (int i = 0; i < keywords.length(); i++) {
                String kw = keywords.optString(i, "").toLowerCase(Locale.US).trim();
                if (kw.isEmpty()) continue;
                if (lowerPrompt.contains(kw)) {
                    boolean exactBoundary = Pattern.compile("\\b" + Pattern.quote(kw) + "\\b")
                            .matcher(lowerPrompt).find();
                    int weight = kw.contains(" ") ? 8 : (exactBoundary ? 5 : 2);
                    score += weight;
                }
            }
        }

        if ("recipe_light_ring".equals(recipeId)
                && (lowerPrompt.contains("light ring") || lowerPrompt.contains("ring light")
                || lowerPrompt.contains("softbox") || lowerPrompt.contains("border light"))) {
            score += 12;
        } else if ("recipe_ink_checklist_modal".equals(recipeId)
                && (lowerPrompt.contains("ink checklist") || lowerPrompt.contains("stylus")
                || lowerPrompt.contains("handwrit") || lowerPrompt.contains("diagram"))) {
            score += 12;
        } else if ("recipe_screen_dimmer_mask".equals(recipeId)
                && (lowerPrompt.contains("peripheral") || lowerPrompt.contains("dim")
                || lowerPrompt.contains("edges") || lowerPrompt.contains("paper mat"))) {
            score += 8;
        } else if ("recipe_reading_pacer".equals(recipeId)
                && (WPM_PATTERN.matcher(lowerPrompt).find() || SEC_CARD_PATTERN.matcher(lowerPrompt).find())) {
            score += 10;
        } else if ("recipe_pomodoro_pill".equals(recipeId)
                && (lowerPrompt.contains("pomodoro") || MIN_PATTERN.matcher(lowerPrompt).find())) {
            score += 6;
        } else if ("recipe_floating_scratchpad".equals(recipeId)
                && (lowerPrompt.contains("scratchpad") || lowerPrompt.contains("meeting notes")
                || lowerPrompt.contains("quick note"))) {
            score += 10;
        }
        return score;
    }

    private JSONObject findRecipeById(JSONArray recipes, String id) {
        for (int i = 0; i < recipes.length(); i++) {
            JSONObject r = recipes.optJSONObject(i);
            if (r != null && id.equals(r.optString("id", ""))) {
                return r;
            }
        }
        return null;
    }

    private SynthesisResult buildFromRecipe(
            String prompt, AppContextualProfile profile, JSONObject recipe) {
        String lower = prompt.toLowerCase(Locale.US);
        String recipeId = recipe != null ? recipe.optString("id", "recipe_floating_scratchpad") : "recipe_fallback";
        String recipeName = recipe != null ? recipe.optString("name", "Custom AI Shim") : "Custom AI Shim";
        String defaultLabel = recipe != null ? recipe.optString("defaultLabel", "AI Shim") : "AI Shim";
        String icon = recipe != null ? recipe.optString("icon", "sparkles") : "sparkles";

        JSONObject template = recipe != null ? recipe.optJSONObject("template") : null;
        boolean toggleable = template == null || template.optBoolean("toggleable", true);
        JSONObject shimJson = template != null ? template.optJSONObject("shim") : null;

        String shimType = shimJson != null ? shimJson.optString("type", ShimSpec.TYPE_FLOATING_DRAWER)
                : ShimSpec.TYPE_FLOATING_DRAWER;
        String surface = shimJson != null
                ? shimJson.optString("androidSurface", ShimSpec.defaultSurfaceForType(shimType))
                : ShimSpec.defaultSurfaceForType(shimType);
        boolean passthrough = shimJson != null
                ? shimJson.optBoolean("touchPassthrough", false)
                : false;

        JSONObject cfg;
        try {
            JSONObject tmplCfg = shimJson != null ? shimJson.optJSONObject("config") : null;
            cfg = tmplCfg != null ? new JSONObject(tmplCfg.toString()) : new JSONObject();
        } catch (JSONException e) {
            cfg = new JSONObject();
        }

        String label = defaultLabel;
        String subtitle = "AI · " + profile.name;
        String summary;

        try {
            if (ShimSpec.TYPE_LIGHT_RING.equals(shimType)) {
                int thickness = extractInt(DP_PATTERN, lower, cfg.optInt("thicknessDp", 44), 16, 96);
                if (!DP_PATTERN.matcher(lower).find()) {
                    if (lower.contains("thick") || lower.contains("wide") || lower.contains("studio")) {
                        thickness = 64;
                    } else if (lower.contains("thin") || lower.contains("subtle") || lower.contains("slim")) {
                        thickness = 24;
                    }
                }
                // Strictly separate "warm/amber" from "soft/feather"!
                boolean warm = lower.contains("warm") || lower.contains("amber");
                boolean softEdge = lower.contains("soft") || lower.contains("feather") || lower.contains("diffuse");
                int featherDp = softEdge ? 18 : 6;
                JSONObject mults = new JSONObject()
                        .put("top", lower.contains("top") ? 1.5 : 1.0)
                        .put("right", 1.0)
                        .put("bottom", (lower.contains("arch") || lower.contains("cutout") || lower.contains("zoom")) ? 0.45 : 1.0)
                        .put("left", 1.0);
                int archCutout = (lower.contains("arch") || lower.contains("cutout") || lower.contains("zoom")) ? 84 : 0;

                cfg.put("thicknessDp", thickness);
                cfg.put("innerFeatherDp", featherDp);
                cfg.put("featherDp", featherDp);
                cfg.put("edgeMultipliers", mults);
                cfg.put("archCutoutDp", archCutout);
                cfg.put("preferPaperWhiteFrontlight", !warm);
                cfg.put("amberRateTarget", warm ? 380 : 256);
                cfg.put("boostBrightness", true);
                cfg.put("restoreOnDisable", true);
                label = warm ? "Warm Ring " + thickness + "dp" : "Light Ring " + thickness + "dp";
                subtitle = (warm ? "Warm fill · " : "Face fill · ") + thickness + "dp";
                summary = "Created " + thickness + "dp " + (warm ? "warm" : "paper-white")
                        + " touch-passthrough Light Ring for " + profile.name + ".";

            } else if (ShimSpec.TYPE_OVERLAY_BAR.equals(shimType)) {
                int mins = extractInt(MIN_PATTERN, lower, cfg.optInt("durationMinutes", 25), 1, 180);
                cfg.put("durationMinutes", mins);
                if (lower.contains("bottom")) {
                    cfg.put("position", "bottom_pill");
                }
                Matcher wpmMatcher = WPM_PATTERN.matcher(lower);
                Matcher secCardMatcher = SEC_CARD_PATTERN.matcher(lower);
                if (wpmMatcher.find()) {
                    int wpm = clamp(Integer.parseInt(wpmMatcher.group(1)), 120, 600);
                    cfg.put("mode", "reading_pacer");
                    cfg.put("targetWpm", wpm);
                    cfg.put("labelPrefix", profile.name + " · " + wpm + " WPM");
                    label = wpm + " WPM Pacer";
                    subtitle = wpm + " wpm · " + mins + "m";
                    summary = "Created " + wpm + " WPM reading pacer bar for " + profile.name + ".";
                } else if (secCardMatcher.find()) {
                    int sec = clamp(Integer.parseInt(secCardMatcher.group(1)), 2, 60);
                    cfg.put("mode", "card_pace");
                    cfg.put("targetSecondsPerCard", sec);
                    cfg.put("labelPrefix", profile.name + " · " + sec + "s/card");
                    label = sec + "s Card Pace";
                    subtitle = sec + "s / card";
                    summary = "Created " + sec + "s/card pace bar for " + profile.name + ".";
                } else {
                    boolean isPomo = lower.contains("pomodoro") || lower.contains("sprint");
                    boolean isSleep = lower.contains("sleep");
                    String shortTopic = isSleep ? "Sleep" : (isPomo ? "Pomodoro" : "Pace Bar");
                    cfg.put("mode", isSleep ? "sleep_fade" : "pomodoro");
                    cfg.put("labelPrefix", shortTopic);
                    label = mins + "m " + shortTopic;
                    subtitle = mins + "m countdown";
                    summary = "Created " + mins + "-minute " + shortTopic.toLowerCase(Locale.US)
                            + " floating bar for " + profile.name + ".";
                }

            } else if (ShimSpec.TYPE_FLOATING_DRAWER.equals(shimType)) {
                String topic = deriveDrawerTopic(prompt, profile.name);
                cfg.put("title", topic);
                cfg.put("anchor", lower.contains("right") || lower.contains("side") ? "right" : "bottom");
                cfg.put("persistKey", "ai_drawer_" + slugify(profile.id + "_" + topic));
                label = truncateLabel(topic, 18);
                subtitle = "Slide-over pad";
                summary = "Created floating Sol:OS drawer '" + topic + "' for " + profile.name + ".";

            } else if (ShimSpec.TYPE_FOCUS_MASK.equals(shimType)) {
                String maskKind = cfg.optString("maskKind", "dim_veil");
                if ("reading_ruler".equals(maskKind)) {
                    int h = extractInt(DP_PATTERN, lower, cfg.optInt("windowHeightDp", 96), 48, 240);
                    cfg.put("windowHeightDp", h);
                    label = "Line Ruler " + h + "dp";
                    subtitle = h + "dp focus band";
                    summary = "Created draggable " + h + "dp reading ruler for " + profile.name + ".";
                } else {
                    int pct = extractInt(PERCENT_PATTERN, lower, 55, 15, 98);
                    double opacity = Math.round(pct) / 100.0;
                    cfg.put("opacity", opacity);
                    boolean peripheral = lower.contains("peripheral") || lower.contains("edge") || lower.contains("edges");
                    boolean bottom = lower.contains("bottom") || lower.contains("lower") || lower.contains("backlog");
                    boolean paperMat = lower.contains("paper mat") || lower.contains("cover ") || lower.contains("hide self");
                    if (peripheral) {
                        cfg.put("maskRegion", "peripheral_edges");
                        cfg.put("maskKind", "peripheral_dim");
                        label = "Edge Dim " + pct + "%";
                        subtitle = "Peripheral · " + pct + "%";
                    } else if (paperMat) {
                        cfg.put("maskRegion", bottom ? "bottom_half" : "bottom_right_pip");
                        cfg.put("maskKind", "paper_mat");
                        cfg.put("color", "#FFFFFF");
                        cfg.put("opacity", 1.0);
                        label = "Paper Mat";
                        subtitle = "Clean cover";
                    } else if (bottom) {
                        cfg.put("maskRegion", "bottom_half");
                        cfg.put("maskKind", "distraction_blinder");
                        label = "Blinder " + pct + "%";
                        subtitle = "Lower mask · " + pct + "%";
                    } else {
                        cfg.put("maskRegion", "full");
                        label = "Dim Veil " + pct + "%";
                        subtitle = pct + "% shade";
                    }
                    summary = "Created " + pct + "% grayscale focus mask for " + profile.name + ".";
                }

            } else if (ShimSpec.TYPE_INK_CHECKLIST_MODAL.equals(shimType)) {
                cfg.put("title", profile.name + " Ink Checklist");
                cfg.put("targetPackage", profile.packageName);
                cfg.put("persistKey", "ai_ink_" + slugify(profile.id));
                passthrough = false;
                label = "Ink Checklist";
                subtitle = "Stylus OCR + draw";
                summary = "Created Wacom EMR stylus ink checklist modal for " + profile.name + ".";

            } else if (ShimSpec.TYPE_AUTOMATION.equals(shimType)) {
                int mins = extractInt(MIN_PATTERN, lower, 25, 5, 120);
                cfg.put("summaryBadge", mins + "m Macro");
                JSONArray steps = cfg.optJSONArray("steps");
                if (steps != null) {
                    for (int i = 0; i < steps.length(); i++) {
                        JSONObject step = steps.optJSONObject(i);
                        if (step != null && "activate_shim".equals(step.optString("op"))) {
                            JSONObject params = step.optJSONObject("params");
                            if (params != null && params.optJSONObject("config") != null) {
                                params.optJSONObject("config").put("durationMinutes", mins);
                            }
                        }
                    }
                }
                label = lower.contains("night") || lower.contains("bedtime") ? "Night Routine" : "Focus " + mins + "m";
                subtitle = "Quiet + " + mins + "m";
                summary = "Created multi-step Calm Focus automation (" + mins + "m) for " + profile.name + ".";

            } else {
                Matcher uriMatcher = URI_PATTERN.matcher(prompt);
                if (uriMatcher.find()) {
                    String uri = uriMatcher.group(1);
                    if (SolShimVerifier.isUriAllowed(uri)) {
                        cfg.put("actionKind", "android_intent");
                        cfg.put("intentAction", "android.intent.action.VIEW");
                        cfg.put("intentUri", uri);
                        cfg.put("feedbackToast", "Opening " + uri);
                        label = "Open Link";
                        subtitle = "Deep link";
                        summary = "Created verified deep-link quick action to " + uri + ".";
                    } else {
                        cfg.put("actionKind", "android_intent");
                        cfg.put("intentUri", "");
                        cfg.put("feedbackToast", "Blocked unsafe URI scheme");
                        label = "Blocked Link";
                        subtitle = "Unsafe scheme";
                        summary = "Blocked disallowed URI scheme (" + uri + ") per SolShimVerifier policy.";
                    }
                } else {
                    cfg.put("feedbackToast", defaultLabel + " executed for " + profile.name);
                    label = defaultLabel;
                    subtitle = "Instant action";
                    summary = "Created quick action '" + defaultLabel + "' for " + profile.name + ".";
                }
            }
        } catch (JSONException ignored) {
            summary = "Created custom AI shim for " + profile.name + ".";
        }

        String stableId = "ai_" + slugify(profile.id) + "_" + slugify(label) + "_"
                + Long.toHexString(System.currentTimeMillis() & 0xFFFFL);
        ShimSpec spec = new ShimSpec(shimType, surface, passthrough, cfg);
        ShortcutSlot rawSlot = new ShortcutSlot(
                stableId,
                truncateLabel(label, 18),
                subtitle,
                icon,
                "AI Shim generated from prompt: \"" + prompt + "\"",
                false,
                toggleable,
                false,
                ShortcutSlot.SOURCE_AI,
                spec);

        ShortcutSlot verified = SolShimVerifier.verifyAndSanitize(SolShimCodec.normalizeSlot(rawSlot));
        SolShimVerifier.VerificationReport report = SolShimVerifier.verify(verified);
        return new SynthesisResult(
                verified, recipeId, recipeName, summary, false,
                "v1 initial", report, SolShimCodec.inferLiveControls(verified));
    }

    private static ShortcutSlot enforceLockedParams(
            ShortcutSlot base, ShortcutSlot candidate, Set<String> locked) {
        if (locked.isEmpty()) return candidate;
        JSONObject baseCfg = base.shim.getConfig();
        JSONObject candCfg = candidate.shim.getConfig();
        try {
            for (String key : locked) {
                if (baseCfg.has(key)) {
                    Object val = baseCfg.opt(key);
                    if (val != null) {
                        candCfg.put(key, val);
                    }
                }
            }
        } catch (JSONException ignored) {
        }
        return candidate.withShim(new ShimSpec(
                candidate.shim.type, candidate.shim.androidSurface, candidate.shim.touchPassthrough, candCfg));
    }

    private static Set<String> normalizeLockedSet(Set<String> lockedParams) {
        if (lockedParams == null || lockedParams.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> out = new HashSet<>();
        for (String k : lockedParams) {
            if (k != null && !k.trim().isEmpty()) {
                out.add(k.trim().toLowerCase(Locale.US));
            }
        }
        return out;
    }

    private static boolean isLocked(Set<String> normalizedLocked, String key) {
        return normalizedLocked.contains(key.toLowerCase(Locale.US));
    }

    private static String deriveDrawerTopic(String prompt, String appName) {
        String lower = prompt.toLowerCase(Locale.US);
        if (lower.contains("meeting")) return "Meeting Notes";
        if (lower.contains("rachel")) return "Rachel Notes";
        if (lower.contains("quote")) return "Quote Clipper";
        if (lower.contains("prompt")) return "Prompt Bank";
        if (lower.contains("checklist")) return "Quick Checklist";
        if (lower.contains("todo") || lower.contains("task")) return "Quick Tasks";
        if (lower.contains("scratchpad")) return appName + " Pad";
        return appName + " Notes";
    }

    private static int extractInt(Pattern pattern, String input, int fallback, int min, int max) {
        Matcher m = pattern.matcher(input);
        if (m.find()) {
            try {
                return clamp(Integer.parseInt(m.group(1)), min, max);
            } catch (NumberFormatException ignored) {
            }
        }
        return clamp(fallback, min, max);
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private static double clampDouble(double val, double min, double max) {
        return Math.max(min, Math.min(max, val));
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static String slugify(String input) {
        if (input == null) return "shim";
        String s = input.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "_");
        s = s.replaceAll("^_+|_+$", "");
        return s.isEmpty() ? "shim" : (s.length() > 24 ? s.substring(0, 24) : s);
    }

    private static String truncateLabel(String label, int maxLen) {
        if (label == null) return "AI Shim";
        String trimmed = label.trim();
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen).trim();
    }
}

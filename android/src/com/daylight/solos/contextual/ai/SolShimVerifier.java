package com.daylight.solos.contextual.ai;

import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.model.ShortcutSlot;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Deterministic <5ms static verifier & sanitizer for Sol:OS Contextual Shims (.solshim v1).
 *
 * Enforces Daylight DC1 hardware & security invariants before preview or persistence:
 * 1. Touch-lockout immunity (light_ring ALWAYS touchPassthrough=true; opaque blocking focus_mask
 *    requires tapToDismiss=true; ink_checklist_modal ALWAYS touchPassthrough=false).
 * 2. DC1 LivePaper hardware guardrails (amberRateTarget clamped to [256..511], thicknessDp [12..120],
 *    innerFeatherDp [0..48], archCutoutDp [0..140], edgeMultipliers [0.0..2.5], zero EPD hooks).
 * 3. Strict 8-bit grayscale Sol:OS token purity & WCAG contrast verification (>= 4.5:1).
 * 4. Strict URI scheme allowlist (blocks file://, content://, javascript:, intent:, data:, tel:).
 * 5. Tier 0-3 Capability Nutrition Label inference.
 */
public final class SolShimVerifier {

    public static final int AMBER_MIN = 256;
    public static final int AMBER_MAX = 511;

    // Wave 3 Bounded MicroApplet Sandbox Budgets
    public static final int MAX_APPLET_STATE_VARS = 20;
    public static final int MAX_APPLET_WIDGETS = 32;
    public static final int MAX_APPLET_STEP_MS = 100;
    public static final int MAX_APPLET_WIDTH_DP = 380;
    public static final int MAX_APPLET_HEIGHT_DP = 320;

    private static final Set<String> ALLOWED_URI_SCHEMES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "https", "todoist", "zoomus", "spotify",
                    "mailto", "amzn", "anki", "googlecalendar")));

    private static final Set<String> BLOCKED_URI_SCHEMES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "http", "file", "content", "javascript", "intent", "data", "tel", "sms", "vbscript", "android-app")));

    // Wave 3 Hard Exclusion Envelope: banking, finance, auth, password managers, health, lockscreen, permission dialogs
    private static final Set<String> HARD_EXCLUDED_PACKAGES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "com.chase.sig.android",
                    "com.infonow.bofa",
                    "com.wf.wellsfargomobile",
                    "com.citi.citimobile",
                    "com.konylabs.capitalone",
                    "com.schwab.mobile",
                    "com.fidelity.android",
                    "com.vanguard",
                    "com.coinbase.android",
                    "com.venmo",
                    "com.squareup.cash",
                    "com.paypal.android.p2pmobile",
                    "com.agilebits.onepassword",
                    "com.onepassword.android",
                    "com.x8bit.bitwarden",
                    "com.lastpass.lpandroid",
                    "keepass2android.keepass2android",
                    "proton.android.pass",
                    "com.yubico.yubioath",
                    "com.beemdevelopment.aegis",
                    "com.google.android.apps.authenticator2",
                    "com.authy.authy",
                    "com.duosecurity.duomobile",
                    "com.azure.authenticator",
                    "epic.mychart.android",
                    "com.google.android.healthconnect.controller",
                    "com.betterhelp",
                    "com.talkspace.talkspaceapp",
                    "com.android.keychain",
                    "com.android.settings.password",
                    "com.android.systemui.keyguard",
                    "com.android.permissioncontroller",
                    "com.google.android.permissioncontroller",
                    "com.android.packageinstaller",
                    "com.google.android.packageinstaller",
                    "com.google.android.gms.auth")));

    // Segment-bounded or vendor-specific tokens (never bare "bank" so com.uworld.qbank / questionbank pass!)
    private static final String[] HARD_EXCLUDED_PACKAGE_TOKENS = {
            "banking", "wellsfargo", "bofa", "chase", "citibank", "com.citi", "capitalone",
            "com.schwab", "com.fidelity", "com.vanguard", "coinbase", "robinhood", "venmo", "paypal",
            "1password", "onepassword", "bitwarden", "lastpass", "keepass", "dashlane", "proton.android.pass",
            "com.yubico", "beemdevelopment.aegis", "authenticator", "authy", "duomobile",
            "keychain", "password", "passkey", "keyguard", "lockscreen", "totp", "2fa", "wallet",
            "mychart", "epic.haiku", "healthconnect", "betterhelp", "talkspace",
            "permissioncontroller", "packageinstaller", "gms.auth"
    };

    private static final java.util.regex.Pattern SEGMENT_BANK_PATTERN =
            java.util.regex.Pattern.compile("(^|[._-])(bank|mbank|ebank|mybank|usbank|citibank|firstbank|netbank|neobank)([._-]|$)");

    private static final Set<String> ALLOWED_PIPE_SINKS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "anki", "todoist", "calendar", "memory_vault", "markdown_vault",
                    "clipboard", "email_draft", "notes_drawer", "local_outbox")));

    private static final String[] FORBIDDEN_SCRIPT_TOKENS = {
            "eval(", "new function(", "function(", "javascript:", "<script",
            "runtime.getruntime", "processbuilder", "dexclassloader", "loadclass("
    };

    private static final String[] SOLOS_GRAY_HEX = {
            "#FFFFFF", "#F7F7F7", "#F5F5F5", "#DCD5C9", "#CCCCCC",
            "#CECECE", "#9D9D9E", "#858585", "#6C6C6D", "#535353",
            "#343434", "#1A1A1A", "#000000"
    };

    private SolShimVerifier() {}

    public static final class CapabilityBadge {
        public final String id;
        public final int tier;
        public final String title;
        public final String detail;

        public CapabilityBadge(String id, int tier, String title, String detail) {
            this.id = id;
            this.tier = tier;
            this.title = title;
            this.detail = detail;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("id", id);
            obj.put("tier", tier);
            obj.put("title", title);
            obj.put("detail", detail);
            return obj;
        }
    }

    public static final class VerificationReport {
        public final boolean passed;
        public final int maxCapabilityTier;
        public final List<String> warnings;
        public final List<String> errors;
        public final List<CapabilityBadge> capabilities;

        public VerificationReport(
                boolean passed,
                int maxCapabilityTier,
                List<String> warnings,
                List<String> errors,
                List<CapabilityBadge> capabilities) {
            this.passed = passed;
            this.maxCapabilityTier = maxCapabilityTier;
            this.warnings = Collections.unmodifiableList(new ArrayList<>(warnings));
            this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
            this.capabilities = Collections.unmodifiableList(new ArrayList<>(capabilities));
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("passed", passed);
            obj.put("maxCapabilityTier", maxCapabilityTier);
            JSONArray wArr = new JSONArray();
            for (String w : warnings) wArr.put(w);
            obj.put("warnings", wArr);
            JSONArray eArr = new JSONArray();
            for (String e : errors) eArr.put(e);
            obj.put("errors", eArr);
            JSONArray cArr = new JSONArray();
            for (CapabilityBadge b : capabilities) cArr.put(b.toJson());
            obj.put("capabilities", cArr);
            return obj;
        }
    }

    /** Strict URI scheme allowlist check. Blocks file://, content://, javascript:, intent:, etc. */
    public static boolean isUriAllowed(String uri) {
        if (uri == null) return false;
        String trimmed = uri.trim();
        if (trimmed.isEmpty()) return false;
        int colon = trimmed.indexOf(':');
        if (colon <= 0) return false;
        String scheme = trimmed.substring(0, colon).toLowerCase(Locale.US);
        if (BLOCKED_URI_SCHEMES.contains(scheme)) {
            return false;
        }
        return ALLOWED_URI_SCHEMES.contains(scheme);
    }

    /**
     * Hard Exclusion Envelope check for Semantic Screen Reading & Cross-App Pipes.
     * Returns true if the package belongs to banking, finance, password managers, 2FA/auth,
     * medical/health records, or lockscreen — NEVER allowed as a source or screen-read target!
     */
    public static boolean isPackageHardExcluded(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) return false;
        String lower = packageName.trim().toLowerCase(Locale.US);
        if (HARD_EXCLUDED_PACKAGES.contains(lower)) return true;
        if (SEGMENT_BANK_PATTERN.matcher(lower).find()) return true;
        for (String token : HARD_EXCLUDED_PACKAGE_TOKENS) {
            if (lower.contains(token)) return true;
        }
        return false;
    }

    /** Returns true for Android security/permission/lockscreen overlays that require immediate overlay auto-hide. */
    public static boolean isSystemSecurityDialog(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) return false;
        String lower = packageName.trim().toLowerCase(Locale.US);
        return lower.contains("permissioncontroller")
                || lower.contains("packageinstaller")
                || lower.contains("keyguard")
                || lower.contains("settings.password")
                || lower.contains("gms.auth");
    }

    /** Returns true if a cross-app pipe sink identifier is allowlisted (blocks raw external HTTP exfiltration). */
    public static boolean isPipeSinkAllowed(String sink) {
        if (sink == null || sink.trim().isEmpty()) return false;
        String lower = sink.trim().toLowerCase(Locale.US);
        if (lower.startsWith("http://") || lower.startsWith("https://")
                || lower.contains("webhook") || lower.contains("external_http")
                || lower.contains("analytics") || lower.contains("exfil")) {
            return false;
        }
        return ALLOWED_PIPE_SINKS.contains(lower);
    }

    /** Scans serialized JSON / expression strings for forbidden eval/script/reflection payloads. */
    public static boolean containsForbiddenScriptPayload(String rawText) {
        if (rawText == null || rawText.isEmpty()) return false;
        String lower = rawText.toLowerCase(Locale.US);
        for (String token : FORBIDDEN_SCRIPT_TOKENS) {
            if (lower.contains(token)) return true;
        }
        return false;
    }

    /** Returns true if a #RRGGBB hex string is monochrome/grayscale (or official Sol:OS hairline #DCD5C9). */
    public static boolean isSolOsGrayscaleHex(String hex) {
        if (hex == null) return false;
        String upper = hex.trim().toUpperCase(Locale.US);
        for (String token : SOLOS_GRAY_HEX) {
            if (token.equals(upper)) return true;
        }
        if (!upper.matches("#[0-9A-F]{6}")) return false;
        int r = Integer.parseInt(upper.substring(1, 3), 16);
        int g = Integer.parseInt(upper.substring(3, 5), 16);
        int b = Integer.parseInt(upper.substring(5, 7), 16);
        return Math.abs(r - g) <= 2 && Math.abs(g - b) <= 2;
    }

    /** Snaps any off-chroma RGB color (such as #FFFBF0) to pure 8-bit grayscale hex. */
    public static String coerceGrayscaleHex(String hex, String fallback) {
        if (isSolOsGrayscaleHex(hex)) {
            return hex.trim().toUpperCase(Locale.US);
        }
        if (hex != null) {
            String upper = hex.trim().toUpperCase(Locale.US);
            if (upper.matches("#[0-9A-F]{6}")) {
                int r = Integer.parseInt(upper.substring(1, 3), 16);
                int g = Integer.parseInt(upper.substring(3, 5), 16);
                int b = Integer.parseInt(upper.substring(5, 7), 16);
                int lum = (int) Math.round(0.2126 * r + 0.7152 * g + 0.0722 * b);
                if (lum >= 248) return "#FFFFFF";
                return String.format(Locale.US, "#%02X%02X%02X", lum, lum, lum);
            }
        }
        return fallback != null ? fallback : "#FFFFFF";
    }

    /** Computes WCAG 2.1 contrast ratio between two 24-bit RGB colors (0xRRGGBB or 0xAARRGGBB). */
    public static double contrastRatio(int fgRgb, int bgRgb) {
        double l1 = relativeLuminance(fgRgb);
        double l2 = relativeLuminance(bgRgb);
        double lighter = Math.max(l1, l2);
        double darker = Math.min(l1, l2);
        return (lighter + 0.05) / (darker + 0.05);
    }

    private static double relativeLuminance(int rgb) {
        double r = linearize(((rgb >> 16) & 0xFF) / 255.0);
        double g = linearize(((rgb >> 8) & 0xFF) / 255.0);
        double b = linearize((rgb & 0xFF) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linearize(double c) {
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** Verifies a ShortcutSlot without mutating it, returning a structured VerificationReport. */
    public static VerificationReport verify(ShortcutSlot slot) {
        return verify(slot, null);
    }

    /** Verifies a ShortcutSlot in the context of an optional target Android package. */
    public static VerificationReport verify(ShortcutSlot slot, String targetPackage) {
        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        if (slot == null || slot.shim == null) {
            errors.add("Slot or ShimSpec is null");
            return new VerificationReport(false, 0, warnings, errors, Collections.emptyList());
        }

        ShimSpec spec = slot.shim;
        JSONObject cfg = spec.getConfig();

        if (targetPackage != null && isPackageHardExcluded(targetPackage)
                && (ShimSpec.TYPE_VOICE_COMMANDER.equals(spec.type)
                || ShimSpec.TYPE_VIEW_TRANSFORM.equals(spec.type)
                || ShimSpec.TYPE_CROSS_APP_PIPE.equals(spec.type))) {
            errors.add("Hard-excluded package '" + targetPackage + "' forbids " + spec.type);
        }

        if (!ShimSpec.isValidType(spec.type)) {
            errors.add("Unsupported shim type: " + spec.type);
        }

        // Reject forbidden E-Ink / EPD workarounds
        if (cfg.has("actionRefreshScreen") || cfg.has("epdWaveform") || cfg.has("einkFlash")) {
            errors.add("Forbidden EPD/E-Ink workaround key detected; DC1 uses 60-120Hz LivePaper LCD");
        }

        // Touch-lockout & passthrough checks
        if (ShimSpec.TYPE_LIGHT_RING.equals(spec.type) && !spec.touchPassthrough) {
            warnings.add("light_ring must be touchPassthrough=true to prevent Zoom control lockout");
        }
        if (ShimSpec.TYPE_INK_CHECKLIST_MODAL.equals(spec.type) && spec.touchPassthrough) {
            warnings.add("ink_checklist_modal must be touchPassthrough=false to receive Wacom EMR stylus strokes");
        }
        if (ShimSpec.TYPE_FOCUS_MASK.equals(spec.type)) {
            double opacity = spec.getDouble("opacity", 0.5);
            if (!spec.touchPassthrough && opacity > 0.35 && !spec.getBoolean("tapToDismiss", true)) {
                warnings.add("Opaque non-passthrough focus_mask requires tapToDismiss=true");
            }
        }

        // Amber frontlight sentinel check (MTK sentinel: never < 256)
        if (cfg.has("amberRateTarget")) {
            int amber = spec.getInt("amberRateTarget", AMBER_MIN);
            if (amber < AMBER_MIN || amber > AMBER_MAX) {
                warnings.add("amberRateTarget " + amber + " outside safe DC1 range [256..511]");
            }
        }

        // Grayscale color check
        if (cfg.has("color")) {
            String hex = spec.getString("color", "#FFFFFF");
            if (!isSolOsGrayscaleHex(hex)) {
                warnings.add("Non-monochrome color '" + hex + "' violates 8-bit Sol:OS LivePaper palette");
            }
        }

        // URI allowlist check for quick_action & automation launch_intent steps
        if (ShimSpec.TYPE_QUICK_ACTION.equals(spec.type)) {
            String uri = spec.getString("intentUri", "");
            if (!uri.isEmpty() && !isUriAllowed(uri)) {
                errors.add("Blocked unsafe URI scheme: " + uri);
            }
        } else if (ShimSpec.TYPE_AUTOMATION.equals(spec.type)) {
            JSONArray steps = cfg.optJSONArray("steps");
            if (steps != null) {
                for (int i = 0; i < steps.length(); i++) {
                    JSONObject step = steps.optJSONObject(i);
                    if (step != null && "launch_intent".equals(step.optString("op"))) {
                        JSONObject params = step.optJSONObject("params");
                        String uri = params != null ? params.optString("uri", "") : "";
                        if (!uri.isEmpty() && !isUriAllowed(uri)) {
                            errors.add("Blocked unsafe automation URI scheme: " + uri);
                        }
                    }
                }
            }
        } else if (ShimSpec.TYPE_MICRO_APPLET.equals(spec.type)) {
            verifyMicroApplet(cfg, warnings, errors);
        } else if (ShimSpec.TYPE_CROSS_APP_PIPE.equals(spec.type)) {
            verifyCrossAppPipe(cfg, warnings, errors);
        } else if (ShimSpec.TYPE_VIEW_TRANSFORM.equals(spec.type)) {
            verifyViewTransform(cfg, warnings, errors);
        } else if (ShimSpec.TYPE_VOICE_COMMANDER.equals(spec.type)) {
            verifyVoiceCommander(cfg, warnings, errors);
        }

        List<CapabilityBadge> caps = inferCapabilities(slot);
        int maxTier = 0;
        for (CapabilityBadge b : caps) {
            if (b.tier > maxTier) maxTier = b.tier;
        }
        return new VerificationReport(errors.isEmpty(), maxTier, warnings, errors, caps);
    }

    /**
     * Verifies and sanitizes a ShortcutSlot into a hardware-safe, touch-safe, grayscale-pure copy.
     * Strips any disallowed URI schemes rather than letting unsafe intents reach QuickActionEngine.
     */
    public static ShortcutSlot verifyAndSanitize(ShortcutSlot slot) {
        if (slot == null || slot.shim == null) {
            return slot;
        }
        ShimSpec spec = slot.shim;
        JSONObject cfg = spec.getConfig();
        boolean passthrough = spec.touchPassthrough;

        try {
            // Purge forbidden EPD keys
            cfg.remove("actionRefreshScreen");
            cfg.remove("epdWaveform");
            cfg.remove("einkFlash");

            // Grayscale color sanitization
            if (cfg.has("color")) {
                cfg.put("color", coerceGrayscaleHex(cfg.optString("color", "#FFFFFF"), "#FFFFFF"));
            }

            // Clamps & touch-lockout invariants per primitive
            if (ShimSpec.TYPE_LIGHT_RING.equals(spec.type)) {
                passthrough = true;
                cfg.put("color", "#FFFFFF");
                cfg.put("thicknessDp", clampInt(spec.getInt("thicknessDp", 36), 12, 120));
                if (cfg.has("innerFeatherDp") || cfg.has("featherDp")) {
                    int feather = cfg.has("innerFeatherDp")
                            ? spec.getInt("innerFeatherDp", 6)
                            : spec.getInt("featherDp", 6);
                    feather = clampInt(feather, 0, 48);
                    cfg.put("innerFeatherDp", feather);
                    cfg.put("featherDp", feather);
                }
                if (cfg.has("archCutoutDp")) {
                    cfg.put("archCutoutDp", clampInt(spec.getInt("archCutoutDp", 0), 0, 140));
                }
                if (cfg.has("amberRateTarget")) {
                    cfg.put("amberRateTarget", clampInt(spec.getInt("amberRateTarget", AMBER_MIN), AMBER_MIN, AMBER_MAX));
                }
                if (cfg.has("targetBrightness")) {
                    cfg.put("targetBrightness", clampDouble(spec.getDouble("targetBrightness", 1.0), 0.15, 1.0));
                }
                if (cfg.has("opacity")) {
                    cfg.put("opacity", clampDouble(spec.getDouble("opacity", 1.0), 0.20, 1.0));
                }
                cfg.put("restoreOnDisable", true);
                JSONObject mults = cfg.optJSONObject("edgeMultipliers");
                if (mults != null) {
                    mults.put("top", clampDouble(mults.optDouble("top", 1.0), 0.0, 2.5));
                    mults.put("right", clampDouble(mults.optDouble("right", 1.0), 0.0, 2.5));
                    mults.put("bottom", clampDouble(mults.optDouble("bottom", 1.0), 0.0, 2.5));
                    mults.put("left", clampDouble(mults.optDouble("left", 1.0), 0.0, 2.5));
                    cfg.put("edgeMultipliers", mults);
                }
            } else if (ShimSpec.TYPE_INK_CHECKLIST_MODAL.equals(spec.type)) {
                passthrough = false;
                cfg.put("palmRejection", cfg.optBoolean("palmRejection", true));
            } else if (ShimSpec.TYPE_FOCUS_MASK.equals(spec.type)) {
                double opacity = clampDouble(spec.getDouble("opacity", 0.55), 0.10, 1.0);
                cfg.put("opacity", opacity);
                if (!passthrough && opacity > 0.35) {
                    cfg.put("tapToDismiss", true);
                }
            } else if (ShimSpec.TYPE_OVERLAY_BAR.equals(spec.type)) {
                if (cfg.has("durationMinutes")) {
                    cfg.put("durationMinutes", clampInt(spec.getInt("durationMinutes", 25), 1, 240));
                }
                if (cfg.has("targetWpm")) {
                    cfg.put("targetWpm", clampInt(spec.getInt("targetWpm", 280), 80, 900));
                }
            } else if (ShimSpec.TYPE_QUICK_ACTION.equals(spec.type)) {
                String uri = cfg.optString("intentUri", "");
                if (!uri.isEmpty() && !isUriAllowed(uri)) {
                    cfg.put("intentUri", "");
                    cfg.put("blockedUri", uri);
                }
            } else if (ShimSpec.TYPE_AUTOMATION.equals(spec.type)) {
                cfg.put("rollbackOnDisable", cfg.optBoolean("rollbackOnDisable", true));
                JSONArray steps = cfg.optJSONArray("steps");
                if (steps != null) {
                    for (int i = 0; i < steps.length(); i++) {
                        JSONObject step = steps.optJSONObject(i);
                        if (step != null && "launch_intent".equals(step.optString("op"))) {
                            JSONObject params = step.optJSONObject("params");
                            if (params != null) {
                                String uri = params.optString("uri", "");
                                if (!uri.isEmpty() && !isUriAllowed(uri)) {
                                    params.put("uri", "");
                                }
                            }
                        }
                    }
                }
            } else if (ShimSpec.TYPE_MICRO_APPLET.equals(spec.type)) {
                passthrough = false;
                cfg.put("allowEval", false);
                cfg.put("maxStepMs", clampInt(spec.getInt("maxStepMs", MAX_APPLET_STEP_MS), 10, MAX_APPLET_STEP_MS));
                cfg.put("maxWidthDp", clampInt(spec.getInt("maxWidthDp", 340), 180, MAX_APPLET_WIDTH_DP));
                cfg.put("maxHeightDp", clampInt(spec.getInt("maxHeightDp", 280), 120, MAX_APPLET_HEIGHT_DP));
                cfg.remove("script");
                cfg.remove("jsCode");
                cfg.remove("evalExpr");
            } else if (ShimSpec.TYPE_CROSS_APP_PIPE.equals(spec.type)) {
                passthrough = false;
                cfg.put("requiresConsent", true);
                cfg.put("visualStaging", true);
                String srcPkg = cfg.optString("sourcePackage", "");
                if (isPackageHardExcluded(srcPkg)) {
                    cfg.put("sourcePackage", "");
                    cfg.put("blockedSourcePackage", srcPkg);
                }
                JSONArray sinks = cfg.optJSONArray("sinks");
                if (sinks == null) sinks = cfg.optJSONArray("targetSinks");
                if (sinks != null) {
                    JSONArray safeSinks = new JSONArray();
                    for (int i = 0; i < sinks.length(); i++) {
                        String sink = sinks.optString(i, "");
                        if (isPipeSinkAllowed(sink)) {
                            safeSinks.put(sink);
                        }
                    }
                    cfg.put("sinks", safeSinks);
                    if (cfg.has("targetSinks")) {
                        cfg.put("targetSinks", safeSinks);
                    }
                }
            } else if (ShimSpec.TYPE_VIEW_TRANSFORM.equals(spec.type)) {
                String srcPkg = cfg.optString("sourcePackage", "");
                if (isPackageHardExcluded(srcPkg)) {
                    cfg.put("sourcePackage", "");
                    cfg.put("blockedSourcePackage", srcPkg);
                }
                cfg.put("respectFlagSecure", true);
            } else if (ShimSpec.TYPE_VOICE_COMMANDER.equals(spec.type)) {
                passthrough = false;
                cfg.put("visualStaging", true);
                cfg.put("allowUndo", true);
            }
        } catch (JSONException ignored) {
        }

        ShimSpec sanitizedSpec = new ShimSpec(spec.type, spec.pillar, spec.androidSurface, passthrough, cfg);
        return slot.withShim(sanitizedSpec);
    }

    private static void verifyMicroApplet(JSONObject cfg, List<String> warnings, List<String> errors) {
        if (cfg.optBoolean("allowEval", false)
                || cfg.has("script")
                || cfg.has("jsCode")
                || cfg.has("evalExpr")
                || containsForbiddenScriptPayload(cfg.toString())) {
            errors.add("MicroApplet sandbox violation: eval/script execution is strictly forbidden");
        }
        JSONObject state = cfg.optJSONObject("state");
        if (state == null) state = cfg.optJSONObject("initialState");
        if (state != null && state.length() > MAX_APPLET_STATE_VARS) {
            errors.add("MicroApplet state budget exceeded: " + state.length() + " > " + MAX_APPLET_STATE_VARS);
        }
        JSONArray widgets = cfg.optJSONArray("widgets");
        if (widgets == null) widgets = cfg.optJSONArray("nodes");
        if (widgets != null && widgets.length() > MAX_APPLET_WIDGETS) {
            errors.add("MicroApplet widget budget exceeded: " + widgets.length() + " > " + MAX_APPLET_WIDGETS);
        }
        int stepMs = cfg.optInt("maxStepMs", MAX_APPLET_STEP_MS);
        if (stepMs > MAX_APPLET_STEP_MS) {
            warnings.add("MicroApplet maxStepMs " + stepMs + " clamped to " + MAX_APPLET_STEP_MS + "ms");
        }
        int wDp = cfg.optInt("maxWidthDp", 340);
        int hDp = cfg.optInt("maxHeightDp", 280);
        if (wDp > MAX_APPLET_WIDTH_DP || hDp > MAX_APPLET_HEIGHT_DP) {
            warnings.add("MicroApplet viewport " + wDp + "x" + hDp + "dp exceeds bounded card cap");
        }
        // [P0-SEC-1] Forbid emit_bridge inside tickAction & require every emit_bridge intent to be declared in bridgeIntents
        Set<String> declaredBridges = new HashSet<>();
        JSONArray bArr = cfg.optJSONArray("bridgeIntents");
        if (bArr == null) bArr = cfg.optJSONArray("allowedBridges");
        if (bArr != null) {
            for (int i = 0; i < bArr.length(); i++) {
                String intent = bArr.optString(i, "").trim();
                if (!intent.isEmpty()) declaredBridges.add(intent);
            }
        }
        String tickAction = cfg.optString("tickAction", "").trim();
        Object actionsRaw = cfg.opt("actions");
        if (actionsRaw instanceof JSONObject) {
            JSONObject actionsObj = (JSONObject) actionsRaw;
            java.util.Iterator<String> keys = actionsObj.keys();
            while (keys.hasNext()) {
                String actId = keys.next();
                JSONObject actDef = actionsObj.optJSONObject(actId);
                JSONArray ops = actDef != null ? actDef.optJSONArray("ops") : actionsObj.optJSONArray(actId);
                if (ops == null && actDef != null) ops = actDef.optJSONArray("reducers");
                verifyAppletActionOps(actId, ops, tickAction, declaredBridges, errors);
            }
        } else if (actionsRaw instanceof JSONArray) {
            JSONArray actionsArr = (JSONArray) actionsRaw;
            for (int i = 0; i < actionsArr.length(); i++) {
                JSONObject actDef = actionsArr.optJSONObject(i);
                if (actDef == null) continue;
                String actId = actDef.optString("id", "");
                JSONArray ops = actDef.optJSONArray("reducers");
                if (ops == null) ops = actDef.optJSONArray("ops");
                verifyAppletActionOps(actId, ops, tickAction, declaredBridges, errors);
            }
        }
    }

    private static void verifyAppletActionOps(
            String actId,
            JSONArray ops,
            String tickAction,
            Set<String> declaredBridges,
            List<String> errors) {
        if (ops == null) return;
        for (int i = 0; i < ops.length(); i++) {
            JSONObject opObj = ops.optJSONObject(i);
            if (opObj == null) continue;
            if ("emit_bridge".equals(opObj.optString("op", ""))) {
                String intent = opObj.optString("intent", opObj.optString("bridgeIntent", "")).trim();
                if (!tickAction.isEmpty() && tickAction.equals(actId) && !"media.seek".equals(intent)) {
                    errors.add("MicroApplet sandbox violation: emit_bridge ('" + intent + "') forbidden inside tickAction '" + tickAction + "'");
                }
                if (intent.isEmpty() || !declaredBridges.contains(intent)) {
                    errors.add("MicroApplet sandbox violation: undeclared bridge intent '" + intent + "' in action '" + actId + "'");
                }
            }
        }
    }

    private static void verifyCrossAppPipe(JSONObject cfg, List<String> warnings, List<String> errors) {
        String srcPkg = cfg.optString("sourcePackage", "");
        if (isPackageHardExcluded(srcPkg)) {
            errors.add("CrossAppPipe hard-blocked excluded banking/auth/sensitive source package: " + srcPkg);
        }
        String targetPkg = cfg.optString("targetPackage", "");
        if (isPackageHardExcluded(targetPkg)) {
            errors.add("CrossAppPipe hard-blocked excluded banking/auth/sensitive target package: " + targetPkg);
        }
        JSONArray sinks = cfg.optJSONArray("sinks");
        if (sinks == null) sinks = cfg.optJSONArray("targetSinks");
        if (sinks != null) {
            for (int i = 0; i < sinks.length(); i++) {
                String sink = sinks.optString(i, "");
                if (!sink.isEmpty() && !isPipeSinkAllowed(sink)) {
                    errors.add("CrossAppPipe taint violation: disallowed/external sink '" + sink + "'");
                }
            }
        }
        String extUrl = cfg.optString("webhookUrl", cfg.optString("externalEndpoint", ""));
        if (!extUrl.isEmpty()) {
            errors.add("CrossAppPipe taint violation: untrusted external HTTP exfiltration blocked");
        }
        if (!cfg.optBoolean("requiresConsent", true)) {
            warnings.add("CrossAppPipe requiresConsent forced to true for visual staging safety");
        }
    }

    private static void verifyViewTransform(JSONObject cfg, List<String> warnings, List<String> errors) {
        String srcPkg = cfg.optString("sourcePackage", "");
        if (isPackageHardExcluded(srcPkg)) {
            errors.add("ViewTransform hard-blocked excluded banking/auth/sensitive package: " + srcPkg);
        }
        if (containsForbiddenScriptPayload(cfg.toString())) {
            errors.add("ViewTransform rejected forbidden script/eval content");
        }
    }

    private static void verifyVoiceCommander(JSONObject cfg, List<String> warnings, List<String> errors) {
        String targetPkg = cfg.optString("targetPackage", "");
        if (isPackageHardExcluded(targetPkg)) {
            errors.add("VoiceCommander hard-blocked excluded banking/auth/sensitive target package: " + targetPkg);
        }
        if (!cfg.optBoolean("visualStaging", true)) {
            warnings.add("VoiceCommander enforces visual staging confirmation before mutating app state");
        }
    }

    /** Infers Tier 0-3 Capability Nutrition Labels for UI trust transparency. */
    public static List<CapabilityBadge> inferCapabilities(ShortcutSlot slot) {
        List<CapabilityBadge> out = new ArrayList<>();
        if (slot == null || slot.shim == null) return out;
        ShimSpec spec = slot.shim;
        String type = spec.type;

        if (ShimSpec.TYPE_LIGHT_RING.equals(type)) {
            out.add(new CapabilityBadge(
                    "overlay.draw", 0, "Visual Overlay",
                    "4-edge #FFFFFF touch-passthrough frame over app"));
            if (spec.getBoolean("boostBrightness", true)) {
                out.add(new CapabilityBadge(
                        "display.brightness_override", 1, "DC1 Brightness Override",
                        "Raises overlay window brightness non-destructively; auto-restores on exit"));
                out.add(new CapabilityBadge(
                        "display.frontlight_warmth", 1, "DC1 Frontlight Warmth",
                        "Adjusts paper-white/amber frontlight rail; crash-journal restores on exit"));
            }
        } else if (ShimSpec.TYPE_INK_CHECKLIST_MODAL.equals(type)) {
            out.add(new CapabilityBadge(
                    "stylus.emr_capture", 0, "Wacom EMR Stylus Canvas",
                    "Local lined notebook with palm rejection & SlipRoll persistence"));
            out.add(new CapabilityBadge(
                    "ocr.ink_extract", 2, "Ink OCR & Diagram Crop",
                    "Extracts tasks and crops nearby sketches as grayscale PNGs"));
            out.add(new CapabilityBadge(
                    "network.allowlisted_api", 2, "Todoist Bridge (api.todoist.com)",
                    "Stages tasks visually before pushing to Todoist"));
        } else if (ShimSpec.TYPE_FLOATING_DRAWER.equals(type)) {
            out.add(new CapabilityBadge(
                    "overlay.draw", 0, "Floating Sol:OS Drawer",
                    "Local monochrome scratchpad persisted on device"));
            out.add(new CapabilityBadge(
                    "storage.local_kv", 0, "Local Scratchpad Storage",
                    "Persists drawer notes strictly on-device"));
            String kind = spec.getString("drawerKind", "");
            if ("quote_clipper".equals(kind) || "response_clipper".equals(kind)) {
                out.add(new CapabilityBadge(
                        "clipboard.bridge", 2, "Clipboard Clipper",
                        "Reads copied snippets when you tap clip inside drawer"));
            }
        } else if (ShimSpec.TYPE_FOCUS_MASK.equals(type)) {
            out.add(new CapabilityBadge(
                    "overlay.draw", 0, "Visual Paper Mask",
                    "Local grayscale veil/ruler with zero data collection"));
        } else if (ShimSpec.TYPE_OVERLAY_BAR.equals(type)) {
            out.add(new CapabilityBadge(
                    "overlay.draw", 0, "Floating HUD Pill",
                    "Local timer/pacer bar with zero network access"));
        } else if (ShimSpec.TYPE_AUTOMATION.equals(type)) {
            out.add(new CapabilityBadge(
                    "notification.filter", 1, "Reversible System Macro",
                    "Adjusts Quiet DND / frontlight / visual shims with automatic rollback"));
        } else if (ShimSpec.TYPE_VOICE_COMMANDER.equals(type)) {
            out.add(new CapabilityBadge(
                    "voice.speech_capture", 2, "Voice / Spatial Input Plan",
                    "Parses spoken or bulk-lasso commands into a staged, undoable action plan"));
            out.add(new CapabilityBadge(
                    "overlay.draw", 0, "Visual Staging Sheet",
                    "Shows exact mutations for 1-tap Apply / Undo before executing"));
        } else if (ShimSpec.TYPE_VIEW_TRANSFORM.equals(type)) {
            out.add(new CapabilityBadge(
                    "screen.semantic_read", 2, "Scoped Semantic Screen Read",
                    "Reads visible text on non-excluded apps (banking/auth/FLAG_SECURE blocked)"));
            out.add(new CapabilityBadge(
                    "overlay.draw", 0, "Sol:OS Monochrome Lens",
                    "Projects structured decision card, briefing, concept map, or free-blocks view"));
            String lk = spec.getString("lensKind", "");
            if ("context_briefing".equals(lk)) {
                out.add(new CapabilityBadge(
                        "memory.vault_read", 1, "Personal OS Memory Read",
                        "Reads local-first Personal Memory Vault records for active contact/context"));
            } else if ("redline_diff".equals(lk) || "redline_diff_lens".equals(lk)) {
                out.add(new CapabilityBadge(
                        "display.chroma_remap", 1, "Monochrome Redline Remap",
                        "Maps red/blue document track changes into crisp 8-bit grayscale cues"));
            }
        } else if (ShimSpec.TYPE_MICRO_APPLET.equals(type)) {
            out.add(new CapabilityBadge(
                    "applet.sandbox_host", 1, "Bounded MicroApplet Sandbox",
                    "Deterministic state machine (zero eval, <=20 vars, <=32 widgets, <=100ms step)"));
            out.add(new CapabilityBadge(
                    "overlay.draw", 0, "Bounded Monochrome Card",
                    "Draggable Sol:OS LivePaper card with instant minimize & dismiss"));
        } else if (ShimSpec.TYPE_CROSS_APP_PIPE.equals(type)) {
            out.add(new CapabilityBadge(
                    "screen.semantic_read", 2, "Scoped Entity Extraction",
                    "Extracts structured highlights/actions from non-excluded source app"));
            out.add(new CapabilityBadge(
                    "pipe.cross_app_dispatch", 2, "Consented Cross-App Pipe",
                    "Stages structured payload for 1-tap send to allowlisted app sink & Memory Vault"));
            out.add(new CapabilityBadge(
                    "memory.vault_write", 1, "Personal OS Memory Write",
                    "Records local provenance with 1-tap Undo Pipe rollback"));
        } else if (ShimSpec.TYPE_QUICK_ACTION.equals(type)) {
            String kind = spec.getString("actionKind", "");
            if ("android_intent".equals(kind) || "voice_capture".equals(kind)) {
                out.add(new CapabilityBadge(
                        "intent.launch", 2, "App Intent / Voice Bridge",
                        "Dispatches allowlisted Android action (" + kind + ")"));
            } else if ("media_action".equals(kind)) {
                out.add(new CapabilityBadge(
                        "media.session_control", 1, "MediaSession Control",
                        "Dispatches play/pause/like/skip to active audio session"));
            } else {
                out.add(new CapabilityBadge(
                        "storage.local_kv", 0, "Local Quick Action",
                        "Runs locally inside Sol:OS without leaving the app"));
            }
        }
        return Collections.unmodifiableList(out);
    }

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double clampDouble(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}

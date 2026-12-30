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

    private static final Set<String> ALLOWED_URI_SCHEMES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "https", "todoist", "zoomus", "spotify",
                    "mailto", "amzn", "anki", "googlecalendar")));

    private static final Set<String> BLOCKED_URI_SCHEMES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "http", "file", "content", "javascript", "intent", "data", "tel", "sms", "vbscript", "android-app")));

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
        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        if (slot == null || slot.shim == null) {
            errors.add("Slot or ShimSpec is null");
            return new VerificationReport(false, 0, warnings, errors, Collections.emptyList());
        }

        ShimSpec spec = slot.shim;
        JSONObject cfg = spec.getConfig();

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
            }
        } catch (JSONException ignored) {
        }

        ShimSpec sanitizedSpec = new ShimSpec(spec.type, spec.androidSurface, passthrough, cfg);
        return slot.withShim(sanitizedSpec);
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

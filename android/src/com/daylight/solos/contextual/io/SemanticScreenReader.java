package com.daylight.solos.contextual.io;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pillar 2 — Universal New View / Transform Layer: Semantic Screen Reader.
 *
 * Safely distills a scoped, PII-sanitized {@link ScreenSnapshot} from either a live
 * Display-0 Android {@link AccessibilityNodeInfo} tree or structured synthetic/test input.
 *
 * Security & Privacy Invariants (hard-enforced, zero bypasses):
 * 1. Hard-blocks banking, finance, password managers, 2FA authenticators, and system auth packages.
 * 2. Hard-blocks any window flagged with {@code FLAG_SECURE} ({@code isSecureWindow == true}).
 * 3. Skips any password input node ({@code AccessibilityNodeInfo.isPassword()}).
 * 4. Redacts credit card numbers, SSNs, 6–8 digit OTP verification codes, and bearer/API tokens.
 * 5. Enforces strict node/character extraction budgets to hold sub-millisecond 120Hz frame pacing.
 *
 * Hardware target: Daylight Computer DC1 (LivePaper 60–120Hz reflective LCD, 8-bit grayscale).
 * Zero external dependencies — compiles cleanly with javac --release 11 + android-33/android.jar.
 */
public final class SemanticScreenReader {

    public static final int MAX_NODES = 240;
    public static final int MAX_TITLES = 12;
    public static final int MAX_PARAGRAPHS = 24;
    public static final int MAX_CONTACTS = 12;
    public static final int MAX_ACTION_TARGETS = 16;
    public static final int MAX_CHARS_PER_ITEM = 420;

    public static final String REDACTED_TOKEN = "[REDACTED]";

    /** Hard-blocked sensitive package prefixes (banking, wallets, password managers, 2FA, auth). */
    private static final List<String> BLOCKED_PACKAGE_PREFIXES = Collections.unmodifiableList(Arrays.asList(
            "com.1password",
            "com.agilebits.onepassword",
            "com.x8bit.bitwarden",
            "com.lastpass",
            "com.dashlane",
            "keepass2android",
            "proton.android.pass",
            "com.yubico",
            "com.beemdevelopment.aegis",
            "com.google.android.apps.authenticator2",
            "com.authy",
            "com.duosecurity",
            "com.microsoft.azureauthenticator",
            "com.chase",
            "com.wf.wellsfargomobile",
            "com.infonow.bofa",
            "com.bankofamerica",
            "com.citi",
            "com.konylabs.capitalone",
            "com.americanexpress",
            "com.schwab",
            "com.fidelity",
            "com.vanguard",
            "com.coinbase",
            "com.venmo",
            "com.paypal",
            "com.squareup.cash",
            "com.robinhood",
            "com.revolut",
            "com.stripe",
            "epic.mychart",
            "com.google.android.healthconnect",
            "com.betterhelp",
            "com.talkspace",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.google.android.gms.auth",
            "com.android.keychain",
            "com.android.settings.password",
            "com.android.systemui.biometrics",
            "com.android.systemui.keyguard"
    ));

    /** Package substring markers that trigger automatic hard exclusion (except Sol:OS itself). */
    private static final List<String> BLOCKED_PACKAGE_KEYWORDS = Collections.unmodifiableList(Arrays.asList(
            "banking",
            ".bank.",
            "wallet",
            "authenticator",
            "password",
            "passkey",
            "keychain",
            "biometric",
            "crypto",
            "brokerage"
    ));

    private static final Pattern CREDIT_CARD_PATTERN =
            Pattern.compile("\\b(?:\\d[ -]*?){13,19}\\b");
    private static final Pattern SSN_PATTERN =
            Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b");
    private static final Pattern OTP_PATTERN =
            Pattern.compile("(?i)\\b(?:otp|code|pin|passcode|verification|2fa)\\s*(?:is|:|#|-)?\\s*(\\d{4,8})\\b");
    private static final Pattern API_KEY_PATTERN =
            Pattern.compile("\\b(?:sk-[A-Za-z0-9_\\-]{16,}|Bearer\\s+[A-Za-z0-9._\\-]{16,}|ghp_[A-Za-z0-9]{20,})\\b");
    private static final Pattern EMAIL_CONTACT_PATTERN =
            Pattern.compile("([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)?)(?:\\s*<[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+>)");
    private static final Pattern COACH_OR_ROLE_CONTACT_PATTERN =
            Pattern.compile("\\b((?:Coach|Dr\\.|Prof\\.)\\s+[A-Z][a-z]+(?:\\s+[A-Z][a-z]+)?)\\b");

    private SemanticScreenReader() {}

    /**
     * Immutable, PII-sanitized semantic snapshot of the foreground Display-0 window.
     */
    public static final class ScreenSnapshot {
        public final String packageName;
        public final String appId;
        public final long capturedAtMs;
        public final boolean blocked;
        public final String blockReason;
        public final List<String> titles;
        public final List<String> paragraphs;
        public final List<String> contacts;
        public final List<String> actionTargets;
        public final int nodesVisited;
        public final int redactedCount;

        public ScreenSnapshot(
                String packageName,
                String appId,
                long capturedAtMs,
                boolean blocked,
                String blockReason,
                List<String> titles,
                List<String> paragraphs,
                List<String> contacts,
                List<String> actionTargets,
                int nodesVisited,
                int redactedCount) {
            this.packageName = packageName != null ? packageName : "";
            this.appId = appId != null ? appId : inferAppId(this.packageName);
            this.capturedAtMs = capturedAtMs;
            this.blocked = blocked;
            this.blockReason = blockReason != null ? blockReason : "";
            this.titles = Collections.unmodifiableList(new ArrayList<>(titles != null ? titles : Collections.emptyList()));
            this.paragraphs = Collections.unmodifiableList(new ArrayList<>(paragraphs != null ? paragraphs : Collections.emptyList()));
            this.contacts = Collections.unmodifiableList(new ArrayList<>(contacts != null ? contacts : Collections.emptyList()));
            this.actionTargets = Collections.unmodifiableList(new ArrayList<>(actionTargets != null ? actionTargets : Collections.emptyList()));
            this.nodesVisited = nodesVisited;
            this.redactedCount = redactedCount;
        }

        public static ScreenSnapshot blocked(String packageName, String reason) {
            return new ScreenSnapshot(
                    packageName,
                    inferAppId(packageName),
                    System.currentTimeMillis(),
                    true,
                    reason,
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    0,
                    0);
        }

        public String primaryTitle() {
            return titles.isEmpty() ? "" : titles.get(0);
        }

        public String primaryContact() {
            return contacts.isEmpty() ? "" : contacts.get(0);
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("packageName", packageName);
                obj.put("appId", appId);
                obj.put("capturedAtMs", capturedAtMs);
                obj.put("blocked", blocked);
                obj.put("blockReason", blockReason);
                obj.put("titles", toJsonArray(titles));
                obj.put("paragraphs", toJsonArray(paragraphs));
                obj.put("contacts", toJsonArray(contacts));
                obj.put("actionTargets", toJsonArray(actionTargets));
                obj.put("nodesVisited", nodesVisited);
                obj.put("redactedCount", redactedCount);
            } catch (JSONException ignored) {}
            return obj;
        }

        public static ScreenSnapshot fromJson(JSONObject obj) {
            if (obj == null) {
                return blocked("", "null_snapshot");
            }
            return new ScreenSnapshot(
                    obj.optString("packageName", ""),
                    obj.optString("appId", ""),
                    obj.optLong("capturedAtMs", System.currentTimeMillis()),
                    obj.optBoolean("blocked", false),
                    obj.optString("blockReason", ""),
                    fromJsonArray(obj.optJSONArray("titles")),
                    fromJsonArray(obj.optJSONArray("paragraphs")),
                    fromJsonArray(obj.optJSONArray("contacts")),
                    fromJsonArray(obj.optJSONArray("actionTargets")),
                    obj.optInt("nodesVisited", 0),
                    obj.optInt("redactedCount", 0));
        }
    }

    /**
     * Returns true when a package is hard-excluded from Semantic Screen Reading
     * (banking, finance, password managers, 2FA authenticators, auth/biometric prompts).
     */
    public static boolean isPackageBlocked(String packageName) {
        if (packageName == null) return false;
        String pkg = packageName.trim().toLowerCase(Locale.US);
        if (pkg.isEmpty()) return false;
        // Never block Sol:OS's own contextual runtime package
        if (pkg.startsWith("com.daylight.solos")) {
            return false;
        }
        for (String prefix : BLOCKED_PACKAGE_PREFIXES) {
            if (pkg.equals(prefix) || pkg.startsWith(prefix + ".") || pkg.startsWith(prefix)) {
                return true;
            }
        }
        for (String kw : BLOCKED_PACKAGE_KEYWORDS) {
            if (pkg.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    /** Maps common Android package names to Sol:OS canonical app IDs. */
    public static String inferAppId(String packageName) {
        if (packageName == null) return "generic";
        String pkg = packageName.trim().toLowerCase(Locale.US);
        if (pkg.contains("zoom")) return "zoom";
        if (pkg.contains("todoist")) return "todoist";
        if (pkg.contains("calendar") || pkg.endsWith(".cal") || pkg.contains(".cal.")) return "calendar";
        if (pkg.equals("com.google.android.gm") || pkg.startsWith("com.google.android.gm.")
                || pkg.contains("gmail") || pkg.contains("mail") || pkg.contains("outlook")
                || pkg.contains("superhuman") || pkg.contains("spark")) return "email";
        if (pkg.contains("spotify")) return "spotify";
        if (pkg.contains("kindle")) return "kindle";
        if (pkg.contains("openai") || pkg.contains("chatgpt")) return "chatgpt";
        if (pkg.contains("anki")) return "anki";
        if (pkg.contains("word") || pkg.contains("docs.editors.docs")) return "word";
        if (pkg.contains("pdf") || pkg.contains("xodo") || pkg.contains("readera") || pkg.contains("librera")) return "pdf";
        return "generic";
    }

    /**
     * Captures a sanitized {@link ScreenSnapshot} from a live Display-0 Android Accessibility tree.
     * Hard-blocks sensitive packages and {@code FLAG_SECURE} windows before traversing any nodes.
     */
    public static ScreenSnapshot captureFromAccessibilityTree(
            String packageName,
            AccessibilityNodeInfo root,
            boolean isSecureWindow) {
        if (isSecureWindow) {
            return ScreenSnapshot.blocked(packageName, "FLAG_SECURE window excluded");
        }
        if (isPackageBlocked(packageName)) {
            return ScreenSnapshot.blocked(packageName, "Sensitive banking/auth/password package excluded");
        }
        if (root == null) {
            return new ScreenSnapshot(
                    packageName,
                    inferAppId(packageName),
                    System.currentTimeMillis(),
                    false,
                    "",
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    0,
                    0);
        }

        LinkedHashSet<String> titles = new LinkedHashSet<>();
        LinkedHashSet<String> paragraphs = new LinkedHashSet<>();
        LinkedHashSet<String> contacts = new LinkedHashSet<>();
        LinkedHashSet<String> actions = new LinkedHashSet<>();
        int[] counters = new int[]{0, 0}; // [nodesVisited, redactedCount]
        boolean[] passwordSurfaceDetected = new boolean[]{false};

        traverseNode(root, titles, paragraphs, contacts, actions, counters, passwordSurfaceDetected);

        if (passwordSurfaceDetected[0]) {
            return ScreenSnapshot.blocked(packageName, "PASSWORD_SURFACE: visible password field detected");
        }

        return new ScreenSnapshot(
                packageName,
                inferAppId(packageName),
                System.currentTimeMillis(),
                false,
                "",
                new ArrayList<>(titles),
                new ArrayList<>(paragraphs),
                new ArrayList<>(contacts),
                new ArrayList<>(actions),
                counters[0],
                counters[1]);
    }

    private static void traverseNode(
            AccessibilityNodeInfo node,
            Set<String> titles,
            Set<String> paragraphs,
            Set<String> contacts,
            Set<String> actions,
            int[] counters,
            boolean[] passwordSurfaceDetected) {
        if (node == null || passwordSurfaceDetected[0] || counters[0] >= MAX_NODES) return;
        counters[0]++;

        // Ignore invisible nodes
        if (!node.isVisibleToUser()) {
            return;
        }
        // Hard-abort the entire window snapshot if ANY visible password input is present (P0-SEC-4)
        if (node.isPassword()) {
            passwordSurfaceDetected[0] = true;
            return;
        }

        CharSequence rawText = node.getText();
        CharSequence rawDesc = node.getContentDescription();
        String candidate = rawText != null && rawText.length() > 0
                ? rawText.toString()
                : (rawDesc != null ? rawDesc.toString() : "");

        if (!candidate.trim().isEmpty()) {
            SanitizeResult sanitized = sanitizeText(candidate);
            counters[1] += sanitized.redactions;
            String clean = sanitized.text;
            if (!clean.isEmpty()) {
                extractContactsFromText(clean, contacts);

                String cls = node.getClassName() != null ? node.getClassName().toString() : "";
                boolean isButton = node.isClickable() && (cls.contains("Button") || clean.length() <= 36);
                Rect bounds = new Rect();
                node.getBoundsInScreen(bounds);
                boolean nearTop = bounds.top >= 0 && bounds.top < 260;

                if (isButton && actions.size() < MAX_ACTION_TARGETS) {
                    actions.add(clean);
                } else if ((node.isHeading() || (nearTop && clean.length() <= 96)) && titles.size() < MAX_TITLES) {
                    titles.add(clean);
                } else if (clean.length() >= 18 && paragraphs.size() < MAX_PARAGRAPHS) {
                    paragraphs.add(clean);
                } else if (titles.size() < MAX_TITLES && clean.length() <= 80) {
                    titles.add(clean);
                }
            }
        }

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount && !passwordSurfaceDetected[0] && counters[0] < MAX_NODES; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                traverseNode(child, titles, paragraphs, contacts, actions, counters, passwordSurfaceDetected);
            }
        }
    }

    /**
     * Pure-JVM entry point for building a sanitized {@link ScreenSnapshot} from synthetic
     * text slices (used by IPC bridges, simulator hooks, and host-JVM unit tests).
     */
    public static ScreenSnapshot captureFromSynthetic(
            String packageName,
            boolean isSecureWindow,
            List<String> rawTitles,
            List<String> rawParagraphs,
            List<String> rawContacts,
            List<String> rawActions) {
        if (isSecureWindow) {
            return ScreenSnapshot.blocked(packageName, "FLAG_SECURE window excluded");
        }
        if (isPackageBlocked(packageName)) {
            return ScreenSnapshot.blocked(packageName, "Sensitive banking/auth/password package excluded");
        }

        int redacted = 0;
        List<String> titles = new ArrayList<>();
        if (rawTitles != null) {
            for (String t : rawTitles) {
                if (titles.size() >= MAX_TITLES) break;
                SanitizeResult r = sanitizeText(t);
                redacted += r.redactions;
                if (!r.text.isEmpty()) titles.add(r.text);
            }
        }

        List<String> paragraphs = new ArrayList<>();
        if (rawParagraphs != null) {
            for (String p : rawParagraphs) {
                if (paragraphs.size() >= MAX_PARAGRAPHS) break;
                SanitizeResult r = sanitizeText(p);
                redacted += r.redactions;
                if (!r.text.isEmpty()) paragraphs.add(r.text);
            }
        }

        LinkedHashSet<String> contacts = new LinkedHashSet<>();
        if (rawContacts != null) {
            for (String c : rawContacts) {
                if (contacts.size() >= MAX_CONTACTS) break;
                SanitizeResult r = sanitizeText(c);
                redacted += r.redactions;
                if (!r.text.isEmpty()) contacts.add(r.text);
            }
        }
        for (String t : titles) extractContactsFromText(t, contacts);
        for (String p : paragraphs) extractContactsFromText(p, contacts);

        List<String> actions = new ArrayList<>();
        if (rawActions != null) {
            for (String a : rawActions) {
                if (actions.size() >= MAX_ACTION_TARGETS) break;
                SanitizeResult r = sanitizeText(a);
                redacted += r.redactions;
                if (!r.text.isEmpty()) actions.add(r.text);
            }
        }

        int visited = titles.size() + paragraphs.size() + contacts.size() + actions.size();
        return new ScreenSnapshot(
                packageName,
                inferAppId(packageName),
                System.currentTimeMillis(),
                false,
                "",
                titles,
                paragraphs,
                new ArrayList<>(contacts),
                actions,
                visited,
                redacted);
    }

    /** Result of PII sanitization. */
    public static final class SanitizeResult {
        public final String text;
        public final int redactions;

        public SanitizeResult(String text, int redactions) {
            this.text = text;
            this.redactions = redactions;
        }
    }

    /**
     * Strips control characters, trims length to {@link #MAX_CHARS_PER_ITEM}, and redacts
     * credit cards, SSNs, OTP codes, and bearer/API tokens.
     */
    public static SanitizeResult sanitizeText(String raw) {
        if (raw == null) return new SanitizeResult("", 0);
        String s = raw.replace('\u0000', ' ').replaceAll("[\\r\\t]+", " ").replaceAll(" {2,}", " ").trim();
        if (s.isEmpty()) return new SanitizeResult("", 0);

        int redactions = 0;

        Matcher ssn = SSN_PATTERN.matcher(s);
        if (ssn.find()) {
            redactions++;
            s = ssn.replaceAll(REDACTED_TOKEN);
        }

        Matcher cc = CREDIT_CARD_PATTERN.matcher(s);
        StringBuffer ccBuf = new StringBuffer();
        while (cc.find()) {
            String digitsOnly = cc.group().replaceAll("\\D", "");
            if (digitsOnly.length() >= 13 && digitsOnly.length() <= 19) {
                redactions++;
                cc.appendReplacement(ccBuf, REDACTED_TOKEN);
            } else {
                cc.appendReplacement(ccBuf, Matcher.quoteReplacement(cc.group()));
            }
        }
        cc.appendTail(ccBuf);
        s = ccBuf.toString();

        Matcher otp = OTP_PATTERN.matcher(s);
        if (otp.find()) {
            redactions++;
            s = otp.replaceAll("code " + REDACTED_TOKEN);
        }

        Matcher key = API_KEY_PATTERN.matcher(s);
        if (key.find()) {
            redactions++;
            s = key.replaceAll(REDACTED_TOKEN);
        }

        if (s.length() > MAX_CHARS_PER_ITEM) {
            s = s.substring(0, MAX_CHARS_PER_ITEM - 1).trim() + "…";
        }
        return new SanitizeResult(s, redactions);
    }

    private static void extractContactsFromText(String text, Set<String> out) {
        if (text == null || out.size() >= MAX_CONTACTS) return;
        Matcher m1 = EMAIL_CONTACT_PATTERN.matcher(text);
        while (m1.find() && out.size() < MAX_CONTACTS) {
            out.add(m1.group(1).trim());
        }
        Matcher m2 = COACH_OR_ROLE_CONTACT_PATTERN.matcher(text);
        while (m2.find() && out.size() < MAX_CONTACTS) {
            out.add(m2.group(1).trim());
        }
    }

    /**
     * Computes open deep-work focus blocks from busy calendar ranges formatted as {@code "HH:MM-HH:MM"}
     * or {@code "HH:MM|durationMin"}. Returns sorted slots meeting {@code minBlockMinutes}.
     */
    public static List<String> computeFreeBlocks(
            List<String> busyIntervals,
            int dayStartMinutes,
            int dayEndMinutes,
            int minBlockMinutes) {
        int start = Math.max(0, Math.min(24 * 60, dayStartMinutes));
        int end = Math.max(start, Math.min(24 * 60, dayEndMinutes));
        int minDur = Math.max(15, minBlockMinutes);

        List<int[]> merged = new ArrayList<>();
        List<int[]> raw = new ArrayList<>();
        if (busyIntervals != null) {
            for (String item : busyIntervals) {
                int[] parsed = parseBusyInterval(item);
                if (parsed != null && parsed[1] > parsed[0]) {
                    int s = Math.max(start, parsed[0]);
                    int e = Math.min(end, parsed[1]);
                    if (e > s) raw.add(new int[]{s, e});
                }
            }
        }
        Collections.sort(raw, (a, b) -> Integer.compare(a[0], b[0]));
        for (int[] cur : raw) {
            if (merged.isEmpty() || cur[0] > merged.get(merged.size() - 1)[1]) {
                merged.add(new int[]{cur[0], cur[1]});
            } else {
                merged.get(merged.size() - 1)[1] = Math.max(merged.get(merged.size() - 1)[1], cur[1]);
            }
        }

        List<String> freeSlots = new ArrayList<>();
        int cursor = start;
        for (int[] busy : merged) {
            if (busy[0] - cursor >= minDur) {
                appendChunkedSlots(freeSlots, cursor, busy[0], minDur);
            }
            cursor = Math.max(cursor, busy[1]);
        }
        if (end - cursor >= minDur) {
            appendChunkedSlots(freeSlots, cursor, end, minDur);
        }
        return freeSlots;
    }

    private static void appendChunkedSlots(List<String> out, int fromMin, int toMin, int minDur) {
        int span = toMin - fromMin;
        if (span <= 120) {
            out.add(formatMinutes(fromMin) + "–" + formatMinutes(toMin) + " · " + span + "m");
            return;
        }
        // Split very wide open stretches into crisp 90m focus blocks so users can reserve cleanly
        int cur = fromMin;
        while (toMin - cur >= minDur && out.size() < 6) {
            int next = Math.min(toMin, cur + 90);
            if (toMin - next < minDur && (toMin - cur) <= 120) {
                next = toMin;
            }
            int dur = next - cur;
            out.add(formatMinutes(cur) + "–" + formatMinutes(next) + " · " + dur + "m");
            cur = next;
        }
    }

    private static int[] parseBusyInterval(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        String s = raw.trim();
        // Format "HH:MM-HH:MM" or "HH:MM–HH:MM"
        String[] range = s.split("[-–]");
        if (range.length == 2) {
            int a = parseClockMinutes(range[0].trim());
            int b = parseClockMinutes(range[1].trim());
            if (a >= 0 && b > a) return new int[]{a, b};
        }
        // Format "HH:MM|45" or "HH:MM|45m"
        String[] pipe = s.split("\\|");
        if (pipe.length == 2) {
            int a = parseClockMinutes(pipe[0].trim());
            int dur = parseDurationMinutes(pipe[1].trim());
            if (a >= 0 && dur > 0) return new int[]{a, a + dur};
        }
        return null;
    }

    public static int parseClockMinutes(String hhmm) {
        if (hhmm == null) return -1;
        String[] parts = hhmm.trim().split(":");
        if (parts.length != 2) return -1;
        try {
            int h = Integer.parseInt(parts[0].trim());
            int m = Integer.parseInt(parts[1].trim().replaceAll("\\D.*", ""));
            if (h < 0 || h > 23 || m < 0 || m > 59) return -1;
            return h * 60 + m;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    public static int parseDurationMinutes(String durStr) {
        if (durStr == null) return 0;
        String clean = durStr.trim().toLowerCase(Locale.US).replace("min", "").replace("m", "").trim();
        try {
            return Integer.parseInt(clean);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    public static String formatMinutes(int totalMin) {
        int clamped = Math.max(0, Math.min(24 * 60, totalMin));
        int h = clamped / 60;
        int m = clamped % 60;
        return String.format(Locale.US, "%02d:%02d", h, m);
    }

    private static JSONArray toJsonArray(List<String> list) {
        JSONArray arr = new JSONArray();
        for (String item : list) arr.put(item);
        return arr;
    }

    private static List<String> fromJsonArray(JSONArray arr) {
        if (arr == null) return Collections.emptyList();
        List<String> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "");
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }
}

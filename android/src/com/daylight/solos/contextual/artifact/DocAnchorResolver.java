package com.daylight.solos.contextual.artifact;

import android.content.Intent;
import android.net.Uri;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Canonical builder, strict parser, safety validator, and jump-back resolver for
 * {@code solos://doc-anchor/v1} deep links.
 *
 * Canonical format:
 * {@code solos://doc-anchor/v1?app=...&doc=...&page=...&section=...&rect=...&quote=...}
 *
 * Security invariants:
 * - Only accepts scheme {@code solos}, host {@code doc-anchor}, path {@code /v1}.
 * - Rejects userinfo, port, fragment, path traversal ({@code ..}), control characters,
 *   script/HTML tags, dangerous URI schemes ({@code javascript:}, {@code file://},
 *   {@code content://}, {@code intent:}, {@code data:}), and unknown query parameters.
 * - Pure-Java parsing/building/validation runs cleanly on desktop JVM tests without
 *   touching {@code android.jar} stubs; Android {@link Intent} construction is isolated
 *   in {@link #buildJumpBackIntent(DocAnchor)}.
 */
public final class DocAnchorResolver {

    public static final String SCHEME = "solos";
    public static final String HOST = "doc-anchor";
    public static final String PATH_V1 = "/v1";
    public static final String PREFIX_V1 = "solos://doc-anchor/v1";

    public static final String ACTION_JUMP_DOC_ANCHOR =
            "com.daylight.solos.contextual.ACTION_JUMP_DOC_ANCHOR";
    public static final String EXTRA_DOC_ANCHOR_URI = "solos_doc_anchor_uri";
    public static final String EXTRA_APP_ID = "solos_anchor_app";
    public static final String EXTRA_DOC_ID = "solos_anchor_doc";
    public static final String EXTRA_PAGE = "solos_anchor_page";
    public static final String EXTRA_SECTION = "solos_anchor_section";
    public static final String EXTRA_RECT = "solos_anchor_rect";
    public static final String EXTRA_QUOTE = "solos_anchor_quote";

    private static final int MAX_URI_LENGTH = 2048;
    private static final int MAX_DOC_LENGTH = 160;
    private static final int MAX_SECTION_LENGTH = 120;
    private static final int MAX_QUOTE_LENGTH = 280;
    private static final int MAX_PAGE_NUMBER = 100000;

    private static final Pattern SAFE_APP_PATTERN =
            Pattern.compile("^[a-zA-Z0-9][a-zA-Z0-9._-]{0,63}$");
    private static final Pattern SAFE_PACKAGE_PATTERN =
            Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$");
    private static final Pattern RECT_PATTERN =
            Pattern.compile("^\\d+(?:\\.\\d+)?,\\d+(?:\\.\\d+)?,\\d+(?:\\.\\d+)?,\\d+(?:\\.\\d+)?$");

    private static final Map<String, String> APP_TO_PACKAGE;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("pdf_textbook", "com.xodo.pdf.reader");
        m.put("pdf", "com.xodo.pdf.reader");
        m.put("kindle", "com.amazon.kindle");
        m.put("word", "com.microsoft.office.word");
        m.put("email", "com.google.android.gm");
        m.put("gmail", "com.google.android.gm");
        m.put("todoist", "com.todoist");
        m.put("anki", "com.ichi2.anki");
        m.put("calendar", "com.google.android.calendar");
        m.put("zoom", "us.zoom.videomeetings");
        m.put("spotify", "com.spotify.music");
        m.put("chatgpt", "com.openai.chatgpt");
        APP_TO_PACKAGE = Collections.unmodifiableMap(m);
    }

    private DocAnchorResolver() {}

    /**
     * Immutable parsed representation of a validated {@code solos://doc-anchor/v1} URI.
     */
    public static final class DocAnchor {
        public final String app;
        public final String doc;
        public final int page;
        public final String section;
        public final String rect;
        public final String quote;
        public final String canonicalUri;

        DocAnchor(
                String app,
                String doc,
                int page,
                String section,
                String rect,
                String quote,
                String canonicalUri
        ) {
            this.app = app;
            this.doc = doc;
            this.page = page;
            this.section = section;
            this.rect = rect;
            this.quote = quote;
            this.canonicalUri = canonicalUri;
        }

        public String getApp() { return app; }
        public String getDoc() { return doc; }
        public int getPage() { return page; }
        public String getSection() { return section; }
        public String getRect() { return rect; }
        public String getQuote() { return quote; }
        public String getCanonicalUri() { return canonicalUri; }

        /**
         * Human-readable compact locator, e.g. {@code "linear-algebra · p.142 · §4.3"}.
         */
        public String describe() {
            StringBuilder sb = new StringBuilder();
            sb.append(!doc.isEmpty() ? doc : app);
            if (page > 0) {
                sb.append(" · p.").append(page);
            }
            if (!section.isEmpty()) {
                sb.append(" · ").append(section);
            }
            return sb.toString();
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("app", app);
                obj.put("doc", doc);
                obj.put("page", page);
                obj.put("section", section);
                obj.put("rect", rect);
                obj.put("quote", quote);
                obj.put("canonicalUri", canonicalUri);
                obj.put("targetPackage", resolveTargetPackage(this));
            } catch (JSONException ignored) {
            }
            return obj;
        }

        @Override
        public String toString() {
            return canonicalUri;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof DocAnchor)) return false;
            return canonicalUri.equals(((DocAnchor) o).canonicalUri);
        }

        @Override
        public int hashCode() {
            return canonicalUri.hashCode();
        }
    }

    /**
     * Structured validation result for callers that prefer explicit reason codes over exceptions.
     */
    public static final class ValidationResult {
        public final boolean valid;
        public final String reason;
        public final DocAnchor anchor;

        ValidationResult(boolean valid, String reason, DocAnchor anchor) {
            this.valid = valid;
            this.reason = reason;
            this.anchor = anchor;
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("valid", valid);
                obj.put("reason", reason);
                if (anchor != null) {
                    obj.put("anchor", anchor.toJson());
                }
            } catch (JSONException ignored) {
            }
            return obj;
        }
    }

    /**
     * Builds a canonical, percent-encoded {@code solos://doc-anchor/v1} URI after strict
     * validation of every parameter.
     */
    public static String buildUri(
            String app,
            String doc,
            int page,
            String section,
            String rect,
            String quote
    ) {
        String cleanApp = validateApp(app);
        String cleanDoc = validateTextParam("doc", doc, MAX_DOC_LENGTH, true);
        int cleanPage = validatePage(page);
        String cleanSection = validateTextParam("section", section, MAX_SECTION_LENGTH, false);
        String cleanRect = validateRect(rect);
        String cleanQuote = validateTextParam("quote", quote, MAX_QUOTE_LENGTH, false);

        StringBuilder sb = new StringBuilder(PREFIX_V1);
        sb.append("?app=").append(urlEncode(cleanApp));
        if (!cleanDoc.isEmpty()) {
            sb.append("&doc=").append(urlEncode(cleanDoc));
        }
        if (cleanPage > 0) {
            sb.append("&page=").append(cleanPage);
        }
        if (!cleanSection.isEmpty()) {
            sb.append("&section=").append(urlEncode(cleanSection));
        }
        if (!cleanRect.isEmpty()) {
            sb.append("&rect=").append(urlEncode(cleanRect));
        }
        if (!cleanQuote.isEmpty()) {
            sb.append("&quote=").append(urlEncode(cleanQuote));
        }
        String result = sb.toString();
        if (result.length() > MAX_URI_LENGTH) {
            throw new IllegalArgumentException("Doc anchor URI exceeds max length (" + MAX_URI_LENGTH + ")");
        }
        return result;
    }

    /**
     * Parses and strictly validates a {@code solos://doc-anchor/v1?...} URI.
     *
     * @throws IllegalArgumentException if the URI is malformed or fails safety validation.
     */
    public static DocAnchor parse(String uriString) {
        if (uriString == null || uriString.trim().isEmpty()) {
            throw new IllegalArgumentException("Doc anchor URI is empty");
        }
        String trimmed = uriString.trim();
        if (trimmed.length() > MAX_URI_LENGTH) {
            throw new IllegalArgumentException("Doc anchor URI exceeds max length");
        }
        if (containsControlOrInjectionRaw(trimmed)) {
            throw new IllegalArgumentException("Doc anchor URI contains unsafe characters or injection pattern");
        }

        final URI parsed;
        try {
            parsed = new URI(trimmed);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Malformed doc anchor URI: " + e.getMessage(), e);
        }

        if (!SCHEME.equals(parsed.getScheme())) {
            throw new IllegalArgumentException("Invalid scheme: expected '" + SCHEME + "'");
        }
        if (!HOST.equals(parsed.getHost())) {
            throw new IllegalArgumentException("Invalid host: expected '" + HOST + "'");
        }
        if (!PATH_V1.equals(parsed.getRawPath())) {
            throw new IllegalArgumentException("Invalid path: expected '" + PATH_V1 + "'");
        }
        if (parsed.getRawUserInfo() != null || parsed.getPort() != -1 || parsed.getRawFragment() != null) {
            throw new IllegalArgumentException("Doc anchor URI must not contain userinfo, port, or fragment");
        }

        String rawQuery = parsed.getRawQuery();
        if (rawQuery == null || rawQuery.isEmpty()) {
            throw new IllegalArgumentException("Doc anchor URI requires query parameters with 'app'");
        }

        String app = "";
        String doc = "";
        int page = 0;
        String section = "";
        String rect = "";
        String quote = "";

        String[] pairs = rawQuery.split("&");
        for (String pair : pairs) {
            if (pair.isEmpty()) {
                throw new IllegalArgumentException("Empty query segment in doc anchor URI");
            }
            int eq = pair.indexOf('=');
            if (eq <= 0) {
                throw new IllegalArgumentException("Malformed query parameter: " + pair);
            }
            String key = urlDecode(pair.substring(0, eq));
            String val = urlDecode(pair.substring(eq + 1));

            switch (key) {
                case "app":
                    app = validateApp(val);
                    break;
                case "doc":
                    doc = validateTextParam("doc", val, MAX_DOC_LENGTH, true);
                    break;
                case "page":
                    try {
                        page = validatePage(Integer.parseInt(val.trim()));
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("Invalid page number: " + val, e);
                    }
                    break;
                case "section":
                    section = validateTextParam("section", val, MAX_SECTION_LENGTH, false);
                    break;
                case "rect":
                    rect = validateRect(val);
                    break;
                case "quote":
                    quote = validateTextParam("quote", val, MAX_QUOTE_LENGTH, false);
                    break;
                default:
                    throw new IllegalArgumentException("Unsupported doc anchor parameter: " + key);
            }
        }

        if (app.isEmpty()) {
            throw new IllegalArgumentException("Doc anchor URI missing required 'app' parameter");
        }

        String canonical = buildUri(app, doc, page, section, rect, quote);
        return new DocAnchor(app, doc, page, section, rect, quote, canonical);
    }

    /**
     * Returns {@code true} iff {@code uriString} parses cleanly as a safe
     * {@code solos://doc-anchor/v1} URI.
     */
    public static boolean isValid(String uriString) {
        return validate(uriString).valid;
    }

    /**
     * Non-throwing validator returning a structured {@link ValidationResult}.
     */
    public static ValidationResult validate(String uriString) {
        try {
            DocAnchor anchor = parse(uriString);
            return new ValidationResult(true, "ok", anchor);
        } catch (IllegalArgumentException e) {
            return new ValidationResult(false, e.getMessage(), null);
        }
    }

    /**
     * Resolves an anchor's {@code app} identifier to an Android target package name when known,
     * or returns the validated package name if {@code app} is already a qualified package.
     */
    public static String resolveTargetPackage(DocAnchor anchor) {
        if (anchor == null) return "";
        return resolveTargetPackage(anchor.app);
    }

    public static String resolveTargetPackage(String appOrPackage) {
        if (appOrPackage == null || appOrPackage.trim().isEmpty()) return "";
        String key = appOrPackage.trim().toLowerCase(Locale.US);
        String mapped = APP_TO_PACKAGE.get(key);
        if (mapped != null) return mapped;
        if (SAFE_PACKAGE_PATTERN.matcher(appOrPackage.trim()).matches()) {
            return appOrPackage.trim();
        }
        return "";
    }

    /**
     * Builds an Android jump-back {@link Intent} carrying the validated anchor URI and
     * structured extras. Call only on Android runtime (not in desktop JVM unit tests).
     */
    public static Intent buildJumpBackIntent(String uriString) {
        return buildJumpBackIntent(parse(uriString));
    }

    public static Intent buildJumpBackIntent(DocAnchor anchor) {
        if (anchor == null) {
            throw new IllegalArgumentException("DocAnchor is required");
        }
        Intent intent = new Intent(ACTION_JUMP_DOC_ANCHOR);
        intent.setData(Uri.parse(anchor.canonicalUri));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra(EXTRA_DOC_ANCHOR_URI, anchor.canonicalUri);
        intent.putExtra(EXTRA_APP_ID, anchor.app);
        if (!anchor.doc.isEmpty()) intent.putExtra(EXTRA_DOC_ID, anchor.doc);
        if (anchor.page > 0) intent.putExtra(EXTRA_PAGE, anchor.page);
        if (!anchor.section.isEmpty()) intent.putExtra(EXTRA_SECTION, anchor.section);
        if (!anchor.rect.isEmpty()) intent.putExtra(EXTRA_RECT, anchor.rect);
        if (!anchor.quote.isEmpty()) intent.putExtra(EXTRA_QUOTE, anchor.quote);

        String targetPackage = resolveTargetPackage(anchor);
        if (!targetPackage.isEmpty()) {
            intent.setPackage(targetPackage);
        }
        return intent;
    }

    // ---- Internal Validation Helpers ----

    private static String validateApp(String app) {
        if (app == null || app.trim().isEmpty()) {
            throw new IllegalArgumentException("Doc anchor 'app' is required");
        }
        String clean = app.trim();
        if (clean.contains("..") || !SAFE_APP_PATTERN.matcher(clean).matches()) {
            throw new IllegalArgumentException("Invalid doc anchor 'app' identifier: " + clean);
        }
        return clean;
    }

    private static int validatePage(int page) {
        if (page < 0 || page > MAX_PAGE_NUMBER) {
            throw new IllegalArgumentException("Page out of valid range [0.." + MAX_PAGE_NUMBER + "]: " + page);
        }
        return page;
    }

    private static String validateRect(String rect) {
        if (rect == null || rect.trim().isEmpty()) return "";
        String clean = rect.trim();
        if (!RECT_PATTERN.matcher(clean).matches()) {
            throw new IllegalArgumentException("Invalid rect format (expected x,y,w,h): " + clean);
        }
        String[] parts = clean.split(",");
        for (String p : parts) {
            double v = Double.parseDouble(p);
            if (!Double.isFinite(v) || v < 0.0 || v > 100000.0) {
                throw new IllegalArgumentException("Rect coordinate out of bounds: " + clean);
            }
        }
        return clean;
    }

    private static String validateTextParam(
            String fieldName,
            String value,
            int maxLen,
            boolean disallowTraversal
    ) {
        if (value == null || value.isEmpty()) return "";
        String clean = value.trim();
        if (clean.length() > maxLen) {
            throw new IllegalArgumentException("Doc anchor '" + fieldName + "' exceeds max length " + maxLen);
        }
        if (containsControlOrInjectionValue(clean, disallowTraversal)) {
            throw new IllegalArgumentException("Doc anchor '" + fieldName + "' failed safety check");
        }
        return clean;
    }

    private static boolean containsControlOrInjectionRaw(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c == 0x7F) return true;
        }
        String lower = s.toLowerCase(Locale.US);
        return lower.contains("<script")
                || lower.contains("javascript:")
                || lower.contains("vbscript:")
                || lower.contains("intent:")
                || lower.contains("file://")
                || lower.contains("content://")
                || lower.contains("%00")
                || lower.contains("%0a")
                || lower.contains("%0d");
    }

    private static boolean containsControlOrInjectionValue(String s, boolean disallowTraversal) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c == 0x7F) return true;
        }
        String lower = s.toLowerCase(Locale.US);
        if (lower.contains("<script")
                || lower.contains("</")
                || lower.contains("javascript:")
                || lower.contains("vbscript:")
                || lower.contains("data:")
                || lower.contains("file://")
                || lower.contains("content://")
                || lower.contains("intent:")) {
            return true;
        }
        if (disallowTraversal && (s.contains("..") || s.contains("\\") || s.contains("/"))) {
            return true;
        }
        return false;
    }

    private static String urlEncode(String s) {
        try {
            return URLEncoder.encode(s, StandardCharsets.UTF_8.name()).replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String urlDecode(String s) {
        try {
            return URLDecoder.decode(s, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException | IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid percent-encoding in doc anchor URI", e);
        }
    }
}

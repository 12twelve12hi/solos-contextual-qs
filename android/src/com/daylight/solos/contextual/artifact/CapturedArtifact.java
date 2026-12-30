package com.daylight.solos.contextual.artifact;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Immutable, versioned source-of-truth artifact for Sol:OS contextual capture,
 * transformation, staging, and cross-app execution.
 *
 * Implements Astra 6.3 Council Decision #8B:
 * Every reading lens, stylus capture, diagram occlusion, and cross-app pipe binds to a
 * single frozen {@code CapturedArtifact} carrying provenance, {@code solos://doc-anchor/v1}
 * jump-back URI, SHA-256 content integrity hash, privacy stance at capture, taint level,
 * and explicitly permitted destination sinks.
 *
 * Zero external dependencies. Runs identically on Android DC1 and desktop JVM unit tests.
 */
public final class CapturedArtifact {

    public static final String SCHEMA_VERSION = "artifact/1.0";

    public static final String TAINT_PUBLIC = "public";
    public static final String TAINT_PRIVATE = "private";
    public static final String TAINT_CONFIDENTIAL = "confidential";
    public static final String TAINT_RESTRICTED = "restricted";

    public final String artifactId;
    public final String schemaVersion;
    public final String sourcePackage;
    public final String sourceAppId;
    public final String docAnchorUri;
    public final String title;
    public final String contentText;
    public final String imagePathOrDataUri;
    public final String provenance;
    public final long capturedAtMs;
    public final String contentHash;
    public final String privacyModeAtCapture;
    public final List<String> allowedSinks;
    public final String taintLevel;

    private CapturedArtifact(Builder b) {
        this.artifactId = (b.artifactId != null && !b.artifactId.trim().isEmpty())
                ? b.artifactId.trim()
                : "art_" + UUID.randomUUID().toString().substring(0, 12);
        this.schemaVersion = validateSchemaVersion(b.schemaVersion);
        this.sourcePackage = safeStr(b.sourcePackage);
        this.sourceAppId = safeStr(b.sourceAppId);

        String rawAnchor = safeStr(b.docAnchorUri);
        if (!rawAnchor.isEmpty()) {
            this.docAnchorUri = DocAnchorResolver.parse(rawAnchor).canonicalUri;
        } else {
            this.docAnchorUri = "";
        }

        this.title = safeStr(b.title);
        this.contentText = b.contentText != null ? b.contentText : "";
        this.imagePathOrDataUri = safeStr(b.imagePathOrDataUri);
        this.provenance = !safeStr(b.provenance).isEmpty() ? safeStr(b.provenance) : "explicit_capture";
        this.capturedAtMs = b.capturedAtMs > 0L ? b.capturedAtMs : System.currentTimeMillis();
        this.privacyModeAtCapture = PrivacyModeController.normalizeModeOrDefault(b.privacyModeAtCapture);
        this.taintLevel = normalizeTaintLevel(b.taintLevel);

        List<String> cleanSinks = new ArrayList<>();
        if (b.allowedSinks != null) {
            for (String sink : b.allowedSinks) {
                if (sink != null && !sink.trim().isEmpty()) {
                    String s = sink.trim().toLowerCase(Locale.US);
                    if (!cleanSinks.contains(s)) cleanSinks.add(s);
                }
            }
        }
        this.allowedSinks = Collections.unmodifiableList(cleanSinks);

        String computedHash = computeContentHash(
                this.sourcePackage,
                this.sourceAppId,
                this.docAnchorUri,
                this.title,
                this.contentText,
                this.imagePathOrDataUri,
                this.provenance,
                this.taintLevel
        );
        this.contentHash = (b.contentHash != null && !b.contentHash.trim().isEmpty())
                ? b.contentHash.trim()
                : computedHash;
    }

    public String getArtifactId() { return artifactId; }
    public String getSchemaVersion() { return schemaVersion; }
    public String getSourcePackage() { return sourcePackage; }
    public String getSourceAppId() { return sourceAppId; }
    public String getDocAnchorUri() { return docAnchorUri; }
    public String getTitle() { return title; }
    public String getContentText() { return contentText; }
    public String getImagePathOrDataUri() { return imagePathOrDataUri; }
    public String getProvenance() { return provenance; }
    public long getCapturedAtMs() { return capturedAtMs; }
    public String getContentHash() { return contentHash; }
    public String getPrivacyModeAtCapture() { return privacyModeAtCapture; }
    public List<String> getAllowedSinks() { return allowedSinks; }
    public String[] getAllowedSinksArray() { return allowedSinks.toArray(new String[0]); }
    public String getTaintLevel() { return taintLevel; }

    /**
     * Recomputes the canonical SHA-256 digest and verifies it matches {@link #contentHash}.
     * Detects post-capture payload tampering across IPC or storage boundaries.
     */
    public boolean verifyIntegrity() {
        String expected = computeContentHash(
                sourcePackage,
                sourceAppId,
                docAnchorUri,
                title,
                contentText,
                imagePathOrDataUri,
                provenance,
                taintLevel
        );
        return expected.equals(contentHash);
    }

    /**
     * Returns {@code true} iff {@code sink} is explicitly authorized in {@link #allowedSinks}.
     * Default-deny when {@link #allowedSinks} is empty.
     */
    public boolean isSinkAllowed(String sink) {
        if (sink == null || sink.trim().isEmpty()) return false;
        String target = sink.trim().toLowerCase(Locale.US);
        return allowedSinks.contains(target);
    }

    public static String computeContentHash(
            String sourcePackage,
            String sourceAppId,
            String docAnchorUri,
            String title,
            String contentText,
            String imagePathOrDataUri,
            String provenance,
            String taintLevel
    ) {
        String canonical = SCHEMA_VERSION
                + "\n" + safeStr(sourcePackage)
                + "\n" + safeStr(sourceAppId)
                + "\n" + safeStr(docAnchorUri)
                + "\n" + safeStr(title)
                + "\n" + (contentText != null ? contentText : "")
                + "\n" + safeStr(imagePathOrDataUri)
                + "\n" + safeStr(provenance)
                + "\n" + normalizeTaintLevel(taintLevel);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(canonical.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(String.format(Locale.US, "%02x", b & 0xFF));
            }
            return "sha256:" + hex;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public JSONObject toJson() {
        JSONObject obj = new JSONObject();
        try {
            obj.put("artifactId", artifactId);
            obj.put("schemaVersion", schemaVersion);
            obj.put("sourcePackage", sourcePackage);
            obj.put("sourceAppId", sourceAppId);
            obj.put("docAnchorUri", docAnchorUri);
            obj.put("title", title);
            obj.put("contentText", contentText);
            obj.put("imagePathOrDataUri", imagePathOrDataUri);
            obj.put("provenance", provenance);
            obj.put("capturedAtMs", capturedAtMs);
            obj.put("contentHash", contentHash);
            obj.put("privacyModeAtCapture", privacyModeAtCapture);
            JSONArray sinksArr = new JSONArray();
            for (String s : allowedSinks) sinksArr.put(s);
            obj.put("allowedSinks", sinksArr);
            obj.put("taintLevel", taintLevel);
        } catch (JSONException ignored) {
        }
        return obj;
    }

    public String toJsonString() {
        return toJson().toString();
    }

    public static CapturedArtifact fromJson(JSONObject obj) {
        if (obj == null) {
            throw new IllegalArgumentException("CapturedArtifact JSONObject is null");
        }
        List<String> sinks = new ArrayList<>();
        JSONArray sinksArr = obj.optJSONArray("allowedSinks");
        if (sinksArr != null) {
            for (int i = 0; i < sinksArr.length(); i++) {
                String s = sinksArr.optString(i, "");
                if (!s.isEmpty()) sinks.add(s);
            }
        }
        return new Builder()
                .artifactId(obj.optString("artifactId", ""))
                .schemaVersion(obj.optString("schemaVersion", SCHEMA_VERSION))
                .sourcePackage(obj.optString("sourcePackage", ""))
                .sourceAppId(obj.optString("sourceAppId", ""))
                .docAnchorUri(obj.optString("docAnchorUri", ""))
                .title(obj.optString("title", ""))
                .contentText(obj.optString("contentText", ""))
                .imagePathOrDataUri(obj.optString("imagePathOrDataUri", ""))
                .provenance(obj.optString("provenance", "explicit_capture"))
                .capturedAtMs(obj.optLong("capturedAtMs", 0L))
                .contentHash(obj.optString("contentHash", ""))
                .privacyModeAtCapture(obj.optString("privacyModeAtCapture", PrivacyModeController.MODE_LOCAL_STRICT))
                .allowedSinks(sinks)
                .taintLevel(obj.optString("taintLevel", TAINT_PRIVATE))
                .build();
    }

    public static CapturedArtifact fromJsonString(String json) throws JSONException {
        return fromJson(new JSONObject(json));
    }

    public static final class Builder {
        private String artifactId;
        private String schemaVersion = SCHEMA_VERSION;
        private String sourcePackage = "";
        private String sourceAppId = "";
        private String docAnchorUri = "";
        private String title = "";
        private String contentText = "";
        private String imagePathOrDataUri = "";
        private String provenance = "explicit_capture";
        private long capturedAtMs = 0L;
        private String contentHash = "";
        private String privacyModeAtCapture = PrivacyModeController.MODE_LOCAL_STRICT;
        private List<String> allowedSinks = Collections.emptyList();
        private String taintLevel = TAINT_PRIVATE;

        public Builder artifactId(String v) { this.artifactId = v; return this; }
        public Builder schemaVersion(String v) { this.schemaVersion = v; return this; }
        public Builder sourcePackage(String v) { this.sourcePackage = v; return this; }
        public Builder sourceAppId(String v) { this.sourceAppId = v; return this; }
        public Builder docAnchorUri(String v) { this.docAnchorUri = v; return this; }
        public Builder title(String v) { this.title = v; return this; }
        public Builder contentText(String v) { this.contentText = v; return this; }
        public Builder imagePathOrDataUri(String v) { this.imagePathOrDataUri = v; return this; }
        public Builder provenance(String v) { this.provenance = v; return this; }
        public Builder capturedAtMs(long v) { this.capturedAtMs = v; return this; }
        public Builder contentHash(String v) { this.contentHash = v; return this; }
        public Builder privacyModeAtCapture(String v) { this.privacyModeAtCapture = v; return this; }
        public Builder allowedSinks(List<String> v) {
            this.allowedSinks = v != null ? new ArrayList<>(v) : Collections.emptyList();
            return this;
        }
        public Builder allowedSinks(String... v) {
            this.allowedSinks = v != null ? Arrays.asList(v) : Collections.emptyList();
            return this;
        }
        public Builder taintLevel(String v) { this.taintLevel = v; return this; }

        public CapturedArtifact build() {
            return new CapturedArtifact(this);
        }
    }

    private static String validateSchemaVersion(String version) {
        String v = safeStr(version);
        if (v.isEmpty()) return SCHEMA_VERSION;
        if (!SCHEMA_VERSION.equals(v)) {
            throw new IllegalArgumentException("Unsupported CapturedArtifact schemaVersion: " + v);
        }
        return v;
    }

    public static String normalizeTaintLevel(String taint) {
        if (taint == null || taint.trim().isEmpty()) return TAINT_PRIVATE;
        String norm = taint.trim().toLowerCase(Locale.US);
        switch (norm) {
            case TAINT_PUBLIC:
            case TAINT_PRIVATE:
            case TAINT_CONFIDENTIAL:
            case TAINT_RESTRICTED:
                return norm;
            default:
                return TAINT_PRIVATE;
        }
    }

    private static String safeStr(String s) {
        return s != null ? s.trim() : "";
    }

    @Override
    public String toString() {
        return "CapturedArtifact{id=" + artifactId + ", app=" + sourceAppId + ", taint=" + taintLevel + "}";
    }
}

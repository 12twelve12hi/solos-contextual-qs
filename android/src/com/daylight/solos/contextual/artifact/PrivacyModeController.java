package com.daylight.solos.contextual.artifact;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * OS-level Toggleable Privacy Mode Controller for Sol:OS on Daylight DC1.
 *
 * Cleanly toggles between two explicit privacy stances:
 * - {@link #MODE_LOCAL_STRICT} (DEFAULT): Zero cloud OCR/LLM inference calls. Only deterministic
 *   offline pipelines are permitted; any cloud request is immediately denied with
 *   {@link ExecutionReceipt.Status#NEEDS_USER_ACTION}.
 * - {@link #MODE_CLOUD_CONSENT}: Cloud AI / Gemini inference is enabled ONLY with a mandatory
 *   per-action {@link ConsentRecord} logging {@code artifactId}, {@code destination},
 *   {@code fieldsShared}, and explicit {@code approvedByUser}.
 *
 * Persists via Android {@link SharedPreferences} when given a {@link Context}, and supports
 * pure-Java in-memory mode ({@link #createForTest()} or {@link #PrivacyModeController()}) for
 * zero-dep desktop JVM testing.
 */
public final class PrivacyModeController {

    public static final String MODE_LOCAL_STRICT = "local_strict";
    public static final String MODE_CLOUD_CONSENT = "cloud_consent";

    public static final String PREFS_NAME = "solos_privacy_mode_prefs";
    public static final String KEY_PRIVACY_MODE = "privacy_mode";
    public static final String KEY_CONSENT_LOG = "consent_log_json";
    public static final int MAX_CONSENT_LOG_ENTRIES = 100;

    private static volatile PrivacyModeController instance;

    private final Object lock = new Object();
    private final SharedPreferences prefs;
    private final List<ConsentRecord> consentLog = new ArrayList<>();
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();

    private volatile String currentMode = MODE_LOCAL_STRICT;

    public interface Listener {
        void onPrivacyModeChanged(String newMode);
    }

    /**
     * Immutable audit record of a single per-action cloud consent evaluation.
     */
    public static final class ConsentRecord {
        public final String consentId;
        public final String artifactId;
        public final String destination;
        public final List<String> fieldsShared;
        public final boolean approvedByUser;
        public final String privacyMode;
        public final String reason;
        public final long timestampMs;

        public ConsentRecord(
                String consentId,
                String artifactId,
                String destination,
                List<String> fieldsShared,
                boolean approvedByUser,
                String privacyMode,
                String reason,
                long timestampMs
        ) {
            this.consentId = (consentId != null && !consentId.trim().isEmpty())
                    ? consentId.trim()
                    : "cns_" + UUID.randomUUID().toString().substring(0, 10);
            this.artifactId = artifactId != null ? artifactId.trim() : "";
            this.destination = destination != null ? destination.trim() : "";
            List<String> cleanFields = new ArrayList<>();
            if (fieldsShared != null) {
                for (String f : fieldsShared) {
                    if (f != null && !f.trim().isEmpty()) {
                        cleanFields.add(f.trim());
                    }
                }
            }
            this.fieldsShared = Collections.unmodifiableList(cleanFields);
            this.approvedByUser = approvedByUser;
            this.privacyMode = normalizeModeOrDefault(privacyMode);
            this.reason = reason != null ? reason.trim() : "";
            this.timestampMs = timestampMs > 0L ? timestampMs : System.currentTimeMillis();
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("consentId", consentId);
                obj.put("artifactId", artifactId);
                obj.put("destination", destination);
                JSONArray arr = new JSONArray();
                for (String f : fieldsShared) arr.put(f);
                obj.put("fieldsShared", arr);
                obj.put("approvedByUser", approvedByUser);
                obj.put("privacyMode", privacyMode);
                obj.put("reason", reason);
                obj.put("timestampMs", timestampMs);
            } catch (JSONException ignored) {
            }
            return obj;
        }

        public static ConsentRecord fromJson(JSONObject obj) {
            if (obj == null) {
                throw new IllegalArgumentException("ConsentRecord JSONObject is null");
            }
            List<String> fields = new ArrayList<>();
            JSONArray arr = obj.optJSONArray("fieldsShared");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    String s = arr.optString(i, "");
                    if (!s.isEmpty()) fields.add(s);
                }
            }
            return new ConsentRecord(
                    obj.optString("consentId", ""),
                    obj.optString("artifactId", ""),
                    obj.optString("destination", ""),
                    fields,
                    obj.optBoolean("approvedByUser", false),
                    obj.optString("privacyMode", MODE_LOCAL_STRICT),
                    obj.optString("reason", ""),
                    obj.optLong("timestampMs", 0L)
            );
        }
    }

    /**
     * Immutable gate result returned when checking whether a cloud AI/OCR call may proceed.
     */
    public static final class CloudGateDecision {
        public final boolean allowed;
        public final String mode;
        public final ExecutionReceipt.Status receiptStatus;
        public final String reason;
        public final ConsentRecord consentRecord;

        public CloudGateDecision(
                boolean allowed,
                String mode,
                ExecutionReceipt.Status receiptStatus,
                String reason,
                ConsentRecord consentRecord
        ) {
            this.allowed = allowed;
            this.mode = mode;
            this.receiptStatus = receiptStatus;
            this.reason = reason;
            this.consentRecord = consentRecord;
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("allowed", allowed);
                obj.put("mode", mode);
                obj.put("receiptStatus", receiptStatus.name());
                obj.put("statusLabel", receiptStatus.displayLabel);
                obj.put("reason", reason);
                if (consentRecord != null) {
                    obj.put("consentRecord", consentRecord.toJson());
                }
            } catch (JSONException ignored) {
            }
            return obj;
        }
    }

    /**
     * Pure-Java in-memory constructor for unit testing (defaults to {@link #MODE_LOCAL_STRICT}).
     */
    public PrivacyModeController() {
        this.prefs = null;
        this.currentMode = MODE_LOCAL_STRICT;
    }

    public static PrivacyModeController createForTest() {
        return new PrivacyModeController();
    }

    /**
     * Android persistent constructor backed by private {@link SharedPreferences}.
     * Falls back cleanly to in-memory mode if {@code context == null}.
     */
    public PrivacyModeController(Context context) {
        if (context != null) {
            Context appCtx = context.getApplicationContext();
            Context target = appCtx != null ? appCtx : context;
            this.prefs = target.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            loadPersisted();
        } else {
            this.prefs = null;
            this.currentMode = MODE_LOCAL_STRICT;
        }
    }

    public static PrivacyModeController getInstance(Context context) {
        if (instance == null) {
            synchronized (PrivacyModeController.class) {
                if (instance == null) {
                    instance = new PrivacyModeController(context);
                }
            }
        }
        return instance;
    }

    public String getMode() {
        return currentMode;
    }

    public boolean isLocalStrict() {
        return MODE_LOCAL_STRICT.equals(currentMode);
    }

    public boolean isCloudAllowed() {
        return MODE_CLOUD_CONSENT.equals(currentMode);
    }

    public String getDisplayLabel() {
        return isLocalStrict() ? "Local-First Strict" : "Cloud AI (Per-Action Consent)";
    }

    /**
     * Sets the active privacy stance strictly to {@link #MODE_LOCAL_STRICT} or
     * {@link #MODE_CLOUD_CONSENT}. Throws {@link IllegalArgumentException} on unknown values.
     */
    public String setMode(String mode) {
        String normalized = validateModeStrict(mode);
        boolean changed;
        synchronized (lock) {
            changed = !normalized.equals(currentMode);
            currentMode = normalized;
            persistModeLocked();
        }
        if (changed) {
            for (Listener l : listeners) {
                try {
                    l.onPrivacyModeChanged(normalized);
                } catch (Throwable ignored) {
                }
            }
        }
        return normalized;
    }

    public String toggleMode() {
        return setMode(isLocalStrict() ? MODE_CLOUD_CONSENT : MODE_LOCAL_STRICT);
    }

    /**
     * Evaluates whether an external cloud AI/OCR action may execute under the current
     * privacy stance and records an immutable {@link ConsentRecord}.
     */
    public CloudGateDecision evaluateCloudAction(
            String artifactId,
            String destination,
            List<String> fieldsShared,
            boolean approvedByUser
    ) {
        String modeSnapshot = currentMode;
        String safeDest = (destination != null && !destination.trim().isEmpty())
                ? destination.trim()
                : "cloud_ai";

        if (MODE_LOCAL_STRICT.equals(modeSnapshot)) {
            String reason = "Local-First Strict mode active — flip to Cloud AI (Consent) to allow external inference";
            ConsentRecord rec = appendConsentRecord(
                    artifactId, safeDest, fieldsShared, false, modeSnapshot, reason);
            return new CloudGateDecision(
                    false, modeSnapshot, ExecutionReceipt.Status.NEEDS_USER_ACTION, reason, rec);
        }

        if (!approvedByUser) {
            String reason = "Cloud AI requires explicit per-action user consent before sending fields to " + safeDest;
            ConsentRecord rec = appendConsentRecord(
                    artifactId, safeDest, fieldsShared, false, modeSnapshot, reason);
            return new CloudGateDecision(
                    false, modeSnapshot, ExecutionReceipt.Status.NEEDS_USER_ACTION, reason, rec);
        }

        String reason = "Per-action cloud consent approved by user for " + safeDest;
        ConsentRecord rec = appendConsentRecord(
                artifactId, safeDest, fieldsShared, true, modeSnapshot, reason);
        return new CloudGateDecision(
                true, modeSnapshot, ExecutionReceipt.Status.APPLIED, reason, rec);
    }

    /**
     * Explicitly logs a {@link ConsentRecord} for auditing.
     */
    public ConsentRecord recordConsent(
            String artifactId,
            String destination,
            List<String> fieldsShared,
            boolean approvedByUser
    ) {
        String modeSnapshot = currentMode;
        boolean effectiveApproved = MODE_CLOUD_CONSENT.equals(modeSnapshot) && approvedByUser;
        String reason = effectiveApproved
                ? "Approved by user under Cloud AI (Consent)"
                : (MODE_LOCAL_STRICT.equals(modeSnapshot)
                    ? "Denied automatically under Local-First Strict"
                    : "Declined by user");
        return appendConsentRecord(
                artifactId, destination, fieldsShared, effectiveApproved, modeSnapshot, reason);
    }

    public List<ConsentRecord> getConsentLog() {
        synchronized (lock) {
            return Collections.unmodifiableList(new ArrayList<>(consentLog));
        }
    }

    public void clearConsentLog() {
        synchronized (lock) {
            consentLog.clear();
            persistConsentLogLocked();
        }
    }

    public void addListener(Listener listener) {
        if (listener != null) listeners.addIfAbsent(listener);
    }

    public void removeListener(Listener listener) {
        if (listener != null) listeners.remove(listener);
    }

    public JSONObject toStatusJson() {
        JSONObject obj = new JSONObject();
        try {
            obj.put("mode", currentMode);
            obj.put("displayLabel", getDisplayLabel());
            obj.put("isLocalStrict", isLocalStrict());
            obj.put("isCloudAllowed", isCloudAllowed());
            synchronized (lock) {
                obj.put("consentCount", consentLog.size());
            }
        } catch (JSONException ignored) {
        }
        return obj;
    }

    public static String validateModeStrict(String mode) {
        if (mode == null || mode.trim().isEmpty()) {
            throw new IllegalArgumentException("Privacy mode must not be empty");
        }
        String norm = mode.trim().toLowerCase(Locale.US);
        if (MODE_LOCAL_STRICT.equals(norm) || "local".equals(norm) || "local_first".equals(norm)) {
            return MODE_LOCAL_STRICT;
        }
        if (MODE_CLOUD_CONSENT.equals(norm) || "cloud".equals(norm) || "cloud_ai".equals(norm)) {
            return MODE_CLOUD_CONSENT;
        }
        throw new IllegalArgumentException("Unsupported privacy mode: " + mode);
    }

    public static String normalizeModeOrDefault(String mode) {
        try {
            return validateModeStrict(mode);
        } catch (IllegalArgumentException e) {
            return MODE_LOCAL_STRICT;
        }
    }

    // ---- Internal Persistence ----

    private ConsentRecord appendConsentRecord(
            String artifactId,
            String destination,
            List<String> fieldsShared,
            boolean approvedByUser,
            String modeSnapshot,
            String reason
    ) {
        ConsentRecord rec = new ConsentRecord(
                null, artifactId, destination, fieldsShared, approvedByUser, modeSnapshot, reason, 0L);
        synchronized (lock) {
            consentLog.add(0, rec);
            while (consentLog.size() > MAX_CONSENT_LOG_ENTRIES) {
                consentLog.remove(consentLog.size() - 1);
            }
            persistConsentLogLocked();
        }
        return rec;
    }

    private void loadPersisted() {
        if (prefs == null) return;
        synchronized (lock) {
            String storedMode = prefs.getString(KEY_PRIVACY_MODE, MODE_LOCAL_STRICT);
            currentMode = normalizeModeOrDefault(storedMode);
            String rawLog = prefs.getString(KEY_CONSENT_LOG, "");
            consentLog.clear();
            if (rawLog != null && !rawLog.isEmpty()) {
                try {
                    JSONArray arr = new JSONArray(rawLog);
                    for (int i = 0; i < arr.length() && i < MAX_CONSENT_LOG_ENTRIES; i++) {
                        JSONObject item = arr.optJSONObject(i);
                        if (item != null) {
                            consentLog.add(ConsentRecord.fromJson(item));
                        }
                    }
                } catch (JSONException | IllegalArgumentException ignored) {
                }
            }
        }
    }

    private void persistModeLocked() {
        if (prefs == null) return;
        prefs.edit().putString(KEY_PRIVACY_MODE, currentMode).apply();
    }

    private void persistConsentLogLocked() {
        if (prefs == null) return;
        JSONArray arr = new JSONArray();
        for (ConsentRecord rec : consentLog) {
            arr.put(rec.toJson());
        }
        prefs.edit().putString(KEY_CONSENT_LOG, arr.toString()).apply();
    }
}

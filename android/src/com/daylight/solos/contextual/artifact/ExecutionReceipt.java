package com.daylight.solos.contextual.artifact;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;
import java.util.UUID;

/**
 * Strict 5-state Truthful Execution Receipt for every Sol:OS contextual action and pipe.
 *
 * Eliminates fabricated "Applied" confirmations (Astra 6.3 Council P0):
 * - {@link Status#PREVIEWED}: Staged/previewed locally only; no external mutation occurred.
 * - {@link Status#APPLIED}: Target action executed and verified by a real adapter/store.
 * - {@link Status#QUEUED}: Durably queued for retry/async delivery; not yet confirmed remotely.
 * - {@link Status#NEEDS_USER_ACTION}: Blocked on explicit user consent, missing bridge,
 *   privacy stance, or unresolved disambiguation.
 * - {@link Status#UNAVAILABLE}: Target capability, revision metadata, or matching items do not exist.
 *
 * Also binds an explicit {@link UndoScope} so local rollback never implies external reversal.
 * Zero external dependencies.
 */
public final class ExecutionReceipt {

    public enum Status {
        PREVIEWED("Previewed"),
        APPLIED("Applied"),
        QUEUED("Queued"),
        NEEDS_USER_ACTION("Needs your action"),
        UNAVAILABLE("Unavailable");

        public final String displayLabel;

        Status(String displayLabel) {
            this.displayLabel = displayLabel;
        }

        public static Status fromString(String value) {
            if (value == null || value.trim().isEmpty()) {
                throw new IllegalArgumentException("ExecutionReceipt.Status is required");
            }
            String norm = value.trim().toLowerCase(Locale.US);
            for (Status s : values()) {
                if (s.name().toLowerCase(Locale.US).equals(norm)
                        || s.displayLabel.toLowerCase(Locale.US).equals(norm)) {
                    return s;
                }
            }
            if ("needs_action".equals(norm) || "awaiting_approval".equals(norm)) {
                return NEEDS_USER_ACTION;
            }
            throw new IllegalArgumentException("Unsupported ExecutionReceipt.Status: " + value);
        }
    }

    public enum UndoScope {
        FULL_LOCAL("full_local"),
        LOCAL_RECORD_ONLY("local_record_only"),
        REMOTE_REVERSIBLE("remote_reversible"),
        NOT_APPLICABLE("not_applicable");

        public final String wireValue;

        UndoScope(String wireValue) {
            this.wireValue = wireValue;
        }

        public static UndoScope fromString(String value) {
            if (value == null || value.trim().isEmpty()) {
                return NOT_APPLICABLE;
            }
            String norm = value.trim().toLowerCase(Locale.US);
            for (UndoScope u : values()) {
                if (u.name().toLowerCase(Locale.US).equals(norm) || u.wireValue.equals(norm)) {
                    return u;
                }
            }
            throw new IllegalArgumentException("Unsupported ExecutionReceipt.UndoScope: " + value);
        }
    }

    public final String receiptId;
    public final Status status;
    public final String target;
    public final String summary;
    public final String remoteId;
    public final UndoScope undoScope;
    public final String artifactId;
    public final long timestampMs;

    public ExecutionReceipt(
            String receiptId,
            Status status,
            String target,
            String summary,
            String remoteId,
            UndoScope undoScope,
            String artifactId,
            long timestampMs
    ) {
        if (status == null) {
            throw new IllegalArgumentException("ExecutionReceipt.status must not be null");
        }
        this.receiptId = (receiptId != null && !receiptId.trim().isEmpty())
                ? receiptId.trim()
                : "rcpt_" + UUID.randomUUID().toString().substring(0, 10);
        this.status = status;
        this.target = target != null ? target.trim() : "";
        this.summary = summary != null ? summary.trim() : status.displayLabel;
        this.remoteId = remoteId != null ? remoteId.trim() : "";
        this.undoScope = undoScope != null ? undoScope : UndoScope.NOT_APPLICABLE;
        this.artifactId = artifactId != null ? artifactId.trim() : "";
        this.timestampMs = timestampMs > 0L ? timestampMs : System.currentTimeMillis();
    }

    public String getReceiptId() { return receiptId; }
    public Status getStatus() { return status; }
    public String getStatusLabel() { return status.displayLabel; }
    public String getTarget() { return target; }
    public String getSummary() { return summary; }
    public String getRemoteId() { return remoteId; }
    public UndoScope getUndoScope() { return undoScope; }
    public String getArtifactId() { return artifactId; }
    public long getTimestampMs() { return timestampMs; }

    public boolean isApplied() {
        return status == Status.APPLIED;
    }

    public boolean isReversible() {
        return undoScope != UndoScope.NOT_APPLICABLE;
    }

    // ---- Static Truthful Factories ----

    public static ExecutionReceipt previewed(String target, String summary, String artifactId) {
        return new ExecutionReceipt(
                null, Status.PREVIEWED, target, summary, "", UndoScope.NOT_APPLICABLE, artifactId, 0L);
    }

    public static ExecutionReceipt applied(
            String target,
            String summary,
            String remoteId,
            UndoScope undoScope,
            String artifactId
    ) {
        return new ExecutionReceipt(
                null,
                Status.APPLIED,
                target,
                summary,
                remoteId,
                undoScope != null ? undoScope : UndoScope.FULL_LOCAL,
                artifactId,
                0L
        );
    }

    public static ExecutionReceipt queued(String target, String summary, String artifactId) {
        return new ExecutionReceipt(
                null, Status.QUEUED, target, summary, "", UndoScope.LOCAL_RECORD_ONLY, artifactId, 0L);
    }

    public static ExecutionReceipt needsUserAction(String target, String summary, String artifactId) {
        return new ExecutionReceipt(
                null, Status.NEEDS_USER_ACTION, target, summary, "", UndoScope.NOT_APPLICABLE, artifactId, 0L);
    }

    public static ExecutionReceipt unavailable(String target, String summary, String artifactId) {
        return new ExecutionReceipt(
                null, Status.UNAVAILABLE, target, summary, "", UndoScope.NOT_APPLICABLE, artifactId, 0L);
    }

    public static final class Builder {
        private String receiptId;
        private Status status = Status.PREVIEWED;
        private String target = "";
        private String summary = "";
        private String remoteId = "";
        private UndoScope undoScope = UndoScope.NOT_APPLICABLE;
        private String artifactId = "";
        private long timestampMs = 0L;

        public Builder receiptId(String v) { this.receiptId = v; return this; }
        public Builder status(Status v) { this.status = v; return this; }
        public Builder target(String v) { this.target = v; return this; }
        public Builder summary(String v) { this.summary = v; return this; }
        public Builder remoteId(String v) { this.remoteId = v; return this; }
        public Builder undoScope(UndoScope v) { this.undoScope = v; return this; }
        public Builder artifactId(String v) { this.artifactId = v; return this; }
        public Builder timestampMs(long v) { this.timestampMs = v; return this; }

        public ExecutionReceipt build() {
            return new ExecutionReceipt(
                    receiptId, status, target, summary, remoteId, undoScope, artifactId, timestampMs);
        }
    }

    public JSONObject toJson() {
        JSONObject obj = new JSONObject();
        try {
            obj.put("receiptId", receiptId);
            obj.put("status", status.name());
            obj.put("statusLabel", status.displayLabel);
            obj.put("target", target);
            obj.put("summary", summary);
            obj.put("remoteId", remoteId);
            obj.put("undoScope", undoScope.name());
            obj.put("undoScopeWire", undoScope.wireValue);
            obj.put("artifactId", artifactId);
            obj.put("timestampMs", timestampMs);
        } catch (JSONException ignored) {
        }
        return obj;
    }

    public String toJsonString() {
        return toJson().toString();
    }

    public static ExecutionReceipt fromJson(JSONObject obj) {
        if (obj == null) {
            throw new IllegalArgumentException("ExecutionReceipt JSONObject is null");
        }
        String rawStatus = obj.optString("status", obj.optString("statusLabel", ""));
        Status st = Status.fromString(rawStatus);
        String rawUndo = obj.optString("undoScope", obj.optString("undoScopeWire", "NOT_APPLICABLE"));
        UndoScope scope = UndoScope.fromString(rawUndo);
        return new ExecutionReceipt(
                obj.optString("receiptId", ""),
                st,
                obj.optString("target", ""),
                obj.optString("summary", st.displayLabel),
                obj.optString("remoteId", ""),
                scope,
                obj.optString("artifactId", ""),
                obj.optLong("timestampMs", 0L)
        );
    }

    public static ExecutionReceipt fromJsonString(String json) throws JSONException {
        return fromJson(new JSONObject(json));
    }

    @Override
    public String toString() {
        return "ExecutionReceipt{" + status.displayLabel + ", target=" + target + ", summary=" + summary + "}";
    }
}

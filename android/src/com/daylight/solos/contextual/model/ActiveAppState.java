package com.daylight.solos.contextual.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Objects;

/**
 * Immutable snapshot of the active foreground application driving Page 1 contextual slots.
 */
public final class ActiveAppState {

    public static final String SOURCE_ACCESSIBILITY = "accessibility";
    public static final String SOURCE_USAGE_STATS = "usage_stats";
    public static final String SOURCE_SIMULATED = "simulated";
    public static final String SOURCE_DEFAULT = "default";

    public final String packageName;
    public final String appId;
    public final String appName;
    public final String accentTag;
    public final String source;
    public final boolean simulated;
    public final long timestampMs;

    public ActiveAppState(
            String packageName,
            String appId,
            String appName,
            String accentTag,
            String source,
            boolean simulated,
            long timestampMs) {
        this.packageName = Objects.requireNonNull(packageName, "packageName must not be null");
        this.appId = appId != null ? appId : packageName;
        this.appName = appName != null ? appName : this.appId;
        this.accentTag = accentTag != null ? accentTag : this.appName;
        this.source = source != null ? source : SOURCE_DEFAULT;
        this.simulated = simulated;
        this.timestampMs = timestampMs;
    }

    public static ActiveAppState fromProfile(AppContextualProfile profile, String source, boolean simulated) {
        return new ActiveAppState(
                profile.packageName,
                profile.id,
                profile.name,
                profile.accentTag,
                source,
                simulated,
                System.currentTimeMillis());
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("packageName", packageName);
        obj.put("appId", appId);
        obj.put("appName", appName);
        obj.put("accentTag", accentTag);
        obj.put("source", source);
        obj.put("simulated", simulated);
        obj.put("timestampMs", timestampMs);
        return obj;
    }

    public static ActiveAppState fromJson(JSONObject obj) throws JSONException {
        if (obj == null) {
            throw new JSONException("ActiveAppState JSON is null");
        }
        return new ActiveAppState(
                obj.getString("packageName"),
                obj.optString("appId", ""),
                obj.optString("appName", ""),
                obj.optString("accentTag", ""),
                obj.optString("source", SOURCE_DEFAULT),
                obj.optBoolean("simulated", false),
                obj.optLong("timestampMs", System.currentTimeMillis()));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ActiveAppState)) return false;
        ActiveAppState that = (ActiveAppState) o;
        return simulated == that.simulated
                && timestampMs == that.timestampMs
                && Objects.equals(packageName, that.packageName)
                && Objects.equals(appId, that.appId)
                && Objects.equals(appName, that.appName)
                && Objects.equals(accentTag, that.accentTag)
                && Objects.equals(source, that.source);
    }

    @Override
    public int hashCode() {
        return Objects.hash(packageName, appId, appName, accentTag, source, simulated, timestampMs);
    }

    @Override
    public String toString() {
        return "ActiveAppState{pkg='" + packageName + "', appId='" + appId
                + "', source='" + source + "', simulated=" + simulated + "}";
    }
}

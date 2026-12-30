package com.daylight.solos.contextual.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Objects;

/**
 * Immutable representation of a Left Page 0 pinned app shortcut from spec/contextual-shortcuts.json.
 */
public final class PinnedApp {

    public final String id;
    public final String appId;
    public final String packageName;
    public final String label;
    public final String subtitle;
    public final String icon;
    public final String actionType;

    public PinnedApp(
            String id,
            String appId,
            String packageName,
            String label,
            String subtitle,
            String icon,
            String actionType) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.appId = appId != null ? appId : id;
        this.packageName = packageName != null ? packageName : "";
        this.label = label != null ? label : this.appId;
        this.subtitle = subtitle != null ? subtitle : "";
        this.icon = icon != null ? icon : "target";
        this.actionType = actionType != null ? actionType : "launch_app";
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("appId", appId);
        obj.put("packageName", packageName);
        obj.put("label", label);
        obj.put("subtitle", subtitle);
        obj.put("icon", icon);
        obj.put("actionType", actionType);
        return obj;
    }

    public static PinnedApp fromJson(JSONObject obj) throws JSONException {
        if (obj == null) {
            throw new JSONException("PinnedApp JSON is null");
        }
        return new PinnedApp(
                obj.getString("id"),
                obj.optString("appId", ""),
                obj.optString("packageName", ""),
                obj.optString("label", ""),
                obj.optString("subtitle", ""),
                obj.optString("icon", "target"),
                obj.optString("actionType", "launch_app"));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PinnedApp)) return false;
        PinnedApp that = (PinnedApp) o;
        return Objects.equals(id, that.id)
                && Objects.equals(appId, that.appId)
                && Objects.equals(packageName, that.packageName)
                && Objects.equals(label, that.label)
                && Objects.equals(subtitle, that.subtitle)
                && Objects.equals(icon, that.icon)
                && Objects.equals(actionType, that.actionType);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, appId, packageName, label, subtitle, icon, actionType);
    }

    @Override
    public String toString() {
        return "PinnedApp{appId='" + appId + "', pkg='" + packageName + "'}";
    }
}

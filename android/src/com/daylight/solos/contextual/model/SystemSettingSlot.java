package com.daylight.solos.contextual.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Objects;

/**
 * Immutable representation of an Anchored Right 6 system setting tile from spec/contextual-shortcuts.json.
 */
public final class SystemSettingSlot {

    public final String id;
    public final String settingKey;
    public final String label;
    public final String icon;
    public final boolean defaultActive;
    public final String defaultSubtitle;
    public final String activeSubtitle;
    public final boolean supportsLongPress;
    public final String description;

    public SystemSettingSlot(
            String id,
            String settingKey,
            String label,
            String icon,
            boolean defaultActive,
            String defaultSubtitle,
            String activeSubtitle,
            boolean supportsLongPress,
            String description) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.settingKey = Objects.requireNonNull(settingKey, "settingKey must not be null");
        this.label = label != null ? label : settingKey;
        this.icon = icon != null ? icon : settingKey;
        this.defaultActive = defaultActive;
        this.defaultSubtitle = defaultSubtitle != null ? defaultSubtitle : "Off";
        this.activeSubtitle = activeSubtitle != null ? activeSubtitle : "On";
        this.supportsLongPress = supportsLongPress;
        this.description = description != null ? description : "";
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("settingKey", settingKey);
        obj.put("label", label);
        obj.put("icon", icon);
        obj.put("defaultActive", defaultActive);
        obj.put("defaultSubtitle", defaultSubtitle);
        obj.put("activeSubtitle", activeSubtitle);
        obj.put("supportsLongPress", supportsLongPress);
        obj.put("description", description);
        return obj;
    }

    public static SystemSettingSlot fromJson(JSONObject obj) throws JSONException {
        if (obj == null) {
            throw new JSONException("SystemSettingSlot JSON is null");
        }
        return new SystemSettingSlot(
                obj.getString("id"),
                obj.getString("settingKey"),
                obj.optString("label", ""),
                obj.optString("icon", ""),
                obj.optBoolean("defaultActive", false),
                obj.optString("defaultSubtitle", "Off"),
                obj.optString("activeSubtitle", "On"),
                obj.optBoolean("supportsLongPress", false),
                obj.optString("description", ""));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SystemSettingSlot)) return false;
        SystemSettingSlot that = (SystemSettingSlot) o;
        return defaultActive == that.defaultActive
                && supportsLongPress == that.supportsLongPress
                && Objects.equals(id, that.id)
                && Objects.equals(settingKey, that.settingKey)
                && Objects.equals(label, that.label)
                && Objects.equals(icon, that.icon)
                && Objects.equals(defaultSubtitle, that.defaultSubtitle)
                && Objects.equals(activeSubtitle, that.activeSubtitle)
                && Objects.equals(description, that.description);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, settingKey, label, icon, defaultActive, defaultSubtitle,
                activeSubtitle, supportsLongPress, description);
    }
}

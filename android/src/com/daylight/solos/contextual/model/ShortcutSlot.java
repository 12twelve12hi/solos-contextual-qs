package com.daylight.solos.contextual.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Objects;

/**
 * Immutable contextual Quick Settings tile envelope matching ContextualTile in
 * spec/contextual-shortcuts.json.
 */
public final class ShortcutSlot {

    public static final String SOURCE_PRESET = "preset";
    public static final String SOURCE_ALTERNATE = "alternate";
    public static final String SOURCE_AI = "ai";

    public final String id;
    public final String label;
    public final String subtitle;
    public final String icon;
    public final String description;
    public final boolean featured;
    public final boolean toggleable;
    public final boolean defaultActive;
    public final String source;
    public final ShimSpec shim;

    public ShortcutSlot(
            String id,
            String label,
            String subtitle,
            String icon,
            String description,
            boolean featured,
            boolean toggleable,
            boolean defaultActive,
            String source,
            ShimSpec shim) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.label = label != null ? label : id;
        this.subtitle = subtitle != null ? subtitle : "";
        this.icon = icon != null ? icon : "sparkles";
        this.description = description != null ? description : "";
        this.featured = featured;
        this.toggleable = toggleable;
        this.defaultActive = defaultActive;
        this.source = source != null && !source.isEmpty() ? source : SOURCE_PRESET;
        this.shim = Objects.requireNonNull(shim, "shim must not be null");
    }

    public ShortcutSlot withShim(ShimSpec updatedShim) {
        return new ShortcutSlot(
                id, label, subtitle, icon, description, featured, toggleable, defaultActive, source, updatedShim);
    }

    public ShortcutSlot withSubtitle(String updatedSubtitle) {
        return new ShortcutSlot(
                id, label, updatedSubtitle, icon, description, featured, toggleable, defaultActive, source, shim);
    }

    public ShortcutSlot withSource(String updatedSource) {
        return new ShortcutSlot(
                id, label, subtitle, icon, description, featured, toggleable, defaultActive, updatedSource, shim);
    }

    public ShortcutSlot withParam(String key, Object value) {
        ShimSpec updated = shim.withParam(key, value);
        String nextSubtitle = subtitle;
        if (ShimSpec.TYPE_LIGHT_RING.equals(updated.type) && "thicknessDp".equals(key)) {
            int dp = updated.getInt("thicknessDp", 36);
            nextSubtitle = "Face fill · " + dp + "dp";
        } else if (ShimSpec.TYPE_OVERLAY_BAR.equals(updated.type) && "durationMinutes".equals(key)) {
            int mins = updated.getInt("durationMinutes", 25);
            nextSubtitle = mins + "m timer";
        }
        return new ShortcutSlot(
                id, label, nextSubtitle, icon, description, featured, toggleable, defaultActive, source, updated);
    }

    public ShortcutSlot withParams(JSONObject overrides) {
        if (overrides == null || overrides.length() == 0) {
            return this;
        }
        ShimSpec updated = shim.withParams(overrides);
        String nextSubtitle = subtitle;
        if (ShimSpec.TYPE_LIGHT_RING.equals(updated.type) && overrides.has("thicknessDp")) {
            int dp = updated.getInt("thicknessDp", 36);
            nextSubtitle = "Face fill · " + dp + "dp";
        }
        return new ShortcutSlot(
                id, label, nextSubtitle, icon, description, featured, toggleable, defaultActive, source, updated);
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("label", label);
        obj.put("subtitle", subtitle);
        obj.put("icon", icon);
        obj.put("description", description);
        obj.put("featured", featured);
        obj.put("toggleable", toggleable);
        obj.put("defaultActive", defaultActive);
        obj.put("source", source);
        obj.put("shim", shim.toJson());
        return obj;
    }

    public static ShortcutSlot fromJson(JSONObject obj) throws JSONException {
        return fromJson(obj, SOURCE_PRESET);
    }

    public static ShortcutSlot fromJson(JSONObject obj, String defaultSource) throws JSONException {
        if (obj == null) {
            throw new JSONException("ShortcutSlot JSON is null");
        }
        String id = obj.getString("id");
        String label = obj.optString("label", id);
        String subtitle = obj.optString("subtitle", "");
        String icon = obj.optString("icon", "sparkles");
        String description = obj.optString("description", "");
        boolean featured = obj.optBoolean("featured", false);
        boolean toggleable = obj.optBoolean("toggleable", true);
        boolean defaultActive = obj.optBoolean("defaultActive", false);
        String source = obj.optString("source", defaultSource != null ? defaultSource : SOURCE_PRESET);
        ShimSpec shim = ShimSpec.fromJson(obj.getJSONObject("shim"));
        return new ShortcutSlot(
                id, label, subtitle, icon, description, featured, toggleable, defaultActive, source, shim);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ShortcutSlot)) return false;
        ShortcutSlot that = (ShortcutSlot) o;
        return featured == that.featured
                && toggleable == that.toggleable
                && defaultActive == that.defaultActive
                && Objects.equals(id, that.id)
                && Objects.equals(label, that.label)
                && Objects.equals(subtitle, that.subtitle)
                && Objects.equals(icon, that.icon)
                && Objects.equals(description, that.description)
                && Objects.equals(source, that.source)
                && Objects.equals(shim, that.shim);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, label, subtitle, icon, description, featured, toggleable, defaultActive, source, shim);
    }

    @Override
    public String toString() {
        return "ShortcutSlot{id='" + id + "', label='" + label + "', shim=" + shim.type + "}";
    }
}

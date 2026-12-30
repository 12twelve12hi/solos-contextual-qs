package com.daylight.solos.contextual.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * Immutable declarative shim specification matching spec/contextual-shortcuts.json.
 * Shared across the Android middleware, overlay engines, ContentProvider IPC, and Web Simulator.
 */
public final class ShimSpec {

    public static final String TYPE_LIGHT_RING = "light_ring";
    public static final String TYPE_OVERLAY_BAR = "overlay_bar";
    public static final String TYPE_FLOATING_DRAWER = "floating_drawer";
    public static final String TYPE_FOCUS_MASK = "focus_mask";
    public static final String TYPE_QUICK_ACTION = "quick_action";
    public static final String TYPE_AUTOMATION = "automation";
    public static final String TYPE_INK_CHECKLIST_MODAL = "ink_checklist_modal";
    public static final String TYPE_MICRO_WIDGET = "micro_widget";

    public static final String SURFACE_OVERLAY_WINDOW = "overlay_window";
    public static final String SURFACE_OVERLAY_PILL = "overlay_pill";
    public static final String SURFACE_OVERLAY_SHEET = "overlay_sheet";
    public static final String SURFACE_ACTION_DISPATCH = "action_dispatch";
    public static final String SURFACE_SERVICE_MACRO = "service_macro";

    public final String type;
    public final String androidSurface;
    public final boolean touchPassthrough;
    private final String configJson;

    public ShimSpec(String type, String androidSurface, boolean touchPassthrough, JSONObject config) {
        this.type = type != null ? type : TYPE_QUICK_ACTION;
        this.androidSurface = androidSurface != null && !androidSurface.isEmpty()
                ? androidSurface
                : defaultSurfaceForType(this.type);
        this.touchPassthrough = touchPassthrough;
        this.configJson = config != null ? config.toString() : "{}";
    }

    public static boolean isValidType(String type) {
        return TYPE_LIGHT_RING.equals(type)
                || TYPE_OVERLAY_BAR.equals(type)
                || TYPE_FLOATING_DRAWER.equals(type)
                || TYPE_FOCUS_MASK.equals(type)
                || TYPE_QUICK_ACTION.equals(type)
                || TYPE_AUTOMATION.equals(type)
                || TYPE_INK_CHECKLIST_MODAL.equals(type)
                || TYPE_MICRO_WIDGET.equals(type);
    }

    public static String defaultSurfaceForType(String type) {
        if (TYPE_LIGHT_RING.equals(type) || TYPE_FOCUS_MASK.equals(type)) {
            return SURFACE_OVERLAY_WINDOW;
        }
        if (TYPE_OVERLAY_BAR.equals(type) || TYPE_MICRO_WIDGET.equals(type)) {
            return SURFACE_OVERLAY_PILL;
        }
        if (TYPE_FLOATING_DRAWER.equals(type) || TYPE_INK_CHECKLIST_MODAL.equals(type)) {
            return SURFACE_OVERLAY_SHEET;
        }
        if (TYPE_AUTOMATION.equals(type)) {
            return SURFACE_SERVICE_MACRO;
        }
        return SURFACE_ACTION_DISPATCH;
    }

    /** Returns a defensive copy of the config JSONObject. */
    public JSONObject getConfig() {
        try {
            return new JSONObject(configJson);
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    public boolean hasParam(String key) {
        return key != null && getConfig().has(key);
    }

    public String getString(String key, String fallback) {
        JSONObject cfg = getConfig();
        if (key == null || !cfg.has(key) || cfg.isNull(key)) {
            return fallback;
        }
        return cfg.optString(key, fallback);
    }

    public int getInt(String key, int fallback) {
        JSONObject cfg = getConfig();
        if (key == null || !cfg.has(key) || cfg.isNull(key)) {
            return fallback;
        }
        Object raw = cfg.opt(key);
        if (raw instanceof Number) {
            return ((Number) raw).intValue();
        }
        try {
            return (int) Math.round(Double.parseDouble(String.valueOf(raw)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public double getDouble(String key, double fallback) {
        JSONObject cfg = getConfig();
        if (key == null || !cfg.has(key) || cfg.isNull(key)) {
            return fallback;
        }
        Object raw = cfg.opt(key);
        if (raw instanceof Number) {
            return ((Number) raw).doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(raw));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public float getFloat(String key, float fallback) {
        return (float) getDouble(key, fallback);
    }

    public boolean getBoolean(String key, boolean fallback) {
        JSONObject cfg = getConfig();
        if (key == null || !cfg.has(key) || cfg.isNull(key)) {
            return fallback;
        }
        Object raw = cfg.opt(key);
        if (raw instanceof Boolean) {
            return (Boolean) raw;
        }
        if (raw instanceof String) {
            String s = ((String) raw).trim().toLowerCase();
            if ("true".equals(s) || "1".equals(s) || "yes".equals(s) || "on".equals(s)) {
                return true;
            }
            if ("false".equals(s) || "0".equals(s) || "no".equals(s) || "off".equals(s)) {
                return false;
            }
        }
        return fallback;
    }

    public JSONObject getJsonObject(String key) {
        if (key == null) return null;
        JSONObject cfg = getConfig();
        return cfg.optJSONObject(key);
    }

    public List<String> getStringList(String key) {
        JSONObject cfg = getConfig();
        JSONArray arr = cfg.optJSONArray(key);
        if (arr == null) {
            return Collections.emptyList();
        }
        List<String> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            String v = arr.optString(i, null);
            if (v != null) {
                out.add(v);
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** Returns a new immutable ShimSpec with a single config key updated. */
    public ShimSpec withParam(String key, Object value) {
        if (key == null || key.isEmpty()) {
            return this;
        }
        JSONObject copy = getConfig();
        try {
            if (value == null) {
                copy.remove(key);
            } else {
                copy.put(key, value);
            }
        } catch (JSONException ignored) {
            return this;
        }
        boolean passthrough = this.touchPassthrough;
        if ("touchPassthrough".equals(key) && value instanceof Boolean) {
            passthrough = (Boolean) value;
        }
        return new ShimSpec(this.type, this.androidSurface, passthrough, copy);
    }

    /** Returns a new immutable ShimSpec with all keys from overrides merged into config. */
    public ShimSpec withParams(JSONObject overrides) {
        if (overrides == null || overrides.length() == 0) {
            return this;
        }
        JSONObject copy = getConfig();
        boolean passthrough = this.touchPassthrough;
        Iterator<String> keys = overrides.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            Object v = overrides.opt(k);
            try {
                if (v == null || v == JSONObject.NULL) {
                    copy.remove(k);
                } else {
                    copy.put(k, v);
                    if ("touchPassthrough".equals(k) && v instanceof Boolean) {
                        passthrough = (Boolean) v;
                    }
                }
            } catch (JSONException ignored) {
            }
        }
        return new ShimSpec(this.type, this.androidSurface, passthrough, copy);
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("type", type);
        obj.put("androidSurface", androidSurface);
        obj.put("touchPassthrough", touchPassthrough);
        obj.put("config", getConfig());
        return obj;
    }

    public static ShimSpec fromJson(JSONObject obj) throws JSONException {
        if (obj == null) {
            throw new JSONException("ShimSpec JSON is null");
        }
        String rawType = obj.getString("type");
        String type = "action_macro".equals(rawType) ? TYPE_AUTOMATION : rawType;
        if (!isValidType(type)) {
            throw new JSONException("Unsupported shim type: " + rawType);
        }
        String surface = obj.optString("androidSurface", defaultSurfaceForType(type));
        boolean defaultPassthrough = TYPE_LIGHT_RING.equals(type)
                || TYPE_QUICK_ACTION.equals(type)
                || TYPE_AUTOMATION.equals(type);
        boolean passthrough = TYPE_INK_CHECKLIST_MODAL.equals(type)
                ? false
                : obj.optBoolean("touchPassthrough", defaultPassthrough);
        JSONObject cfg = obj.optJSONObject("config");
        return new ShimSpec(type, surface, passthrough, cfg != null ? cfg : new JSONObject());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ShimSpec)) return false;
        ShimSpec other = (ShimSpec) o;
        return touchPassthrough == other.touchPassthrough
                && Objects.equals(type, other.type)
                && Objects.equals(androidSurface, other.androidSurface)
                && Objects.equals(configJson, other.configJson);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, androidSurface, touchPassthrough, configJson);
    }

    @Override
    public String toString() {
        return "ShimSpec{type='" + type + "', surface='" + androidSurface
                + "', passthrough=" + touchPassthrough + "}";
    }
}

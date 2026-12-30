package org.json;

import java.util.ArrayList;
import java.util.List;

/**
 * Minimal pure-Java org.json.JSONArray for desktop JVM unit tests (replaces android.jar stubs).
 * Never compiled into the Android APK.
 */
public class JSONArray {

    private final List<Object> list = new ArrayList<>();

    public JSONArray() {}

    public JSONArray(String json) throws JSONException {
        if (json == null) throw new JSONException("Null JSONArray string");
        JSONObject.Parser p = new JSONObject.Parser(json);
        Object v = p.parseValue();
        p.skipWs();
        if (!p.eof()) throw new JSONException("Trailing chars in JSONArray");
        if (!(v instanceof JSONArray)) {
            throw new JSONException("Expected JSONArray");
        }
        this.list.addAll(((JSONArray) v).list);
    }

    public int length() { return list.size(); }

    public JSONArray put(Object value) {
        list.add(value == null ? JSONObject.NULL : value);
        return this;
    }

    public Object opt(int index) {
        return (index >= 0 && index < list.size()) ? list.get(index) : null;
    }

    public Object get(int index) throws JSONException {
        if (index < 0 || index >= list.size()) {
            throw new JSONException("Index " + index + " out of range [0.." + list.size() + ")");
        }
        return list.get(index);
    }

    public JSONObject optJSONObject(int index) {
        Object v = opt(index);
        return v instanceof JSONObject ? (JSONObject) v : null;
    }

    public JSONObject getJSONObject(int index) throws JSONException {
        Object v = opt(index);
        if (v instanceof JSONObject) return (JSONObject) v;
        throw new JSONException("Index " + index + " is not a JSONObject");
    }

    public String optString(int index, String fallback) {
        Object v = opt(index);
        if (v == null || v == JSONObject.NULL) return fallback;
        return String.valueOf(v);
    }

    public String optString(int index) {
        return optString(index, "");
    }

    @Override
    public String toString() {
        return toJsonString(0, 0);
    }

    String toJsonString(int indentStep, int depth) {
        StringBuilder sb = new StringBuilder();
        sb.append('[');
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            if (indentStep > 0) {
                sb.append('\n');
                JSONObject.appendIndent(sb, depth + indentStep);
            }
            sb.append(JSONObject.valueToString(list.get(i), indentStep, depth + indentStep));
        }
        if (!list.isEmpty() && indentStep > 0) {
            sb.append('\n');
            JSONObject.appendIndent(sb, depth);
        }
        sb.append(']');
        return sb.toString();
    }
}

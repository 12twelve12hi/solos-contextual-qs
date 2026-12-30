package org.json;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Minimal pure-Java org.json.JSONObject for desktop JVM unit tests (replaces android.jar stubs).
 * Never compiled into the Android APK.
 */
public class JSONObject {

    public static final Object NULL = new Object() {
        @Override public boolean equals(Object o) { return o == null || o == this; }
        @Override public String toString() { return "null"; }
    };

    private final Map<String, Object> map = new LinkedHashMap<>();

    public JSONObject() {}

    public JSONObject(String json) throws JSONException {
        if (json == null) throw new JSONException("Null JSON string");
        Parser p = new Parser(json);
        Object v = p.parseValue();
        p.skipWs();
        if (!p.eof()) throw new JSONException("Trailing characters in JSON at pos " + p.pos);
        if (!(v instanceof JSONObject)) {
            throw new JSONException("Expected JSONObject, got " + (v == null ? "null" : v.getClass().getSimpleName()));
        }
        this.map.putAll(((JSONObject) v).map);
    }

    public int length() { return map.size(); }
    public boolean has(String key) { return map.containsKey(key); }
    public boolean isNull(String key) {
        Object v = map.get(key);
        return v == null || v == NULL;
    }

    public Iterator<String> keys() { return map.keySet().iterator(); }

    public JSONArray names() {
        if (map.isEmpty()) return null;
        JSONArray arr = new JSONArray();
        for (String k : map.keySet()) arr.put(k);
        return arr;
    }

    public JSONArray getJSONArray(String key) throws JSONException {
        Object v = map.get(key);
        if (v instanceof JSONArray) return (JSONArray) v;
        throw new JSONException("No JSONArray for " + key);
    }

    public Object opt(String key) {
        return key == null ? null : map.get(key);
    }

    public Object remove(String key) {
        return map.remove(key);
    }

    public JSONObject put(String key, Object value) throws JSONException {
        if (key == null) throw new JSONException("Null key");
        if (value == null) {
            map.remove(key);
        } else {
            map.put(key, value);
        }
        return this;
    }

    public JSONObject put(String key, boolean value) throws JSONException { return put(key, Boolean.valueOf(value)); }
    public JSONObject put(String key, int value) throws JSONException { return put(key, Integer.valueOf(value)); }
    public JSONObject put(String key, long value) throws JSONException { return put(key, Long.valueOf(value)); }
    public JSONObject put(String key, double value) throws JSONException { return put(key, Double.valueOf(value)); }

    public String getString(String key) throws JSONException {
        Object v = map.get(key);
        if (v == null || v == NULL) throw new JSONException("No value for " + key);
        return String.valueOf(v);
    }

    public String optString(String key) { return optString(key, ""); }
    public String optString(String key, String fallback) {
        Object v = map.get(key);
        if (v == null || v == NULL) return fallback;
        return String.valueOf(v);
    }

    public int optInt(String key, int fallback) {
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).intValue();
        if (v instanceof String) {
            try { return (int) Math.round(Double.parseDouble((String) v)); } catch (NumberFormatException ignored) {}
        }
        return fallback;
    }

    public long optLong(String key, long fallback) {
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).longValue();
        if (v instanceof String) {
            try { return Long.parseLong((String) v); } catch (NumberFormatException ignored) {}
        }
        return fallback;
    }

    public double optDouble(String key, double fallback) {
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v instanceof String) {
            try { return Double.parseDouble((String) v); } catch (NumberFormatException ignored) {}
        }
        return fallback;
    }

    public boolean optBoolean(String key, boolean fallback) {
        Object v = map.get(key);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof String) {
            if ("true".equalsIgnoreCase((String) v)) return true;
            if ("false".equalsIgnoreCase((String) v)) return false;
        }
        return fallback;
    }

    public JSONObject getJSONObject(String key) throws JSONException {
        Object v = map.get(key);
        if (v instanceof JSONObject) return (JSONObject) v;
        throw new JSONException("Not a JSONObject: " + key);
    }

    public JSONObject optJSONObject(String key) {
        Object v = map.get(key);
        return v instanceof JSONObject ? (JSONObject) v : null;
    }

    public JSONArray optJSONArray(String key) {
        Object v = map.get(key);
        return v instanceof JSONArray ? (JSONArray) v : null;
    }

    @Override
    public String toString() {
        return toJsonString(0, 0);
    }

    public String toString(int indentSpaces) throws JSONException {
        return toJsonString(indentSpaces, 0);
    }

    String toJsonString(int indentStep, int depth) {
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        boolean first = true;
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            if (indentStep > 0) {
                sb.append('\n');
                appendIndent(sb, depth + indentStep);
            }
            sb.append(quote(e.getKey())).append(indentStep > 0 ? ": " : ":");
            sb.append(valueToString(e.getValue(), indentStep, depth + indentStep));
        }
        if (!first && indentStep > 0) {
            sb.append('\n');
            appendIndent(sb, depth);
        }
        sb.append('}');
        return sb.toString();
    }

    static String valueToString(Object v, int indentStep, int depth) {
        if (v == null || v == NULL) return "null";
        if (v instanceof JSONObject) return ((JSONObject) v).toJsonString(indentStep, depth);
        if (v instanceof JSONArray) return ((JSONArray) v).toJsonString(indentStep, depth);
        if (v instanceof Boolean) return v.toString();
        if (v instanceof Number) return v.toString();
        return quote(String.valueOf(v));
    }

    static void appendIndent(StringBuilder sb, int n) {
        for (int i = 0; i < n; i++) sb.append(' ');
    }

    static String quote(String s) {
        StringBuilder sb = new StringBuilder();
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
        return sb.toString();
    }

    static final class Parser {
        final String s;
        int pos = 0;

        Parser(String s) { this.s = s; }

        boolean eof() { return pos >= s.length(); }

        void skipWs() {
            while (!eof()) {
                char c = s.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') pos++;
                else break;
            }
        }

        Object parseValue() throws JSONException {
            skipWs();
            if (eof()) throw new JSONException("Unexpected EOF");
            char c = s.charAt(pos);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't' && s.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
            if (c == 'f' && s.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
            if (c == 'n' && s.startsWith("null", pos)) { pos += 4; return NULL; }
            if (c == '-' || (c >= '0' && c <= '9')) return parseNumber();
            throw new JSONException("Unexpected char '" + c + "' at pos " + pos);
        }

        JSONObject parseObject() throws JSONException {
            JSONObject obj = new JSONObject();
            pos++; // '{'
            skipWs();
            if (!eof() && s.charAt(pos) == '}') { pos++; return obj; }
            while (true) {
                skipWs();
                if (eof() || s.charAt(pos) != '"') throw new JSONException("Expected key at pos " + pos);
                String key = parseString();
                skipWs();
                if (eof() || s.charAt(pos) != ':') throw new JSONException("Expected ':' at pos " + pos);
                pos++;
                Object val = parseValue();
                obj.map.put(key, val);
                skipWs();
                if (eof()) throw new JSONException("Unterminated object");
                char sep = s.charAt(pos++);
                if (sep == '}') return obj;
                if (sep != ',') throw new JSONException("Expected ',' or '}' at pos " + (pos - 1));
            }
        }

        JSONArray parseArray() throws JSONException {
            JSONArray arr = new JSONArray();
            pos++; // '['
            skipWs();
            if (!eof() && s.charAt(pos) == ']') { pos++; return arr; }
            while (true) {
                arr.put(parseValue());
                skipWs();
                if (eof()) throw new JSONException("Unterminated array");
                char sep = s.charAt(pos++);
                if (sep == ']') return arr;
                if (sep != ',') throw new JSONException("Expected ',' or ']' at pos " + (pos - 1));
            }
        }

        String parseString() throws JSONException {
            pos++; // '"'
            StringBuilder sb = new StringBuilder();
            while (!eof()) {
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (eof()) throw new JSONException("Unterminated escape");
                    char e = s.charAt(pos++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 > s.length()) throw new JSONException("Bad unicode escape");
                            String hex = s.substring(pos, pos + 4);
                            pos += 4;
                            sb.append((char) Integer.parseInt(hex, 16));
                            break;
                        default: sb.append(e);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new JSONException("Unterminated string");
        }

        Number parseNumber() throws JSONException {
            int start = pos;
            if (s.charAt(pos) == '-') pos++;
            while (!eof() && Character.isDigit(s.charAt(pos))) pos++;
            boolean isFloat = false;
            if (!eof() && s.charAt(pos) == '.') {
                isFloat = true;
                pos++;
                while (!eof() && Character.isDigit(s.charAt(pos))) pos++;
            }
            if (!eof() && (s.charAt(pos) == 'e' || s.charAt(pos) == 'E')) {
                isFloat = true;
                pos++;
                if (!eof() && (s.charAt(pos) == '+' || s.charAt(pos) == '-')) pos++;
                while (!eof() && Character.isDigit(s.charAt(pos))) pos++;
            }
            String num = s.substring(start, pos);
            try {
                if (isFloat) return Double.parseDouble(num);
                long l = Long.parseLong(num);
                if (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) return (int) l;
                return l;
            } catch (NumberFormatException e) {
                throw new JSONException("Invalid number: " + num, e);
            }
        }
    }
}

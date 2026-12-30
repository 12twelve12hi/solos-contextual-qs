package com.daylight.solos.contextual.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable per-app contextual Quick Settings profile containing effective Page-1 slots,
 * baseline defaults, swap-in alternates, Page-2 custom AI shims, and inspiration chips.
 */
public final class AppContextualProfile {

    public static final int SLOT_COUNT = 6;

    public final String id;
    public final String name;
    public final String packageName;
    public final String category;
    public final String icon;
    public final String accentTag;
    public final List<String> aiPromptChips;
    public final List<ShortcutSlot> activeSlots;
    public final List<ShortcutSlot> defaults;
    public final List<ShortcutSlot> alternates;
    public final List<ShortcutSlot> customAiShims;
    public final boolean isFallback;

    public AppContextualProfile(
            String id,
            String name,
            String packageName,
            String category,
            String icon,
            String accentTag,
            List<String> aiPromptChips,
            List<ShortcutSlot> activeSlots,
            List<ShortcutSlot> defaults,
            List<ShortcutSlot> alternates,
            List<ShortcutSlot> customAiShims,
            boolean isFallback) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.name = name != null ? name : id;
        this.packageName = packageName != null ? packageName : "";
        this.category = category != null ? category : "App";
        this.icon = icon != null ? icon : "sparkles";
        this.accentTag = accentTag != null ? accentTag : this.name;
        this.aiPromptChips = Collections.unmodifiableList(
                aiPromptChips != null ? new ArrayList<>(aiPromptChips) : new ArrayList<>());
        this.defaults = Collections.unmodifiableList(
                defaults != null ? new ArrayList<>(defaults) : new ArrayList<>());
        this.activeSlots = Collections.unmodifiableList(
                activeSlots != null && !activeSlots.isEmpty()
                        ? new ArrayList<>(activeSlots)
                        : new ArrayList<>(this.defaults));
        this.alternates = Collections.unmodifiableList(
                alternates != null ? new ArrayList<>(alternates) : new ArrayList<>());
        this.customAiShims = Collections.unmodifiableList(
                customAiShims != null ? new ArrayList<>(customAiShims) : new ArrayList<>());
        this.isFallback = isFallback;
    }

    /** Finds a slot by id across active Page-1 slots, Page-2 custom AI shims, alternates, and defaults. */
    public ShortcutSlot findSlotById(String slotId) {
        if (slotId == null) return null;
        for (ShortcutSlot s : activeSlots) {
            if (slotId.equals(s.id)) return s;
        }
        for (ShortcutSlot s : customAiShims) {
            if (slotId.equals(s.id)) return s;
        }
        for (ShortcutSlot s : alternates) {
            if (slotId.equals(s.id)) return s;
        }
        for (ShortcutSlot s : defaults) {
            if (slotId.equals(s.id)) return s;
        }
        return null;
    }

    /** Returns all swap-in candidates (alternates + custom AI shims + baseline defaults) deduplicated by id. */
    public List<ShortcutSlot> getSwapLibrary() {
        Map<String, ShortcutSlot> byId = new LinkedHashMap<>();
        for (ShortcutSlot s : alternates) byId.put(s.id, s);
        for (ShortcutSlot s : customAiShims) byId.put(s.id, s);
        for (ShortcutSlot s : defaults) {
            if (!byId.containsKey(s.id)) {
                byId.put(s.id, s);
            }
        }
        return Collections.unmodifiableList(new ArrayList<>(byId.values()));
    }

    public AppContextualProfile withActiveSlots(List<ShortcutSlot> updatedSlots) {
        return new AppContextualProfile(
                id, name, packageName, category, icon, accentTag, aiPromptChips,
                updatedSlots, defaults, alternates, customAiShims, isFallback);
    }

    public AppContextualProfile withCustomAiShims(List<ShortcutSlot> updatedCustom) {
        return new AppContextualProfile(
                id, name, packageName, category, icon, accentTag, aiPromptChips,
                activeSlots, defaults, alternates, updatedCustom, isFallback);
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("name", name);
        obj.put("packageName", packageName);
        obj.put("category", category);
        obj.put("icon", icon);
        obj.put("accentTag", accentTag);
        obj.put("isFallback", isFallback);

        JSONArray chipsArr = new JSONArray();
        for (String chip : aiPromptChips) chipsArr.put(chip);
        obj.put("aiPromptChips", chipsArr);

        JSONArray activeArr = new JSONArray();
        for (ShortcutSlot s : activeSlots) activeArr.put(s.toJson());
        obj.put("activeSlots", activeArr);

        JSONArray defaultsArr = new JSONArray();
        for (ShortcutSlot s : defaults) defaultsArr.put(s.toJson());
        obj.put("defaults", defaultsArr);

        JSONArray altsArr = new JSONArray();
        for (ShortcutSlot s : alternates) altsArr.put(s.toJson());
        obj.put("alternates", altsArr);

        JSONArray customArr = new JSONArray();
        for (ShortcutSlot s : customAiShims) customArr.put(s.toJson());
        obj.put("customAiShims", customArr);

        return obj;
    }

    public static AppContextualProfile fromJson(JSONObject obj) throws JSONException {
        if (obj == null) {
            throw new JSONException("AppContextualProfile JSON is null");
        }
        String id = obj.getString("id");
        String name = obj.optString("name", id);
        String packageName = obj.optString("packageName", "");
        String category = obj.optString("category", "App");
        String icon = obj.optString("icon", "sparkles");
        String accentTag = obj.optString("accentTag", name);
        boolean isFallback = obj.optBoolean("isFallback", false);

        List<String> chips = new ArrayList<>();
        JSONArray chipsArr = obj.optJSONArray("aiPromptChips");
        if (chipsArr != null) {
            for (int i = 0; i < chipsArr.length(); i++) {
                chips.add(chipsArr.optString(i, ""));
            }
        }

        List<ShortcutSlot> defaults = parseSlotList(obj.optJSONArray("defaults"), ShortcutSlot.SOURCE_PRESET);
        List<ShortcutSlot> alternates = parseSlotList(obj.optJSONArray("alternates"), ShortcutSlot.SOURCE_ALTERNATE);
        List<ShortcutSlot> custom = parseSlotList(obj.optJSONArray("customAiShims"), ShortcutSlot.SOURCE_AI);
        JSONArray activeArr = obj.optJSONArray("activeSlots");
        List<ShortcutSlot> active = activeArr != null
                ? parseSlotList(activeArr, ShortcutSlot.SOURCE_PRESET)
                : new ArrayList<>(defaults);

        return new AppContextualProfile(
                id, name, packageName, category, icon, accentTag,
                chips, active, defaults, alternates, custom, isFallback);
    }

    private static List<ShortcutSlot> parseSlotList(JSONArray arr, String defaultSource) throws JSONException {
        List<ShortcutSlot> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject item = arr.optJSONObject(i);
            if (item != null) {
                out.add(ShortcutSlot.fromJson(item, defaultSource));
            }
        }
        return out;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AppContextualProfile)) return false;
        AppContextualProfile that = (AppContextualProfile) o;
        return isFallback == that.isFallback
                && Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && Objects.equals(packageName, that.packageName)
                && Objects.equals(category, that.category)
                && Objects.equals(icon, that.icon)
                && Objects.equals(accentTag, that.accentTag)
                && Objects.equals(aiPromptChips, that.aiPromptChips)
                && Objects.equals(activeSlots, that.activeSlots)
                && Objects.equals(defaults, that.defaults)
                && Objects.equals(alternates, that.alternates)
                && Objects.equals(customAiShims, that.customAiShims);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, packageName, category, icon, accentTag,
                aiPromptChips, activeSlots, defaults, alternates, customAiShims, isFallback);
    }

    @Override
    public String toString() {
        return "AppContextualProfile{id='" + id + "', pkg='" + packageName
                + "', slots=" + activeSlots.size() + ", custom=" + customAiShims.size() + "}";
    }
}

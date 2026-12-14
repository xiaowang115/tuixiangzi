package com.woodbox.tuixiangzi;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/** SharedPreferences-backed library for the player's own levels. */
final class CustomStore {
    private static final String FILE = "woodbox_custom_levels";
    private final SharedPreferences prefs;
    final List<CustomLevel> list = new ArrayList<>();
    private int nextId = 1;

    CustomStore(Context context) {
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        load();
    }

    private void load() {
        nextId = Math.max(1, prefs.getInt("next_id", 1));
        String raw = prefs.getString("levels", "");
        if (raw == null || raw.isEmpty()) return;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                try {
                    CustomLevel c = CustomLevel.fromJson(arr.getJSONObject(i));
                    list.add(c);
                    nextId = Math.max(nextId, c.id + 1);
                } catch (Exception ignored) {
                }
            }
        } catch (Exception ignored) {
            list.clear();
        }
    }

    private void persist() {
        try {
            JSONArray arr = new JSONArray();
            for (CustomLevel c : list) arr.put(c.toJson());
            prefs.edit().putString("levels", arr.toString()).putInt("next_id", nextId).apply();
        } catch (Exception ignored) {
        }
    }

    int nextNumber() {
        return nextId;
    }

    CustomLevel find(int id) {
        for (CustomLevel c : list) {
            if (c.id == id) return c;
        }
        return null;
    }

    CustomLevel add(String name, String[] map) {
        CustomLevel c = new CustomLevel(nextId++, name, map);
        list.add(c);
        persist();
        return c;
    }

    void update(int id, String name, String[] map) {
        CustomLevel c = find(id);
        if (c == null) return;
        c.setContent(name, map);
        persist();
    }

    void delete(int id) {
        CustomLevel c = find(id);
        if (c == null) return;
        list.remove(c);
        persist();
    }

    boolean recordWin(int id, int moves, int pushes) {
        CustomLevel c = find(id);
        if (c == null) return false;
        if (c.bestMoves == 0 || moves < c.bestMoves) {
            c.bestMoves = moves;
            c.bestPushes = pushes;
            persist();
            return true;
        }
        return false;
    }
}

package com.woodbox.tuixiangzi;

import org.json.JSONArray;
import org.json.JSONObject;

/** A player-made board stored locally. */
final class CustomLevel {
    final int id;
    String name;
    String[] map;
    int cols;
    int height;
    int boxCount;
    int bestMoves;
    int bestPushes;

    CustomLevel(int id, String name, String[] map) {
        this.id = id;
        setContent(name, map);
    }

    void setContent(String newName, String[] newMap) {
        this.name = newName;
        this.map = newMap.clone();
        this.height = map.length;
        int maxCols = 0;
        int boxes = 0;
        for (String line : map) {
            maxCols = Math.max(maxCols, line.length());
            for (int i = 0; i < line.length(); i++) {
                char ch = line.charAt(i);
                if (ch == '$' || ch == '*') boxes++;
            }
        }
        this.cols = maxCols;
        this.boxCount = boxes;
    }

    Level toLevel() {
        return Level.fromCustom(name, map);
    }

    JSONObject toJson() throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        JSONArray rows = new JSONArray();
        for (String line : map) rows.put(line);
        o.put("map", rows);
        o.put("bestMoves", bestMoves);
        o.put("bestPushes", bestPushes);
        return o;
    }

    static CustomLevel fromJson(JSONObject o) throws Exception {
        JSONArray rows = o.getJSONArray("map");
        String[] map = new String[rows.length()];
        for (int i = 0; i < map.length; i++) map[i] = rows.getString(i);
        CustomLevel c = new CustomLevel(o.getInt("id"), o.getString("name"), map);
        c.bestMoves = o.optInt("bestMoves", 0);
        c.bestPushes = o.optInt("bestPushes", 0);
        return c;
    }
}

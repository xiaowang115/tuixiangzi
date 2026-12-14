package com.woodbox.tuixiangzi;

import org.json.JSONArray;
import org.json.JSONObject;

/** Immutable definition of one hand-picked, solver-verified Sokoban board. */
final class Level {
    final int index;
    final int chapter;
    final String name;
    final int cols;
    final int rows;
    final int parMoves;
    final int parPushes;
    final boolean[][] wall;
    final boolean[][] goal;
    final int[] startBoxR;
    final int[] startBoxC;
    final int startPlayerR;
    final int startPlayerC;

    Level(int index, JSONObject o) throws Exception {
        this(index, o.getString("name"), o.getInt("chapter"), jsonToStrings(o.getJSONArray("map")),
                o.getInt("parMoves"), o.getInt("parPushes"));
    }

    static Level fromCustom(String name, String[] map) {
        return new Level(-1, name, 0, map, 0, 0);
    }

    private static String[] jsonToStrings(JSONArray a) throws Exception {
        String[] result = new String[a.length()];
        for (int i = 0; i < result.length; i++) result[i] = a.getString(i);
        return result;
    }

    private Level(int index, String name, int chapter, String[] map, int parMoves, int parPushes) {
        this.index = index;
        this.chapter = chapter;
        this.name = name;
        this.parMoves = parMoves;
        this.parPushes = parPushes;
        this.rows = map.length;
        int maxCols = 0;
        for (int r = 0; r < rows; r++) {
            maxCols = Math.max(maxCols, map[r].length());
        }
        this.cols = maxCols;
        this.wall = new boolean[rows][cols];
        this.goal = new boolean[rows][cols];
        int[] br = new int[rows * cols];
        int[] bc = new int[rows * cols];
        int boxCount = 0;
        int sr = 0, sc = 0;
        for (int r = 0; r < rows; r++) {
            String line = map[r];
            for (int c = 0; c < cols; c++) {
                char ch = c < line.length() ? line.charAt(c) : ' ';
                if (ch == '#') {
                    wall[r][c] = true;
                    continue;
                }
                if (ch == '.' || ch == '*' || ch == '+') {
                    goal[r][c] = true;
                }
                if (ch == '$' || ch == '*') {
                    br[boxCount] = r;
                    bc[boxCount] = c;
                    boxCount++;
                }
                if (ch == '@' || ch == '+') {
                    sr = r;
                    sc = c;
                }
            }
        }
        this.startBoxR = new int[boxCount];
        this.startBoxC = new int[boxCount];
        System.arraycopy(br, 0, startBoxR, 0, boxCount);
        System.arraycopy(bc, 0, startBoxC, 0, boxCount);
        this.startPlayerR = sr;
        this.startPlayerC = sc;
    }
}

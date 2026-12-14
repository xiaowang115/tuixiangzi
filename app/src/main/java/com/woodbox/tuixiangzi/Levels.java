package com.woodbox.tuixiangzi;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Loads the bundled level pack; no network access is ever needed. */
final class Levels {
    final List<Level> list = new ArrayList<>();
    final String[] chapterTitles;
    final String[] chapterTags;

    private Levels(JSONObject root) throws Exception {
        JSONArray chapters = root.getJSONArray("chapters");
        chapterTitles = new String[chapters.length()];
        chapterTags = new String[chapters.length()];
        for (int i = 0; i < chapters.length(); i++) {
            JSONObject ch = chapters.getJSONObject(i);
            chapterTitles[i] = ch.getString("title");
            chapterTags[i] = ch.getString("tag");
        }
        JSONArray levels = root.getJSONArray("levels");
        for (int i = 0; i < levels.length(); i++) {
            list.add(new Level(i, levels.getJSONObject(i)));
        }
    }

    static Levels load(Context context) {
        try {
            InputStream in = context.getAssets().open("levels.json");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) >= 0) {
                out.write(buffer, 0, read);
            }
            in.close();
            String json = new String(out.toByteArray(), StandardCharsets.UTF_8);
            return new Levels(new JSONObject(json));
        } catch (Exception e) {
            throw new IllegalStateException("Unable to load bundled levels", e);
        }
    }
}

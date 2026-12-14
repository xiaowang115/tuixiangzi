package com.woodbox.tuixiangzi;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

/** Tiny synthesized wood-and-bell foley for tactile feedback. Fails silently if audio is unavailable. */
final class SoundFx {
    private static final int STEP = 0;
    private static final int PUSH = 1;
    private static final int BLOCKED = 2;
    private static final int PLACE = 3;
    private static final int UNDO = 4;
    private static final int CLICK = 5;
    private static final int RESET = 6;
    private static final int WIN = 7;

    private final SoundPool pool;
    private final int[] ids = new int[8];
    private boolean enabled = true;

    SoundFx(Context context) {
        SoundPool created = null;
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            created = new SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build();
            ids[STEP] = created.load(context, R.raw.step, 1);
            ids[PUSH] = created.load(context, R.raw.push, 1);
            ids[BLOCKED] = created.load(context, R.raw.blocked, 1);
            ids[PLACE] = created.load(context, R.raw.place, 1);
            ids[UNDO] = created.load(context, R.raw.undo, 1);
            ids[CLICK] = created.load(context, R.raw.click, 1);
            ids[RESET] = created.load(context, R.raw.reset, 1);
            ids[WIN] = created.load(context, R.raw.win, 1);
        } catch (Throwable ignored) {
            created = null;
        }
        pool = created;
    }

    void setEnabled(boolean value) {
        enabled = value;
    }

    private void play(int which, float volume, float rate) {
        if (!enabled || pool == null || ids[which] == 0) return;
        try {
            pool.play(ids[which], volume, volume, 1, 0, rate);
        } catch (Throwable ignored) {
        }
    }

    void step() { play(STEP, 0.25f, 0.97f + (float) Math.random() * 0.07f); }
    void push() { play(PUSH, 0.34f, 0.96f + (float) Math.random() * 0.08f); }
    void blocked() { play(BLOCKED, 0.28f, 1f); }
    void place() { play(PLACE, 0.42f, 1f); }
    void undo() { play(UNDO, 0.28f, 1f); }
    void click() { play(CLICK, 0.30f, 1f); }
    void reset() { play(RESET, 0.33f, 1f); }
    void win() { play(WIN, 0.55f, 1f); }

    void release() {
        if (pool != null) {
            try {
                pool.release();
            } catch (Throwable ignored) {
            }
        }
    }
}

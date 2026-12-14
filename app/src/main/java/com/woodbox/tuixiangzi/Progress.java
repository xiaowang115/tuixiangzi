package com.woodbox.tuixiangzi;

import android.content.Context;
import android.content.SharedPreferences;

/** Local-only progress, ratings and preferences. */
final class Progress {
    private static final String FILE = "woodbox_progress";
    private final SharedPreferences prefs;
    private final int count;

    static final class WinOutcome {
        final boolean newRecord;
        final int stars;
        final int storedStars;
        final int previousBest;
        final int bestNow;

        WinOutcome(boolean newRecord, int stars, int storedStars, int previousBest, int bestNow) {
            this.newRecord = newRecord;
            this.stars = stars;
            this.storedStars = storedStars;
            this.previousBest = previousBest;
            this.bestNow = bestNow;
        }
    }

    Progress(Context context, int count) {
        this.prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        this.count = count;
        // Older builds shipped 24 levels and did not store the pack size. If a
        // returning player had reached the old final level, open the first level
        // of the newly added pack instead of silently locking everything new.
        int known = prefs.getInt("known_total", 24);
        if (known != count) {
            int unlocked = Math.max(0, Math.min(count - 1, prefs.getInt("unlocked", 0)));
            if (count > known && unlocked >= known - 1) {
                unlocked = Math.min(count - 1, known);
                prefs.edit().putInt("unlocked", unlocked).apply();
            }
            prefs.edit().putInt("known_total", count).apply();
        }
    }

    boolean soundOn() {
        return prefs.getBoolean("sound", true);
    }

    void setSoundOn(boolean on) {
        prefs.edit().putBoolean("sound", on).apply();
    }

    int unlocked() {
        return Math.max(0, Math.min(count - 1, prefs.getInt("unlocked", 0)));
    }

    int bestMoves(int index) {
        return prefs.getInt("best_moves_" + index, 0);
    }

    int bestPushes(int index) {
        return prefs.getInt("best_pushes_" + index, 0);
    }

    int bestStars(int index) {
        return prefs.getInt("best_stars_" + index, 0);
    }

    boolean completed(int index) {
        return bestMoves(index) > 0;
    }

    int completedCount() {
        int done = 0;
        for (int i = 0; i < count; i++) {
            if (completed(i)) done++;
        }
        return done;
    }

    int totalStars() {
        int stars = 0;
        for (int i = 0; i < count; i++) {
            stars += bestStars(i);
        }
        return stars;
    }

    int continueLevel() {
        int limit = unlocked();
        for (int i = 0; i <= limit; i++) {
            if (!completed(i)) return i;
        }
        return limit;
    }

    static int twoStarMoves(int parMoves) {
        return (parMoves * 140 + 99) / 100;
    }

    static int starsForMoves(int moves, int parMoves) {
        if (moves <= parMoves) return 3;
        if (moves <= twoStarMoves(parMoves)) return 2;
        return 1;
    }

    WinOutcome recordWin(int index, int moves, int pushes, int parMoves) {
        int previousBest = bestMoves(index);
        int previousStars = bestStars(index);
        boolean newRecord = previousBest == 0 || moves < previousBest;
        int attemptStars = starsForMoves(moves, parMoves);
        int storedStars = Math.max(previousStars, attemptStars);
        int bestNow = newRecord ? moves : previousBest;
        SharedPreferences.Editor editor = prefs.edit();
        if (newRecord) {
            editor.putInt("best_moves_" + index, moves);
            editor.putInt("best_pushes_" + index, pushes);
        }
        if (storedStars > previousStars) {
            editor.putInt("best_stars_" + index, storedStars);
        }
        int unlocked = unlocked();
        if (index + 1 < count && index + 1 > unlocked) {
            editor.putInt("unlocked", index + 1);
        }
        editor.apply();
        return new WinOutcome(newRecord, attemptStars, storedStars, previousBest, bestNow);
    }
}

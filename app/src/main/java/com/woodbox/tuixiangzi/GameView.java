package com.woodbox.tuixiangzi;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputFilter;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.OverScroller;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static com.woodbox.tuixiangzi.Art.*;

/**
 * 木匣记 · 推箱子 — a complete tiny game in one custom-drawn view.
 *
 * Screens: illustrated home, scrollable chapter select, the board itself, and a
 * player-made-level library with a paint-style editor.
 * Interaction: horizontal/vertical swipe on the board (keyboard arrows also work).
 */
public final class GameView extends View {
    private static final int SCREEN_MENU = 0;
    private static final int SCREEN_LEVELS = 1;
    private static final int SCREEN_GAME = 2;
    private static final int SCREEN_CUSTOM_LIST = 3;
    private static final int SCREEN_EDITOR = 4;

    private static final int DIR_U = 0;
    private static final int DIR_L = 1;
    private static final int DIR_D = 2;
    private static final int DIR_R = 3;
    private static final int[] DR = {-1, 0, 1, 0};
    private static final int[] DC = {0, -1, 0, 1};

    private static final long MOVE_MS = 112L;
    private static final long BUMP_MS = 185L;
    private static final long BOARD_IN_MS = 230L;
    private static final long PENDING_WIN_MS = 310L;

    private static final int HOT_SOUND = 1;
    private static final int HOT_BACK = 2;
    private static final int HOT_PRIMARY = 3;
    private static final int HOT_SECONDARY = 4;
    private static final int HOT_UNDO = 6;
    private static final int HOT_RESET = 7;
    private static final int HOT_WIN_PRIMARY = 8;
    private static final int HOT_WIN_SECONDARY = 9;
    private static final int HOT_LEVEL = 10;
    private static final int HOT_CUSTOM = 11;
    private static final int HOT_CUSTOM_NEW = 12;
    private static final int HOT_CUSTOM_PLAY = 13;
    private static final int HOT_CUSTOM_EDIT = 14;
    private static final int HOT_CUSTOM_DELETE = 15;
    private static final int HOT_EDITOR_TOOL = 16;
    private static final int HOT_EDITOR_SAVE = 17;
    private static final int HOT_EDITOR_CLEAR = 18;
    private static final int HOT_EDITOR_PLAY = 19;

    private static final int CELL_WALL = 1;
    private static final int CELL_TARGET = 2;
    private static final int CELL_BOX = 4;
    private static final int CELL_PLAYER = 8;

    private static final int EMPTY_STAR_COLOR = 0xFF9B8462;
    private static final String[] TOOL_NAMES = {"地面", "高墙", "目标", "木箱", "玩家"};

    private static final class Hot {
        final int kind;
        final int index;
        final int dir;
        final float l, t, r, b;
        final boolean enabled;

        Hot(int kind, int index, int dir, float l, float t, float r, float b, boolean enabled) {
            this.kind = kind;
            this.index = index;
            this.dir = dir;
            this.l = l;
            this.t = t;
            this.r = r;
            this.b = b;
            this.enabled = enabled;
        }

        boolean contains(float x, float y) {
            return x >= l && x <= r && y >= t && y <= b;
        }
    }

    private static final class Box {
        int r, c;
        float fromR, fromC;
        long animStart;

        Box(int r, int c, long animStart) {
            this.r = r;
            this.c = c;
            this.fromR = r;
            this.fromC = c;
            this.animStart = animStart;
        }
    }

    private static final class Undo {
        int oldPr, oldPc, oldFacing;
        int boxIdx = -1;
        int oldBoxR, oldBoxC, newBoxR, newBoxC;
    }

    private static final class Particle {
        float x0;
        float delay;
        float speed;
        float sway;
        float freq;
        float phase;
        float rot0;
        float rotSpeed;
        float size;
        int color;
        int shape;
    }

    private final Activity activity;
    private final SoundFx sounds;
    private final Levels data;
    private final List<Level> levels;
    private final Progress progress;
    private final CustomStore customStore;
    private final Art a;
    private final int total;
    private final Random rnd = new Random();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final OverScroller scroller;
    private final VelocityTracker velocity;
    private final ArrayList<Hot> hits = new ArrayList<>();
    private final ArrayList<Undo> undoStack = new ArrayList<>();
    private final ArrayList<Particle> particles = new ArrayList<>();
    private final Paint tempPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Bitmap bg;
    private int viewW, viewH;
    private int safeL, safeT, safeR, safeB;

    private int screen = SCREEN_MENU;
    private boolean soundOn;

    private String toastText;
    private long toastUntil;

    // --- current level / board -------------------------------------------------
    private int levelIndex;
    private boolean[][] wall;
    private boolean[][] goal;
    private int cols, rows;
    private Box[] boxes;
    private int playerR, playerC, facing = DIR_D;
    private float pxFrom, pyFrom;
    private long pAnimStart = -100000L;
    private int moves, pushes;
    private boolean won;
    private long pendingWinAt;
    private long winStart;
    private Progress.WinOutcome winOutcome;
    private int winAttemptMoves, winAttemptPushes;
    private long bumpStart;
    private int bumpDir;
    private long lastBlockedSound;
    private long boardInStart;
    private Level currentLevel;
    private boolean customPlay;
    private int playingCustomId = -1;
    private boolean customNewRecord;
    private int customPrevBest;
    private int customBest;

    // Board geometry, valid during the game screen's draw/touch pass.
    private float boardFrameL, boardFrameT, boardFrameR, boardFrameB;
    private float boardGridL, boardGridT, boardCell;

    // Game action geometry, valid during the game screen.
    private float actionTop, actionH;
    private float undoBtnL, undoBtnR, resetBtnL, resetBtnR;

    // --- player-made level editor ---------------------------------------------
    private int edCols = 9, edRows = 9;
    private int[][] edCells;
    private int edTool = 0;
    private int edCustomId = 0;
    private String edName = "";
    private boolean edDirty;
    private boolean edPainting;
    private int edLastCell = -1;
    private float edFrameL, edFrameT, edFrameR, edFrameB;
    private float edGridL, edGridT, edCell;

    // --- touch state -----------------------------------------------------------
    private Hot pressedHot;
    private float downX, downY;
    private boolean movedOff;
    private boolean swipeDone;
    private final Runnable toastDismiss = new Runnable() {
        @Override
        public void run() {
            invalidate();
        }
    };

    // --- level list ------------------------------------------------------------
    private float levelsScrollY;
    private float levelsMaxScroll;
    private float levelsListTop, levelsListBottom;
    private boolean scrollToCurrent = true;
    private boolean levelsScrollTracking;
    private boolean levelsScrollMoved;
    private float levelsTouchDownY;
    private float levelsTouchDownScroll;

    // --- card grid geometry kept from the last levels draw --------------------
    private float lastLevelsContentW;
    private float lastLevelsLeft;
    private float lastLevelsCardW;
    private float lastLevelsCardH;
    private float lastLevelsSectionH;
    private float lastLevelsHeaderH;
    private float lastLevelsRowGap;

    public GameView(Activity activity, SoundFx sounds) {
        super(activity);
        this.activity = activity;
        this.sounds = sounds;
        this.a = new Art(activity);
        this.data = Levels.load(activity);
        this.levels = data.list;
        this.total = levels.size();
        this.progress = new Progress(activity, total);
        this.customStore = new CustomStore(activity);
        this.soundOn = progress.soundOn();
        this.sounds.setEnabled(soundOn);
        this.scroller = new OverScroller(activity);
        this.scroller.setFriction(ViewConfiguration.getScrollFriction() * 1.25f);
        this.velocity = VelocityTracker.obtain();
        setFocusable(true);
        setFocusableInTouchMode(true);
        setClickable(true);
        setContentDescription("推箱子 · 木匣记");
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    // ---------------------------------------------------------------------------
    //  Public lifecycle / system integration
    // ---------------------------------------------------------------------------

    public void setSafeInsets(int l, int t, int r, int b) {
        if (safeL == l && safeT == t && safeR == r && safeB == b) return;
        safeL = l;
        safeT = t;
        safeR = r;
        safeB = b;
        if (screen == SCREEN_LEVELS) scrollToCurrent = true;
        invalidate();
    }

    /** @return true when consumed (moved to a parent screen); false closes the activity. */
    boolean handleBack() {
        if (screen == SCREEN_GAME) {
            if (customPlay) enterCustomList();
            else enterLevels();
            return true;
        }
        if (screen == SCREEN_LEVELS || screen == SCREEN_CUSTOM_LIST) {
            enterMenu();
            return true;
        }
        if (screen == SCREEN_EDITOR) {
            requestExitEditor();
            return true;
        }
        return false;
    }

    boolean handleKeyDown(int keyCode) {
        if (keyCode == android.view.KeyEvent.KEYCODE_M) {
            toggleSound();
            return true;
        }
        if (screen == SCREEN_GAME) {
            switch (keyCode) {
                case android.view.KeyEvent.KEYCODE_DPAD_UP:
                case android.view.KeyEvent.KEYCODE_W:
                    doMove(DIR_U, true);
                    return true;
                case android.view.KeyEvent.KEYCODE_DPAD_LEFT:
                case android.view.KeyEvent.KEYCODE_A:
                    doMove(DIR_L, true);
                    return true;
                case android.view.KeyEvent.KEYCODE_DPAD_DOWN:
                case android.view.KeyEvent.KEYCODE_S:
                    doMove(DIR_D, true);
                    return true;
                case android.view.KeyEvent.KEYCODE_DPAD_RIGHT:
                case android.view.KeyEvent.KEYCODE_D:
                    doMove(DIR_R, true);
                    return true;
                case android.view.KeyEvent.KEYCODE_Z:
                case android.view.KeyEvent.KEYCODE_U:
                    doUndo();
                    return true;
                case android.view.KeyEvent.KEYCODE_R:
                    doReset(true);
                    return true;
                case android.view.KeyEvent.KEYCODE_ENTER:
                case android.view.KeyEvent.KEYCODE_DPAD_CENTER:
                case android.view.KeyEvent.KEYCODE_SPACE:
                    if (won) winPrimaryAction();
                    return true;
                default:
                    return false;
            }
        }
        if (screen == SCREEN_MENU
                && (keyCode == android.view.KeyEvent.KEYCODE_ENTER
                || keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == android.view.KeyEvent.KEYCODE_SPACE)) {
            menuPrimaryAction();
            return true;
        }
        if (screen == SCREEN_LEVELS || screen == SCREEN_CUSTOM_LIST) {
            if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN) {
                scroller.forceFinished(true);
                levelsScrollY = clamp(levelsScrollY + a.dp(140f), 0f, levelsMaxScroll);
                invalidate();
                return true;
            }
            if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP) {
                scroller.forceFinished(true);
                levelsScrollY = clamp(levelsScrollY - a.dp(140f), 0f, levelsMaxScroll);
                invalidate();
                return true;
            }
        }
        return false;
    }

    void dispose() {
        handler.removeCallbacksAndMessages(null);
        try {
            velocity.recycle();
        } catch (Throwable ignored) {
        }
        if (bg != null && !bg.isRecycled()) bg.recycle();
        bg = null;
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        viewW = w;
        viewH = h;
        rebuildBackground();
        if (screen == SCREEN_LEVELS) scrollToCurrent = true;
    }

    private void rebuildBackground() {
        if (viewW <= 0 || viewH <= 0) return;
        if (bg != null && !bg.isRecycled()) bg.recycle();
        bg = a.makePaperBackground(viewW, viewH);
    }

    private void drawBackground(Canvas c) {
        if (bg == null || bg.isRecycled()) rebuildBackground();
        if (bg != null && !bg.isRecycled()) c.drawBitmap(bg, 0f, 0f, null);
        else c.drawColor(PAPER_MID);
    }

    // ---------------------------------------------------------------------------
    //  Navigation helpers
    // ---------------------------------------------------------------------------

    private void enterMenu() {
        screen = SCREEN_MENU;
        scroller.forceFinished(true);
        pressedHot = null;
        edPainting = false;
        toastText = null;
        setKeepScreenOn(false);
        invalidate();
    }

    private void enterLevels() {
        screen = SCREEN_LEVELS;
        scrollToCurrent = true;
        levelsScrollY = 0f;
        levelsScrollTracking = false;
        levelsScrollMoved = false;
        scroller.forceFinished(true);
        pressedHot = null;
        toastText = null;
        setKeepScreenOn(false);
        invalidate();
    }

    private void enterCustomList() {
        screen = SCREEN_CUSTOM_LIST;
        levelsScrollY = 0f;
        levelsScrollTracking = false;
        levelsScrollMoved = false;
        scroller.forceFinished(true);
        pressedHot = null;
        edPainting = false;
        toastText = null;
        setKeepScreenOn(false);
        invalidate();
    }

    private void enterCustomListWithClick() {
        sounds.click();
        enterCustomList();
    }

    private void menuPrimaryAction() {
        int done = progress.completedCount();
        int target;
        if (done <= 0 || done >= total) target = 0;
        else target = progress.continueLevel();
        startLevel(target);
    }

    private void startLevel(int index) {
        if (index < 0 || index >= total) return;
        if (index > progress.unlocked()) {
            showToast("先完成上一关，才能解锁这一关");
            sounds.blocked();
            return;
        }
        long now = SystemClock.uptimeMillis();
        screen = SCREEN_GAME;
        levelIndex = index;
        currentLevel = levels.get(index);
        customPlay = false;
        playingCustomId = -1;
        loadInitial(now);
        resetRunState(now);
    }

    private void startCustomLevel(CustomLevel custom) {
        if (custom == null) return;
        long now = SystemClock.uptimeMillis();
        screen = SCREEN_GAME;
        currentLevel = custom.toLevel();
        customPlay = true;
        playingCustomId = custom.id;
        levelIndex = -1;
        loadInitial(now);
        resetRunState(now);
    }

    private void resetRunState(long now) {
        moves = 0;
        pushes = 0;
        undoStack.clear();
        won = false;
        pendingWinAt = 0L;
        winStart = 0L;
        winOutcome = null;
        customNewRecord = false;
        customPrevBest = 0;
        customBest = 0;
        particles.clear();
        bumpStart = 0L;
        boardInStart = now;
        toastText = null;
        pressedHot = null;
        swipeDone = false;
        movedOff = false;
        edPainting = false;
        scroller.forceFinished(true);
        setKeepScreenOn(true);
        sounds.click();
        invalidate();
    }

    private void enterLevelsWithClick() {
        sounds.click();
        enterLevels();
    }

    private void winPrimaryAction() {
        if (!won) return;
        if (customPlay) {
            enterCustomListWithClick();
        } else if (levelIndex + 1 < total) {
            startLevel(levelIndex + 1);
        } else {
            enterLevelsWithClick();
        }
    }

    private void winSecondaryAction() {
        if (!won) return;
        if (customPlay) {
            CustomLevel c = customStore.find(playingCustomId);
            if (c != null) startCustomLevel(c);
            else enterCustomList();
        } else {
            startLevel(levelIndex);
        }
    }

    private void toggleSound() {
        soundOn = !soundOn;
        sounds.setEnabled(soundOn);
        progress.setSoundOn(soundOn);
        if (soundOn) sounds.click();
        invalidate();
    }

    private void handleHot(Hot h) {
        if (h == null) return;
        switch (h.kind) {
            case HOT_SOUND:
                toggleSound();
                break;
            case HOT_BACK:
                sounds.click();
                handleBack();
                break;
            case HOT_PRIMARY:
                menuPrimaryAction();
                break;
            case HOT_SECONDARY:
                enterLevelsWithClick();
                break;
            case HOT_CUSTOM:
                enterCustomListWithClick();
                break;
            case HOT_CUSTOM_NEW:
                promptNewCustomLevel();
                break;
            case HOT_CUSTOM_PLAY:
                openCustomForPlay(h.index);
                break;
            case HOT_CUSTOM_EDIT:
                openEditorExisting(h.index);
                break;
            case HOT_CUSTOM_DELETE:
                confirmDeleteCustom(h.index);
                break;
            case HOT_LEVEL:
                onLevelCard(h.index, h.enabled);
                break;
            case HOT_EDITOR_TOOL:
                if (screen == SCREEN_EDITOR) {
                    edTool = h.index;
                    sounds.click();
                    haptic(HapticFeedbackConstants.KEYBOARD_TAP);
                    invalidate();
                }
                break;
            case HOT_EDITOR_SAVE:
                editorSave(false);
                break;
            case HOT_EDITOR_CLEAR:
                confirmClearEditor();
                break;
            case HOT_EDITOR_PLAY:
                editorSave(true);
                break;
            case HOT_UNDO:
                doUndo();
                break;
            case HOT_RESET:
                doReset(true);
                break;
            case HOT_WIN_PRIMARY:
                winPrimaryAction();
                break;
            case HOT_WIN_SECONDARY:
                winSecondaryAction();
                break;
            default:
                break;
        }
    }

    // ---------------------------------------------------------------------------
    //  Game rules
    // ---------------------------------------------------------------------------

    private void loadInitial(long now) {
        Level lv = currentLevel;
        wall = lv.wall;
        goal = lv.goal;
        cols = lv.cols;
        rows = lv.rows;
        boxes = new Box[lv.startBoxR.length];
        for (int i = 0; i < boxes.length; i++) {
            boxes[i] = new Box(lv.startBoxR[i], lv.startBoxC[i], now - MOVE_MS);
        }
        playerR = lv.startPlayerR;
        playerC = lv.startPlayerC;
        facing = DIR_D;
        pxFrom = playerC;
        pyFrom = playerR;
        pAnimStart = now - MOVE_MS;
    }

    private boolean canControl() {
        return screen == SCREEN_GAME && !won && pendingWinAt == 0L;
    }

    private boolean isWall(int r, int c) {
        return r < 0 || c < 0 || r >= rows || c >= cols || wall[r][c];
    }

    private boolean isGoal(int r, int c) {
        return r >= 0 && c >= 0 && r < rows && c < cols && goal[r][c];
    }

    private Box boxAt(int r, int c) {
        for (Box b : boxes) {
            if (b.r == r && b.c == c) return b;
        }
        return null;
    }

    private int boxIndex(Box target) {
        for (int i = 0; i < boxes.length; i++) {
            if (boxes[i] == target) return i;
        }
        return -1;
    }

    private boolean allBoxesHome() {
        for (Box b : boxes) {
            if (!goal[b.r][b.c]) return false;
        }
        return true;
    }

    private float boxDrawC(Box b, long now) {
        float t = (now - b.animStart) / (float) MOVE_MS;
        if (t >= 1f) return b.c;
        return b.fromC + (b.c - b.fromC) * easeOutCubic(t);
    }

    private float boxDrawR(Box b, long now) {
        float t = (now - b.animStart) / (float) MOVE_MS;
        if (t >= 1f) return b.r;
        return b.fromR + (b.r - b.fromR) * easeOutCubic(t);
    }

    private float playerDrawC(long now) {
        float t = (now - pAnimStart) / (float) MOVE_MS;
        if (t >= 1f) return playerC;
        return pxFrom + (playerC - pxFrom) * easeOutCubic(t);
    }

    private float playerDrawR(long now) {
        float t = (now - pAnimStart) / (float) MOVE_MS;
        if (t >= 1f) return playerR;
        return pyFrom + (playerR - pyFrom) * easeOutCubic(t);
    }

    private boolean doMove(int dir, boolean fromKey) {
        if (!canControl()) return false;
        int nr = playerR + DR[dir];
        int nc = playerC + DC[dir];
        facing = dir;
        if (isWall(nr, nc)) {
            bump(dir);
            return false;
        }
        long now = SystemClock.uptimeMillis();
        Box b = boxAt(nr, nc);
        if (b != null) {
            int br = nr + DR[dir];
            int bc = nc + DC[dir];
            if (isWall(br, bc) || boxAt(br, bc) != null) {
                bump(dir);
                return false;
            }
            float boxOldC = boxDrawC(b, now);
            float boxOldR = boxDrawR(b, now);
            Undo u = new Undo();
            u.oldPr = playerR;
            u.oldPc = playerC;
            u.oldFacing = facing;
            u.boxIdx = boxIndex(b);
            u.oldBoxR = b.r;
            u.oldBoxC = b.c;
            u.newBoxR = br;
            u.newBoxC = bc;
            undoStack.add(u);

            float pOldC = playerDrawC(now);
            float pOldR = playerDrawR(now);
            boolean wasHome = goal[b.r][b.c];
            b.fromC = boxOldC;
            b.fromR = boxOldR;
            b.r = br;
            b.c = bc;
            b.animStart = now;
            pxFrom = pOldC;
            pyFrom = pOldR;
            playerR = nr;
            playerC = nc;
            pAnimStart = now;
            moves++;
            pushes++;
            boolean nowHome = goal[br][bc];
            if (nowHome && !wasHome) {
                sounds.place();
                haptic(HapticFeedbackConstants.CONFIRM);
            } else {
                sounds.push();
                haptic(HapticFeedbackConstants.KEYBOARD_TAP);
            }
            bumpStart = 0L;
        } else {
            float pOldC = playerDrawC(now);
            float pOldR = playerDrawR(now);
            Undo u = new Undo();
            u.oldPr = playerR;
            u.oldPc = playerC;
            u.oldFacing = facing;
            u.boxIdx = -1;
            undoStack.add(u);
            pxFrom = pOldC;
            pyFrom = pOldR;
            playerR = nr;
            playerC = nc;
            pAnimStart = now;
            moves++;
            sounds.step();
            if (!fromKey) haptic(HapticFeedbackConstants.KEYBOARD_TAP);
            bumpStart = 0L;
        }
        if (allBoxesHome()) {
            pendingWinAt = now + PENDING_WIN_MS;
        }
        invalidate();
        return true;
    }

    private void bump(int dir) {
        long now = SystemClock.uptimeMillis();
        facing = dir;
        bumpDir = dir;
        bumpStart = now;
        if (now - lastBlockedSound > 120L) {
            sounds.blocked();
            lastBlockedSound = now;
            haptic(HapticFeedbackConstants.CLOCK_TICK);
        }
        invalidate();
    }

    private void doUndo() {
        if (!canControl() || undoStack.isEmpty()) return;
        long now = SystemClock.uptimeMillis();
        Undo u = undoStack.remove(undoStack.size() - 1);
        float pOldC = playerDrawC(now);
        float pOldR = playerDrawR(now);
        pxFrom = pOldC;
        pyFrom = pOldR;
        playerR = u.oldPr;
        playerC = u.oldPc;
        facing = u.oldFacing;
        pAnimStart = now;
        if (u.boxIdx >= 0) {
            Box b = boxes[u.boxIdx];
            b.fromC = boxDrawC(b, now);
            b.fromR = boxDrawR(b, now);
            b.r = u.oldBoxR;
            b.c = u.oldBoxC;
            b.animStart = now;
            pushes--;
        }
        moves--;
        bumpStart = 0L;
        pendingWinAt = 0L;
        sounds.undo();
        haptic(HapticFeedbackConstants.KEYBOARD_TAP);
        invalidate();
    }

    private void doReset(boolean feedback) {
        if (screen != SCREEN_GAME || won) return;
        if (!feedback && moves == 0) return;
        long now = SystemClock.uptimeMillis();
        loadInitial(now);
        moves = 0;
        pushes = 0;
        undoStack.clear();
        won = false;
        pendingWinAt = 0L;
        winStart = 0L;
        winOutcome = null;
        particles.clear();
        bumpStart = 0L;
        boardInStart = now;
        pressedHot = null;
        edPainting = false;
        if (feedback) {
            sounds.reset();
            haptic(HapticFeedbackConstants.CONTEXT_CLICK);
        }
        invalidate();
    }

    private void triggerWin(long now) {
        pendingWinAt = 0L;
        won = true;
        winStart = now;
        winAttemptMoves = moves;
        winAttemptPushes = pushes;
        if (customPlay) {
            CustomLevel c = customStore.find(playingCustomId);
            if (c != null) {
                customPrevBest = c.bestMoves;
                customNewRecord = customStore.recordWin(playingCustomId, moves, pushes);
                customBest = c.bestMoves;
            } else {
                customPrevBest = 0;
                customNewRecord = false;
                customBest = moves;
            }
            winOutcome = null;
        } else {
            winOutcome = progress.recordWin(levelIndex, moves, pushes, currentLevel.parMoves);
            customNewRecord = false;
        }
        pressedHot = null;
        makeParticles(now);
        sounds.win();
        haptic(HapticFeedbackConstants.LONG_PRESS);
    }

    private void makeParticles(long now) {
        particles.clear();
        Random r = new Random(now ^ ((customPlay ? playingCustomId : levelIndex) * 7919L) ^ 0x5DEECE66DL);
        int[] palette = {GOLD, GOLD_LIGHT, TERRACOTTA, 0xFF6E9A80, CREAM, 0xFFE8B45C};
        for (int i = 0; i < 30; i++) {
            Particle p = new Particle();
            p.x0 = 0.04f + r.nextFloat() * 0.92f;
            p.delay = 0.02f + r.nextFloat() * 0.65f;
            p.speed = a.dp(150f + r.nextFloat() * 190f);
            p.sway = a.dp(10f + r.nextFloat() * 26f);
            p.freq = 1.4f + r.nextFloat() * 1.8f;
            p.phase = r.nextFloat() * 6.2832f;
            p.rot0 = r.nextFloat() * 6.2832f;
            p.rotSpeed = (r.nextFloat() - 0.5f) * 5.5f;
            p.size = a.dp(5.5f + r.nextFloat() * 5.5f);
            p.color = palette[r.nextInt(palette.length)];
            p.shape = r.nextInt(3);
            particles.add(p);
        }
    }

    private void haptic(int constant) {
        try {
            performHapticFeedback(constant);
        } catch (Throwable ignored) {
        }
    }

    // ---------------------------------------------------------------------------
    //  Touch & scroll
    // ---------------------------------------------------------------------------

    private Hot findHit(float x, float y) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hot h = hits.get(i);
            if (h.contains(x, y)) return h;
        }
        return null;
    }

    private boolean isListScreen() {
        return screen == SCREEN_LEVELS || screen == SCREEN_CUSTOM_LIST;
    }

    private int editorCellAt(float x, float y) {
        if (screen != SCREEN_EDITOR || edCells == null || edCell <= 0f) return -1;
        int c = (int) Math.floor((x - edGridL) / edCell);
        int r = (int) Math.floor((y - edGridT) / edCell);
        if (r < 0 || c < 0 || r >= edRows || c >= edCols) return -1;
        return r * edCols + c;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        long now = SystemClock.uptimeMillis();
        int action = e.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                downX = e.getX();
                downY = e.getY();
                movedOff = false;
                swipeDone = false;
                if (toastText != null && now >= toastUntil) toastText = null;
                if (screen == SCREEN_EDITOR) {
                    int cell = editorCellAt(downX, downY);
                    if (cell >= 0) {
                        edPainting = true;
                        edLastCell = cell;
                        applyEditorCell(cell / edCols, cell % edCols);
                        pressedHot = null;
                        invalidate();
                        return true;
                    }
                }
                if (isListScreen() && downY >= levelsListTop && downY <= levelsListBottom) {
                    levelsScrollTracking = true;
                    levelsScrollMoved = false;
                    levelsTouchDownY = downY;
                    levelsTouchDownScroll = levelsScrollY;
                    scroller.forceFinished(true);
                    velocity.clear();
                    velocity.addMovement(e);
                    Hot h = findHit(downX, downY);
                    pressedHot = h;
                    invalidate();
                    return true;
                }
                Hot h = findHit(downX, downY);
                pressedHot = h;
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (screen == SCREEN_EDITOR && edPainting) {
                    int cell = editorCellAt(e.getX(), e.getY());
                    if (cell != edLastCell) {
                        edLastCell = cell;
                        if (cell >= 0) applyEditorCell(cell / edCols, cell % edCols);
                    }
                    return true;
                }
                if (isListScreen() && levelsScrollTracking) {
                    velocity.addMovement(e);
                    float dy = e.getY() - levelsTouchDownY;
                    if (!levelsScrollMoved && Math.abs(dy) > ViewConfiguration.get(activity).getScaledTouchSlop()) {
                        levelsScrollMoved = true;
                        pressedHot = null;
                        invalidate();
                    }
                    if (levelsScrollMoved) {
                        levelsScrollY = clamp(levelsTouchDownScroll - dy, 0f, levelsMaxScroll);
                        invalidate();
                    }
                    return true;
                }
                if (pressedHot == null && screen == SCREEN_GAME && canControl() && !swipeDone) {
                    float dx = e.getX() - downX;
                    float dy = e.getY() - downY;
                    float threshold = Math.max(ViewConfiguration.get(activity).getScaledTouchSlop() * 1.5f, a.dp(20f));
                    if (Math.abs(dx) > threshold || Math.abs(dy) > threshold) {
                        int dir = Math.abs(dx) > Math.abs(dy)
                                ? (dx > 0 ? DIR_R : DIR_L)
                                : (dy > 0 ? DIR_D : DIR_U);
                        doMove(dir, false);
                        swipeDone = true;
                    }
                    return true;
                }
                if (pressedHot != null) {
                    float dx = e.getX() - downX;
                    float dy = e.getY() - downY;
                    if (Math.abs(dx) > ViewConfiguration.get(activity).getScaledTouchSlop()
                            || Math.abs(dy) > ViewConfiguration.get(activity).getScaledTouchSlop()) {
                        movedOff = true;
                        pressedHot = null;
                        invalidate();
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                if (screen == SCREEN_EDITOR && edPainting) {
                    edPainting = false;
                    edLastCell = -1;
                    invalidate();
                    return true;
                }
                if (isListScreen() && levelsScrollTracking) {
                    levelsScrollTracking = false;
                    velocity.addMovement(e);
                    velocity.computeCurrentVelocity(1000);
                    float vy = velocity.getYVelocity();
                    Hot pressed = pressedHot;
                    pressedHot = null;
                    if (levelsScrollMoved) {
                        int minFling = ViewConfiguration.get(activity).getScaledMinimumFlingVelocity();
                        if (Math.abs(vy) > minFling && levelsMaxScroll > 0f) {
                            scroller.fling(0, Math.round(levelsScrollY), 0, Math.round(-vy),
                                    0, 0, 0, Math.max(0, Math.round(levelsMaxScroll)));
                        }
                    } else if (pressed != null) {
                        if (screen == SCREEN_LEVELS && pressed.kind == HOT_LEVEL) {
                            onLevelCard(pressed.index, pressed.enabled);
                        } else if (pressed.enabled) {
                            performClick();
                            handleHot(pressed);
                        }
                    }
                    invalidate();
                    return true;
                }
                Hot h = pressedHot;
                pressedHot = null;
                if (h != null && h.enabled && !movedOff) {
                    performClick();
                    handleHot(h);
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                pressedHot = null;
                levelsScrollTracking = false;
                levelsScrollMoved = false;
                edPainting = false;
                edLastCell = -1;
                invalidate();
                return true;
            }
            default:
                return super.onTouchEvent(e);
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private void onLevelCard(int index, boolean enabled) {
        if (!enabled) {
            sounds.blocked();
            haptic(HapticFeedbackConstants.CLOCK_TICK);
            showToast("先完成上一关，才能解锁这一关");
            invalidate();
            return;
        }
        startLevel(index);
    }

    private void showToast(String text) {
        toastText = text;
        toastUntil = SystemClock.uptimeMillis() + 1900L;
        handler.removeCallbacks(toastDismiss);
        handler.postDelayed(toastDismiss, 1950L);
        invalidate();
    }

    // ---------------------------------------------------------------------------
    //  Draw entry
    // ---------------------------------------------------------------------------

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        if (viewW == 0 || viewH == 0) {
            viewW = getWidth();
            viewH = getHeight();
        }
        hits.clear();
        if (screen == SCREEN_MENU) {
            drawMenu(c, now);
        } else if (screen == SCREEN_LEVELS) {
            drawLevels(c, now);
        } else if (screen == SCREEN_GAME) {
            drawGame(c, now);
        } else if (screen == SCREEN_CUSTOM_LIST) {
            drawCustomList(c, now);
        } else {
            drawEditor(c, now);
        }
        drawToast(c, now);

        if (screen == SCREEN_MENU) {
            postInvalidateDelayed(42L);
        } else if (screen == SCREEN_LEVELS || screen == SCREEN_CUSTOM_LIST) {
            if (!scroller.isFinished() && !levelsScrollTracking) postInvalidateOnAnimation();
        } else if (screen == SCREEN_GAME && gameNeedsAnimation(now)) {
            postInvalidateOnAnimation();
        }
    }

    private boolean gameNeedsAnimation(long now) {
        if (won) return now - winStart < 4600L;
        if (pendingWinAt > 0L) return true;
        if (now - boardInStart < BOARD_IN_MS) return true;
        if (bumpStart > 0L && now - bumpStart < BUMP_MS) return true;
        if (now - pAnimStart < MOVE_MS) return true;
        for (Box b : boxes) {
            if (now - b.animStart < MOVE_MS) return true;
        }
        return false;
    }

    private void drawToast(Canvas c, long now) {
        if (toastText == null || now >= toastUntil) return;
        float size = a.sp(12.5f);
        float tw = a.textWidth(toastText, size, a.bodyBold, 0.01f);
        float h = a.dp(38f);
        float w = tw + a.dp(32f);
        float l = (viewW - w) * 0.5f;
        float b = viewH - safeB - (screen == SCREEN_EDITOR ? a.dp(150f) : a.dp(20f));
        float t = b - h;
        a.round(c, l, t + a.dp(3f), l + w, b + a.dp(3f), h * 0.5f, alpha(0xFF000000, 45));
        a.round(c, l, t, l + w, b, h * 0.5f, alpha(FOREST_DEEP, 242));
        a.text(c, toastText, viewW * 0.5f, t + h * 0.5f, size, CREAM, a.bodyBold, Paint.Align.CENTER, 0.01f);
    }

    // ---------------------------------------------------------------------------
    //  Shared button chrome
    // ---------------------------------------------------------------------------

    private void drawCircleChrome(Canvas c, float cx, float cy, float r, boolean pressed) {
        float oy = pressed ? a.dp(1.2f) : 0f;
        a.circle(c, cx, cy + a.dp(3f), r, alpha(INK, pressed ? 18 : 28));
        a.circle(c, cx, cy + oy, r, pressed ? 0xFFF0DFC4 : alpha(CREAM, 238));
        a.circleStroke(c, cx, cy + oy, r - a.dp(0.6f), a.dp(1.1f), alpha(BORDER, 190));
    }

    private void drawSoundButton(Canvas c, float cx, float cy, float r) {
        boolean pressed = pressedHot != null && pressedHot.kind == HOT_SOUND;
        drawCircleChrome(c, cx, cy, r, pressed);
        a.soundIcon(c, cx, cy + (pressed ? a.dp(1.2f) : 0f), r * 0.92f, soundOn, INK);
        hits.add(new Hot(HOT_SOUND, 0, 0, cx - r - a.dp(4f), cy - r - a.dp(4f),
                cx + r + a.dp(4f), cy + r + a.dp(4f), true));
    }

    private void drawBackButton(Canvas c, float cx, float cy, float r) {
        boolean pressed = pressedHot != null && pressedHot.kind == HOT_BACK;
        drawCircleChrome(c, cx, cy, r, pressed);
        a.chevronLeft(c, cx - a.dp(1f), cy + (pressed ? a.dp(1.2f) : 0f), r * 0.92f, INK);
        hits.add(new Hot(HOT_BACK, 0, 0, cx - r - a.dp(4f), cy - r - a.dp(4f),
                cx + r + a.dp(4f), cy + r + a.dp(4f), true));
    }

    private void drawFilledButton(Canvas c, float l, float t, float r, float b, String label,
                                  boolean pressed, float radius, float textSize, boolean withArrow) {
        float oy = pressed ? a.dp(2f) : 0f;
        a.round(c, l, t + a.dp(4f), r, b + a.dp(4f), radius, alpha(INK, pressed ? 22 : 58));
        a.round(c, l, t + oy, r, b + oy, radius, pressed ? FOREST_DEEP : FOREST);
        a.ring(c, l + a.dp(1.2f), t + oy + a.dp(1.2f), r - a.dp(1.2f), b + oy - a.dp(1.2f),
                radius - a.dp(1.2f), a.dp(1.1f), alpha(0xFFFFFFFF, 26));
        float tw = a.textWidth(label, textSize, a.displayBold, 0.03f);
        float arrowSize = a.dp(20f);
        float gap = withArrow ? a.dp(9f) : 0f;
        float totalW = tw + gap + (withArrow ? arrowSize : 0f);
        float start = (l + r - totalW) * 0.5f;
        float cy = (t + b) * 0.5f + oy;
        a.text(c, label, start, cy, textSize, CREAM, a.displayBold, Paint.Align.LEFT, 0.03f);
        if (withArrow) a.arrowRight(c, start + tw + gap + arrowSize * 0.5f, cy, arrowSize, CREAM);
    }

    private void drawOutlinedButton(Canvas c, float l, float t, float r, float b, String label,
                                    boolean pressed, float radius, float textSize,
                                    boolean withResetGlyph) {
        float oy = pressed ? a.dp(1.5f) : 0f;
        a.round(c, l, t + a.dp(3f), r, b + a.dp(3f), radius, alpha(INK, 20));
        a.round(c, l, t + oy, r, b + oy, radius, pressed ? 0xFFF0DFC2 : alpha(0xFFFFF4E1, 215));
        a.ring(c, l + a.dp(0.7f), t + oy + a.dp(0.7f), r - a.dp(0.7f), b + oy - a.dp(0.7f),
                radius, a.dp(1.15f), alpha(0xFFBE9D70, 205));
        float tw = a.textWidth(label, textSize, a.bodyBold, 0.02f);
        float glyph = withResetGlyph ? a.dp(19f) : 0f;
        float gap = withResetGlyph ? a.dp(7f) : 0f;
        float extraRight = withResetGlyph ? 0f : a.dp(19f);
        float arrowSize = a.dp(16f);
        float totalW = tw + gap + glyph + (withResetGlyph ? 0f : extraRight);
        float start = (l + r - totalW) * 0.5f;
        float cy = (t + b) * 0.5f + oy;
        if (withResetGlyph) {
            a.resetIcon(c, start + glyph * 0.5f, cy, glyph * 1.05f, INK);
            a.text(c, label, start + glyph + gap, cy, textSize, INK, a.bodyBold, Paint.Align.LEFT, 0.02f);
        } else {
            a.text(c, label, start, cy, textSize, INK, a.bodyBold, Paint.Align.LEFT, 0.02f);
            a.arrowRight(c, start + tw + extraRight * 0.5f, cy, arrowSize, INK_SOFT);
        }
    }

    // ---------------------------------------------------------------------------
    //  Screen 1 — home
    // ---------------------------------------------------------------------------

    private void drawMenu(Canvas c, long now) {
        drawBackground(c);
        final float W = viewW, H = viewH;
        float top = safeT + a.dp(4f);
        float bottom = H - safeB - a.dp(6f);
        float maxW = Math.min(W - a.dp(34f), a.dp(480f));
        float left = (W - maxW) * 0.5f;
        float right = left + maxW;
        float cx = W * 0.5f;

        // Brand line, anchored to the top safe edge.
        float barCy = top + a.dp(23f);
        a.circle(c, left + a.dp(18f), barCy, a.dp(17f), FOREST);
        a.leaf(c, left + a.dp(18f), barCy, a.dp(18f), -0.72f, alpha(GOLD_LIGHT, 235));
        a.text(c, "木匣记", left + a.dp(43f), barCy, a.sp(18f), INK, a.displayBold,
                Paint.Align.LEFT, 0.06f);
        drawSoundButton(c, right - a.dp(22f), barCy, a.dp(21f));

        float blockTop = bottom - a.dp(144f);
        float regionTop = top + a.dp(48f);
        float regionBottom = blockTop - a.dp(10f);
        float regionH = Math.max(a.dp(224f), regionBottom - regionTop);
        float titleBlockH = Math.min(a.dp(140f), Math.max(a.dp(102f), regionH * 0.42f));
        float heroTop = regionTop + titleBlockH;
        float heroH = Math.max(a.dp(120f), regionBottom - heroTop);
        float ts = clamp(titleBlockH / a.dp(140f), 0.82f, 1.06f);

        float overlineCy = regionTop + titleBlockH * 0.08f;
        a.text(c, "一匣一世界", cx, overlineCy, a.sp(10.8f) * ts, INK_SOFT,
                a.bodyBold, Paint.Align.CENTER, 0.34f);
        float titleCy = regionTop + titleBlockH * 0.43f;
        float titleSize = a.sp(57f) * ts;
        float tw = a.textWidth("推箱子", titleSize, a.displayBold, 0.055f);
        a.text(c, "推箱子", cx, titleCy, titleSize, INK, a.displayBold, Paint.Align.CENTER, 0.055f);

        // A small vermilion seal tucked beside the title.
        float sealSide = a.dp(23f) * ts;
        float sealX = cx + tw * 0.5f + a.dp(17f) * ts;
        float sealY = titleCy - a.dp(13f) * ts;
        c.save();
        c.rotate(-7f, sealX, sealY);
        a.round(c, sealX - sealSide * 0.5f, sealY - sealSide * 0.5f,
                sealX + sealSide * 0.5f, sealY + sealSide * 0.5f, a.dp(4f) * ts, TERRACOTTA);
        a.ring(c, sealX - sealSide * 0.41f, sealY - sealSide * 0.41f,
                sealX + sealSide * 0.41f, sealY + sealSide * 0.41f, a.dp(2.5f) * ts,
                a.dp(1.1f) * ts, alpha(0xFFFFE7BF, 160));
        a.text(c, "匣", sealX, sealY, a.sp(13f) * ts, alpha(0xFFFFF0D5, 245),
                a.displayBold, Paint.Align.CENTER);
        c.restore();

        float tagCy = regionTop + titleBlockH * 0.80f;
        a.text(c, "把散落的木箱，推到发光的印记上。", cx, tagCy, a.sp(13.6f) * ts,
                INK_SOFT, a.body, Paint.Align.CENTER, 0.025f);

        drawHero(c, left, heroTop, right, heroTop + heroH, now);

        // Actions.
        float btnW = Math.min(maxW - a.dp(16f), a.dp(342f));
        float btnL = cx - btnW * 0.5f;
        float btnR = cx + btnW * 0.5f;
        float primaryT = blockTop;
        float primaryB = primaryT + a.dp(56f);
        int done = progress.completedCount();
        String primaryLabel;
        if (done <= 0) primaryLabel = "开始搬运";
        else if (done >= total) primaryLabel = "重温旅程";
        else primaryLabel = "继续第 " + (progress.continueLevel() + 1) + " 关";
        boolean primaryDown = pressedHot != null && pressedHot.kind == HOT_PRIMARY;
        drawFilledButton(c, btnL, primaryT, btnR, primaryB, primaryLabel, primaryDown,
                a.dp(22f), a.sp(20f), true);
        hits.add(new Hot(HOT_PRIMARY, 0, 0, btnL, primaryT, btnR, primaryB, true));

        float secT = primaryB + a.dp(10f);
        float secB = secT + a.dp(46f);
        boolean secDown = pressedHot != null && pressedHot.kind == HOT_SECONDARY;
        float secGap = a.dp(9f);
        float halfW = (btnW - secGap) * 0.5f;
        drawOutlinedButton(c, btnL, secT, btnL + halfW, secB, "选择关卡", secDown,
                a.dp(19f), a.sp(15.2f), false);
        hits.add(new Hot(HOT_SECONDARY, 0, 0, btnL, secT, btnL + halfW, secB, true));
        boolean customDown = pressedHot != null && pressedHot.kind == HOT_CUSTOM;
        drawOutlinedButton(c, btnL + halfW + secGap, secT, btnR, secB, "自制关卡", customDown,
                a.dp(19f), a.sp(15.2f), false);
        hits.add(new Hot(HOT_CUSTOM, 0, 0, btnL + halfW + secGap, secT, btnR, secB, true));

        float footCy = secB + a.dp(22f);
        if (done <= 0) {
            a.text(c, total + " 关 · 自制同乐 · 进度自动保存", cx, footCy, a.sp(11.3f),
                    INK_SOFT, a.body, Paint.Align.CENTER, 0.015f);
        } else if (done >= total) {
            a.text(c, "全 " + total + " 关，尽数妥当。", cx, footCy, a.sp(12f), TERRACOTTA_DARK,
                    a.bodyBold, Paint.Align.CENTER, 0.035f);
        } else {
            String foot = "已安放 " + done + " / " + total + " 只木箱";
            float fs = a.sp(11.5f);
            float fw = a.textWidth(foot, fs, a.body, 0.015f);
            float barW = a.dp(92f);
            float space = a.dp(9f);
            float totalW = fw + space + barW;
            float start = cx - totalW * 0.5f;
            a.text(c, foot, start, footCy, fs, INK_SOFT, a.body, Paint.Align.LEFT, 0.015f);
            float barL = start + fw + space;
            float barH = a.dp(6f);
            a.round(c, barL, footCy - barH * 0.5f, barL + barW, footCy + barH * 0.5f,
                    barH * 0.5f, alpha(0xFF9C815D, 70));
            float fillW = Math.max(barH, barW * done / (float) total);
            a.round(c, barL, footCy - barH * 0.5f, barL + fillW, footCy + barH * 0.5f,
                    barH * 0.5f, GOLD);
        }
    }

    private void drawHero(Canvas c, float l, float t, float r, float b, long now) {
        float w = r - l;
        float h = b - t;
        float rad = Math.min(a.dp(28f), h * 0.18f);
        a.round(c, l, t + a.dp(7f), r, b + a.dp(7f), rad, alpha(INK, 46));

        c.save();
        a.path.reset();
        a.path.addRoundRect(l, t, r, b, rad, rad, Path.Direction.CW);
        c.clipPath(a.path);
        tempPaint.setShader(new LinearGradient(l, t, r, b,
                new int[]{0xFF315647, 0xFF1C372E}, null, Shader.TileMode.CLAMP));
        c.drawRect(l, t, r, b, tempPaint);
        tempPaint.setShader(null);

        float sunX = r - w * 0.20f;
        float sunY = t + h * 0.31f;
        float sunR = h * 0.245f;
        a.circle(c, sunX, sunY, sunR * 1.30f, alpha(GOLD, 28));
        a.circleStroke(c, sunX, sunY, sunR * 1.48f, a.dp(1.1f), alpha(GOLD_LIGHT, 52));
        a.circle(c, sunX, sunY, sunR, 0xFFDB9F4E);
        a.circle(c, sunX - sunR * 0.16f, sunY - sunR * 0.17f, sunR * 0.72f, alpha(0xFFF4C878, 205));

        // Tiny drifting specks and two distant birds in the dusk sky.
        for (int i = 0; i < 12; i++) {
            float fx = ((i * 73 + 17) % 97) / 97f;
            float fy = ((i * 41 + 9) % 89) / 89f;
            float px = l + w * (0.06f + fx * 0.88f);
            float py = t + h * (0.08f + fy * 0.40f);
            float ddx = px - sunX, ddy = py - sunY;
            if (ddx * ddx + ddy * ddy < (sunR * 1.55f) * (sunR * 1.55f)) continue;
            float dot = Math.max(a.dp(1.0f), h * (0.005f + (i % 3) * 0.0025f));
            a.circle(c, px, py, dot, alpha(0xFFF6D9A4, 35 + (i * 13) % 45));
        }
        float birdSize = Math.max(a.dp(5f), h * 0.032f);
        drawBird(c, sunX - w * 0.23f, t + h * 0.17f, birdSize, alpha(0xFFF7DFB3, 150));
        drawBird(c, sunX - w * 0.17f, t + h * 0.22f, birdSize * 0.72f, alpha(0xFFF7DFB3, 115));

        // Two soft green hills give the little scene depth.
        a.path.reset();
        a.path.moveTo(l, b);
        a.path.lineTo(l, b - h * 0.28f);
        a.path.cubicTo(l + w * 0.20f, b - h * 0.47f, l + w * 0.40f, b - h * 0.28f,
                l + w * 0.63f, b - h * 0.25f);
        a.path.cubicTo(l + w * 0.78f, b - h * 0.22f, r - w * 0.05f, b - h * 0.34f, r, b - h * 0.24f);
        a.path.lineTo(r, b);
        a.path.close();
        a.fill.setStyle(Paint.Style.FILL);
        a.fill.setColor(0xFF345C4C);
        c.drawPath(a.path, a.fill);

        a.path.reset();
        a.path.moveTo(l, b);
        a.path.lineTo(l, b - h * 0.17f);
        a.path.cubicTo(l + w * 0.25f, b - h * 0.38f, l + w * 0.56f, b - h * 0.09f, r, b - h * 0.22f);
        a.path.lineTo(r, b);
        a.path.close();
        a.fill.setColor(0xFF3E6854);
        c.drawPath(a.path, a.fill);

        // Let the occasional paper dot live on the far right.
        float s = Math.min(h * 0.66f, w * 0.255f);
        float ground = b - h * 0.115f;
        float secondS = s * 0.71f;
        float secondCx = r - w * 0.10f;
        if (secondCx - secondS * 0.5f < sunX + sunR * 0.2f && h < a.dp(155f)) {
            secondCx = r - w * 0.09f;
        }
        a.drawCrate(c, secondCx, ground - secondS * 0.43f, secondS, true, true, now);

        float targetCx = l + w * 0.18f;
        float targetCy = ground - s * 0.14f;
        a.circle(c, targetCx, ground - s * 0.05f, s * 0.34f, alpha(GOLD, 20));
        c.save();
        c.translate(targetCx, targetCy);
        c.scale(1f, 0.52f);
        a.drawTarget(c, 0f, 0f, s * 0.70f);
        c.restore();

        float crateCx = l + w * 0.435f;
        float crateCy = ground - s * 0.43f;
        float playerS = s * 1.08f;
        float playerCx = crateCx + s * 0.43f + playerS * 0.335f + a.dp(1.5f);
        float playerCy = ground - playerS * 0.405f;

        // Dotted push cue between crate and its glowing destination.
        float ay = crateCy - s * 0.61f;
        float ax1 = crateCx - s * 0.34f;
        float ax2 = targetCx + s * 0.29f;
        for (int i = 0; i < 4; i++) {
            float q = i / 3f;
            a.circle(c, ax1 + (ax2 - ax1) * q, ay, s * 0.024f, alpha(GOLD_LIGHT, 185));
        }
        a.line(c, ax2 + a.dp(7f), ay - a.dp(6f), ax2, ay, a.dp(2.1f), alpha(GOLD_LIGHT, 215));
        a.line(c, ax2 + a.dp(7f), ay + a.dp(6f), ax2, ay, a.dp(2.1f), alpha(GOLD_LIGHT, 215));

        a.drawCrate(c, crateCx, crateCy, s, false, true, now);
        a.drawPlayer(c, playerCx, playerCy, playerS, DIR_L, -1f, now);

        // Deep ink foreground rim grounds the whole diorama.
        tempPaint.setShader(new LinearGradient(0f, b - h * 0.12f, 0f, b,
                new int[]{alpha(0xFF142720, 0), alpha(0xFF142720, 130)},
                null, Shader.TileMode.CLAMP));
        c.drawRect(l, b - h * 0.12f, r, b, tempPaint);
        tempPaint.setShader(null);

        a.text(c, "慢慢搬，总会归位。", l + a.dp(21f), t + a.dp(22f), a.sp(11.3f),
                alpha(0xFFF0D29C, 225), a.body, Paint.Align.LEFT, 0.07f);
        c.restore();
        a.ring(c, l + a.dp(1f), t + a.dp(1f), r - a.dp(1f), b - a.dp(1f),
                rad - a.dp(1f), a.dp(1.1f), alpha(GOLD_LIGHT, 60));
    }

    private void drawBird(Canvas c, float cx, float cy, float size, int color) {
        a.line(c, cx - size, cy, cx - size * 0.35f, cy - size * 0.48f, size * 0.20f, color);
        a.line(c, cx - size * 0.35f, cy - size * 0.48f, cx, cy - size * 0.04f, size * 0.20f, color);
        a.line(c, cx, cy - size * 0.04f, cx + size * 0.36f, cy - size * 0.48f, size * 0.20f, color);
        a.line(c, cx + size * 0.36f, cy - size * 0.48f, cx + size, cy, size * 0.20f, color);
    }

    // ---------------------------------------------------------------------------
    //  Screen 2 — level select
    // ---------------------------------------------------------------------------

    private void drawLevels(Canvas c, long now) {
        drawBackground(c);
        final float W = viewW, H = viewH;
        float left = Math.max(safeL + a.dp(16f), (W - a.dp(560f)) * 0.5f);
        float right = Math.min(W - safeR - a.dp(16f), (W + a.dp(560f)) * 0.5f);
        float top = safeT + a.dp(8f);
        float barCy = top + a.dp(24f);
        drawBackButton(c, left + a.dp(22f), barCy, a.dp(21f));
        a.text(c, "选择关卡", W * 0.5f, barCy, a.sp(24f), INK, a.displayBold,
                Paint.Align.CENTER, 0.05f);
        drawSoundButton(c, right - a.dp(22f), barCy, a.dp(21f));

        float cardT = top + a.dp(56f);
        float cardB = cardT + a.dp(58f);
        a.round(c, left, cardT + a.dp(4f), right, cardB + a.dp(4f), a.dp(18f), alpha(INK, 24));
        a.round(c, left, cardT, right, cardB, a.dp(18f), alpha(0xFFFFF5E2, 232));
        a.ring(c, left + a.dp(0.6f), cardT + a.dp(0.6f), right - a.dp(0.6f), cardB - a.dp(0.6f),
                a.dp(18f), a.dp(1.05f), alpha(BORDER, 185));
        int done = progress.completedCount();
        a.text(c, "搬 运 进 度", left + a.dp(16f), cardT + a.dp(20f), a.sp(11.4f),
                INK_SOFT, a.bodyBold, Paint.Align.LEFT, 0.05f);
        String count = done + " / " + total;
        float countSize = a.sp(20f);
        a.text(c, count, right - a.dp(16f), cardT + a.dp(20f), countSize, INK,
                a.displayBold, Paint.Align.RIGHT, 0.02f);
        float countW = a.textWidth(count, countSize, a.displayBold, 0.02f);
        String starsLabel = "★ " + progress.totalStars() + " / " + (total * 3);
        a.text(c, starsLabel, right - a.dp(16f) - countW - a.dp(12f), cardT + a.dp(20f),
                a.sp(10.8f), alpha(0xFFAA7A32, 235), a.bodyBold, Paint.Align.RIGHT, 0.01f);
        float barL = left + a.dp(16f);
        float barR = right - a.dp(16f);
        float barT = cardB - a.dp(17f);
        float barH = a.dp(6f);
        a.round(c, barL, barT, barR, barT + barH, barH * 0.5f, 0xFFE1CBAA);
        if (done > 0) {
            float fillW = Math.max(barH, (barR - barL) * done / (float) total);
            a.round(c, barL, barT, barL + fillW, barT + barH, barH * 0.5f, GOLD);
        }

        levelsListTop = cardB + a.dp(11f);
        levelsListBottom = H - safeB - a.dp(6f);
        final float contentW = right - left;
        final float gap = a.dp(8f);
        final float cardW = (contentW - gap * 3f) / 4f;
        final float rowGap = a.dp(8f);
        final float headerH = a.dp(37f);
        final float sectionGap = a.dp(10f);
        final int chapterCount = data.chapterTitles.length;
        final float creditH = chapterCount > 3 ? a.dp(58f) : 0f;
        float cardH = Math.max(a.dp(100f), Math.min(a.dp(122f), cardW * 1.16f + a.dp(8f)));
        // On tall phones all three chapters can fit at once if we trim a few dp from
        // each card. That avoids a clipped half-row and makes the whole journey visible.
        float fixedH = a.dp(4f) + chapterCount * (headerH + rowGap + sectionGap) + creditH + a.dp(6f);
        float fitCardH = (levelsListBottom - levelsListTop - fixedH) / (chapterCount * 2f);
        if (fitCardH >= a.dp(84f) && fitCardH < cardH) cardH = fitCardH;
        final float sectionH = headerH + cardH * 2f + rowGap + sectionGap;
        final float contentH = a.dp(4f) + chapterCount * sectionH + creditH + a.dp(6f);

        levelsMaxScroll = Math.max(0f, contentH - (levelsListBottom - levelsListTop));
        if (scrollToCurrent) {
            int focus = progress.continueLevel();
            int ch = focus / 8;
            // Bring the whole current chapter into view. Scrolling only far enough for
            // the card would leave its chapter heading half-clipped under the header.
            float chapterTop = a.dp(4f) + ch * sectionH;
            levelsScrollY = clamp(chapterTop - a.dp(2f), 0f, levelsMaxScroll);
            scrollToCurrent = false;
        }
        if (!scroller.isFinished() && scroller.computeScrollOffset()) {
            levelsScrollY = clamp(scroller.getCurrY(), 0f, levelsMaxScroll);
        }
        levelsScrollY = clamp(levelsScrollY, 0f, levelsMaxScroll);

        lastLevelsContentW = contentW;
        lastLevelsLeft = left;
        lastLevelsCardW = cardW;
        lastLevelsCardH = cardH;
        lastLevelsSectionH = sectionH;
        lastLevelsHeaderH = headerH;
        lastLevelsRowGap = rowGap;

        c.save();
        c.clipRect(0f, levelsListTop, W, levelsListBottom);
        float baseY = levelsListTop - levelsScrollY;
        for (int ch = 0; ch < chapterCount; ch++) {
            float headerTop = baseY + a.dp(4f) + ch * sectionH;
            float headerCy = headerTop + headerH * 0.5f;
            a.text(c, data.chapterTitles[ch], left, headerCy, a.sp(16.8f), INK,
                    a.displayBold, Paint.Align.LEFT, 0.025f);
            String tag = data.chapterTags[ch];
            float tagSize = a.sp(10.3f);
            float tagW = a.textWidth(tag, tagSize, a.bodyBold, 0.06f) + a.dp(16f);
            float tagH = a.dp(21f);
            float tagL = right - tagW;
            float tagT = headerCy - tagH * 0.5f;
            int tagBg = ch == 0 ? 0xFFF0D7AB : (ch == 1 ? 0xFFD6E0D0 : 0xFFEFD3BD);
            a.round(c, tagL, tagT, right, tagT + tagH, tagH * 0.5f, alpha(tagBg, 235));
            a.text(c, tag, tagL + tagW * 0.5f, headerCy, tagSize, INK_SOFT,
                    a.bodyBold, Paint.Align.CENTER, 0.06f);

            float cardsTop = headerTop + headerH;
            for (int k = 0; k < 8; k++) {
                int idx = ch * 8 + k;
                if (idx >= total) break;
                int row = k / 4;
                int col = k % 4;
                float l = left + col * (cardW + gap);
                float t = cardsTop + row * (cardH + rowGap);
                float r = l + cardW;
                float b = t + cardH;
                if (b < levelsListTop - a.dp(4f) || t > levelsListBottom + a.dp(4f)) continue;
                drawLevelCard(c, idx, l, t, r, b, cardW, cardH, now);
                float ht = Math.max(t, levelsListTop + a.dp(1f));
                float hb = Math.min(b, levelsListBottom - a.dp(1f));
                if (hb > ht) {
                    hits.add(new Hot(HOT_LEVEL, idx, 0, l, ht, r, hb, idx <= progress.unlocked()));
                }
            }
        }
        if (creditH > 0f) {
            float creditTop = baseY + a.dp(4f) + chapterCount * sectionH + a.dp(10f);
            a.line(c, W * 0.5f - a.dp(22f), creditTop, W * 0.5f + a.dp(22f), creditTop,
                    a.dp(1.2f), alpha(GOLD, 125));
            a.text(c, "高难关卡选自 Boxoban 公开数据集", W * 0.5f, creditTop + a.dp(18f),
                    a.sp(11f), INK_SOFT, a.bodyBold, Paint.Align.CENTER, 0.025f);
            a.text(c, "DeepMind 出品 · Apache-2.0 许可", W * 0.5f, creditTop + a.dp(37f),
                    a.sp(9.8f), alpha(INK_SOFT, 215), a.body, Paint.Align.CENTER, 0.02f);
        }
        c.restore();

        if (levelsMaxScroll > a.dp(1f)) {
            float trackTop = levelsListTop + a.dp(10f);
            float trackH = Math.max(a.dp(30f), levelsListBottom - levelsListTop - a.dp(20f));
            float viewH = levelsListBottom - levelsListTop;
            float thumbH = Math.max(a.dp(32f), trackH * viewH / contentH);
            float thumbT = trackTop + (trackH - thumbH) * (levelsScrollY / levelsMaxScroll);
            float x = Math.min(W - safeR - a.dp(6f), right + a.dp(4f));
            a.round(c, x, thumbT, x + a.dp(3f), thumbT + thumbH, a.dp(1.5f), alpha(INK_SOFT, 58));
        }
    }

    private void drawLevelCard(Canvas c, int idx, float l, float t, float r, float b,
                               float cardW, float cardH, long now) {
        boolean locked = idx > progress.unlocked();
        boolean completed = progress.completed(idx);
        boolean current = idx == progress.continueLevel() && !locked;
        int stars = progress.bestStars(idx);
        boolean pressed = pressedHot != null && pressedHot.kind == HOT_LEVEL && pressedHot.index == idx;
        float oy = pressed ? a.dp(1.6f) : 0f;
        float radius = a.dp(17f);

        a.round(c, l, t + a.dp(4f), r, b + a.dp(4f), radius, alpha(INK, locked ? 12 : 26));
        int fillColor = locked ? 0xFFEADDC5 : (completed ? 0xFFFFF7E8 : 0xFFFFF2DE);
        a.round(c, l, t + oy, r, b + oy, radius, fillColor);
        int borderCol = locked ? alpha(0xFFC4B08F, 150)
                : (completed ? alpha(0xFFD9AE63, 225) : alpha(0xFFD4BA90, 215));
        a.ring(c, l + a.dp(0.8f), t + oy + a.dp(0.8f), r - a.dp(0.8f), b + oy - a.dp(0.8f),
                radius, a.dp(1.2f), borderCol);
        if (current) {
            a.ring(c, l - a.dp(1.4f), t - a.dp(1.4f), r + a.dp(1.4f), b + a.dp(1.4f),
                    radius + a.dp(1.4f), a.dp(1.65f), alpha(TERRACOTTA, 225));
        }

        float pad = a.dp(9.5f);
        float numSize = a.sp(cardW < a.dp(88f) ? 20.5f : 23f);
        int numColor = locked ? alpha(INK, 76) : INK;
        a.text(c, String.format(Locale.US, "%02d", idx + 1), l + pad, t + oy + a.dp(19f),
                numSize, numColor, a.displayBold, Paint.Align.LEFT);

        if (locked) {
            a.lock(c, r - pad - a.dp(7f), t + oy + a.dp(18f), a.dp(16f), alpha(INK_SOFT, 145));
        } else {
            float starR = a.dp(4.9f);
            float starSp = a.dp(10.4f);
            for (int i = 0; i < 3; i++) {
                float sx = r - pad - starR - (2 - i) * starSp;
                boolean filled = i < stars;
                a.star(c, sx, t + oy + a.dp(18f), starR, filled,
                        filled ? GOLD : alpha(EMPTY_STAR_COLOR, 145));
            }
        }

        float nameSize = a.sp(cardW < a.dp(88f) ? 12.8f : 14f);
        int nameColor = locked ? alpha(INK, 98) : INK;
        a.text(c, levels.get(idx).name, l + pad, b + oy - a.dp(35f), nameSize,
                nameColor, a.bodyBold, Paint.Align.LEFT, 0.005f);

        String status;
        int stColor;
        if (locked) {
            status = "尚未解锁";
            stColor = alpha(INK_SOFT, 132);
        } else if (completed) {
            status = "最佳 " + progress.bestMoves(idx) + " 步";
            stColor = INK_SOFT;
        } else if (current) {
            status = "继续搬运";
            stColor = TERRACOTTA_DARK;
        } else {
            status = "待搬运";
            stColor = INK_SOFT;
        }
        a.text(c, status, l + pad, b + oy - a.dp(15f), a.sp(cardW < a.dp(88f) ? 9.3f : 10f),
                stColor, a.body, Paint.Align.LEFT, 0.005f);
    }

    // ---------------------------------------------------------------------------
    //  Screen 3 — player-made level library
    // ---------------------------------------------------------------------------

    private void addListHit(int kind, int index, float l, float t, float r, float b) {
        float ht = Math.max(t, levelsListTop + a.dp(1f));
        float hb = Math.min(b, levelsListBottom - a.dp(1f));
        if (hb > ht) hits.add(new Hot(kind, index, 0, l, ht, r, hb, true));
    }

    private void drawScrollbar(Canvas c, float right, float contentH) {
        if (levelsMaxScroll <= a.dp(1f)) return;
        float trackTop = levelsListTop + a.dp(10f);
        float trackH = Math.max(a.dp(30f), levelsListBottom - levelsListTop - a.dp(20f));
        float viewHt = levelsListBottom - levelsListTop;
        float thumbH = Math.max(a.dp(32f), trackH * viewHt / contentH);
        float thumbT = trackTop + (trackH - thumbH) * (levelsScrollY / levelsMaxScroll);
        float x = Math.min(viewW - safeR - a.dp(6f), right + a.dp(4f));
        a.round(c, x, thumbT, x + a.dp(3f), thumbT + thumbH, a.dp(1.5f), alpha(INK_SOFT, 58));
    }

    private void drawCustomList(Canvas c, long now) {
        drawBackground(c);
        final float W = viewW, H = viewH;
        float left = Math.max(safeL + a.dp(16f), (W - a.dp(560f)) * 0.5f);
        float right = Math.min(W - safeR - a.dp(16f), (W + a.dp(560f)) * 0.5f);
        float top = safeT + a.dp(8f);
        float barCy = top + a.dp(24f);
        drawBackButton(c, left + a.dp(22f), barCy, a.dp(21f));
        a.text(c, "自制关卡", W * 0.5f, barCy, a.sp(24f), INK, a.displayBold,
                Paint.Align.CENTER, 0.05f);
        drawSoundButton(c, right - a.dp(22f), barCy, a.dp(21f));

        float btnW = Math.min(right - left - a.dp(20f), a.dp(326f));
        float btnL = W * 0.5f - btnW * 0.5f;
        float btnR = btnL + btnW;
        float btnT = top + a.dp(57f);
        float btnB = btnT + a.dp(48f);
        boolean newDown = pressedHot != null && pressedHot.kind == HOT_CUSTOM_NEW;
        drawFilledButton(c, btnL, btnT, btnR, btnB, "新建关卡", newDown,
                a.dp(20f), a.sp(17.5f), true);
        hits.add(new Hot(HOT_CUSTOM_NEW, 0, 0, btnL, btnT, btnR, btnB, true));

        levelsListTop = btnB + a.dp(12f);
        levelsListBottom = H - safeB - a.dp(8f);
        final int n = customStore.list.size();
        if (n == 0) {
            levelsMaxScroll = 0f;
            levelsScrollY = 0f;
            drawCustomEmpty(c, levelsListTop, levelsListBottom, now);
            return;
        }
        final float cardH = a.dp(96f);
        final float gap = a.dp(10f);
        final float contentH = a.dp(2f) + n * (cardH + gap) + a.dp(6f);
        levelsMaxScroll = Math.max(0f, contentH - (levelsListBottom - levelsListTop));
        if (!scroller.isFinished() && scroller.computeScrollOffset()) {
            levelsScrollY = clamp(scroller.getCurrY(), 0f, levelsMaxScroll);
        }
        levelsScrollY = clamp(levelsScrollY, 0f, levelsMaxScroll);

        c.save();
        c.clipRect(0f, levelsListTop, W, levelsListBottom);
        float baseY = levelsListTop - levelsScrollY + a.dp(2f);
        for (int i = 0; i < n; i++) {
            float t = baseY + i * (cardH + gap);
            float b = t + cardH;
            if (b < levelsListTop - a.dp(4f) || t > levelsListBottom + a.dp(4f)) continue;
            drawCustomCard(c, i, customStore.list.get(i), left, right, t, b, now);
        }
        c.restore();
        drawScrollbar(c, right, contentH);
    }

    private void drawCustomEmpty(Canvas c, float top, float bottom, long now) {
        float cx = viewW * 0.5f;
        float mid = top + (bottom - top) * 0.44f;
        a.circle(c, cx, mid - a.dp(42f), a.dp(53f), alpha(FOREST, 18));
        a.circle(c, cx, mid - a.dp(42f), a.dp(41f), alpha(CREAM, 232));
        a.circleStroke(c, cx, mid - a.dp(42f), a.dp(41f), a.dp(1.2f), alpha(BORDER, 175));
        a.drawTarget(c, cx + a.dp(24f), mid - a.dp(34f), a.dp(40f));
        a.drawCrate(c, cx - a.dp(15f), mid - a.dp(43f), a.dp(49f), false, true, now);
        a.leaf(c, cx + a.dp(36f), mid - a.dp(80f), a.dp(19f), -0.8f, alpha(MOSS, 185));
        a.circle(c, cx - a.dp(39f), mid - a.dp(72f), a.dp(3.5f), alpha(GOLD, 200));
        a.circle(c, cx - a.dp(54f), mid - a.dp(46f), a.dp(2.2f), alpha(GOLD, 150));

        a.text(c, "还没有自己的木匣阵", cx, mid + a.dp(33f), a.sp(22f), INK,
                a.displayBold, Paint.Align.CENTER, 0.03f);
        a.text(c, "点「新建关卡」，亲手摆下木箱与目标，", cx, mid + a.dp(68f),
                a.sp(12.5f), INK_SOFT, a.body, Paint.Align.CENTER, 0.015f);
        a.text(c, "做一道只属于你的谜题。", cx, mid + a.dp(90f),
                a.sp(12.5f), INK_SOFT, a.body, Paint.Align.CENTER, 0.015f);
    }

    private void drawCustomChip(Canvas c, float l, float t, float r, float b,
                                String label, int kind, int index, boolean accent) {
        boolean down = pressedHot != null && pressedHot.kind == kind && pressedHot.index == index;
        float oy = down ? a.dp(1.2f) : 0f;
        int base = accent ? TERRACOTTA : FOREST;
        a.round(c, l, t + oy, r, b + oy, a.dp(10f), alpha(base, down ? 38 : 22));
        a.ring(c, l + a.dp(0.4f), t + oy + a.dp(0.4f), r - a.dp(0.4f), b + oy - a.dp(0.4f),
                a.dp(10f), a.dp(1.0f), alpha(base, accent ? 130 : 95));
        a.text(c, label, (l + r) * 0.5f, (t + b) * 0.5f + oy, a.sp(10.8f),
                accent ? TERRACOTTA_DARK : FOREST, a.bodyBold, Paint.Align.CENTER, 0.01f);
        addListHit(kind, index, l - a.dp(2f), t - a.dp(2f), r + a.dp(2f), b + a.dp(2f));
    }

    private void drawCustomCard(Canvas c, int listIndex, CustomLevel cl,
                                float l, float r, float t, float b, long now) {
        boolean completed = cl.bestMoves > 0;
        boolean pressed = pressedHot != null && pressedHot.kind == HOT_CUSTOM_PLAY
                && pressedHot.index == listIndex;
        float oy = pressed ? a.dp(1.5f) : 0f;
        float rad = a.dp(20f);
        a.round(c, l, t + a.dp(4f), r, b + a.dp(4f), rad, alpha(INK, 26));
        a.round(c, l, t + oy, r, b + oy, rad, completed ? 0xFFFFF7E8 : 0xFFFFF2DE);
        a.ring(c, l + a.dp(0.8f), t + oy + a.dp(0.8f), r - a.dp(0.8f), b + oy - a.dp(0.8f),
                rad, a.dp(1.2f), alpha(completed ? 0xFFD9AE63 : 0xFFD4BA90, completed ? 225 : 215));

        a.text(c, cl.name, l + a.dp(17f), t + oy + a.dp(27f), a.sp(18f), INK,
                a.displayBold, Paint.Align.LEFT, 0.025f);

        String meta = cl.cols + " × " + cl.height + " · 木箱 " + cl.boxCount + " · "
                + (completed ? "最佳 " + cl.bestMoves + " 步" : "等待挑战");
        a.text(c, meta, l + a.dp(17f), b + oy - a.dp(20f), a.sp(10.6f), INK_SOFT,
                a.body, Paint.Align.LEFT, 0.012f);

        String go = "去挑战";
        float gs = a.sp(11.2f);
        float gw = a.textWidth(go, gs, a.bodyBold, 0.02f);
        float gx = r - a.dp(29f) - gw;
        a.text(c, go, gx, b + oy - a.dp(20f), gs, TERRACOTTA_DARK, a.bodyBold,
                Paint.Align.LEFT, 0.02f);
        a.arrowRight(c, gx + gw + a.dp(11f), b + oy - a.dp(20f), a.dp(15f), TERRACOTTA_DARK);

        addListHit(HOT_CUSTOM_PLAY, listIndex, l, t, r, b);

        float chipH = a.dp(28f);
        float chipW = a.dp(42f);
        float chipGap = a.dp(6f);
        float chipT = t + oy + a.dp(12f);
        float delR = r - a.dp(12f);
        float delL = delR - chipW;
        float editR = delL - chipGap;
        float editL = editR - chipW;
        drawCustomChip(c, editL, chipT, editR, chipT + chipH, "编辑",
                HOT_CUSTOM_EDIT, listIndex, false);
        drawCustomChip(c, delL, chipT, delR, chipT + chipH, "删除",
                HOT_CUSTOM_DELETE, listIndex, true);
    }

    // ---------------------------------------------------------------------------
    //  Screen 4 — paint-style level editor
    // ---------------------------------------------------------------------------

    private void promptNewCustomLevel() {
        if (screen != SCREEN_CUSTOM_LIST) return;
        sounds.click();
        final String[] options = {"小 · 7 × 7", "中 · 9 × 9", "大 · 11 × 11"};
        new AlertDialog.Builder(activity)
                .setTitle("新建自制关卡")
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int size = which == 0 ? 7 : (which == 1 ? 9 : 11);
                        enterEditorNew(size);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openCustomForPlay(int index) {
        if (index < 0 || index >= customStore.list.size()) return;
        startCustomLevel(customStore.list.get(index));
    }

    private void openEditorExisting(int index) {
        if (index < 0 || index >= customStore.list.size()) return;
        enterEditorExisting(customStore.list.get(index));
    }

    private void enterEditorNew(int size) {
        edCols = size;
        edRows = size;
        edCustomId = 0;
        edName = "";
        edTool = 0;
        edDirty = false;
        edPainting = false;
        edLastCell = -1;
        initEditorBlank();
        screen = SCREEN_EDITOR;
        pressedHot = null;
        toastText = null;
        setKeepScreenOn(true);
        sounds.click();
        invalidate();
    }

    private void enterEditorExisting(CustomLevel c) {
        edCols = c.cols;
        edRows = c.height;
        edCustomId = c.id;
        edName = c.name;
        edTool = 0;
        edDirty = false;
        edPainting = false;
        edLastCell = -1;
        edCells = new int[edRows][edCols];
        for (int r = 0; r < edRows; r++) {
            String line = c.map[r];
            for (int cc = 0; cc < edCols; cc++) {
                char ch = cc < line.length() ? line.charAt(cc) : ' ';
                int v = 0;
                if (ch == '#') v = CELL_WALL;
                else if (ch != ' ') {
                    if (ch == '.' || ch == '*' || ch == '+') v |= CELL_TARGET;
                    if (ch == '$' || ch == '*') v |= CELL_BOX;
                    if (ch == '@' || ch == '+') v |= CELL_PLAYER;
                }
                edCells[r][cc] = v;
            }
        }
        screen = SCREEN_EDITOR;
        pressedHot = null;
        toastText = null;
        setKeepScreenOn(true);
        sounds.click();
        invalidate();
    }

    private void initEditorBlank() {
        edCells = new int[edRows][edCols];
        for (int r = 0; r < edRows; r++) {
            for (int cc = 0; cc < edCols; cc++) {
                if (r == 0 || cc == 0 || r == edRows - 1 || cc == edCols - 1) {
                    edCells[r][cc] = CELL_WALL;
                }
            }
        }
        edCells[edRows / 2][edCols / 2] = CELL_PLAYER;
    }

    private void applyEditorCell(int r, int c) {
        if (edCells == null || r < 0 || c < 0 || r >= edRows || c >= edCols) return;
        int old = edCells[r][c];
        int next = old;
        if (edTool == 0) {
            next = 0;
        } else if (edTool == 1) {
            next = CELL_WALL;
        } else if (edTool == 2) {
            if ((old & CELL_WALL) != 0) next = CELL_TARGET;
            else next = old ^ CELL_TARGET;
        } else if (edTool == 3) {
            if ((old & CELL_PLAYER) != 0) return;
            if ((old & CELL_BOX) != 0) next = old & ~CELL_BOX;
            else if ((old & CELL_WALL) != 0) next = CELL_BOX;
            else next = old | CELL_BOX;
        } else if (edTool == 4) {
            for (int rr = 0; rr < edRows; rr++) {
                for (int cc = 0; cc < edCols; cc++) {
                    if ((edCells[rr][cc] & CELL_PLAYER) != 0) {
                        edCells[rr][cc] &= ~CELL_PLAYER;
                    }
                }
            }
            next = (old & ~(CELL_WALL | CELL_BOX)) | CELL_PLAYER;
        }
        if (edTool != 4 && next == old) {
            // Still count a tap as an edit so the unsaved marker responds.
            edDirty = true;
            return;
        }
        edCells[r][c] = next;
        edDirty = true;
        invalidate();
    }

    private int countEditorCells(int flag) {
        int n = 0;
        if (edCells == null) return 0;
        for (int r = 0; r < edRows; r++) {
            for (int cc = 0; cc < edCols; cc++) {
                if ((edCells[r][cc] & flag) != 0) n++;
            }
        }
        return n;
    }

    private String[] editorToRows() {
        String[] result = new String[edRows];
        for (int r = 0; r < edRows; r++) {
            char[] line = new char[edCols];
            for (int cc = 0; cc < edCols; cc++) {
                int v = edCells[r][cc];
                boolean isWall = (v & CELL_WALL) != 0;
                boolean isTarget = (v & CELL_TARGET) != 0;
                boolean isBox = (v & CELL_BOX) != 0;
                boolean isPlayer = (v & CELL_PLAYER) != 0;
                char ch;
                if (isWall) ch = '#';
                else if (isBox) ch = isTarget ? '*' : '$';
                else if (isPlayer) ch = isTarget ? '+' : '@';
                else if (isTarget) ch = '.';
                else ch = ' ';
                line[cc] = ch;
            }
            result[r] = new String(line);
        }
        return result;
    }

    private String validateEditor() {
        if (edCells == null || edCols < 5 || edRows < 5) return "画布还没有准备好";
        for (int cc = 0; cc < edCols; cc++) {
            if ((edCells[0][cc] & CELL_WALL) == 0
                    || (edCells[edRows - 1][cc] & CELL_WALL) == 0) {
                return "最外圈需要全部是高墙";
            }
        }
        for (int r = 0; r < edRows; r++) {
            if ((edCells[r][0] & CELL_WALL) == 0
                    || (edCells[r][edCols - 1] & CELL_WALL) == 0) {
                return "最外圈需要全部是高墙";
            }
        }
        if (countEditorCells(CELL_PLAYER) != 1) return "请放置一个搬运工";
        int boxes = countEditorCells(CELL_BOX);
        int targets = countEditorCells(CELL_TARGET);
        if (boxes == 0) return "至少放置一只木箱";
        if (boxes > 8) return "木箱最多放置 8 只";
        if (targets == 0) return "至少放置一个目标";
        if (boxes != targets) return "木箱和目标数量要相同";
        boolean allHome = true;
        for (int r = 0; r < edRows; r++) {
            for (int cc = 0; cc < edCols; cc++) {
                int v = edCells[r][cc];
                if ((v & CELL_BOX) != 0 && (v & CELL_TARGET) == 0) {
                    allHome = false;
                    break;
                }
            }
            if (!allHome) break;
        }
        if (allHome) return "木箱不能一开始就全部归位";
        return null;
    }

    private void editorSave(final boolean playAfter) {
        if (screen != SCREEN_EDITOR) return;
        String error = validateEditor();
        if (error != null) {
            sounds.blocked();
            haptic(HapticFeedbackConstants.CLOCK_TICK);
            showToast(error);
            return;
        }
        final String[] rows = editorToRows();
        if (edCustomId == 0) {
            final EditText input = new EditText(activity);
            input.setSingleLine(true);
            input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(10)});
            String suggestion = "自制关卡 " + customStore.nextNumber();
            input.setText(suggestion);
            input.setSelection(0, suggestion.length());
            input.setContentDescription("关卡名称");
            final AlertDialog dialog = new AlertDialog.Builder(activity)
                    .setTitle("给自制关卡起个名字")
                    .setView(input)
                    .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int which) {
                            String name = input.getText().toString().trim();
                            if (name.length() == 0) name = "自制关卡 " + customStore.nextNumber();
                            CustomLevel c = customStore.add(name, rows);
                            edCustomId = c.id;
                            edName = c.name;
                            edDirty = false;
                            if (playAfter) {
                                startCustomLevel(c);
                            } else {
                                sounds.click();
                                showToast("关卡已保存");
                                invalidate();
                            }
                        }
                    })
                    .setNegativeButton("取消", null)
                    .create();
            dialog.setOnShowListener(new DialogInterface.OnShowListener() {
                @Override
                public void onShow(DialogInterface d) {
                    input.requestFocus();
                    if (dialog.getWindow() != null) {
                        dialog.getWindow().setSoftInputMode(
                                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
                    }
                    input.setSelection(0, input.length());
                }
            });
            dialog.show();
        } else {
            customStore.update(edCustomId, edName, rows);
            edDirty = false;
            if (playAfter) {
                CustomLevel c = customStore.find(edCustomId);
                if (c != null) startCustomLevel(c);
            } else {
                sounds.click();
                showToast("已保存修改");
                invalidate();
            }
        }
    }

    private void confirmClearEditor() {
        if (screen != SCREEN_EDITOR) return;
        new AlertDialog.Builder(activity)
                .setTitle("清空画布？")
                .setMessage("所有木箱、目标和内墙都会清除，画布会回到空白状态。")
                .setPositiveButton("清空", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        initEditorBlank();
                        edTool = 0;
                        edDirty = true;
                        edPainting = false;
                        edLastCell = -1;
                        sounds.reset();
                        invalidate();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmDeleteCustom(final int index) {
        if (index < 0 || index >= customStore.list.size()) return;
        final CustomLevel c = customStore.list.get(index);
        new AlertDialog.Builder(activity)
                .setTitle("删除「" + c.name + "」？")
                .setMessage("删除后无法恢复。")
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        customStore.delete(c.id);
                        if (playingCustomId == c.id) playingCustomId = -1;
                        if (edCustomId == c.id) edCustomId = 0;
                        sounds.click();
                        showToast("已删除「" + c.name + "」");
                        invalidate();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void requestExitEditor() {
        if (!edDirty) {
            enterCustomList();
            return;
        }
        new AlertDialog.Builder(activity)
                .setTitle("放弃未保存的修改？")
                .setMessage("离开后，这次在画布上的改动不会保留。")
                .setPositiveButton("放弃", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        enterCustomList();
                    }
                })
                .setNegativeButton("继续编辑", null)
                .show();
    }

    private void drawEditor(Canvas c, long now) {
        drawBackground(c);
        final float W = viewW, H = viewH;
        float left = Math.max(safeL + a.dp(13f), (W - a.dp(560f)) * 0.5f);
        float right = Math.min(W - safeR - a.dp(13f), (W + a.dp(560f)) * 0.5f);
        float contentW = right - left;
        float top = safeT + a.dp(8f);
        float barCy = top + a.dp(22f);
        drawBackButton(c, left + a.dp(22f), barCy, a.dp(21f));
        a.text(c, "布置木匣", W * 0.5f, barCy, a.sp(21f), INK, a.displayBold,
                Paint.Align.CENTER, 0.05f);

        float saveW = a.dp(62f);
        float saveH = a.dp(34f);
        float saveR = right;
        float saveL = saveR - saveW;
        float saveT = barCy - saveH * 0.5f;
        float saveB = saveT + saveH;
        boolean saveDown = pressedHot != null && pressedHot.kind == HOT_EDITOR_SAVE;
        float saveOy = saveDown ? a.dp(1.4f) : 0f;
        a.round(c, saveL, saveT + a.dp(2.5f), saveR, saveB + a.dp(2.5f), saveH * 0.5f, alpha(INK, 40));
        a.round(c, saveL, saveT + saveOy, saveR, saveB + saveOy, saveH * 0.5f,
                saveDown ? FOREST_DEEP : FOREST);
        a.text(c, "保存", (saveL + saveR) * 0.5f, (saveT + saveB) * 0.5f + saveOy,
                a.sp(13f), CREAM, a.bodyBold, Paint.Align.CENTER, 0.04f);
        if (edDirty) {
            a.circle(c, saveR - a.dp(2f), saveT + a.dp(2f), a.dp(4.2f), TERRACOTTA);
            a.circleStroke(c, saveR - a.dp(2f), saveT + a.dp(2f), a.dp(4.2f), a.dp(1.4f), CREAM);
        }
        hits.add(new Hot(HOT_EDITOR_SAVE, 0, 0, saveL - a.dp(2f), saveT - a.dp(3f),
                saveR + a.dp(2f), saveB + a.dp(4f), true));

        int boxes = countEditorCells(CELL_BOX);
        int targets = countEditorCells(CELL_TARGET);
        String meta = "木箱 " + boxes + "   ·   目标 " + targets + "   ·   画布 " + edCols + " × " + edRows;
        a.text(c, meta, W * 0.5f, top + a.dp(56f), a.sp(11.3f),
                boxes > 0 && boxes == targets ? FOREST : TERRACOTTA_DARK,
                a.bodyBold, Paint.Align.CENTER, 0.035f);
        a.text(c, "点按或拖动绘制 · 外圈须为高墙 · 木箱可叠在目标上", W * 0.5f,
                top + a.dp(75f), a.sp(10.1f), INK_SOFT, a.body, Paint.Align.CENTER, 0.01f);

        float bottom = H - safeB - a.dp(10f);
        float btnH = a.dp(52f);
        float btnTop = bottom - btnH;
        float gap = a.dp(12f);
        float btnW = Math.min(a.dp(164f), (contentW - gap) * 0.5f);
        float groupL = W * 0.5f - btnW - gap * 0.5f;
        float clearL = groupL;
        float clearR = clearL + btnW;
        float playL = clearR + gap;
        float playR = playL + btnW;

        float paletteH = a.dp(60f);
        float paletteTop = btnTop - a.dp(12f) - paletteH;
        float boardAvailT = top + a.dp(90f);
        float boardAvailB = paletteTop - a.dp(10f);
        float availW = contentW;
        float availH = Math.max(a.dp(100f), boardAvailB - boardAvailT);
        float pad = a.dp(8f);
        float cell = Math.min((availW - 2f * pad) / edCols, (availH - 2f * pad) / edRows);
        if (cell > a.dp(68f)) cell = a.dp(68f);
        if (cell < a.dp(16f)) cell = a.dp(16f);
        pad = clamp(cell * 0.14f, a.dp(5f), a.dp(10f));
        cell = Math.min((availW - 2f * pad) / edCols, (availH - 2f * pad) / edRows);
        if (cell > a.dp(68f)) cell = a.dp(68f);
        float frameW = edCols * cell + 2f * pad;
        float frameH = edRows * cell + 2f * pad;
        edFrameL = left + (availW - frameW) * 0.5f;
        edFrameT = boardAvailT + (availH - frameH) * 0.5f;
        edFrameR = edFrameL + frameW;
        edFrameB = edFrameT + frameH;
        edGridL = edFrameL + pad;
        edGridT = edFrameT + pad;
        edCell = cell;
        drawEditorBoard(c, now);

        float palW = Math.min(contentW, a.dp(376f));
        float palL = W * 0.5f - palW * 0.5f;
        float pGap = a.dp(6f);
        float toolW = (palW - pGap * 4f) / 5f;
        for (int i = 0; i < 5; i++) {
            float tl = palL + i * (toolW + pGap);
            drawEditorTool(c, i, tl, paletteTop, tl + toolW, paletteTop + paletteH, now);
        }

        boolean clearDown = pressedHot != null && pressedHot.kind == HOT_EDITOR_CLEAR;
        drawOutlinedButton(c, clearL, btnTop, clearR, btnTop + btnH, "清空", clearDown,
                a.dp(19f), a.sp(15.5f), true);
        hits.add(new Hot(HOT_EDITOR_CLEAR, 0, 0, clearL, btnTop, clearR, btnTop + btnH, true));
        boolean playDown = pressedHot != null && pressedHot.kind == HOT_EDITOR_PLAY;
        drawFilledButton(c, playL, btnTop, playR, btnTop + btnH, "试玩", playDown,
                a.dp(20f), a.sp(17.5f), true);
        hits.add(new Hot(HOT_EDITOR_PLAY, 0, 0, playL, btnTop, playR, btnTop + btnH, true));
    }

    private void drawEditorBoard(Canvas c, long now) {
        final float L = edGridL;
        final float T = edGridT;
        final float cell = edCell;
        float framePad = L - edFrameL;
        float rad = framePad + a.dp(10f);
        a.round(c, edFrameL, edFrameT + a.dp(5f), edFrameR, edFrameB + a.dp(5f),
                rad, alpha(INK, 52));
        a.round(c, edFrameL, edFrameT, edFrameR, edFrameB, rad, 0xFF1E352C);
        a.ring(c, edFrameL + a.dp(1.8f), edFrameT + a.dp(1.8f),
                edFrameR - a.dp(1.8f), edFrameB - a.dp(1.8f), rad - a.dp(1.8f),
                a.dp(1.0f), alpha(GOLD, 70));

        for (int r = 0; r < edRows; r++) {
            for (int cc = 0; cc < edCols; cc++) {
                if ((edCells[r][cc] & CELL_WALL) == 0) {
                    a.drawFloorTile(c, L + cc * cell, T + r * cell,
                            L + (cc + 1) * cell, T + (r + 1) * cell, cell, r, cc);
                }
            }
        }
        for (int r = 0; r < edRows; r++) {
            for (int cc = 0; cc < edCols; cc++) {
                int v = edCells[r][cc];
                if ((v & CELL_TARGET) != 0 && (v & CELL_WALL) == 0) {
                    a.drawTarget(c, L + (cc + 0.5f) * cell, T + (r + 0.5f) * cell, cell);
                }
            }
        }
        for (int r = 0; r < edRows; r++) {
            for (int cc = 0; cc < edCols; cc++) {
                if ((edCells[r][cc] & CELL_WALL) != 0) {
                    a.drawWallTile(c, L + cc * cell, T + r * cell,
                            L + (cc + 1) * cell, T + (r + 1) * cell, cell, r, cc);
                }
            }
        }
        for (int r = 0; r < edRows; r++) {
            for (int cc = 0; cc < edCols; cc++) {
                int v = edCells[r][cc];
                float cx = L + (cc + 0.5f) * cell;
                float cy = T + (r + 0.5f) * cell;
                if ((v & CELL_BOX) != 0) {
                    a.drawCrate(c, cx, cy, cell * 0.94f, (v & CELL_TARGET) != 0, true, now);
                }
                if ((v & CELL_PLAYER) != 0) {
                    a.drawPlayer(c, cx, cy, cell * 1.075f, DIR_D, -1f, now);
                }
            }
        }
    }

    private void drawEditorTool(Canvas c, int idx, float l, float t, float r, float b, long now) {
        boolean selected = edTool == idx;
        int fill = selected ? FOREST : alpha(0xFFFFF5E2, 236);
        int fg = selected ? CREAM : INK;
        int border = selected ? FOREST : alpha(BORDER, 185);
        float rad = a.dp(15f);
        a.round(c, l, t + a.dp(3f), r, b + a.dp(3f), rad, alpha(INK, selected ? 38 : 20));
        a.round(c, l, t, r, b, rad, fill);
        a.ring(c, l + a.dp(0.7f), t + a.dp(0.7f), r - a.dp(0.7f), b - a.dp(0.7f),
                rad, a.dp(1.1f), border);
        float cx = (l + r) * 0.5f;
        float cy = t + (b - t) * 0.34f;
        float size = a.dp(22f);
        if (selected && (idx == 1 || idx == 4)) {
            a.circle(c, cx, cy, size * 0.70f, alpha(CREAM, 238));
        }
        if (idx == 0) {
            a.round(c, cx - size * 0.42f, cy - size * 0.42f, cx + size * 0.42f,
                    cy + size * 0.42f, size * 0.16f, 0xFFEEDFC3);
            a.ring(c, cx - size * 0.42f, cy - size * 0.42f, cx + size * 0.42f,
                    cy + size * 0.42f, size * 0.16f, a.dp(1.2f), alpha(0xFFAA8D62, 175));
        } else if (idx == 1) {
            a.drawWallTile(c, cx - size * 0.58f, cy - size * 0.58f,
                    cx + size * 0.58f, cy + size * 0.58f, size * 1.16f, 1, 1);
        } else if (idx == 2) {
            a.drawTarget(c, cx, cy, size * 1.2f);
        } else if (idx == 3) {
            a.drawCrate(c, cx, cy, size * 1.16f, false, false, now);
        } else {
            a.drawPlayer(c, cx, cy + a.dp(1f), size * 1.28f, DIR_D, -1f, now);
        }
        a.text(c, TOOL_NAMES[idx], cx, t + (b - t) * 0.765f, a.sp(11.2f), fg,
                a.bodyBold, Paint.Align.CENTER, 0.035f);
        hits.add(new Hot(HOT_EDITOR_TOOL, idx, 0, l, t, r, b, true));
    }

    // ---------------------------------------------------------------------------
    //  Screen 5 — board
    // ---------------------------------------------------------------------------

    private void drawGame(Canvas c, long now) {
        drawBackground(c);
        if (!won && pendingWinAt > 0L && now >= pendingWinAt) {
            triggerWin(now);
        }
        final float W = viewW, H = viewH;
        float gLeft = Math.max(safeL + a.dp(13f), (W - a.dp(560f)) * 0.5f);
        float gRight = Math.min(W - safeR - a.dp(13f), (W + a.dp(560f)) * 0.5f);
        float contentW = gRight - gLeft;
        float top = safeT + a.dp(7f);
        float barH = a.dp(52f);
        float barCy = top + barH * 0.5f;

        drawBackButton(c, gLeft + a.dp(22f), barCy, a.dp(21f));
        drawSoundButton(c, gRight - a.dp(22f), barCy, a.dp(21f));
        String topLine = customPlay
                ? "我的木匣阵 · " + cols + " × " + rows
                : String.format(Locale.US, "第 %02d 关 · 共 %d 关", levelIndex + 1, total);
        a.text(c, topLine, W * 0.5f, barCy - a.dp(10f), a.sp(10.4f), INK_SOFT, a.bodyBold,
                Paint.Align.CENTER, 0.10f);
        a.text(c, currentLevel.name, W * 0.5f, barCy + a.dp(11f), a.sp(21f),
                INK, a.displayBold, Paint.Align.CENTER, 0.05f);

        // Three quiet counters in one soft card.
        float statsT = top + barH + a.dp(1f);
        float statsB = statsT + a.dp(52f);
        a.round(c, gLeft, statsT + a.dp(3f), gRight, statsB + a.dp(3f), a.dp(18f), alpha(INK, 25));
        a.round(c, gLeft, statsT, gRight, statsB, a.dp(18f), alpha(0xFFFFF5E2, 234));
        a.ring(c, gLeft + a.dp(0.6f), statsT + a.dp(0.6f), gRight - a.dp(0.6f), statsB - a.dp(0.6f),
                a.dp(18f), a.dp(1.05f), alpha(BORDER, 180));
        float colW = contentW / 3f;
        for (int i = 1; i <= 2; i++) {
            a.line(c, gLeft + colW * i, statsT + a.dp(14f), gLeft + colW * i,
                    statsB - a.dp(14f), a.dp(1f), alpha(INK, 27));
        }
        int bestValue = 0;
        if (customPlay) {
            CustomLevel cc = customStore.find(playingCustomId);
            if (cc != null) bestValue = cc.bestMoves;
        } else if (progress.completed(levelIndex)) {
            bestValue = progress.bestMoves(levelIndex);
        }
        String best = bestValue > 0 ? String.valueOf(bestValue) : "—";
        String[] vals = {String.valueOf(moves), String.valueOf(pushes), best};
        String[] labs = {"步 数", "推 动", "最 佳"};
        for (int i = 0; i < 3; i++) {
            float ccx = gLeft + colW * (i + 0.5f);
            a.text(c, vals[i], ccx, statsT + a.dp(19f), a.sp(21f), INK, a.displayBold,
                    Paint.Align.CENTER, 0.02f);
            a.text(c, labs[i], ccx, statsT + a.dp(38f), a.sp(9.3f), INK_SOFT, a.body,
                    Paint.Align.CENTER, 0.05f);
        }

        // Swipe-only gameplay leaves room for two generous action pills and a quiet hint.
        float actionGap = a.dp(12f);
        float controlsBottom = H - safeB - a.dp(10f);
        actionH = a.dp(54f);
        actionTop = controlsBottom - actionH;
        float hintCy = actionTop - a.dp(17f);
        float btnW = Math.min(a.dp(150f), (contentW - actionGap) * 0.5f);
        float groupW = btnW * 2f + actionGap;
        float groupL = (W - groupW) * 0.5f;
        undoBtnL = groupL;
        undoBtnR = undoBtnL + btnW;
        resetBtnL = undoBtnR + actionGap;
        resetBtnR = resetBtnL + btnW;

        // Board geometry: largest square cells that respect the available rectangle.
        float boardAvailL = gLeft;
        float boardAvailR = gRight;
        float boardAvailT = statsB + a.dp(9f);
        float boardAvailB = hintCy - a.dp(22f);
        float availW = boardAvailR - boardAvailL;
        float availH = boardAvailB - boardAvailT;
        float pad = a.dp(8f);
        float cell = Math.min((availW - 2f * pad) / cols, (availH - 2f * pad) / rows);
        if (cell > a.dp(78f)) cell = a.dp(78f);
        if (cell < a.dp(14f)) cell = a.dp(14f);
        pad = clamp(cell * 0.14f, a.dp(5f), a.dp(11f));
        cell = Math.min((availW - 2f * pad) / cols, (availH - 2f * pad) / rows);
        if (cell > a.dp(78f)) cell = a.dp(78f);
        float frameW = cols * cell + 2f * pad;
        float frameH = rows * cell + 2f * pad;
        boardFrameL = boardAvailL + (availW - frameW) * 0.5f;
        boardFrameT = boardAvailT + (availH - frameH) * 0.5f;
        boardFrameR = boardFrameL + frameW;
        boardFrameB = boardFrameT + frameH;
        boardGridL = boardFrameL + pad;
        boardGridT = boardFrameT + pad;
        boardCell = cell;

        float enter = clamp((now - boardInStart) / (float) BOARD_IN_MS, 0f, 1f);
        float scale = 0.973f + 0.027f * easeOutCubic(enter);
        c.save();
        c.translate((boardFrameL + boardFrameR) * 0.5f, (boardFrameT + boardFrameB) * 0.5f);
        c.scale(scale, scale);
        c.translate(-(boardFrameL + boardFrameR) * 0.5f, -(boardFrameT + boardFrameB) * 0.5f);
        drawBoard(c, now);
        c.restore();

        drawControls(c, now, !won);
        if (won && (customPlay || winOutcome != null)) drawWinOverlay(c, now);
    }

    private void drawBoard(Canvas c, long now) {
        final float L = boardGridL;
        final float T = boardGridT;
        final float cell = boardCell;
        float framePad = L - boardFrameL;
        float rad = framePad + a.dp(12f);

        a.round(c, boardFrameL, boardFrameT + a.dp(6f), boardFrameR, boardFrameB + a.dp(6f),
                rad, alpha(INK, 56));
        a.round(c, boardFrameL, boardFrameT, boardFrameR, boardFrameB, rad, 0xFF1E352C);
        a.ring(c, boardFrameL + a.dp(1.8f), boardFrameT + a.dp(1.8f),
                boardFrameR - a.dp(1.8f), boardFrameB - a.dp(1.8f), rad - a.dp(1.8f),
                a.dp(1.0f), alpha(GOLD, 70));

        for (int r = 0; r < rows; r++) {
            for (int cc = 0; cc < cols; cc++) {
                if (!wall[r][cc]) {
                    a.drawFloorTile(c, L + cc * cell, T + r * cell,
                            L + (cc + 1) * cell, T + (r + 1) * cell, cell, r, cc);
                }
            }
        }
        for (int r = 0; r < rows; r++) {
            for (int cc = 0; cc < cols; cc++) {
                if (goal[r][cc] && !wall[r][cc]) {
                    a.drawTarget(c, L + (cc + 0.5f) * cell, T + (r + 0.5f) * cell, cell);
                }
            }
        }
        for (int r = 0; r < rows; r++) {
            for (int cc = 0; cc < cols; cc++) {
                if (wall[r][cc]) {
                    a.drawWallTile(c, L + cc * cell, T + r * cell,
                            L + (cc + 1) * cell, T + (r + 1) * cell, cell, r, cc);
                }
            }
        }

        // Sort the handful of boxes and the keeper back-to-front.
        Box[] order = new Box[boxes.length];
        int n = 0;
        for (Box b : boxes) {
            float y = boxDrawR(b, now);
            int j = n;
            while (j > 0 && boxDrawR(order[j - 1], now) > y) {
                order[j] = order[j - 1];
                j--;
            }
            order[j] = b;
            n++;
        }

        float pCol = playerDrawC(now);
        float pRow = playerDrawR(now);
        float pX = L + (pCol + 0.5f) * cell;
        float pY = T + (pRow + 0.5f) * cell;
        if (bumpStart > 0L) {
            float u = (now - bumpStart) / (float) BUMP_MS;
            if (u < 1f) {
                float away = (float) Math.sin(Math.PI * clamp(u, 0f, 1f)) * cell * 0.105f;
                pX += DC[bumpDir] * away;
                pY += DR[bumpDir] * away;
            }
        }
        float phase = (now - pAnimStart) / (float) MOVE_MS;
        if (phase >= 1f) phase = -1f;

        boolean playerDrawn = false;
        for (Box b : order) {
            float bRow = boxDrawR(b, now);
            if (!playerDrawn && pRow <= bRow) {
                a.drawPlayer(c, pX, pY, cell * 1.075f, facing, phase, now);
                playerDrawn = true;
            }
            float bx = L + (boxDrawC(b, now) + 0.5f) * cell;
            float by = T + (bRow + 0.5f) * cell;
            a.drawCrate(c, bx, by, cell * 0.94f, goal[b.r][b.c], true, now);
        }
        if (!playerDrawn) {
            a.drawPlayer(c, pX, pY, cell * 1.075f, facing, phase, now);
        }
    }

    private void drawControls(Canvas c, long now, boolean addHits) {
        boolean active = canControl();
        a.text(c, "在棋盘上滑动，让木箱归位。", viewW * 0.5f, actionTop - a.dp(17f),
                a.sp(11.2f), INK_SOFT, a.body, Paint.Align.CENTER, 0.035f);

        // --- Undo / restart -----------------------------------------------------
        boolean pressedUndo = pressedHot != null && pressedHot.kind == HOT_UNDO;
        boolean pressedReset = pressedHot != null && pressedHot.kind == HOT_RESET;
        boolean undoEnabled = active && !undoStack.isEmpty();
        boolean resetEnabled = active && moves > 0;
        drawActionButton(c, undoBtnL, actionTop, undoBtnR, actionTop + actionH, HOT_UNDO, undoEnabled,
                pressedUndo, false, "撤销", undoIcon, addHits);
        drawActionButton(c, resetBtnL, actionTop, resetBtnR, actionTop + actionH, HOT_RESET, resetEnabled,
                pressedReset, true, "重来", resetIcon, addHits);
    }

    private interface SmallIcon {
        void draw(Canvas c, float cx, float cy, float size, int color);
    }

    private final SmallIcon undoIcon = new SmallIcon() {
        @Override
        public void draw(Canvas c, float cx, float cy, float size, int color) {
            a.undoIcon(c, cx, cy, size, color);
        }
    };
    private final SmallIcon resetIcon = new SmallIcon() {
        @Override
        public void draw(Canvas c, float cx, float cy, float size, int color) {
            a.resetIcon(c, cx, cy, size, color);
        }
    };

    private void drawActionButton(Canvas c, float l, float t, float r, float b, int kind,
                                  boolean enabled, boolean pressed, boolean accent,
                                  String label, SmallIcon icon, boolean addHit) {
        float radius = a.dp(19f);
        float oy = pressed && enabled ? a.dp(1.6f) : 0f;
        int fillCol = !enabled ? alpha(0xFFFFF5E2, 135) : (pressed ? 0xFFF1E0C5 : 0xFFFFF5E2);
        int borderCol = !enabled ? alpha(BORDER, 95)
                : (accent ? alpha(TERRACOTTA, 155) : alpha(BORDER, 195));
        int fg = !enabled ? alpha(INK_SOFT, 120) : (accent ? TERRACOTTA_DARK : INK);
        a.round(c, l, t + a.dp(3f), r, b + a.dp(3f), radius, alpha(INK, enabled ? 26 : 10));
        a.round(c, l, t + oy, r, b + oy, radius, fillCol);
        a.ring(c, l + a.dp(0.7f), t + oy + a.dp(0.7f), r - a.dp(0.7f), b + oy - a.dp(0.7f),
                radius, a.dp(1.15f), borderCol);
        float iconSize = a.dp(20f);
        float textSize = a.sp(16.2f);
        float tw = a.textWidth(label, textSize, a.bodyBold, 0.02f);
        float gap = a.dp(7f);
        float totalW = iconSize + gap + tw;
        float start = (l + r - totalW) * 0.5f;
        float cy = (t + b) * 0.5f + oy;
        icon.draw(c, start + iconSize * 0.5f, cy, iconSize, fg);
        a.text(c, label, start + iconSize + gap, cy, textSize, fg, a.bodyBold,
                Paint.Align.LEFT, 0.02f);
        if (addHit) {
            hits.add(new Hot(kind, 0, 0, l, t, r, b, enabled));
        }
    }

    private void drawWinOverlay(Canvas c, long now) {
        float time = (now - winStart) / 1000f;
        float fade = clamp(time / 0.22f, 0f, 1f);
        float scrim = clamp(time / 0.22f, 0f, 1f);
        // A modal result card owns all touch input; do not leak taps to the top bar.
        hits.clear();
        tempPaint.setStyle(Paint.Style.FILL);
        tempPaint.setShader(null);
        tempPaint.setColor(alpha(0xFF13251E, (int) (158 * scrim)));
        c.drawRect(0f, 0f, viewW, viewH, tempPaint);
        drawParticles(c, now);

        float cardW = Math.min(viewW - a.dp(36f), a.dp(344f));
        float cardH = a.dp(404f);
        float availH = viewH - safeT - safeB;
        float cardL = (viewW - cardW) * 0.5f;
        float cardR = cardL + cardW;
        float cardT = safeT + (availH - cardH) * 0.5f;
        float cardB = cardT + cardH;
        float centerX = viewW * 0.5f;

        float appear = clamp((time - 0.035f) / 0.34f, 0f, 1f);
        float cs = 0.90f + 0.10f * easeOutBack(appear);
        c.save();
        c.translate(centerX, (cardT + cardB) * 0.5f);
        c.scale(cs, cs);
        c.translate(-centerX, -(cardT + cardB) * 0.5f);

        a.round(c, cardL, cardT + a.dp(10f), cardR, cardB + a.dp(10f), a.dp(28f),
                alpha(0xFF06130E, (int) (72 * fade)));
        a.round(c, cardL, cardT, cardR, cardB, a.dp(28f), 0xFFFFF7E7);
        a.ring(c, cardL + a.dp(1f), cardT + a.dp(1f), cardR - a.dp(1f), cardB - a.dp(1f),
                a.dp(27f), a.dp(1.2f), alpha(BORDER, 220));
        // Fine gold accent under the top edge.
        a.round(c, centerX - a.dp(22f), cardT, centerX + a.dp(22f), cardT + a.dp(3.5f),
                a.dp(2f), alpha(GOLD, 190));

        float ex = centerX;
        float ey = cardT + a.dp(55f);
        float er = a.dp(29f);
        a.circle(c, ex, ey, er + a.dp(7f), alpha(GOLD, 46));
        a.circleStroke(c, ex, ey, er + a.dp(1.5f), a.dp(1f), alpha(GOLD, 100));
        a.circle(c, ex, ey, er, FOREST);
        a.circleStroke(c, ex, ey, er, a.dp(1.5f), alpha(GOLD_LIGHT, 235));
        a.drawCrate(c, ex, ey + a.dp(1f), a.dp(50f), false, false, now);

        a.text(c, "安放妥当！", centerX, cardT + a.dp(111f), a.sp(29f), INK,
                a.displayBold, Paint.Align.CENTER, 0.045f);
        String winSubtitle = customPlay
                ? "我的木匣阵 · " + currentLevel.name
                : "第 " + (levelIndex + 1) + " 关 · " + currentLevel.name;
        a.text(c, winSubtitle,
                centerX, cardT + a.dp(139f), a.sp(12f), INK_SOFT, a.body,
                Paint.Align.CENTER, 0.025f);

        // Three stars; earned stars pop in one after another.
        float starCy = cardT + a.dp(174f);
        float starBase = a.dp(15.5f);
        float starGap = a.dp(40f);
        int earned = customPlay ? 3 : winOutcome.stars;
        for (int i = 0; i < 3; i++) {
            float sx = centerX + (i - 1) * starGap;
            boolean on = i < earned;
            if (on) {
                float pop = clamp((time - 0.27f - i * 0.11f) / 0.26f, 0f, 1f);
                if (pop > 0f) {
                    float ss = 0.5f + 0.5f * easeOutBack(pop);
                    a.circle(c, sx, starCy, starBase * 1.38f * ss, alpha(GOLD, (int) (32 * pop)));
                    c.save();
                    c.translate(sx, starCy);
                    c.scale(ss, ss);
                    a.star(c, 0f, 0f, starBase * 1.12f, true, GOLD);
                    a.star(c, -starBase * 0.06f, -starBase * 0.07f, starBase * 0.72f, true,
                            alpha(0xFFFFDB8C, 100));
                    c.restore();
                } else {
                    a.star(c, sx, starCy, starBase, false, alpha(EMPTY_STAR_COLOR, 150));
                }
            } else {
                a.star(c, sx, starCy, starBase, false, alpha(EMPTY_STAR_COLOR, 150));
            }
        }

        // Run statistics.
        float statsY = cardT + a.dp(206f);
        float padCols = a.dp(25f);
        float colW = (cardW - padCols * 2f) / 3f;
        String[] values = {String.valueOf(winAttemptMoves), String.valueOf(winAttemptPushes),
                String.valueOf(customPlay ? customBest : winOutcome.bestNow)};
        String[] labels = {"步 数", "推 动", "最 佳"};
        for (int i = 0; i < 3; i++) {
            float sx = cardL + padCols + colW * (i + 0.5f);
            a.text(c, values[i], sx, statsY, a.sp(20f), INK, a.displayBold,
                    Paint.Align.CENTER, 0.02f);
            a.text(c, labels[i], sx, statsY + a.dp(18f), a.sp(9.2f), INK_SOFT, a.body,
                    Paint.Align.CENTER, 0.05f);
        }
        for (int i = 1; i <= 2; i++) {
            float sx = cardL + padCols + colW * i;
            a.line(c, sx, statsY - a.dp(8f), sx, statsY + a.dp(23f), a.dp(1f), alpha(INK, 24));
        }

        // Record pill or an encouraging nudge.
        float msgCy = cardT + a.dp(252f);
        boolean isRecord = customPlay ? customNewRecord : winOutcome.newRecord;
        if (isRecord) {
            String msg;
            int previousBest = customPlay ? customPrevBest : winOutcome.previousBest;
            int bestNow = customPlay ? customBest : winOutcome.bestNow;
            if (previousBest == 0) {
                msg = customPlay ? "新纪录 · 自制关卡首次通关" : "新纪录 · 首次安放妥当";
            } else {
                int saved = previousBest - bestNow;
                msg = "新纪录 · 少用 " + saved + " 步";
            }
            float ms = a.sp(11.4f);
            float mw = a.textWidth(msg, ms, a.bodyBold, 0.02f) + a.dp(25f);
            a.round(c, centerX - mw * 0.5f, msgCy - a.dp(13f), centerX + mw * 0.5f,
                    msgCy + a.dp(13f), a.dp(13f), alpha(TERRACOTTA, 238));
            a.text(c, msg, centerX, msgCy, ms, CREAM, a.bodyBold,
                    Paint.Align.CENTER, 0.02f);
        } else {
            String msg;
            if (customPlay) msg = "自制关卡 · 顺利通关";
            else msg = earned >= 3 ? "三星水准，依旧漂亮"
                    : (earned == 2 ? "再想一想，三星就在前面" : "慢慢来，每一步都算数");
            a.text(c, msg, centerX, msgCy, a.sp(11.4f), INK_SOFT, a.body,
                    Paint.Align.CENTER, 0.025f);
        }

        // Next-level / replay actions.
        float btnL = cardL + a.dp(24f);
        float btnR = cardR - a.dp(24f);
        float pT = cardT + a.dp(276f);
        float pB = pT + a.dp(52f);
        String primaryLabel;
        if (customPlay) primaryLabel = "返回自制";
        else primaryLabel = (levelIndex + 1 < total) ? "下一关" : "回到选关";
        boolean pDown = pressedHot != null && pressedHot.kind == HOT_WIN_PRIMARY;
        drawFilledButton(c, btnL, pT, btnR, pB, primaryLabel, pDown, a.dp(20f),
                a.sp(19f), true);
        float sT = pB + a.dp(10f);
        float sB = sT + a.dp(44f);
        boolean sDown = pressedHot != null && pressedHot.kind == HOT_WIN_SECONDARY;
        drawOutlinedButton(c, btnL, sT, btnR, sB, "再搬一次", sDown, a.dp(17f),
                a.sp(15.5f), true);
        hits.add(new Hot(HOT_WIN_PRIMARY, 0, 0, btnL, pT, btnR, pB, true));
        hits.add(new Hot(HOT_WIN_SECONDARY, 0, 0, btnL, sT, btnR, sB, true));
        c.restore();
    }

    private void drawParticles(Canvas c, long now) {
        float elapsed = (now - winStart) / 1000f;
        if (elapsed > 4.4f) return;
        for (Particle p : particles) {
            float age = elapsed - p.delay;
            if (age < 0f) continue;
            float y = -a.dp(18f) + age * p.speed;
            if (y > viewH + a.dp(22f)) continue;
            float x = p.x0 * viewW + (float) Math.sin(age * p.freq + p.phase) * p.sway;
            float fade = clamp(1f - age / 3.4f, 0f, 1f);
            int col = alpha(p.color, (int) (230 * fade));
            c.save();
            c.translate(x, y);
            c.rotate((float) Math.toDegrees(p.rot0 + age * p.rotSpeed));
            if (p.shape == 0) {
                a.round(c, -p.size * 0.52f, -p.size * 0.33f, p.size * 0.52f,
                        p.size * 0.33f, p.size * 0.17f, col);
            } else if (p.shape == 1) {
                a.circle(c, 0f, 0f, p.size * 0.43f, col);
            } else {
                a.leaf(c, 0f, 0f, p.size * 1.1f, 0.72f, col);
            }
            c.restore();
        }
    }
}

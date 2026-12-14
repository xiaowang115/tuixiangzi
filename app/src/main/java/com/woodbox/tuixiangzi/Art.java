package com.woodbox.tuixiangzi;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.DisplayMetrics;

import java.util.Random;

/**
 * Hand-drawn-with-code artwork. Keeping every sprite procedural means the APK stays
 * tiny, crisp at any density, and has no external image dependencies.
 */
final class Art {
    static final int INK = 0xFF22382F;
    static final int INK_SOFT = 0xFF647165;
    static final int FOREST = 0xFF27493D;
    static final int FOREST_DEEP = 0xFF1B332B;
    static final int FOREST_LIGHT = 0xFF3B6352;
    static final int MOSS = 0xFF6F927C;
    static final int GOLD = 0xFFD9A14D;
    static final int GOLD_LIGHT = 0xFFF2C777;
    static final int TERRACOTTA = 0xFFC4613F;
    static final int TERRACOTTA_DARK = 0xFFA24D32;
    static final int CREAM = 0xFFFFF6E5;
    static final int CREAM_DIM = 0xFFF4E6CD;
    static final int CARD = 0xFFFFF6E4;
    static final int BORDER = 0xFFD8BF96;
    static final int PAPER_TOP = 0xFFF8EFDE;
    static final int PAPER_MID = 0xFFEFE0C5;
    static final int PAPER_BOTTOM = 0xFFE4CFAB;
    static final int WOOD_DARK = 0xFF7D4B29;
    static final int FLOOR_A = 0xFFEEDFC3;
    static final int FLOOR_B = 0xFFE8D5B3;

    final float d;
    final float sd;
    final Typeface display;
    final Typeface displayBold;
    final Typeface body;
    final Typeface bodyBold;
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    final RectF r1 = new RectF();
    final RectF r2 = new RectF();
    final Rect r3 = new Rect();

    Art(Context context) {
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        d = dm.density;
        sd = Math.min(dm.scaledDensity, d * 1.15f);
        Typeface displayTmp;
        Typeface bodyTmp;
        try {
            AssetManager assets = context.getAssets();
            displayTmp = Typeface.createFromAsset(assets, "fonts/display.ttf");
            bodyTmp = Typeface.createFromAsset(assets, "fonts/body.ttf");
        } catch (Throwable t) {
            displayTmp = Typeface.create(Typeface.SERIF, Typeface.BOLD);
            bodyTmp = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL);
        }
        display = displayTmp;
        body = bodyTmp;
        // The display face is already a bold cut; avoid synthetic double-bolding.
        displayBold = display;
        bodyBold = Typeface.create(body, Typeface.BOLD);
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        tp.setStyle(Paint.Style.FILL);
        tp.setSubpixelText(true);
        fill.setDither(true);
    }

    float dp(float v) {
        return v * d;
    }

    float sp(float v) {
        return v * sd;
    }

    static int alpha(int color, int a) {
        int clamped = Math.max(0, Math.min(255, a));
        return (color & 0x00FFFFFF) | (clamped << 24);
    }

    static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    static float easeOutCubic(float t) {
        float p = clamp(t, 0f, 1f);
        float q = 1f - p;
        return 1f - q * q * q;
    }

    static float easeOutBack(float t) {
        float p = clamp(t, 0f, 1f);
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float q = p - 1f;
        return 1f + c3 * q * q * q + c1 * q * q;
    }

    void round(Canvas c, float l, float t, float r, float b, float rad, int color) {
        fill.setColor(color);
        fill.setStyle(Paint.Style.FILL);
        c.drawRoundRect(l, t, r, b, rad, rad, fill);
    }

    void ring(Canvas c, float l, float t, float r, float b, float rad, float width, int color) {
        stroke.setColor(color);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(width);
        c.drawRoundRect(l, t, r, b, rad, rad, stroke);
    }

    void circle(Canvas c, float cx, float cy, float radius, int color) {
        fill.setColor(color);
        fill.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, radius, fill);
    }

    void circleStroke(Canvas c, float cx, float cy, float radius, float width, int color) {
        stroke.setColor(color);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(width);
        c.drawCircle(cx, cy, radius, stroke);
    }

    void oval(Canvas c, float cx, float cy, float rx, float ry, int color) {
        fill.setColor(color);
        fill.setStyle(Paint.Style.FILL);
        c.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, fill);
    }

    void line(Canvas c, float x1, float y1, float x2, float y2, float width, int color) {
        stroke.setColor(color);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(width);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(x1, y1, x2, y2, stroke);
    }

    float text(Canvas c, String s, float x, float cy, float size, int color,
               Typeface tf, Paint.Align align) {
        return text(c, s, x, cy, size, color, tf, align, 0f);
    }

    float text(Canvas c, String s, float x, float cy, float size, int color,
               Typeface tf, Paint.Align align, float letterSpacingEm) {
        tp.setTypeface(tf);
        tp.setTextSize(size);
        tp.setColor(color);
        tp.setStyle(Paint.Style.FILL);
        tp.setTextAlign(align);
        tp.setLetterSpacing(letterSpacingEm);
        tp.setFakeBoldText(false);
        Paint.FontMetrics fm = tp.getFontMetrics();
        float y = cy - (fm.ascent + fm.descent) * 0.5f;
        c.drawText(s, x, y, tp);
        float width = tp.measureText(s);
        tp.setLetterSpacing(0f);
        return width;
    }

    float textWidth(String s, float size, Typeface tf, float letterSpacingEm) {
        tp.setTypeface(tf);
        tp.setTextSize(size);
        tp.setLetterSpacing(letterSpacingEm);
        float width = tp.measureText(s);
        tp.setLetterSpacing(0f);
        return width;
    }

    void star(Canvas c, float cx, float cy, float radius, boolean filled, int color) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double angle = -Math.PI / 2.0 + i * Math.PI / 5.0;
            float rr = (i % 2 == 0) ? radius : radius * 0.46f;
            float x = cx + (float) Math.cos(angle) * rr;
            float y = cy + (float) Math.sin(angle) * rr;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
        if (filled) {
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(color);
            c.drawPath(path, fill);
        } else {
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(alpha(color, 34));
            c.drawPath(path, fill);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(Math.max(dp(1f), radius * 0.13f));
            stroke.setColor(alpha(color, 150));
            c.drawPath(path, stroke);
        }
    }

    void leaf(Canvas c, float cx, float cy, float size, float angleRad, int color) {
        c.save();
        c.rotate((float) Math.toDegrees(angleRad), cx, cy);
        path.reset();
        path.moveTo(cx, cy + size * 0.56f);
        path.quadTo(cx + size * 0.68f, cy, cx, cy - size * 0.56f);
        path.quadTo(cx - size * 0.68f, cy, cx, cy + size * 0.56f);
        path.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        c.drawPath(path, fill);
        c.restore();
    }

    void chevronLeft(Canvas c, float cx, float cy, float size, int color) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(color);
        stroke.setStrokeWidth(size * 0.14f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        path.reset();
        path.moveTo(cx + size * 0.14f, cy - size * 0.30f);
        path.lineTo(cx - size * 0.17f, cy);
        path.lineTo(cx + size * 0.14f, cy + size * 0.30f);
        c.drawPath(path, stroke);
    }

    void arrowRight(Canvas c, float cx, float cy, float size, int color) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(color);
        stroke.setStrokeWidth(size * 0.13f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        path.reset();
        path.moveTo(cx - size * 0.30f, cy);
        path.lineTo(cx + size * 0.28f, cy);
        path.moveTo(cx + size * 0.06f, cy - size * 0.22f);
        path.lineTo(cx + size * 0.29f, cy);
        path.lineTo(cx + size * 0.06f, cy + size * 0.22f);
        c.drawPath(path, stroke);
    }

    void lock(Canvas c, float cx, float cy, float size, int color) {
        round(c, cx - size * 0.27f, cy - size * 0.03f, cx + size * 0.27f, cy + size * 0.32f,
                size * 0.09f, color);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(color);
        stroke.setStrokeWidth(size * 0.095f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        r1.set(cx - size * 0.18f, cy - size * 0.33f, cx + size * 0.18f, cy + size * 0.03f);
        c.drawArc(r1, 180, 180, false, stroke);
        circle(c, cx, cy + size * 0.12f, size * 0.052f, alpha(0xFFFFFFFF, 205));
        line(c, cx, cy + size * 0.13f, cx, cy + size * 0.225f, size * 0.05f, alpha(0xFFFFFFFF, 190));
    }

    void soundIcon(Canvas c, float cx, float cy, float size, boolean on, int color) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        path.reset();
        path.moveTo(cx - size * 0.39f, cy - size * 0.12f);
        path.lineTo(cx - size * 0.20f, cy - size * 0.12f);
        path.lineTo(cx + size * 0.03f, cy - size * 0.31f);
        path.lineTo(cx + size * 0.03f, cy + size * 0.31f);
        path.lineTo(cx - size * 0.20f, cy + size * 0.12f);
        path.lineTo(cx - size * 0.39f, cy + size * 0.12f);
        path.close();
        c.drawPath(path, fill);
        if (on) {
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setColor(color);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeWidth(size * 0.075f);
            r1.set(cx - size * 0.02f, cy - size * 0.22f, cx + size * 0.32f, cy + size * 0.22f);
            c.drawArc(r1, -45, 90, false, stroke);
            r2.set(cx - size * 0.02f, cy - size * 0.35f, cx + size * 0.46f, cy + size * 0.35f);
            c.drawArc(r2, -45, 90, false, stroke);
        } else {
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setColor(color);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeWidth(size * 0.08f);
            c.drawLine(cx + size * 0.13f, cy - size * 0.12f, cx + size * 0.35f, cy + size * 0.13f, stroke);
            c.drawLine(cx + size * 0.35f, cy - size * 0.12f, cx + size * 0.13f, cy + size * 0.13f, stroke);
        }
    }

    void undoIcon(Canvas c, float cx, float cy, float size, int color) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(color);
        stroke.setStrokeWidth(size * 0.09f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        path.reset();
        path.moveTo(cx + size * 0.34f, cy + size * 0.25f);
        path.cubicTo(cx + size * 0.33f, cy - size * 0.17f,
                cx - size * 0.12f, cy - size * 0.36f,
                cx - size * 0.35f, cy - size * 0.04f);
        c.drawPath(path, stroke);
        path.reset();
        path.moveTo(cx - size * 0.15f, cy - size * 0.06f);
        path.lineTo(cx - size * 0.35f, cy - size * 0.04f);
        path.lineTo(cx - size * 0.32f, cy - size * 0.25f);
        c.drawPath(path, stroke);
    }

    void resetIcon(Canvas c, float cx, float cy, float size, int color) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(color);
        stroke.setStrokeWidth(size * 0.09f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        r1.set(cx - size * 0.31f, cy - size * 0.31f, cx + size * 0.31f, cy + size * 0.31f);
        c.drawArc(r1, -65, 286, false, stroke);
        float ang = (float) Math.toRadians(221);
        float ax = cx + (float) Math.cos(ang) * size * 0.31f;
        float ay = cy + (float) Math.sin(ang) * size * 0.31f;
        path.reset();
        path.moveTo(ax - size * 0.07f, ay - size * 0.21f);
        path.lineTo(ax, ay);
        path.lineTo(ax + size * 0.20f, ay - size * 0.05f);
        c.drawPath(path, stroke);
    }

    // ---------------------------------------------------------------------
    //  Paper background
    // ---------------------------------------------------------------------

    Bitmap makePaperBackground(int w, int h) {
        if (w <= 0 || h <= 0) return null;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w * 0.22f, h,
                new int[]{PAPER_TOP, PAPER_MID, PAPER_BOTTOM},
                new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        // Warm late-afternoon glow in the upper right, cool ink wash in the lower left.
        float big = Math.max(w, h);
        p.setShader(new RadialGradient(w * 0.90f, h * 0.07f, big * 0.55f,
                new int[]{alpha(0xFFF2BB6B, 58), alpha(0xFFF2BB6B, 0)},
                null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.08f, h * 0.93f, big * 0.48f,
                new int[]{alpha(0xFF7A9A84, 26), alpha(0xFF7A9A84, 0)},
                null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        // Fine, intentionally quiet concentric rings, like the rim of a tea cup.
        Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(1.15f));
        float ringCx = w + dp(12f), ringCy = dp(6f);
        for (int i = 0; i < 4; i++) {
            linePaint.setColor(alpha(0xFF9A7547, 18 - i * 3));
            c.drawCircle(ringCx, ringCy, dp(112f + i * 34f), linePaint);
        }
        float lowCx = -dp(8f), lowCy = h + dp(10f);
        for (int i = 0; i < 3; i++) {
            linePaint.setColor(alpha(0xFF567B68, 18 - i * 4));
            c.drawCircle(lowCx, lowCy, dp(132f + i * 38f), linePaint);
        }

        // Faint botanical sprigs in opposing corners.
        drawBackgroundSprig(c, w - dp(25f), h - dp(21f), -1f, dp(1f));
        drawBackgroundSprig(c, dp(24f), dp(74f), 1f, -1f);

        // Laid-paper grain: lots of barely-there specks and short fibres.
        Random rnd = new Random(20261214L);
        Paint grain = new Paint(Paint.ANTI_ALIAS_FLAG);
        int specks = Math.min(4200, (int) (w * h / (dp(17f) * dp(17f))));
        for (int i = 0; i < specks; i++) {
            float x = rnd.nextFloat() * w;
            float y = rnd.nextFloat() * h;
            float rad = dp(0.45f + rnd.nextFloat() * 0.85f);
            boolean warm = rnd.nextBoolean();
            grain.setColor(warm ? alpha(0xFF6B4C2D, 5 + rnd.nextInt(9))
                    : alpha(0xFFFFFFFF, 7 + rnd.nextInt(12)));
            c.drawCircle(x, y, rad, grain);
        }
        grain.setStrokeWidth(dp(0.65f));
        grain.setStrokeCap(Paint.Cap.ROUND);
        int fibres = Math.min(700, (int) (w * h / (dp(42f) * dp(42f))));
        for (int i = 0; i < fibres; i++) {
            float x = rnd.nextFloat() * w;
            float y = rnd.nextFloat() * h;
            float len = dp(3f + rnd.nextFloat() * 8f);
            float tilt = (rnd.nextFloat() - 0.5f) * 0.7f;
            grain.setColor(alpha(0xFF8C6B45, 6 + rnd.nextInt(8)));
            c.drawLine(x, y, x + len, y + len * tilt, grain);
        }
        return bmp;
    }

    private void drawBackgroundSprig(Canvas c, float x, float y, float dirX, float dirY) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(dp(1.4f));
        p.setColor(alpha(0xFF557D68, 22));
        path.reset();
        float ex = x + dirX * dp(98f);
        float ey = y + dirY * dp(98f);
        path.moveTo(x, y);
        path.quadTo((x + ex) * 0.5f + dp(22f) * dirY, (y + ey) * 0.5f - dp(10f) * dirX, ex, ey);
        c.drawPath(path, p);
        for (int i = 0; i < 5; i++) {
            float t = 0.18f + i * 0.17f;
            float bx = x + (ex - x) * t + dp(9f) * dirY * (float) Math.sin(t * Math.PI);
            float by = y + (ey - y) * t;
            float side = (i % 2 == 0) ? 1f : -1f;
            leaf(c, bx + dp(10f) * side * dirY, by + dp(11f) * side * dirX,
                    dp(20f + i * 1.6f), side * 0.75f * dirX, alpha(0xFF557D68, 22));
        }
    }

    // ---------------------------------------------------------------------
    //  Board sprites
    // ---------------------------------------------------------------------

    void drawFloorTile(Canvas c, float l, float t, float r, float b, float cell, int row, int col) {
        float gap = cell * 0.018f;
        boolean alt = ((row + col) & 1) == 0;
        int base = alt ? FLOOR_A : FLOOR_B;
        round(c, l + gap, t + gap, r - gap, b - gap, cell * 0.11f, base);
        line(c, l + cell * 0.17f, t + cell * 0.075f, r - cell * 0.17f, t + cell * 0.075f,
                Math.max(1f, cell * 0.018f), alpha(0xFFFFFBF0, 95));
        int h = (row * 11 + col * 23) * 7 + 3;
        float gx = l + cell * (0.18f + (h & 7) * 0.025f);
        float gy = t + cell * (0.30f + ((h >> 3) & 7) * 0.06f);
        line(c, gx, gy, gx + cell * 0.12f, gy + cell * 0.018f,
                Math.max(1f, cell * 0.014f), alpha(0xFF9B7A4F, 40));
    }

    void drawWallTile(Canvas c, float l, float t, float r, float b, float cell, int row, int col) {
        float in = cell * 0.018f;
        l += in;
        t += in;
        r -= in;
        b -= in;
        float rad = cell * 0.17f;
        round(c, l + cell * 0.018f, t + cell * 0.03f, r + cell * 0.018f, b + cell * 0.06f,
                rad, alpha(0xFF0C1D17, 175));
        round(c, l, t, r, b, rad, 0xFF29473B);
        float i2 = cell * 0.075f;
        round(c, l + i2, t + i2, r - i2, b - i2 * 1.35f, rad * 0.70f, 0xFF3D6252);
        line(c, l + i2 + cell * 0.06f, t + i2 + cell * 0.04f,
                r - i2 - cell * 0.06f, t + i2 + cell * 0.04f,
                cell * 0.032f, alpha(0xFFA3C3A7, 68));
        float seamW = Math.max(1f, cell * 0.022f);
        line(c, l + i2 + cell * 0.07f, (t + b) * 0.5f, r - i2 - cell * 0.07f, (t + b) * 0.5f,
                seamW, alpha(0xFF1C372D, 80));
        int h = ((row * 31 + col * 17) * 13) & 7;
        float seamX = l + cell * (0.30f + (h / 7f) * 0.40f);
        line(c, seamX, t + i2 + cell * 0.07f, seamX, (t + b) * 0.5f - cell * 0.025f,
                Math.max(1f, cell * 0.018f), alpha(0xFF1C372D, 55));
        int h2 = (row * 13 + col * 29) & 7;
        float px = l + cell * (0.25f + h2 * 0.06f);
        float py = t + cell * (0.68f + ((h2 * 3) & 3) * 0.03f);
        circle(c, px, py, cell * 0.034f, alpha(0xFF8FB17A, 56));
        circle(c, px + cell * 0.085f, py + cell * 0.02f, cell * 0.021f, alpha(0xFF8FB17A, 40));
    }

    void drawTarget(Canvas c, float cx, float cy, float tile) {
        float ring = tile * 0.255f;
        circle(c, cx, cy, ring * 1.14f, alpha(GOLD, 44));
        circleStroke(c, cx, cy, ring, Math.max(dp(0.9f), tile * 0.034f), alpha(0xFFD49B45, 210));
        float dd = tile * 0.108f;
        path.reset();
        path.moveTo(cx, cy - dd);
        path.lineTo(cx + dd, cy);
        path.lineTo(cx, cy + dd);
        path.lineTo(cx - dd, cy);
        path.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFFD7A14D);
        c.drawPath(path, fill);
        circle(c, cx, cy, dd * 0.38f, alpha(0xFFFFF1CD, 235));
        circle(c, cx - ring * 0.75f, cy - ring * 0.75f, tile * 0.025f, alpha(0xFFD9A14D, 120));
        circle(c, cx + ring * 0.75f, cy + ring * 0.75f, tile * 0.025f, alpha(0xFFD9A14D, 120));
    }

    void drawCrate(Canvas c, float cx, float cy, float s, boolean placed, boolean shadow, long now) {
        float half = s * 0.43f;
        float r = s * 0.105f;
        if (placed) {
            float pulse = 0.5f + 0.5f * (float) Math.sin(now / 1000.0 * 2.8);
            round(c, cx - half - s * 0.065f, cy - half - s * 0.06f,
                    cx + half + s * 0.065f, cy + half + s * 0.07f,
                    r * 1.35f, alpha(0xFFF2C26B, (int) (40 + 24 * pulse)));
        }
        if (shadow) {
            round(c, cx - half * 0.96f, cy - half * 0.72f + s * 0.065f,
                    cx + half * 1.02f, cy + half + s * 0.065f, r, alpha(0xFF0F1F18, 78));
        }
        round(c, cx - half, cy - half, cx + half, cy + half, r,
                placed ? 0xFF8B5A30 : 0xFF704427);
        float inset = s * 0.058f;
        round(c, cx - half + inset, cy - half + inset, cx + half - inset, cy + half - inset,
                r * 0.55f, placed ? 0xFFD7A55D : 0xFFC38D56);
        ring(c, cx - half + inset + s * 0.012f, cy - half + inset + s * 0.012f,
                cx + half - inset - s * 0.012f, cy + half - inset - s * 0.012f,
                r * 0.50f, s * 0.016f, alpha(0xFFFFDDA8, 105));
        float il = cx - half + inset + s * 0.055f;
        float ir = cx + half - inset - s * 0.055f;
        float it = cy - half + inset + s * 0.055f;
        float ib = cy + half - inset - s * 0.055f;
        line(c, il, ib, ir, it, s * 0.078f, alpha(0xFF8F5A30, 210));
        line(c, il + s * 0.015f, ib - s * 0.025f, ir - s * 0.015f, it + s * 0.025f,
                s * 0.028f, alpha(0xFFDBA86D, 150));
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(alpha(0xFF754727, 190));
        stroke.setStrokeWidth(s * 0.024f);
        stroke.setStrokeCap(Paint.Cap.BUTT);
        c.drawLine(il - s * 0.04f, cy - s * 0.115f, ir + s * 0.04f, cy - s * 0.115f, stroke);
        c.drawLine(il - s * 0.04f, cy + s * 0.115f, ir + s * 0.04f, cy + s * 0.115f, stroke);
        stroke.setColor(alpha(0xFFFFDEAA, 85));
        stroke.setStrokeWidth(s * 0.012f);
        c.drawLine(il - s * 0.04f, cy - s * 0.131f, ir + s * 0.04f, cy - s * 0.131f, stroke);
        c.drawLine(il - s * 0.04f, cy + s * 0.099f, ir + s * 0.04f, cy + s * 0.099f, stroke);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        float nx = half - s * 0.03f;
        float ny = half - s * 0.03f;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                circle(c, cx + sx * nx, cy + sy * ny, s * 0.023f, alpha(0xFF4F301D, 235));
                circle(c, cx + sx * nx - s * 0.006f, cy + sy * ny - s * 0.006f,
                        s * 0.008f, alpha(0xFFFFD7A0, 130));
            }
        }
        if (placed) {
            circle(c, cx, cy, s * 0.158f, 0xFF2E5647);
            circleStroke(c, cx, cy, s * 0.158f, s * 0.022f, alpha(0xFFF3CB7B, 225));
            leaf(c, cx - s * 0.005f, cy, s * 0.135f, -0.72f, 0xFFFFF1CE);
        }
    }

    private void arm(Canvas c, float sx, float sy, float hx, float hy, float s,
                     int sleeve, int skin) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(sleeve);
        stroke.setStrokeWidth(s * 0.108f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(sx, sy, hx, hy, stroke);
        circle(c, hx, hy, s * 0.064f, skin);
    }

    /** Friendly little warehouseman. facing: 0 up, 1 left, 2 down, 3 right. */
    void drawPlayer(Canvas c, float cx, float cy, float s, int facing, float movingPhase, long now) {
        boolean moving = movingPhase >= 0f && movingPhase < 1f;
        float bob = moving ? -s * 0.036f * (float) Math.sin(Math.PI * movingPhase) : 0f;
        float idle = moving ? 0f : (float) Math.sin(now / 1000.0 * 2.2) * s * 0.006f;
        float by = cy + bob + idle;
        float swing = moving ? (float) Math.sin(Math.PI * 2f * movingPhase) : 0f;
        boolean up = facing == 0;
        boolean left = facing == 1;
        boolean right = facing == 3;
        int coat = 0xFFC66642;
        int coatDark = 0xFFA85136;
        int skin = 0xFFF2C99F;
        int skinShade = 0xFFDDAE84;
        int cap = 0xFF2D5144;
        int capDark = 0xFF233E35;
        int hair = 0xFF4B3326;

        oval(c, cx, cy + s * 0.385f, s * 0.31f, s * 0.105f, alpha(INK, 62));

        // Boots, animated in opposing steps while walking.
        round(c, cx - s * 0.19f, by + s * 0.245f - swing * s * 0.045f,
                cx - s * 0.035f, by + s * 0.405f - swing * s * 0.045f,
                s * 0.06f, 0xFF3C302B);
        round(c, cx + s * 0.035f, by + s * 0.245f + swing * s * 0.045f,
                cx + s * 0.19f, by + s * 0.405f + swing * s * 0.045f,
                s * 0.06f, 0xFF3C302B);

        if (left || right) {
            float dx = left ? -1f : 1f;
            arm(c, cx + dx * s * 0.10f, by + s * 0.035f,
                    cx + dx * s * 0.335f, by + s * 0.105f, s, coatDark, skin);
        }

        // Rounded work coat.
        round(c, cx - s * 0.265f, by - s * 0.065f, cx + s * 0.265f, by + s * 0.345f,
                s * 0.155f, coat);
        round(c, cx - s * 0.265f, by - s * 0.04f, cx + s * 0.265f, by + s * 0.032f,
                s * 0.06f, alpha(0xFFFFA17A, 55));

        if (up) {
            round(c, cx - s * 0.175f, by - s * 0.02f, cx + s * 0.175f, by + s * 0.245f,
                    s * 0.085f, 0xFF25453A);
            round(c, cx - s * 0.07f, by + s * 0.10f, cx + s * 0.07f, by + s * 0.145f,
                    s * 0.02f, 0xFFD3A156);
            line(c, cx - s * 0.185f, by + s * 0.02f, cx - s * 0.24f, by + s * 0.21f,
                    s * 0.04f, 0xFF224035);
            line(c, cx + s * 0.185f, by + s * 0.02f, cx + s * 0.24f, by + s * 0.21f,
                    s * 0.04f, 0xFF224035);
        } else {
            float ax = left ? -s * 0.055f : (right ? s * 0.055f : 0f);
            round(c, cx - s * 0.155f + ax, by + s * 0.015f,
                    cx + s * 0.155f + ax, by + s * 0.33f, s * 0.07f, 0xFFF0D6A4);
            line(c, cx - s * 0.09f + ax, by + s * 0.135f,
                    cx + s * 0.09f + ax, by + s * 0.135f, s * 0.026f, 0xFFD1AD78);
            circle(c, cx + ax, by + s * 0.175f, s * 0.026f, 0xFFB76A43);
        }

        if (left || right) {
            float dx = left ? -1f : 1f;
            arm(c, cx + dx * s * 0.105f, by + s * 0.11f,
                    cx + dx * s * 0.335f, by + s * 0.185f, s, coat, skin);
        } else {
            arm(c, cx - s * 0.18f, by + s * 0.03f, cx - s * 0.285f, by + s * 0.205f,
                    s, coat, skin);
            arm(c, cx + s * 0.18f, by + s * 0.03f, cx + s * 0.285f, by + s * 0.205f,
                    s, coat, skin);
        }

        float lookX = left ? -s * 0.035f : (right ? s * 0.035f : 0f);
        float hx = cx + lookX;
        float hy = by - s * 0.245f;
        circle(c, hx - s * 0.225f, hy + s * 0.015f, s * 0.055f, skinShade);
        circle(c, hx + s * 0.225f, hy + s * 0.015f, s * 0.055f, skinShade);
        circle(c, hx, hy, s * 0.235f, hair);

        if (!up) {
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(skin);
            c.drawOval(hx - s * 0.20f, hy - s * 0.18f, hx + s * 0.20f, hy + s * 0.24f, fill);
            round(c, hx - s * 0.23f, hy - s * 0.11f, hx - s * 0.17f, hy + s * 0.065f,
                    s * 0.03f, hair);
            round(c, hx + s * 0.17f, hy - s * 0.11f, hx + s * 0.23f, hy + s * 0.065f,
                    s * 0.03f, hair);
            circle(c, hx - s * 0.125f + lookX * 0.45f, hy + s * 0.105f, s * 0.038f,
                    alpha(0xFFD9775A, 82));
            circle(c, hx + s * 0.125f + lookX * 0.45f, hy + s * 0.105f, s * 0.038f,
                    alpha(0xFFD9775A, 82));
            float ex = left ? -s * 0.052f : (right ? s * 0.052f : 0f);
            float eyeY = hy + s * 0.01f;
            circle(c, hx - s * 0.078f + ex, eyeY, s * 0.029f, 0xFF2B241F);
            circle(c, hx + s * 0.078f + ex, eyeY, s * 0.029f, 0xFF2B241F);
            circle(c, hx - s * 0.078f + ex - s * 0.009f, eyeY - s * 0.01f, s * 0.0085f,
                    alpha(0xFFFFFFFF, 215));
            circle(c, hx + s * 0.078f + ex - s * 0.009f, eyeY - s * 0.01f, s * 0.0085f,
                    alpha(0xFFFFFFFF, 215));
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setColor(0xFF8A4C3A);
            stroke.setStrokeWidth(s * 0.022f);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            path.reset();
            path.moveTo(hx - s * 0.044f + ex * 0.55f, hy + s * 0.13f);
            path.quadTo(hx + ex * 0.55f, hy + s * 0.16f, hx + s * 0.044f + ex * 0.55f, hy + s * 0.13f);
            c.drawPath(path, stroke);
        }

        // Soft cap with a little brim that points where the keeper is looking.
        path.reset();
        path.moveTo(hx - s * 0.252f, hy - s * 0.052f);
        path.cubicTo(hx - s * 0.265f, hy - s * 0.31f, hx + s * 0.265f, hy - s * 0.31f,
                hx + s * 0.252f, hy - s * 0.052f);
        path.cubicTo(hx + s * 0.13f, hy - s * 0.135f, hx - s * 0.13f, hy - s * 0.135f,
                hx - s * 0.252f, hy - s * 0.052f);
        path.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(cap);
        c.drawPath(path, fill);
        oval(c, hx - s * 0.045f, hy - s * 0.215f, s * 0.085f, s * 0.045f, alpha(0xFF4F7A66, 150));
        if (up) {
            round(c, hx - s * 0.21f, hy - s * 0.09f, hx + s * 0.21f, hy - s * 0.035f,
                    s * 0.025f, capDark);
        } else if (left) {
            round(c, hx - s * 0.36f, hy - s * 0.098f, hx + s * 0.10f, hy - s * 0.036f,
                    s * 0.03f, capDark);
        } else if (right) {
            round(c, hx - s * 0.10f, hy - s * 0.098f, hx + s * 0.36f, hy - s * 0.036f,
                    s * 0.03f, capDark);
        } else {
            round(c, hx - s * 0.27f, hy - s * 0.095f, hx + s * 0.27f, hy - s * 0.032f,
                    s * 0.03f, capDark);
        }
        circle(c, hx, hy - s * 0.28f, s * 0.034f, 0xFFD8A456);
    }
}

package com.greentable.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import java.util.function.Consumer;

/**
 * What the tables and boards of all the games have in common: colors, rings around pieces, and
 * pictures of what stays still.
 */
public abstract class Surface extends View {
    /**
     * GOLD is for what the player has chosen and whose turn it is, ORANGE for hints, YELLOW for
     * where a hint leads, CREAM for the last move.
     */
    public static final int GOLD = 0xFFF3B340,
            ORANGE = 0xFFFF7A1A,
            YELLOW = 0xFFFFD23F,
            CREAM = Key.PAPER;

    protected final float dp;
    protected final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG),
            pic = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    protected final RectF box = new RectF();
    private Bitmap still;
    private int stillX, stillY;

    protected Surface(Context c, String name) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        setContentDescription(name);
    }

    protected static long now() {
        return SystemClock.uptimeMillis();
    }

    // ---------- where things go ----------
    /** Calls measure whenever one of these views moves. */
    protected final void watch(Runnable measure, View... views) {
        OnLayoutChangeListener l = (v, a, b, c, d, e, f, g, h) -> measure.run();
        for (View v : views) v.addOnLayoutChangeListener(l);
    }

    /** Where another view lies on this one. */
    protected final RectF area(View v) {
        int[] a = new int[2], b = new int[2];
        v.getLocationInWindow(a);
        getLocationInWindow(b);
        float x = a[0] - b[0], y = a[1] - b[1];
        return new RectF(x, y, x + v.getWidth(), y + v.getHeight());
    }

    // ---------- drawing ----------
    /**
     * A ring in this color with an ink edge. wide is the color's width, edge that of the ink under
     * it.
     */
    protected final void ring(
            Canvas c,
            float l,
            float t,
            float r,
            float b,
            float round,
            float wide,
            float edge,
            int color,
            float alpha) {
        pen.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 2; i++) {
            pen.setColor(i == 0 ? Pen.INK : color);
            pen.setAlpha((int) (alpha * 255));
            pen.setStrokeWidth(i == 0 ? edge : wide);
            c.drawRoundRect(l, t, r, b, round, round, pen);
        }
    }

    /** An empty place that a piece can go to. line is the width of its edge. */
    protected final void space(
            Canvas c, float l, float t, float r, float b, float round, float line) {
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(CREAM);
        pen.setAlpha(96);
        c.drawRoundRect(l, t, r, b, round, round, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setColor(Pen.INK);
        pen.setAlpha(150);
        pen.setStrokeWidth(line * 2);
        c.drawRoundRect(l, t, r, b, round, round, pen);
        pen.setColor(CREAM);
        pen.setStrokeWidth(line);
        c.drawRoundRect(l, t, r, b, round, round, pen);
    }

    /** How bright a hint is that stays until the next move: it breathes. */
    protected static float glow(long since) {
        return .6f + .4f * (float) Math.cos((now() - since) / 170.0);
    }

    /** How bright a hint is that breathes for a moment and then stays lit. */
    protected static float flash(long since) {
        long t = now() - since;
        return t < 2600 ? .55f + .45f * (float) Math.cos(t / 150.0) : 1;
    }

    /**
     * Draws something that stays the same, all of it inside this area, and keeps a picture of it
     * for the next time.
     */
    protected final void still(Canvas c, RectF area, Consumer<Canvas> draw) {
        if (still == null) {
            stillX = (int) Math.floor(area.left);
            stillY = (int) Math.floor(area.top);
            still =
                    Bitmap.createBitmap(
                            (int) Math.ceil(area.right) - stillX,
                            (int) Math.ceil(area.bottom) - stillY,
                            Bitmap.Config.ARGB_8888);
            Canvas k = new Canvas(still);
            k.translate(-stillX, -stillY);
            draw.accept(k);
        }
        c.drawBitmap(still, stillX, stillY, null);
    }

    /** Has it drawn afresh, after its size or place has changed. */
    protected final void renew() {
        still = null;
    }
}

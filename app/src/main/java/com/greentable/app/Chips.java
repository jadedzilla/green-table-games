package com.greentable.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** The players' names and points in boxes; gold marks whose turn it is. */
public final class Chips {
    private final float dp;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG),
            pic = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    public Chips(float dp) {
        this.dp = dp;
    }

    /**
     * How far a row of boxes stays from the top of the table. Beside a column of buttons it lines
     * up with those.
     */
    public float inset(RectF table, boolean wide) {
        return (wide && !low(table) ? 16 : 8) * dp;
    }

    /** How tall the boxes in a row are. */
    public float height(RectF table) {
        return (low(table) ? 40 : 56) * dp;
    }

    private boolean low(RectF table) {
        return table.height() < 420 * dp;
    }

    /** The box of player i of n, in a row along the top of the table. */
    public RectF along(RectF table, boolean wide, int i, int n) {
        float gap = 8 * dp, w = Math.min(210 * dp, (table.width() - 24 * dp - gap * (n - 1)) / n);
        float x = table.centerX() - (n * w + (n - 1) * gap) / 2 + i * (w + gap),
                y = table.top + inset(table, wide);
        return new RectF(x, y, x + w, y + height(table));
    }

    /** Sets the text to this size, or smaller if there is no room for it. */
    private void fit(String s, float size, float room) {
        p.setTextSize(size);
        float w = p.measureText(s);
        if (w > room) p.setTextSize(size * Math.max(0, room) / w);
    }

    /**
     * piece is the player's own piece as Block draws it, with a face this wide, or null. note is a
     * second, smaller line, or null.
     */
    public void draw(
            Canvas c,
            RectF r,
            boolean on,
            Bitmap piece,
            float face,
            String name,
            String note,
            String points) {
        float round = 13 * dp, line = 2.5f * dp, h = r.height(), mid = r.centerY();
        p.setStyle(Paint.Style.FILL);
        p.setColor(Pen.INK);
        c.drawRoundRect(r, round, round, p);
        p.setColor(on ? Surface.GOLD : Surface.CREAM);
        c.drawRoundRect(
                r.left + line,
                r.top + line,
                r.right - line,
                r.bottom - line,
                round - line,
                round - line,
                p);
        p.setColor(Key.DARK);
        p.setTypeface(Pen.bold);
        if (piece == null && r.width() < 150 * dp && h >= 50 * dp) {
            narrow(c, r, name, note, points);
            return;
        }
        float x = r.left + 12 * dp;
        if (piece != null) {
            float s = h * .56f, k = s / face, pad = Block.pad(face) * k;
            x = r.left + 9 * dp;
            box.set(
                    x - pad,
                    mid - s * .55f - pad,
                    x - pad + piece.getWidth() * k,
                    mid - s * .55f - pad + piece.getHeight() * k);
            c.drawBitmap(piece, null, box, pic);
            x += s * 1.1f + 7 * dp;
        }
        p.setTextAlign(Paint.Align.RIGHT);
        p.setTextSize(Math.min(26 * dp, h * .5f));
        c.drawText(points, r.right - 11 * dp, mid + p.getTextSize() * .35f, p);
        float room = r.right - 18 * dp - p.measureText(points) - x;
        p.setTextAlign(Paint.Align.LEFT);
        fit(name, Math.min(18 * dp, h * .42f), room);
        float t = p.getTextSize();
        c.drawText(name, x, note == null ? mid + t * .35f : mid - t * .12f, p);
        if (note != null) {
            p.setTypeface(Pen.regular);
            fit(note, Math.min(16 * dp, h * .36f), room);
            c.drawText(note, x, mid + p.getTextSize() * 1.02f, p);
        }
    }

    /** With several players on a narrow screen the name has the first line to itself. */
    private void narrow(Canvas c, RectF r, String name, String note, String points) {
        float x = r.left + 9 * dp, right = r.right - 9 * dp, low = r.top + 46 * dp;
        p.setTextAlign(note == null ? Paint.Align.CENTER : Paint.Align.LEFT);
        fit(name, 16 * dp, right - x);
        c.drawText(name, note == null ? r.centerX() : x, r.top + 21 * dp, p);
        p.setTextAlign(note == null ? Paint.Align.CENTER : Paint.Align.RIGHT);
        p.setTextSize(23 * dp);
        c.drawText(points, note == null ? r.centerX() : right, low, p);
        if (note == null) return;
        float room = right - x - p.measureText(points) - 5 * dp;
        p.setTypeface(Pen.regular);
        p.setTextAlign(Paint.Align.LEFT);
        fit(note, 15 * dp, room);
        c.drawText(note, x, low - 1.5f * dp, p);
    }
}

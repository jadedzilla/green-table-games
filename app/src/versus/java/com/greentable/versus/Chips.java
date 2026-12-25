package com.greentable.versus;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import com.greentable.app.Block;
import com.greentable.app.Key;
import com.greentable.app.Pen;

/** The players' names and points in boxes; gold marks whose turn it is. */
public final class Chips {
    public static final int GOLD = 0xFFF3B340, ORANGE = 0xFFFF7A1A, CREAM = 0xFFFDF8EC;
    private final float dp; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), pic = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG); private final RectF box = new RectF();
    public Chips(float dp) { this.dp = dp; }
    private void fit(String s, float size, float room) { p.setTextSize(size); float w = p.measureText(s); if (w > room) p.setTextSize(size * room / w); }
    /** piece is the player's own piece as Block draws it, or null. note is a second, smaller line, or null. */
    public void draw(Canvas c, RectF r, boolean on, Bitmap piece, float face, String name, String note, String points) {
        float round = 13 * dp, line = 2.5f * dp, x = r.left + 12 * dp, h = r.height(), mid = r.centerY(); p.setStyle(Paint.Style.FILL); p.setColor(Pen.INK); c.drawRoundRect(r, round, round, p); p.setColor(on ? GOLD : CREAM); c.drawRoundRect(r.left + line, r.top + line, r.right - line, r.bottom - line, round - line, round - line, p);
        if (piece != null) { float s = h * .58f, k = s / face, pad = Block.pad(face) * k; x = r.left + 7 * dp; box.set(x - pad, mid - s / 2 - pad, x - pad + piece.getWidth() * k, mid - s / 2 - pad + piece.getHeight() * k); c.drawBitmap(piece, null, box, pic); x += s + 6 * dp; }
        p.setColor(Key.DARK); p.setTypeface(Pen.bold); p.setTextAlign(Paint.Align.RIGHT); p.setTextSize(Math.min(26 * dp, h * .55f)); c.drawText(points, r.right - 9 * dp, mid + p.getTextSize() * .35f, p); float room = r.right - 15 * dp - p.measureText(points) - x;
        p.setTextAlign(Paint.Align.LEFT); fit(name, Math.min(18 * dp, h * .42f), room); float t = p.getTextSize(); c.drawText(name, x, note == null ? mid + t * .35f : mid - t * .12f, p);
        if (note != null) { p.setTypeface(Pen.regular); fit(note, Math.min(16 * dp, h * .36f), room); c.drawText(note, x, mid + p.getTextSize() * 1.02f, p); }
    }
}

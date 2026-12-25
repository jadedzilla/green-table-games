package com.greentable.versus;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import com.greentable.app.Art;
import com.greentable.app.Block;
import com.greentable.app.Pen;

/** A board of eight by eight squares with the players' names beside it. Squares are numbered row by row from the top left; the person sits at the bottom. */
public abstract class BoardView extends View {
    protected static final float FACE = .8f; // a piece, as a share of its square
    protected final MatchActivity<?> on; private final Match g; private final View stage, rack; protected final float dp; private final Chips chips;
    protected final RectF B = new RectF(); private RectF T = new RectF(), K = new RectF(); private final RectF[] chip = {new RectF(), new RectF()}; protected float s, frame; // the squares, the side of one, and the frame's width
    protected final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG), pic = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG); private final RectF box = new RectF(); private final boolean turned;
    private final Bitmap[] men = new Bitmap[4]; private float downX, downY; protected float x, y; private boolean moving; protected boolean dragging; protected int hint = -1; private long hintAt;

    protected BoardView(MatchActivity<?> on, Match g, View stage, View rack) {
        super(on); this.on = on; this.g = g; this.stage = stage; this.rack = rack; dp = getResources().getDisplayMetrics().density; chips = new Chips(dp); turned = g.person[1] && !g.person[0]; setContentDescription("Board");
        OnLayoutChangeListener l = (v, a, b, c, d, e, f, h, i) -> measure(); stage.addOnLayoutChangeListener(l); rack.addOnLayoutChangeListener(l);
    }
    protected static long now() { return SystemClock.uptimeMillis(); }

    // ---------- what each game provides ----------
    /** A picture of piece number kind; 0 and 1 are the two players' plain ones. */
    protected abstract Bitmap man(int kind, float w);
    /** Draws the squares inside B, on top of the frame. */
    protected abstract void squares(Canvas c);
    /** Draws everything on the board. Returns whether anything is still moving. */
    protected abstract boolean pieces(Canvas c, long t, float glow);
    protected abstract void tap(int square);
    /** May this square's piece be dragged? If so it is picked up. */
    protected boolean lift(int square) { return false; }
    protected void drop(int square) { }

    // ---------- where things go ----------
    private RectF area(View v) { int[] a = new int[2], b = new int[2]; v.getLocationInWindow(a); getLocationInWindow(b); float x = a[0] - b[0], y = a[1] - b[1]; return new RectF(x, y, x + v.getWidth(), y + v.getHeight()); }
    private void measure() {
        if (getWidth() == 0 || stage.getWidth() == 0) return; RectF t = area(stage), k = area(rack); if (t.equals(T) && k.equals(K)) return; T = t; K = k;
        boolean side = K.width() > 0 && K.height() >= 84 * dp; float h = side ? Math.min(56 * dp, (K.height() - 8 * dp) / 2) : T.height() < 420 * dp ? 38 * dp : 56 * dp, gap = 8 * dp;
        float top = side ? T.top + 10 * dp : T.top + 2 * dp + h + 10 * dp, room = Math.min(T.width() - 16 * dp, T.bottom - 10 * dp - top); s = (float) Math.floor(room / 8.75f); frame = s * .34f; float x = T.centerX() - 4 * s, y = Math.min((top + T.bottom) / 2 - 4 * s, side ? 1e9f : top + s * 1.8f); B.set(x, y, x + 8 * s, y + 8 * s);
        if (side) for (int i = 0; i < 2; i++) { float q = K.centerY() + (i == 0 ? -h - gap / 2 : gap / 2); chip[i].set(K.left, q, K.right, q + h); }
        else { float w = Math.min(230 * dp, (T.width() - 24 * dp - gap) / 2), q = Math.max(T.top + 2 * dp, y - frame - 14 * dp - h); for (int i = 0; i < 2; i++) { float l = T.centerX() + (i == 0 ? -w - gap / 2 : gap / 2); chip[i].set(l, q, l + w, q + h); } }
        for (int i = 0; i < 4; i++) men[i] = null; invalidate();
    }
    private Bitmap pic(int kind) { return men[kind] == null ? men[kind] = man(kind, (float) Math.floor(s * FACE)) : men[kind]; }
    /** The top left corner of a square. */
    protected final float left(int q) { return B.left + (turned ? 7 - q % 8 : q % 8) * s; }
    protected final float top(int q) { return B.top + (turned ? 7 - q / 8 : q / 8) * s; }
    private int square(float x, float y) { if (!B.contains(x, y)) return -1; int q = (int) ((y - B.top) / s) * 8 + (int) ((x - B.left) / s); q = Math.max(0, Math.min(63, q)); return turned ? 63 - q : q; }

    // ---------- drawing ----------
    /** A piece with its middle here. wide narrows it as it turns over, size enlarges it. */
    protected final void piece(Canvas c, int kind, float cx, float cy, float wide, float size, float alpha) {
        Bitmap b = pic(kind); float w = (float) Math.floor(s * FACE), pad = Block.pad(w), kx = wide * size, off = w / 2 + w * .05f; pic.setAlpha(Math.round(alpha * 255)); box.set(cx - (off + pad) * kx, cy - (off + pad) * size, cx + (b.getWidth() - off - pad) * kx, cy + (b.getHeight() - off - pad) * size); c.drawBitmap(b, null, box, pic);
    }
    protected final void ring(Canvas c, int q, int color, float alpha) {
        float m = s * .06f, r = s * .12f, a = left(q) + m, b = top(q) + m, w = s - 2 * m; pen.setStyle(Paint.Style.STROKE); pen.setColor(Pen.INK); pen.setAlpha((int) (alpha * 255)); pen.setStrokeWidth(s * .085f); c.drawRoundRect(a, b, a + w, b + w, r, r, pen); pen.setColor(color); pen.setAlpha((int) (alpha * 255)); pen.setStrokeWidth(s * .05f); c.drawRoundRect(a, b, a + w, b + w, r, r, pen);
    }
    protected final void fill(Canvas c, float l, float t, float r, float b, float round, int color) { pen.setStyle(Paint.Style.FILL); pen.setColor(color); c.drawRoundRect(l, t, r, b, round, round, pen); }
    protected int[] wood() { return Art.WOOD; }
    @Override protected void onDraw(Canvas c) {
        if (B.isEmpty()) return; long t = now(); Art.frame(c, B, frame, s, dp, wood()); squares(c); float glow = .6f + .4f * (float) Math.cos((t - hintAt) / 170.0); boolean more = pieces(c, t, glow) || hint >= 0;
        for (int i = 0; i < 2; i++) chips.draw(c, chip[i], g.over ? g.winners().contains(i) : i == g.turn, pic(i), (float) Math.floor(s * FACE), on.name(i), null, "" + g.points(i)); if (more) postInvalidateOnAnimation();
    }
    public void hint(int move) { clear(); hint = move; hintAt = now(); invalidate(); }
    /** Forgets anything chosen, dragged or moving. */
    public void clear() { hint = -1; dragging = false; invalidate(); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        x = e.getX(); y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: downX = x; downY = y; moving = false; return true;
            case MotionEvent.ACTION_MOVE: if (!moving && Math.hypot(x - downX, y - downY) > 10 * dp) { moving = true; int q = square(downX, downY); dragging = q >= 0 && on.mine() && lift(q); } if (dragging) invalidate(); return true;
            case MotionEvent.ACTION_UP: { int q = square(x, y); if (dragging) { dragging = false; drop(on.mine() ? q : -1); invalidate(); } else if (q >= 0 && q == square(downX, downY) && on.mine()) tap(q); return true; }
            case MotionEvent.ACTION_CANCEL: if (dragging) { dragging = false; drop(-1); invalidate(); } return true;
            default: return true;
        }
    }
}

package com.greentable.catdoku;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;

import com.greentable.app.Art;
import com.greentable.app.Pen;
import com.greentable.app.Sound;
import com.greentable.app.Surface;

import java.util.Arrays;
import java.util.Collections;

/**
 * The board. A tap goes from nothing to a cross to a cat; sliding crosses squares out, or clears
 * crosses when it starts on one.
 */
final class BoardView extends Surface {
    private static final double[][] MEW = {{784, 0, .1, .12, 1}, {988, .05, .16, .12, 1}},
            TICK = {{420, 0, .05, .08, 1}};
    private static final int RED = 0xFFD3221F;
    private final MainActivity on;
    private final Save save;
    private final Save.Game g;
    private final int n;
    private final RectF B = new RectF(), slab = new RectF();
    private float s;
    private final Bitmap[] cats = new Bitmap[CatArt.KINDS];
    private final long[] at;
    private long doneAt, hintAt;
    private Rules.Step hint;
    private boolean wrong; // wrong: the hint is a mistake to take back
    private int from = -1, over = -1, paint = -1;
    private String was;

    BoardView(MainActivity on, Save save, Save.Game g) {
        super(on, "Board");
        this.on = on;
        this.save = save;
        this.g = g;
        n = g.size;
        at = new long[n * n];
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    protected void onSizeChanged(int w, int h, int a, int b) {
        s = (float) Math.floor(Math.min(Math.min(w - 16 * dp, h - 20 * dp) / (n + 1), 120 * dp));
        float x = (w - n * s - s * .1f) / 2, y = (h - n * s) / 2;
        B.set(x, y, x + n * s, y + n * s);
        slab.set(B);
        slab.inset(-s, -s);
        renew();
        Arrays.fill(cats, null); // x: the frame is thicker on the right
    }

    // ---------- changes ----------
    private void set(int q, int mark) {
        hint = null;
        g.marks[q] = mark;
        if (mark != Rules.CAT) return;
        at[q] = now();
        on.play(MEW);
        if (save.auto)
            for (int i = 0; i < n * n; i++)
                if (g.marks[i] == Rules.EMPTY && Rules.clash(g.board, q, i))
                    g.marks[i] = Rules.CROSS;
    }

    /** Keeps what the board was before a change, and sees whether that was the last one. */
    private void changed(String before) {
        if (!before.equals(g.text())) g.keep(before);
        invalidate();
        if (g.done()) {
            doneAt = now() + 250;
            on.won();
        } else on.moved();
    }

    void undo() {
        if (g.undo.isEmpty()) return;
        hint = null;
        g.read(g.undo.remove(g.undo.size() - 1));
        on.play(Sound.PICK);
        on.moved();
        invalidate();
    }

    void wipe() {
        if (on.busy || g.blank()) return;
        String before = g.text();
        hint = null;
        Arrays.fill(g.marks, Rules.EMPTY);
        on.play(Sound.PICK);
        changed(before);
    }

    void hint() {
        if (on.busy) return;
        if (hint != null) {
            String before = g.text();
            Rules.Step h = hint;
            boolean back = wrong;
            for (int q : h.squares) set(q, back ? Rules.EMPTY : h.cat ? Rules.CAT : Rules.CROSS);
            if (!h.cat || back) on.play(Sound.PICK);
            changed(before);
            return;
        }
        wrong = false;
        for (int q = 0; q < n * n && hint == null; q++)
            if (g.marks[q] == (g.board.cat(q) ? Rules.CROSS : Rules.CAT)) {
                wrong = true;
                hint =
                        new Rules.Step(
                                false,
                                Collections.singletonList(q),
                                Collections.emptyList(),
                                g.board.cat(q)
                                        ? "This square can't be crossed out"
                                        : "This cat is in the wrong place");
            }
        if (hint == null) hint = Rules.step(g.board, g.marks);
        if (hint == null) return;
        hintAt = now();
        on.play(Sound.PICK);
        on.toast(hint.text);
        invalidate();
    }

    // ---------- drawing ----------
    private void line(Canvas c, float x, float y, float X, float Y, int color, float w) {
        pen.setStyle(Paint.Style.STROKE);
        pen.setColor(color);
        pen.setStrokeWidth(w);
        c.drawLine(x, y, X, Y, pen);
    }

    private void cross(Canvas c, float x, float y, int color, float w) {
        float r = s * .15f;
        line(c, x - r, y - r, x + r, y + r, color, w);
        line(c, x + r, y - r, x - r, y + r, color, w);
    }

    private void cat(Canvas c, int q, float grow, float up, float alpha) {
        int k = g.board.color[q];
        float w = (float) Math.ceil(s * .98f);
        if (cats[k] == null) cats[k] = CatArt.cat(k, w);
        float x = B.left + (q % n + .5f) * s, y = B.top + (q / n + .5f) * s - up, r = w / 2 * grow;
        pic.setAlpha(Math.round(alpha * 255));
        box.set(x - r, y - r, x + r, y + r);
        c.drawBitmap(cats[k], null, box, pic);
    }

    private void ring(Canvas c, int q, int color, float alpha) {
        float m = s * .09f, x = B.left + q % n * s, y = B.top + q / n * s;
        ring(c, x + m, y + m, x + s - m, y + s - m, s * .14f, s * .06f, s * .1f, color, alpha);
    }

    /** The empty board: its frame, colors and lines. */
    private void board(Canvas c) {
        Rules.Board b = g.board;
        Art.frame(c, B, s * .3f, s, dp, Art.WOOD);
        pen.setStyle(Paint.Style.FILL);
        for (int q = 0; q < n * n; q++) {
            pen.setColor(CatArt.COLORS[b.color[q]][0]);
            float x = B.left + q % n * s, y = B.top + q / n * s;
            c.drawRect(x, y, x + s, y + s, pen);
        }
        for (int q = 0; q < n * n; q++) {
            float x = B.left + q % n * s, y = B.top + q / n * s;
            int soft = 0x4010231D;
            if (q % n > 0) line(c, x, y, x, y + s, soft, Math.max(1, dp));
            if (q >= n) line(c, x, y, x + s, y, soft, Math.max(1, dp));
        }
        float w = Math.max(3 * dp, s * .06f);
        for (int q = 0; q < n * n; q++) {
            float x = B.left + q % n * s, y = B.top + q / n * s;
            if (q % n > 0 && b.color[q] != b.color[q - 1]) line(c, x, y, x, y + s, Pen.INK, w);
            if (q >= n && b.color[q] != b.color[q - n]) line(c, x, y, x + s, y, Pen.INK, w);
        }
        Art.nook(c, B, s * .2f);
        pen.setStyle(Paint.Style.STROKE);
        pen.setColor(Pen.INK);
        pen.setStrokeWidth(w);
        c.drawRoundRect(B, s * .06f, s * .06f, pen);
    }

    @Override
    protected void onDraw(Canvas c) {
        long t = now();
        boolean more = hint != null;
        Rules.Board b = g.board;
        still(c, slab, this::board);
        if (hint != null)
            for (int q = 0; q < n * n; q++)
                if (!hint.why.isEmpty() && !hint.why.contains(q) && !hint.squares.contains(q)) {
                    pen.setStyle(Paint.Style.FILL);
                    pen.setColor(0x7310231D);
                    float x = B.left + q % n * s, y = B.top + q / n * s;
                    c.drawRect(x, y, x + s, y + s, pen);
                }
        for (int q = 0; q < n * n; q++) {
            float x = B.left + (q % n + .5f) * s, y = B.top + (q / n + .5f) * s;
            if (g.marks[q] == Rules.CROSS) cross(c, x, y, 0xA610231D, s * .075f);
            if (g.marks[q] != Rules.CAT) continue;
            float k = (t - at[q]) / 220f,
                    grow = k >= 1 ? 1 : 1 + .28f * (float) Math.sin(k * Math.PI) - .5f * (1 - k),
                    up = 0;
            if (k < 1) more = true;
            if (doneAt > 0) {
                float j = (t - doneAt - q / n * 90) / 380f;
                if (j < 1) more = true;
                if (j > 0 && j < 1) up = s * .3f * (float) Math.sin(j * Math.PI);
            }
            cat(c, q, grow, up, 1);
            if (save.dim && doneAt == 0)
                for (int r = 0; r < n * n; r++)
                    if (g.marks[r] == Rules.CAT && Rules.clash(b, q, r)) {
                        ring(c, q, RED, 1);
                        break;
                    }
        }
        if (hint != null) {
            float glow = glow(hintAt);
            for (int q : hint.squares) {
                if (hint.cat) cat(c, q, 1, 0, .3f + .4f * glow);
                else if (!wrong)
                    cross(
                            c,
                            B.left + (q % n + .5f) * s,
                            B.top + (q / n + .5f) * s,
                            ((int) (255 * (.4f + .6f * glow)) << 24) | ORANGE & 0xFFFFFF,
                            s * .09f);
                if (hint.cat || wrong) ring(c, q, wrong ? RED : ORANGE, .4f + .6f * glow);
            }
        }
        if (more) postInvalidateOnAnimation();
    }

    // ---------- touch ----------
    private int square(float x, float y) {
        return B.contains(x, y)
                ? Math.min(n - 1, (int) ((y - B.top) / s)) * n
                        + Math.min(n - 1, (int) ((x - B.left) / s))
                : -1;
    }

    /** Marks every square between two points, so a quick slide leaves no gaps. */
    private void slide(int q) {
        if (paint < 0) {
            was = g.text();
            paint =
                    g.marks[from] == Rules.EMPTY
                            ? Rules.CROSS
                            : g.marks[from] == Rules.CROSS ? Rules.EMPTY : 9;
        }
        if (paint == 9) return;
        int a = over % n,
                b = over / n,
                x = q % n,
                y = q / n,
                k = Math.max(Math.max(Math.abs(x - a), Math.abs(y - b)), 1);
        boolean any = false;
        for (int i = 0; i <= k; i++) {
            int r =
                    Math.round(b + (y - b) * i / (float) k) * n
                            + Math.round(a + (x - a) * i / (float) k);
            if (g.marks[r] == (paint == Rules.CROSS ? Rules.EMPTY : Rules.CROSS)) {
                set(r, paint);
                any = true;
            }
        }
        if (any) on.play(TICK);
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int q = square(e.getX(), e.getY()), a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            from = over = on.busy ? -1 : q;
            paint = -1;
            return true;
        }
        if (from < 0) return true;
        if (a == MotionEvent.ACTION_MOVE) {
            if (q >= 0 && q != over) {
                slide(q);
                over = q;
            }
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            if (paint >= 0) changed(was);
            else if (a == MotionEvent.ACTION_UP && q == from) {
                String before = g.text();
                int m = (g.marks[q] + 1) % 3;
                set(q, m);
                if (m != Rules.CAT) on.play(TICK);
                changed(before);
            }
            from = -1;
            paint = -1;
        }
        return true;
    }
}

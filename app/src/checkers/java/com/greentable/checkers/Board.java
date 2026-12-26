package com.greentable.checkers;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.greentable.app.Art;
import com.greentable.app.Block;
import com.greentable.app.Pen;
import com.greentable.app.Sound;
import com.greentable.versus.BoardView;
import com.greentable.versus.MatchActivity;

import java.util.ArrayList;
import java.util.List;

/** The checkerboard. A piece is tapped and then its square, or dragged there. */
final class Board extends BoardView {
    private static final Block
            RED =
                    new Block(
                            1,
                            .11f,
                            .5f,
                            .5f,
                            0xFF8E2015,
                            0xFF6B150D,
                            0xFF8E2015,
                            0xFF6B150D,
                            0xFFA32A1C,
                            0xFFD13F2C),
            IVORY =
                    new Block(
                            1,
                            .11f,
                            .5f,
                            .5f,
                            0xFFBBA77E,
                            0xFF9C8860,
                            0xFFBBA77E,
                            0xFF9C8860,
                            0xFFDCCBA2,
                            0xFFFAF1D8);
    static final Path CROWN = Pen.path("M24 66L19 36L36 48L50 27L64 48L81 36L76 66Z");
    private static final int HOP = 260;
    private final Rules.Game g;
    private final boolean show;
    private int sel = -1;
    private List<Integer> can = new ArrayList<>(); // the moves of the chosen piece
    private int[] was, path, taken;
    private long at; // the move on show: the board before it, its squares and what it took

    Board(MatchActivity<?> on, Rules.Game g, boolean show, View stage, View rack) {
        super(on, g, stage, rack);
        this.g = g;
        this.show = show;
    }

    /** 0 and 1 are men, 2 and 3 kings. */
    static Bitmap piece(int kind, float w) {
        boolean red = kind % 2 == 0;
        Bitmap b = (red ? RED : IVORY).copy(w);
        Canvas c = new Canvas(b);
        Pen p = new Pen(c);
        float k = w / 100;
        c.translate(Block.pad(w), Block.pad(w));
        c.scale(k, k);
        c.translate(-2.5f, -2.5f);
        int low = red ? 0xFF97261A : 0xFFCDB98C;
        Path ring = new Path();
        ring.addCircle(50, 50, 34, Path.Direction.CW);
        p.line(ring, low, 4.5f);
        if (kind < 2) {
            Path in = new Path();
            in.addCircle(50, 50, 20, Path.Direction.CW);
            p.line(in, low, 4.5f);
        } else {
            p.line(CROWN, Pen.INK, 7);
            p.fill(CROWN, 0xFFFFC928);
        }
        return b;
    }

    @Override
    protected Bitmap man(int kind, float w) {
        return piece(kind, w);
    }

    private static int kind(int p) {
        return (p > 0 ? 0 : 1) + (Math.abs(p) == 2 ? 2 : 0);
    }

    int make(int m) {
        clear();
        was = g.board.clone();
        path = Rules.path(was, m);
        taken = Rules.taken(was, m);
        g.play(m);
        at = now();
        on.play(Sound.DROP);
        invalidate();
        return (path.length - 1) * HOP + 60;
    }

    @Override
    public void clear() {
        sel = -1;
        can = new ArrayList<>();
        if (at > 0 && path != null && now() - at > (path.length - 1) * HOP) was = null;
        super.clear();
    }

    void refresh() {
        was = null;
        clear();
        if (g.moves.isEmpty()) path = null;
    }

    void undone() {
        was = null;
        path = null;
        clear();
    }

    @Override
    protected void squares(Canvas c) {
        float o = 1.5f * dp;
        fill(c, B.left - o, B.top - o, B.right + o, B.bottom + o, 0, Pen.INK);
        for (int i = 0; i < 64; i++) {
            float l = B.left + i % 8 * s, t = B.top + i / 8 * s;
            fill(c, l, t, l + s, t + s, 0, (i / 8 + i) % 2 == 1 ? 0xFF3E6B57 : 0xFFEFE0BC);
        }
        Art.nook(c, B, s * .3f);
    }

    @Override
    protected boolean pieces(Canvas c, long t, float glow) {
        boolean mine = on.mine(), moving = was != null && t < at + (path.length - 1) * HOP;
        if (!moving) was = null;
        int hops = moving ? (int) ((t - at) / HOP) : 99;
        int[] b = moving ? was : g.board;
        int hf = hint >= 0 ? Rules.from(hint) : -1;
        int[] hp = hint >= 0 ? Rules.path(g.board, hint) : new int[0];
        if (path != null && !moving)
            for (int q : new int[] {path[0], path[path.length - 1]}) {
                pen.setStyle(Paint.Style.FILL);
                pen.setColor(0x59FFD76A);
                c.drawRect(left(q), top(q), left(q) + s, top(q) + s, pen);
            } // the last move
        if (mine && sel < 0 && hint < 0 && show)
            for (int m : g.open) ring(c, Rules.from(m), CREAM, .75f);
        for (int q = 0; q < 64; q++) {
            if (b[q] == 0 || moving && q == path[0] || dragging && q == sel) continue;
            float alpha = 1;
            if (moving)
                for (int i = 0; i < taken.length; i++)
                    if (taken[i] == q)
                        alpha = Math.max(0, Math.min(1, 1.6f - 1.3f * (t - at - i * HOP) / HOP));
            if (alpha > 0)
                piece(
                        c,
                        kind(b[q]),
                        left(q) + s / 2,
                        top(q) + s / 2,
                        1,
                        q == sel ? 1.06f : 1,
                        alpha);
        }
        if (sel >= 0) {
            ring(c, sel, GOLD, 1);
            for (int m : can) {
                int[] p = Rules.path(g.board, m);
                for (int i = 1; i < p.length; i++) {
                    boolean end = i == p.length - 1;
                    pen.setStyle(Paint.Style.FILL);
                    pen.setColor(end ? 0xE6FFF3C9 : 0x80FFF3C9);
                    c.drawCircle(
                            left(p[i]) + s / 2, top(p[i]) + s / 2, s * (end ? .19f : .11f), pen);
                }
            }
        }
        if (mine && hf >= 0) {
            ring(c, hf, ORANGE, .4f + .6f * glow);
            for (int i = 1; i < hp.length; i++) {
                ring(c, hp[i], ORANGE, .4f + .6f * glow);
                if (i == hp.length - 1)
                    piece(
                            c,
                            kind(g.board[hf]),
                            left(hp[i]) + s / 2,
                            top(hp[i]) + s / 2,
                            1,
                            1,
                            .25f + .35f * glow);
            }
        }
        if (moving) {
            int i = Math.min(hops, path.length - 2);
            float q = (t - at - i * (long) HOP) / (float) HOP,
                    e = q * q * (3 - 2 * q),
                    x = left(path[i]) + (left(path[i + 1]) - left(path[i])) * e,
                    y = top(path[i]) + (top(path[i + 1]) - top(path[i])) * e;
            piece(
                    c,
                    kind(was[path[0]]),
                    x + s / 2,
                    y + s / 2,
                    1,
                    1 + (taken.length > 0 ? .22f : .08f) * (float) Math.sin(q * Math.PI),
                    1);
        }
        if (dragging && sel >= 0) piece(c, kind(g.board[sel]), x, y - s * .35f, 1, 1.15f, 1);
        return moving;
    }

    private boolean choose(int q) {
        hint = -1;
        can = new ArrayList<>();
        for (int m : g.open) if (Rules.from(m) == q) can.add(m);
        sel = can.isEmpty() ? -1 : q;
        invalidate();
        return sel >= 0;
    }

    /**
     * Plays the chosen piece to this square. Where runs of jumps part ways, a square on the way
     * settles which one is meant.
     */
    private boolean go(int q) {
        List<Integer> end = new ArrayList<>(), past = new ArrayList<>();
        for (int m : can) {
            int[] p = Rules.path(g.board, m);
            if (p[p.length - 1] == q) end.add(m);
            else
                for (int i = 1; i < p.length - 1; i++)
                    if (p[i] == q) {
                        past.add(m);
                        break;
                    }
        }
        if (!end.isEmpty()) {
            on.act(end.get(0));
            return true;
        }
        if (past.isEmpty()) return false;
        if (past.size() == 1) on.act(past.get(0));
        else {
            can = past;
            on.play(Sound.PICK);
            invalidate();
        }
        return true;
    }

    private void no(int q) {
        on.play(Sound.NO);
        boolean own = q >= 0 && (g.turn == 0 ? g.board[q] > 0 : g.board[q] < 0);
        if (g.jumping())
            on.toast(
                    own || sel >= 0
                            ? "You have to jump when you can"
                            : "Tap one of the marked pieces");
        else if (own) on.toast("That piece can't move");
    }

    @Override
    protected void tap(int q) {
        if (sel == q) {
            sel = -1;
            can.clear();
            invalidate();
            return;
        }
        if (sel >= 0 && go(q)) return;
        if (choose(q)) on.play(Sound.PICK);
        else if (g.board[q] != 0) no(q);
    }

    @Override
    protected boolean lift(int q) {
        if (sel != q && !choose(q)) {
            if (g.board[q] != 0) no(q);
            return false;
        }
        return true;
    }

    @Override
    protected void drop(int q) {
        int from = sel;
        if (q < 0 || q == from || !go(q)) {
            if (q >= 0 && q != from) no(q);
            sel = -1;
            can.clear();
        }
    }
}

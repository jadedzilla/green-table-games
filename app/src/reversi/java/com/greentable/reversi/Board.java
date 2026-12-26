package com.greentable.reversi;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

import com.greentable.app.Art;
import com.greentable.app.Block;
import com.greentable.app.Pen;
import com.greentable.app.Sound;
import com.greentable.versus.BoardView;
import com.greentable.versus.MatchActivity;

/** The Reversi board: green felt sunk into a dark frame, and discs that turn over. */
final class Board extends BoardView {
    private static final Block
            DARK =
                    new Block(
                            1,
                            .1f,
                            .5f,
                            .5f,
                            0xFFD8CFBA,
                            0xFFB5AA91,
                            0xFF39444A,
                            0xFF283136,
                            0xFF12181B,
                            0xFF252D31),
            LIGHT =
                    new Block(
                            1,
                            .1f,
                            .5f,
                            .5f,
                            0xFF39444A,
                            0xFF283136,
                            0xFFD8CFBA,
                            0xFFB5AA91,
                            0xFFDDD5C3,
                            0xFFFFFDF6);
    private static final int TURN = 340; // how long a disc takes to turn over
    private final Rules.Game g;
    private final boolean show;
    private final long[] from = new long[64];
    private int last = -1;
    private final Paint nap = new Paint(), shade = new Paint();

    Board(MatchActivity<?> on, Rules.Game g, boolean show, View stage, View rack) {
        super(on, g, stage, rack);
        this.g = g;
        this.show = show;
        last = g.moves.isEmpty() ? -1 : g.moves.get(g.moves.size() - 1);
    }

    static Bitmap disc(int kind, float w) {
        return (kind == 0 ? DARK : LIGHT).copy(w);
    }

    @Override
    protected Bitmap man(int kind, float w) {
        return disc(kind, w);
    }

    /** Makes a move and turns the discs over one after another, outwards from the new one. */
    int make(int m) {
        clear();
        long f = Rules.flips(g.discs[g.turn], g.discs[1 - g.turn], m), t = now();
        int far = 0;
        g.play(m);
        last = m;
        from[m] = 0;
        for (; f != 0; f &= f - 1) {
            int q = Long.numberOfTrailingZeros(f),
                    d = Math.max(Math.abs(q % 8 - m % 8), Math.abs(q / 8 - m / 8));
            far = Math.max(far, d);
            from[q] = t + 60 + d * 90L;
        }
        on.play(Sound.DROP);
        invalidate();
        return 60 + far * 90 + TURN;
    }

    void refresh() {
        last = g.moves.isEmpty() ? -1 : g.moves.get(g.moves.size() - 1);
        invalidate();
    }

    @Override
    public void clear() {
        java.util.Arrays.fill(from, 0);
        super.clear();
    }

    @Override
    protected int[] wood() {
        return new int[] {0xFF2A3135, 0xFF1C2225, 0xFF333C41, 0xFF56636A};
    }

    @Override
    protected boolean settled() {
        return Art.nap(this) != null;
    }

    @Override
    protected void squares(Canvas c) {
        float l = B.left, t = B.top, r = B.right, b = B.bottom, lip = s * .09f, d = s * .16f;
        fill(c, l - lip, t - lip, r + lip, b + lip, s * .1f, Pen.INK);
        fill(c, l, t, r, b, s * .03f, 0xFF1B8055);
        Shader felt = Art.nap(this);
        if (felt != null) {
            nap.setShader(felt);
            for (int i = 0; i < 2; i++) c.drawRect(l, t, r, b, nap);
        } // twice: this felt is seen from closer by
        // the frame stands higher, so its shadow falls on the felt along the top and left, and the
        // far edge catches some light
        shade.setShader(
                new LinearGradient(
                        0, t, 0, t + d * 1.8f, 0x8C04120C, 0x0004120C, Shader.TileMode.CLAMP));
        c.drawRect(l, t, r, t + d * 1.8f, shade);
        shade.setShader(
                new LinearGradient(
                        l, 0, l + d * 1.8f, 0, 0x8C04120C, 0x0004120C, Shader.TileMode.CLAMP));
        c.drawRect(l, t, l + d * 1.8f, b, shade);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.5f * dp);
        pen.setColor(0xFF6E7D85);
        c.drawLine(l, b + lip * .8f, r + lip * .8f, b + lip * .8f, pen);
        c.drawLine(r + lip * .8f, t, r + lip * .8f, b + lip * .8f, pen);
        pen.setColor(0xFF0C3524);
        pen.setStrokeWidth(Math.max(1, s * .03f));
        for (int i = 1; i < 8; i++) {
            c.drawLine(l, t + i * s, r, t + i * s, pen);
            c.drawLine(l + i * s, t, l + i * s, b, pen);
        }
        pen.setStyle(Paint.Style.FILL);
        for (int i = 2; i < 7; i += 4)
            for (int j = 2; j < 7; j += 4) c.drawCircle(l + i * s, t + j * s, s * .075f, pen);
    }

    @Override
    protected boolean pieces(Canvas c, long t, float glow) {
        boolean more = false;
        for (int q = 0; q < 64; q++) {
            int who = (g.discs[0] >>> q & 1) != 0 ? 0 : (g.discs[1] >>> q & 1) != 0 ? 1 : -1;
            if (who < 0) continue;
            float x = left(q) + s / 2, y = top(q) + s / 2, k = (t - from[q]) / (float) TURN;
            if (k >= 1) {
                piece(c, who, x, y, 1, 1, 1);
                continue;
            }
            more = true;
            if (k <= 0) {
                piece(c, 1 - who, x, y, 1, 1, 1);
                continue;
            }
            double a = Math.cos(k * Math.PI);
            piece(
                    c,
                    a > 0 ? 1 - who : who,
                    x,
                    y,
                    Math.max(.06f, (float) Math.abs(a)),
                    1 + .14f * (float) Math.sin(k * Math.PI),
                    1);
        }
        if (last >= 0) {
            pen.setStyle(Paint.Style.FILL);
            pen.setColor(ORANGE);
            c.drawCircle(
                    left(last) + s / 2 - s * .04f, top(last) + s / 2 - s * .04f, s * .07f, pen);
        }
        if (on.mine()) {
            if (show)
                for (long m = g.open(); m != 0; m &= m - 1) {
                    int q = Long.numberOfTrailingZeros(m);
                    pen.setStyle(Paint.Style.FILL);
                    pen.setColor(g.turn == 0 ? 0x8010231D : 0x8CFFFDF6);
                    c.drawCircle(left(q) + s / 2, top(q) + s / 2, s * .15f, pen);
                }
            if (hint >= 0) {
                piece(c, g.turn, left(hint) + s / 2, top(hint) + s / 2, 1, 1, .3f + .4f * glow);
                ring(c, hint, ORANGE, .4f + .6f * glow);
            }
        }
        return more;
    }

    @Override
    protected void tap(int q) {
        if (g.legal(q)) on.act(q);
        else {
            on.play(Sound.NO);
            if ((g.discs[0] >>> q & 1 | g.discs[1] >>> q & 1) == 0)
                on.toast("That doesn't trap any discs");
        }
    }
}

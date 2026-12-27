package com.greentable.buttons;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import com.greentable.app.Art;
import com.greentable.app.Chips;
import com.greentable.app.Pen;
import com.greentable.app.Sound;
import com.greentable.app.Surface;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The quilt with the buttons on it. Slide a button towards its neighbor, or tap one and then the
 * other. The rules play a whole move at once; what is seen follows round by round.
 */
final class BoardView extends Surface {
    private static final int SWAP = 170, OFF = 260, REST = 60;
    private static final double[][] SNIP = {{2600, 0, .05, .12, 2}, {3100, .07, .05, .12, 2}},
            POP = {{520, 0, .07, .12, 1}, {160, 0, .06, .16, 0}},
            PULL = {{294, 0, .12, .12, 1}, {440, .07, .12, .12, 1}, {660, .14, .2, .12, 1}};

    /** Buttons coming off, a little higher every round. */
    private static final double[][][] SNAP = new double[6][][];

    static {
        double[] notes = {523, 587, 659, 784, 880, 1047};
        for (int i = 0; i < SNAP.length; i++)
            SNAP[i] = new double[][] {{notes[i], 0, .1, .13, 1}, {notes[i] * 1.5, .06, .16, .1, 0}};
    }

    private final MainActivity on;
    private final Save save;
    private final Save.Game g;
    private final Rules.Board b;
    private final View stage;
    private final Chips chips;
    private final RectF T = new RectF(), B = new RectF(), slab = new RectF();
    private final Bitmap[] pieces = new Bitmap[Rules.YARN + 1];
    private Bitmap sign;
    private float s;

    /** What is shown while a move is played out: its rounds, the one shown now, and since when. */
    private List<Rules.Step> steps;

    private int round, from = -1, to = -1;
    private long since, badAt;
    private boolean falling, bad;
    private int[] patch, need;
    private int held = -1, chosen = -1;
    private float downX, downY;
    private int[] hint;
    private long hintAt;

    BoardView(MainActivity on, Save save, Save.Game g, View stage) {
        super(on, "Board");
        this.on = on;
        this.save = save;
        this.g = g;
        this.stage = stage;
        b = g.board;
        chips = new Chips(dp);
        watch(this::measure, stage);
        shown();
    }

    private void shown() {
        patch = b.patch.clone();
        need = b.need.clone();
        renew();
    }

    @Override
    protected void onSizeChanged(int w, int h, int a, int e) {
        measure();
    }

    private void measure() {
        if (getWidth() == 0 || stage.getWidth() == 0) return;
        RectF t = area(stage);
        if (t.equals(T)) return;
        T.set(t);
        float top = T.top + chips.inset(T, false) + chips.height(T) + 10 * dp;
        float across = (T.width() - 12 * dp) / (b.w + .5f),
                down = (T.bottom - 10 * dp - top) / (b.h + .5f);
        s = (float) Math.floor(Math.min(Math.min(across, down), 112 * dp));
        float x = T.centerX() - (b.w + .1f) * s / 2; // the frame is thicker on the right
        float y = top + s * .2f + Math.max(0, (T.bottom - 10 * dp - top - (b.h + .5f) * s) * .42f);
        B.set(x, y, x + b.w * s, y + b.h * s);
        slab.set(B);
        slab.inset(-s, -s);
        Arrays.fill(pieces, null);
        sign = null;
        renew();
        invalidate();
    }

    // ---------- playing ----------
    private boolean still() {
        return steps == null && !on.busy;
    }

    private void play(int p, int q) {
        chosen = -1;
        hint = null;
        if (p != q && !b.can(p, q)) {
            if (!b.beside(p, q)) return;
            bad = true;
            from = p;
            to = q;
            badAt = now();
            on.play(Sound.NO);
            invalidate();
            return;
        }
        String was = b.text();
        g.played = true;
        steps = b.play(p, q, save.count);
        g.keep(was);
        round = 0;
        falling = false;
        from = p;
        to = q;
        since = now() + (p == q ? 0 : SWAP);
        int ms = p == q ? 0 : SWAP;
        for (Rules.Step t : steps) ms += OFF + fall(t) + REST;
        on.played(ms);
        sound();
        invalidate();
    }

    /** How long the pieces of this round take to drop. */
    private int fall(Rules.Step t) {
        int far = 0;
        for (int q = 0; q < t.from.length; q++) far = Math.max(far, drop(t, q));
        return t.mixed ? 420 : (int) (150 + 95 * Math.sqrt(far * 2));
    }

    /** How many squares a piece drops to get to q. */
    private int drop(Rules.Step t, int q) {
        int f = t.from[q];
        if (f >= 0) return q / b.w - f / b.w;
        int top = 0;
        while (t.before[top * b.w + q % b.w] == Rules.HOLE) top++;
        return q / b.w - top - f;
    }

    private void sound() {
        Rules.Step t = steps.get(round);
        double[][] k = t.mixed ? Sound.MIX : SNAP[Math.min(round, SNAP.length - 1)];
        for (Rules.Use u : t.uses)
            k = u.tool == Rules.SCISSORS ? SNIP : u.tool == Rules.PINS ? POP : PULL;
        double[][] now = k;
        postDelayed(() -> on.play(now), Math.max(0, since - now()));
    }

    /** Moves on to what should be seen by now. */
    private void follow(long t) {
        while (steps != null) {
            Rules.Step k = steps.get(round);
            if (!falling && t >= since + OFF) {
                falling = true;
                since += OFF;
                patch = k.patch;
                need = k.need;
                renew();
            } else if (falling && t >= since + fall(k) + REST) {
                since += fall(k) + REST;
                falling = false;
                from = to = -1;
                if (++round == steps.size()) {
                    steps = null;
                    shown();
                } else sound();
            } else return;
        }
    }

    void undo() {
        if (!still() || g.undo.isEmpty()) return;
        b.read(g.undo.remove(g.undo.size() - 1));
        hint = null;
        chosen = -1;
        shown();
        on.play(Sound.PICK);
        on.moved();
        invalidate();
    }

    void mix() {
        if (!still()) return;
        String was = b.text();
        steps = Collections.singletonList(b.mix());
        g.keep(was);
        g.played = true;
        hint = null;
        chosen = from = to = -1;
        round = 0;
        falling = false;
        since = now() - OFF;
        on.played(fall(steps.get(0)) + REST);
        sound();
        invalidate();
    }

    void hint() {
        if (!still()) return;
        hint = b.hint();
        chosen = -1;
        hintAt = now();
        on.play(Sound.PICK);
        if (hint[0] == hint[1])
            on.toast(
                    "Tap the "
                            + new String[] {"scissors", "pincushion", "magnet"}
                                    [b.at[hint[0]] - Rules.SCISSORS]);
        invalidate();
    }

    // ---------- touch ----------
    private int square(float x, float y) {
        if (x < B.left || y < B.top || x >= B.right || y >= B.bottom) return -1;
        int q = (int) ((y - B.top) / s) * b.w + (int) ((x - B.left) / s);
        return b.at[q] >= 0 && b.at[q] != Rules.YARN ? q : -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                follow(now());
                held = still() ? square(e.getX(), e.getY()) : -1;
                downX = e.getX();
                downY = e.getY();
                invalidate();
                break;
            case MotionEvent.ACTION_MOVE:
                float mx = e.getX() - downX, my = e.getY() - downY;
                if (held >= 0 && Math.max(Math.abs(mx), Math.abs(my)) > s * .38f) {
                    int p = held, d = Math.abs(mx) > Math.abs(my) ? 1 : b.w;
                    int q = p + ((d == 1 ? mx : my) > 0 ? d : -d);
                    held = -1;
                    chosen = -1;
                    if (q >= 0 && q < b.at.length && b.beside(p, q) && b.at[q] != Rules.HOLE)
                        play(p, q);
                    invalidate();
                }
                break;
            case MotionEvent.ACTION_UP:
                if (held >= 0) tap(held);
                held = -1;
                invalidate();
                break;
            case MotionEvent.ACTION_CANCEL:
                held = -1;
                invalidate();
                break;
            default:
        }
        return true;
    }

    private void tap(int q) {
        if (chosen >= 0 && chosen != q && b.beside(chosen, q)) play(chosen, q);
        else if (Rules.Board.tool(b.at[q])) play(q, q);
        else {
            chosen = chosen == q ? -1 : q;
            hint = null;
            if (chosen >= 0) on.play(Sound.PICK);
        }
    }

    // ---------- drawing ----------
    private float x(int q) {
        return B.left + q % b.w * s;
    }

    private float y(int q) {
        return B.top + q / b.w * s;
    }

    /** The frame and the quilt as far as it is sewn. */
    private void board(Canvas c) {
        Art.frame(c, B, s * .2f, s, dp, Art.WOOD);
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(0xFFF3EAD3);
        c.drawRect(B, pen);
        for (int q = 0; q < b.at.length; q++) {
            if (b.at[q] == Rules.HOLE) {
                pen.setStyle(Paint.Style.FILL);
                pen.setColor(Art.WOOD[2]);
                c.drawRect(x(q) - 1, y(q) - 1, x(q) + s + 1, y(q) + s + 1, pen);
            } else if (patch[q] > 0) ButtonArt.bare(c, patch[q], x(q), y(q), s);
            else ButtonArt.patch(c, g.quilt, Rules.cloth(g.quilt, b.w, b.h, q), x(q), y(q), s);
        }
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(Math.max(1, dp));
        pen.setColor(0x4010231D);
        for (int q = 0; q < b.at.length; q++)
            if (b.at[q] != Rules.HOLE) c.drawRect(x(q), y(q), x(q) + s, y(q) + s, pen);
        Art.nook(c, B, s * .16f);
    }

    private void piece(Canvas c, int kind, float x, float y, float grow, float turn) {
        if (kind < 0 || grow <= 0) return;
        float w = s * .84f;
        if (pieces[kind] == null) pieces[kind] = ButtonArt.piece(kind, w);
        int half = pieces[kind].getWidth() / 2;
        c.save();
        c.translate(x + s / 2, y + s / 2);
        c.scale(grow, grow);
        c.rotate(turn);
        c.drawBitmap(pieces[kind], -half, -half, pic);
        c.restore();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (s <= 0) return;
        long t = now();
        follow(t);
        goals(c);
        still(c, slab, this::board);
        c.save();
        c.clipRect(B);
        if (steps == null) lie(c, t);
        else if (falling)
            drop(c, steps.get(round), Math.min(1, (t - since) / (float) fall(steps.get(round))));
        else off(c, steps.get(round), (t - since) / (float) OFF);
        c.restore();
        if (steps != null) postInvalidateOnAnimation();
        else if (hint != null) {
            float a = glow(hintAt);
            for (int q : hint) mark(c, q, q == hint[0] ? ORANGE : YELLOW, a);
            postInvalidateOnAnimation();
        } else if (held >= 0 || chosen >= 0) mark(c, held >= 0 ? held : chosen, GOLD, 1);
    }

    private void mark(Canvas c, int q, int color, float alpha) {
        float m = s * .05f;
        ring(
                c,
                x(q) + m,
                y(q) + m,
                x(q) + s - m,
                y(q) + s - m,
                s * .18f,
                s * .06f,
                s * .1f,
                color,
                alpha);
    }

    /** The board at rest, but for two that won't change places. */
    private void lie(Canvas c, long t) {
        float k = bad ? (t - badAt) / 320f : 1, go = 0;
        if (k < 1) {
            go = .45f * (float) Math.sin(k * Math.PI);
            postInvalidateOnAnimation();
        } else bad = false;
        for (int q = 0; q < b.at.length; q++) {
            int o = !bad ? q : q == from ? to : q == to ? from : q;
            piece(
                    c,
                    b.at[q],
                    x(q) + (x(o) - x(q)) * go,
                    y(q) + (y(o) - y(q)) * go,
                    q == held ? 1.06f : 1,
                    0);
        }
    }

    /** Two change places while k is below 0; then buttons come off, and tools do their work. */
    private void off(Canvas c, Rules.Step r, float k) {
        float go = round > 0 || from < 0 || from == to ? 0 : -k * OFF / SWAP;
        go = Math.max(0, Math.min(1, go));
        go = go * go * (3 - 2 * go);
        k = Math.max(0, Math.min(1, k));
        for (int q = 0; q < r.before.length; q++) {
            float x = x(q), y = y(q), grow = 1;
            if (go > 0 && (q == from || q == to)) {
                int o = q == from ? to : from;
                x += (x(o) - x) * go;
                y += (y(o) - y) * go;
            }
            if (r.gone[q]) grow = k < .3f ? 1 + k * .5f : 1.15f * (1 - (k - .3f) / .7f);
            piece(c, r.before[q], x, y, grow, r.gone[q] ? k * 50 : 0);
            if (r.gone[q] && r.made[q] != Rules.HOLE) piece(c, r.made[q], x, y, k, 0);
        }
        if (k <= 0) return;
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeCap(Paint.Cap.ROUND);
        for (Rules.Use u : r.uses) use(c, r, u, k);
        pen.setStrokeCap(Paint.Cap.BUTT);
        pen.setStyle(Paint.Style.FILL);
        for (int q = 0; q < r.gone.length; q++)
            if (r.gone[q])
                for (int i = 0; i < 6; i++) { // bits of thread
                    double a = i * Math.PI / 3 + q;
                    float far = s * (.2f + .38f * k);
                    pen.setColor(i % 2 == 0 ? 0xFFFFFFFE : GOLD);
                    pen.setAlpha(Math.round(255 * (1 - k)));
                    c.drawCircle(
                            x(q) + s / 2 + far * (float) Math.cos(a),
                            y(q) + s / 2 + far * (float) Math.sin(a),
                            s * .045f,
                            pen);
                }
    }

    /** The cut of the scissors, the flying pins, or the magnet's pull. */
    private void use(Canvas c, Rules.Step r, Rules.Use u, float k) {
        float x = x(u.at) + s / 2, y = y(u.at) + s / 2;
        for (int pass = 0; pass < 2; pass++) {
            pen.setColor(pass == 0 ? Pen.INK : 0xFFFFFFFE);
            pen.setAlpha(Math.round(255 * (1 - k * k)));
            pen.setStrokeWidth(s * (pass == 0 ? .13f : .07f));
            if (u.tool == Rules.SCISSORS) {
                float a = k * B.width(), d = k * B.height();
                c.drawLine(Math.max(B.left, x - a), y, Math.min(B.right, x + a), y, pen);
                c.drawLine(x, Math.max(B.top, y - d), x, Math.min(B.bottom, y + d), pen);
            } else if (u.tool == Rules.PINS)
                for (int i = 0; i < 8; i++) {
                    float dx = (float) Math.cos(i * Math.PI / 4),
                            dy = (float) Math.sin(i * Math.PI / 4);
                    float far = s * 2.4f * k * (i % 2 == 0 ? 1 : .8f),
                            near = Math.max(0, far - s * .5f);
                    c.drawLine(x + dx * near, y + dy * near, x + dx * far, y + dy * far, pen);
                }
            else
                for (int q = 0; q < r.before.length; q++)
                    if (r.before[q] == u.kind) {
                        float a = x(q) + s / 2, e = y(q) + s / 2;
                        c.drawLine(a + (x - a) * k, e + (y - e) * k, x, y, pen);
                    }
        }
    }

    private void drop(Canvas c, Rules.Step r, float k) {
        for (int q = 0; q < r.after.length; q++) {
            float x = x(q), y = y(q);
            if (r.mixed) {
                float e = 1 - k * k * (3 - 2 * k);
                x += (x(r.from[q]) - x) * e;
                y += (y(r.from[q]) - y) * e;
            } else {
                int far = drop(r, q);
                // all of them fall equally fast, so a short way is over sooner
                float ms = k * fall(r), all = 150 + 95 * (float) Math.sqrt(far * 2);
                float e = far == 0 ? 1 : Math.min(1, ms / all);
                y -= far * s * (1 - e * e);
            }
            piece(c, r.after[q], x, y, 1, 0);
        }
    }

    /** What is left to do, in boxes over the board. */
    private void goals(Canvas c) {
        int n = save.count ? 1 : 0, i = n, open = 0;
        for (int q = 0; q < b.at.length; q++) if (patch[q] > 0) open++;
        boolean sew = Rules.sews(g.quilt);
        if (sew) n++;
        boolean[] wants = Rules.wants(g.quilt);
        for (boolean w : wants) if (w) n++;
        float face = 60 * dp;
        if (save.count)
            chips.draw(
                    c,
                    chips.along(T, false, 0, n),
                    b.moves <= 5,
                    null,
                    1,
                    "Moves",
                    null,
                    "" + b.moves);
        if (sew) {
            if (sign == null) sign = ButtonArt.sign(face);
            goal(c, i++, n, sign, face, open);
        }
        for (int k = 0; k < wants.length; k++)
            if (wants[k]) {
                float w = s * .84f;
                if (pieces[k] == null) pieces[k] = ButtonArt.piece(k, w);
                goal(c, i++, n, pieces[k], w, need[k]);
            }
    }

    private void goal(Canvas c, int i, int n, Bitmap of, float face, int left) {
        chips.draw(
                c,
                chips.along(T, false, i, n),
                left == 0,
                of,
                face,
                "",
                null,
                left == 0 ? "Done" : "" + left);
    }
}

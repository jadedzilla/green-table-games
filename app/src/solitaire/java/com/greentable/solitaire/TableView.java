package com.greentable.solitaire;

import static com.greentable.solitaire.Rules.last;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import com.greentable.app.Art;
import com.greentable.app.Sound;
import com.greentable.app.Surface;
import com.greentable.cards.CardArt;
import com.greentable.solitaire.Rules.Card;
import com.greentable.solitaire.Rules.Step;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * The table: works out where every card belongs, glides them there, and turns taps and drags into
 * moves. The pack, the open cards and the four homes are in a row above the seven columns, or at
 * both sides of them on a screen held sideways, where height is short.
 */
final class TableView extends Surface {
    /** How slowly cards move: 1 is brisk, 2 takes twice as long. */
    static final double PACE = 1.6;

    private static final double[][] FLIP = {{420, 0, .06, .1, 1}},
            DEAL = new double[10][],
            UP[] = new double[13][][];

    static {
        for (int i = 0; i < 10; i++)
            DEAL[i] = new double[] {300 + i * 18, i * .045 * PACE, .07, .09, 1};
        int[] scale = {0, 2, 4, 5, 7, 9, 11};
        for (int i = 0; i < 13; i++) {
            double f = 392 * Math.pow(2, i / 7 + scale[i % 7] / 12.0);
            UP[i] = new double[][] {{f, 0, .3, .13, 0}, {f * 2, .02, .2, .05, 0}};
        }
    } // a step up the scale for each rank

    /** Where a card is, or is going, and how far up its pile it lies. */
    private static final class Spot {
        final float x, y;
        final int order;

        Spot(float x, float y, int order) {
            this.x = x;
            this.y = y;
            this.order = order;
        }
    }

    /** A card on its way from an earlier place to its spot. */
    private static final class Glide {
        float x, y;
        long t0;
        double ms;
        boolean flip, far;
    }

    private static final class Drag {
        int pointer, pile, n;
        boolean ok, on;
        List<Card> cards;
        float x, y, x0, y0, dx, dy;
        float[] off;
    }

    /**
     * Card pictures of one size: 0 is the back. Kept between games, so coming back to a table is
     * instant.
     */
    private static final class Set {
        final float w;
        final boolean four;
        Bitmap[] face;

        Set(float w, boolean four) {
            this.w = w;
            this.four = four;
        }
    }

    private final Save save;
    private final Rules.Game g;
    private final MainActivity on;
    private final View stage;
    private RectF T = new RectF();
    private final float[] colX = new float[7];
    private float W, H, topY, colY, packX, homeX, homeStep;
    private boolean sides;
    private final Spot[] spots = new Spot[52];
    private final Glide[] glides = new Glide[52];
    private final boolean[] up = new boolean[52];
    private static Set kept;
    private Set set;
    private boolean dealing;
    private Drag drag;
    private long hintAt, shakeAt;
    private boolean[] shaking;
    private Rules.Idea hint;
    private boolean hintDraw;

    TableView(MainActivity on, Save save, Rules.Game g, View stage) {
        super(on, "Card table");
        this.on = on;
        this.save = save;
        this.g = g;
        this.stage = stage;
        watch(this::measure, stage);
    }

    private boolean ready() {
        return set != null && !dealing;
    }

    // ---------- where things go ----------
    private void measure() {
        if (getWidth() == 0 || stage.getWidth() == 0) return;
        RectF t = area(stage);
        if (t.equals(T)) return;
        T = t;
        float m = (T.width() < 600 * dp ? 5 : 14) * dp, room = T.width() - 2 * m;
        sides = T.width() > T.height() * 1.2f;
        float edge = (T.height() < 480 * dp ? 6 : 10) * dp;
        topY = T.top + edge;
        W =
                Math.max(
                        8,
                        (float)
                                Math.floor(
                                        sides
                                                ? Math.min(
                                                        room / 9.9f,
                                                        (T.height() - 2 * edge)
                                                                / (4 * CardArt.RATIO + .24f))
                                                : Math.min(
                                                        Math.min(room / 7.42f, T.height() / 4.5f),
                                                        130 * dp)));
        H = W * CardArt.RATIO;
        colY = sides ? topY : topY + H + W * .2f;
        float step = Math.min(W * 1.22f, (room - W - (sides ? W * 2.7f : 0)) / 6),
                x0 = T.left + (T.width() - step * 6 - W) / 2;
        packX = x0 - W * 1.35f;
        homeX = x0 + step * 6 + W * 1.35f;
        homeStep = (T.height() - 2 * edge - H) / 3;
        for (int i = 0; i < 7; i++) colX[i] = x0 + i * step;
        Arrays.fill(glides, null);
        drag = null;
        place();
        pictures();
    }

    /** Gets the card pictures for this size, in the background unless they are ready. */
    private void pictures() {
        Set s =
                kept != null && kept.w == W && kept.four == save.four
                        ? kept
                        : new Set(W, save.four);
        kept = s;
        set = null;
        if (s.face != null) {
            ready(s);
            return;
        }
        Art.WORK.execute(
                () -> {
                    Bitmap[] f = new Bitmap[53];
                    java.util.stream.IntStream.range(0, 53)
                            .parallel()
                            .forEach(
                                    i ->
                                            f[i] =
                                                    i == 0
                                                            ? CardArt.card(0, 1, s.w, s.four)
                                                            : CardArt.card(
                                                                    (i - 1) % 13 + 1,
                                                                    (i - 1) / 13,
                                                                    s.w,
                                                                    s.four));
                    post(
                            () -> {
                                s.face = f;
                                if (kept == s && s.w == W) ready(s);
                            });
                });
    }

    private void ready(Set s) {
        set = s;
        if (dealing) dealOut();
        invalidate();
    }

    private float pileX(int i) {
        if (sides && i >= Rules.HOME) return i < Rules.OPEN ? homeX : packX;
        return colX[
                i < Rules.HOME ? i : i < Rules.OPEN ? i - Rules.HOME + 3 : i == Rules.OPEN ? 1 : 0];
    }

    private float pileY(int i) {
        return Rules.column(i)
                ? colY
                : !sides
                        ? topY
                        : i < Rules.OPEN
                                ? topY + (i - Rules.HOME) * homeStep
                                : i == Rules.OPEN ? topY + H + W * .2f : topY;
    }

    /** Works out where every card belongs. */
    private void place() {
        float avail = T.bottom - 10 * dp - H - colY;
        for (int i = 0; i < Rules.PILES; i++) {
            List<Card> c = g.piles.get(i);
            float x = pileX(i), y = pileY(i);
            int size = c.size();
            if (Rules.column(i)) {
                int nd = 0;
                for (Card k : c) if (!k.up) nd++;
                int nu = Math.max(0, size - nd - 1);
                float dn = W * .22f, open = W * .56f;
                if (nd * dn + nu * open > avail) {
                    dn = Math.max(W * .1f, Math.min(dn, (avail - nu * open) / Math.max(1, nd)));
                    if (nd * dn + nu * open > avail)
                        open = Math.max(W * .12f, (avail - nd * dn) / Math.max(1, nu));
                }
                for (int j = 0; j < size; j++) {
                    Card k = c.get(j);
                    spots[k.id] = new Spot(x, y, j);
                    y += k.up ? open : dn;
                }
            } else { // when three are drawn, the last three open cards all show
                int show = i == Rules.OPEN && g.draw > 1 ? Math.min(3, size) : 1;
                float aside = Math.min(W * .5f, (colX[2] - colX[1]) / 2);
                for (int j = 0; j < size; j++) {
                    float q = Math.max(0, j - (size - show));
                    spots[c.get(j).id] =
                            sides
                                    ? new Spot(x, y + q * W * .56f, j)
                                    : new Spot(x + q * aside, y, j);
                }
            }
            for (Card k : c) up[k.id] = k.up;
        }
    }

    // ---------- moving ----------
    private static boolean going(Glide v, long t) {
        return v != null && t < v.t0 + v.ms;
    }

    private Spot shown(int id, long t) {
        Glide v = glides[id];
        Spot s = spots[id];
        if (!going(v, t)) return s;
        float q = t <= v.t0 ? 0 : 1 - (float) Math.pow(1 - (t - v.t0) / v.ms, 3);
        return new Spot(v.x + (s.x - v.x) * q, v.y + (s.y - v.y) * q, s.order);
    }

    /**
     * Lays the table again; every card that has a new place glides there. delay(id), in ms,
     * staggers them.
     */
    private void settle(int ms, IntUnaryOperator delay) {
        long t = now();
        Spot[] old = new Spot[52];
        for (int i = 0; i < 52; i++) old[i] = shown(i, t);
        boolean[] was = up.clone();
        place();
        for (int i = 0; i < 52; i++) {
            Spot o = old[i], s = spots[i];
            boolean flip = was[i] != up[i];
            if (!flip && Math.abs(o.x - s.x) + Math.abs(o.y - s.y) <= .5) {
                glides[i] = null;
                continue;
            }
            Glide v = glides[i] = new Glide();
            v.x = o.x;
            v.y = o.y;
            v.t0 = t + Math.round(delay.applyAsInt(i) * PACE);
            v.ms = ms * PACE;
            v.flip = flip;
            v.far = Math.hypot(o.x - s.x, o.y - s.y) > W * .3;
        }
        invalidate();
    }

    /** Deals the table out from the pack, as soon as the pictures are ready. */
    void dealt() {
        dealing = true;
        if (set != null) dealOut();
    }

    private void dealOut() {
        dealing = false;
        long t = now();
        int n = 0;
        for (int j = 0; j < 7; j++)
            for (int i = j; i < 7; i++) {
                Card k = g.piles.get(i).get(j);
                Glide v = glides[k.id] = new Glide();
                v.x = pileX(Rules.PACK);
                v.y = topY;
                v.t0 = t + Math.round(n++ * 24 * PACE);
                v.ms = 240 * PACE;
                v.far = true;
                v.flip = k.up;
            }
        on.play(DEAL);
        invalidate();
    }

    // ---------- drawing ----------
    private void slot(Canvas c, int i) {
        float x = pileX(i), y = pileY(i), r = W * .1f;
        box.set(x, y, x + W, y + H);
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(0x46041E14);
        c.drawRoundRect(box, r, r, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setColor(0x80FDF8EC);
        pen.setStrokeWidth(Math.max(1, 1.5f * dp));
        c.drawRoundRect(box, r, r, pen);
        if (Rules.isHome(i)) {
            pen.setStyle(Paint.Style.FILL);
            pen.setColor(0x66FDF8EC);
            c.save();
            c.translate(x + W / 2, y + H / 2);
            c.scale(W * .0055f, W * .0055f);
            c.drawPath(CardArt.PIP[i - Rules.HOME], pen);
            c.restore();
        } else if (i == Rules.PACK
                && !g.open().isEmpty()) { // a round arrow: tap to turn the cards over
            float a = W * .24f, cx = x + W / 2, cy = y + H / 2;
            pen.setColor(0xB3FDF8EC);
            pen.setStrokeWidth(W * .07f);
            pen.setStrokeCap(Paint.Cap.ROUND);
            box.set(cx - a, cy - a, cx + a, cy + a);
            c.drawArc(box, -50, 290, false, pen);
            double e = Math.toRadians(-50);
            float px = cx + a * (float) Math.cos(e),
                    py = cy + a * (float) Math.sin(e),
                    q = W * .13f;
            c.drawLine(px, py, px - q * 1.05f, py - q * .15f, pen);
            c.drawLine(px, py, px + q * .1f, py - q * 1.05f, pen);
            pen.setStrokeCap(Paint.Cap.BUTT);
        }
    }

    private void ring(Canvas c, float x, float y, float h, int col, float alpha) {
        ring(c, x, y, x + W, y + h, W * .1f, W * .07f, W * .112f, col, alpha);
    }

    private void paint(Canvas c, Card k, Spot p, long t) {
        Glide v = glides[k.id];
        float turn = 1;
        boolean face = k.up;
        if (v != null && v.flip) {
            double q = t <= v.t0 ? 0 : Math.min(1, (t - v.t0) / v.ms);
            turn = (float) Math.max(.04, Math.abs(1 - 2 * q));
            if (q < .5) face = !face;
        }
        Bitmap b = set.face[face ? 1 + k.id : 0];
        float pad = CardArt.pad(W), w = b.getWidth(), x = p.x - pad, y = p.y - pad;
        if (shaking != null && shaking[k.id]) {
            float q = (t - shakeAt) / 320f;
            if (q < 1) x += Math.sin(q * 20) * W * .06 * (1 - q);
        }
        if (turn == 1) c.drawBitmap(b, Math.round(x), Math.round(y), pic);
        else {
            box.set(x + w * (1 - turn) / 2, y, x + w * (1 + turn) / 2, y + b.getHeight());
            c.drawBitmap(b, null, box, pic);
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (W == 0) return;
        long t = now();
        for (int i = 0; i < Rules.PILES; i++) if (i != Rules.OPEN) slot(c, i);
        if (!ready()) return;
        List<Card> fly = new ArrayList<>();
        for (int i = 0;
                i < Rules.PILES;
                i++) { // cards in flight come last, above the rest; of a squared pile only the top
                       // ones show
            List<Card> rest = new ArrayList<>();
            for (Card k : g.piles.get(i)) {
                if (drag != null && drag.on && drag.cards.contains(k)) continue;
                if (going(glides[k.id], t) && glides[k.id].far) fly.add(k);
                else rest.add(k);
            }
            for (int j = Rules.column(i) ? 0 : Math.max(0, rest.size() - (i == Rules.OPEN ? 4 : 1));
                    j < rest.size();
                    j++) paint(c, rest.get(j), shown(rest.get(j).id, t), t);
        }
        float a = flash(hintAt);
        if (hintDraw) ring(c, pileX(Rules.PACK), topY, H, ORANGE, a);
        else if (hint != null) {
            List<Card> f = g.piles.get(hint.f), d = g.piles.get(hint.t);
            Spot s = spots[f.get(f.size() - hint.n).id];
            ring(c, s.x, s.y, spots[last(f).id].y - s.y + H, ORANGE, a);
            ring(c, pileX(hint.t), d.isEmpty() ? pileY(hint.t) : spots[last(d).id].y, H, YELLOW, a);
        }
        fly.sort((p, q) -> spots[p.id].order - spots[q.id].order);
        for (Card k : fly) paint(c, k, shown(k.id, t), t);
        if (drag != null && drag.on)
            for (int j = 0; j < drag.n; j++)
                paint(
                        c,
                        drag.cards.get(j),
                        new Spot(drag.x - drag.dx, drag.y - drag.dy + drag.off[j], j),
                        t);
        boolean live = (hint != null || hintDraw) && t - hintAt < 2700;
        for (int i = 0; i < 52; i++)
            if (going(glides[i], t)) live = true;
            else glides[i] = null;
        if (shaking != null) {
            if (t - shakeAt < 320) live = true;
            else shaking = null;
        }
        if (live) postInvalidateOnAnimation();
    }

    // ---------- playing ----------
    private void noHint() {
        hint = null;
        hintDraw = false;
        invalidate();
    }

    private void sound(Step s) {
        on.play(
                Rules.isHome(s.to)
                        ? UP[g.piles.get(s.to).size() - 1]
                        : s.from >= Rules.OPEN && s.to >= Rules.OPEN ? FLIP : Sound.DROP);
    }

    /** After any move: glide the cards, then look for a win, an open end or a dead one. */
    private void after(Step s) {
        List<Card> d = g.piles.get(s.to);
        int[] delay = new int[52];
        if (s.to == Rules.OPEN)
            for (int i = 0; i < s.n; i++) delay[d.get(d.size() - s.n + i).id] = i * 90;
        sound(s);
        settle(230, id -> delay[id]);
        if (Rules.won(g)) {
            on.busy = true;
            on.won();
            return;
        }
        on.moved();
        if (Rules.finishing(g)) on.finishUp();
        else if (!Rules.anyMove(g)) {
            on.busy = true;
            on.stuckSoon();
        }
    }

    private void move(int f, int t, int n) {
        noHint();
        after(Rules.move(g, f, t, n));
    }

    void draw() {
        if (on.busy || !ready() || drag != null) return;
        noHint();
        if (!Rules.canDraw(g)) {
            on.play(Sound.NO);
            return;
        }
        after(Rules.draw(g));
    }

    /**
     * One step of the ending that plays itself; the time in ms until the next, or 0 when that was
     * the last.
     */
    int finish() {
        if (!ready() || drag != null) return 100;
        noHint();
        Step s = Rules.finish(g);
        if (Rules.isHome(s.to)) sound(s);
        settle(200, id -> 0);
        if (Rules.won(g)) {
            on.won();
            return 0;
        }
        on.moved();
        return Rules.isHome(s.to) ? 150 : 50; // going through the pack is quick
    }

    void undo() {
        if (on.busy || !ready() || drag != null || g.undo.isEmpty()) return;
        noHint();
        Rules.undo(g);
        settle(200, id -> 0);
        on.moved();
        on.play(Sound.PICK);
    }

    void hint() {
        if (on.busy || !ready() || drag != null) return;
        noHint();
        List<Rules.Idea> o = Rules.ideas(g);
        if (!o.isEmpty()) hint = o.get(0);
        else if (Rules.drawHelps(g)) {
            hintDraw = true;
            on.toast(
                    g.pack().isEmpty()
                            ? "Turn the pack over and go through it again"
                            : "Nothing better to move. Open more cards");
        } else {
            on.play(Sound.NO);
            on.stuck();
            return;
        }
        hintAt = now();
        on.play(Sound.PICK);
        invalidate();
    }

    // ---------- touch: tap a card to send it to its best spot, or drag it anywhere ----------
    private boolean inside(float x, float y, float left, float up) {
        return x >= left && x <= left + W && y >= up && y <= up + H;
    }

    private void down(int pointer, float x, float y) {
        if (on.busy || !ready() || drag != null) return;
        if (inside(x, y, pileX(Rules.PACK), pileY(Rules.PACK))) {
            draw();
            return;
        }
        for (int i = 0; i < Rules.PACK; i++) {
            List<Card> c = g.piles.get(i);
            for (int j = c.size() - 1;
                    j >= (Rules.column(i) ? 0 : Math.max(0, c.size() - 1));
                    j--) {
                Spot a = spots[c.get(j).id];
                if (!inside(x, y, a.x, a.y)) continue;
                Drag d = drag = new Drag();
                d.pointer = pointer;
                d.pile = i;
                d.n = c.size() - j;
                d.ok = d.n <= Rules.runOf(g, i);
                d.cards = new ArrayList<>(c.subList(j, c.size()));
                d.x = d.x0 = x;
                d.y = d.y0 = y;
                d.dx = x - a.x;
                d.dy = y - a.y;
                d.off = new float[d.n];
                for (int k = 0; k < d.n; k++) d.off[k] = spots[d.cards.get(k).id].y - a.y;
                return;
            }
        }
        noHint();
    }

    /**
     * The pile that dragged cards are let go over, or -1. x and y: the upper left corner of the
     * first one.
     */
    private int under(Drag d, float x, float y) {
        int best = -1;
        float near = W * 1.1f;
        if (sides ? x > homeX - W * .75f : y < colY - H * .3f) {
            for (int t = Rules.HOME; t < Rules.OPEN; t++)
                if ((sides || Math.abs(pileX(t) - x) < W * 2) && Rules.fits(g, d.pile, t, d.n))
                    return t;
        } // each suit has its one home, so near is good enough
        for (int t = 0; t < 7; t++) {
            float q = Math.abs(colX[t] - x);
            if ((sides || y > colY - H * .7f) && q < near && Rules.fits(g, d.pile, t, d.n)) {
                near = q;
                best = t;
            }
        }
        return best >= 0 && Rules.column(d.pile) && Math.abs(colX[d.pile] - x) < near ? -1 : best;
    }

    private void drop(boolean cancel) {
        Drag d = drag;
        drag = null;
        if (d == null) return;
        invalidate();
        if (d.on) {
            // the cards glide from where they were let go
            for (int j = 0; j < d.n; j++) {
                Glide v = glides[d.cards.get(j).id] = new Glide();
                v.x = d.x - d.dx;
                v.y = d.y - d.dy + d.off[j];
                v.t0 = now() + 1000000;
                v.ms = 1;
            }
            int t = cancel ? -1 : under(d, d.x - d.dx, d.y - d.dy);
            if (t >= 0) move(d.pile, t, d.n);
            else settle(200, id -> 0);
            return;
        }
        if (cancel) return;
        int t = d.ok ? Rules.bestSpot(g, d.pile, d.n) : -1;
        if (t >= 0) {
            move(d.pile, t, d.n);
            return;
        }
        on.play(Sound.NO);
        shaking = new boolean[52];
        for (Card k : d.cards) shaking[k.id] = true;
        shakeAt = now();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int at = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                drop(true);
                down(e.getPointerId(0), e.getX(), e.getY());
                break;
            case MotionEvent.ACTION_MOVE:
                {
                    int i = drag == null ? -1 : e.findPointerIndex(drag.pointer);
                    if (i < 0) break;
                    drag.x = e.getX(i);
                    drag.y = e.getY(i);
                    if (!drag.on
                            && drag.ok
                            && Math.hypot(drag.x - drag.x0, drag.y - drag.y0) > 9 * dp) {
                        drag.on = true;
                        noHint();
                        on.play(Sound.PICK);
                    }
                    if (drag.on) invalidate();
                    break;
                }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (drag != null && e.getPointerId(at) == drag.pointer) drop(false);
                break;
            case MotionEvent.ACTION_CANCEL:
                drop(true);
                break;
        }
        return true;
    }
}

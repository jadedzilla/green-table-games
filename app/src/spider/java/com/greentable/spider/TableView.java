package com.greentable.spider;

import static com.greentable.spider.Rules.last;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import com.greentable.app.Art;
import com.greentable.app.Sound;
import com.greentable.app.Surface;
import com.greentable.cards.CardArt;
import com.greentable.spider.Rules.Card;
import com.greentable.spider.Rules.Step;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * The table: works out where every card belongs, glides them there, and turns taps and drags into
 * moves. It lies under the whole screen, so cards can fly between the columns and the pack.
 */
final class TableView extends Surface {
    /** How slowly cards move: 1 is brisk, 2 takes twice as long. */
    static final double PACE = 1.8;

    static final double[][] SUIT = new double[4][], DEAL = new double[10][];

    static {
        double[] f = {659, 784, 988, 1319};
        for (int i = 0; i < 4; i++)
            SUIT[i] = new double[] {f[i], (.16 + i * .09) * PACE, .5, .18, 0};
        for (int i = 0; i < 10; i++)
            DEAL[i] = new double[] {300 + i * 18, i * .045 * PACE, .07, .09, 1};
    }

    /** Where a card is, or is going. Smaller cards lie in the pack and the finished runs. */
    private static final class Spot {
        final float x, y, scale;
        final int order;

        Spot(float x, float y, float scale, int order) {
            this.x = x;
            this.y = y;
            this.scale = scale;
            this.order = order;
        }
    }

    /** A card on its way from an earlier place to its spot. */
    private static final class Glide {
        float x, y, scale;
        long t0;
        double ms;
        boolean flip, far;
    }

    private static final class Drag {
        int pointer, col, n;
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
        final Bitmap[] face = new Bitmap[53];

        Set(float w, boolean four) {
            this.w = w;
            this.four = four;
        }
    }

    /**
     * Finished runs each have their own place, never overlapping: eight in a row, or two rows of
     * four, beside or below the pack. Sizes in card widths, pack included.
     */
    private enum Rack {
        ROW(8, 11.05f, 1.42f),
        BESIDE(4, 6.65f, 2.94f),
        BELOW(4, 4.3f, 4.6f);
        final int per;
        final float across, down;

        Rack(int per, float across, float down) {
            this.per = per;
            this.across = across;
            this.down = down;
        }
    }

    private Rack layout = Rack.ROW;

    private final Save save;
    private final Rules.Game g;
    private final MainActivity on;
    private final View stage, rack;
    private RectF T = new RectF(), K = new RectF();
    private final float[] colX = new float[10];
    private float W, H, mini;
    private final Spot[] spots = new Spot[104];
    private final Glide[] glides = new Glide[104];
    private final boolean[] up = new boolean[104], blocked = new boolean[104];
    private static Set kept;
    private Set set;
    private boolean dealing;
    private Drag drag;
    private long hintAt, shakeAt;
    private boolean[] shaking;
    private Rules.Idea hint;
    private boolean hintDeal;
    private final PorterDuffColorFilter shade =
            new PorterDuffColorFilter(0x4D0A1E22, PorterDuff.Mode.SRC_ATOP);

    TableView(MainActivity on, Save save, Rules.Game g, View stage, View rack) {
        super(on, "Card table");
        this.on = on;
        this.save = save;
        this.g = g;
        this.stage = stage;
        this.rack = rack;
        watch(this::measure, stage, rack);
    }

    private boolean ready() {
        return set != null && !dealing;
    }

    // ---------- where things go ----------
    /** Room above the cards. */
    private float margin() {
        return (T.height() < 480 * dp ? 6 : 10) * dp;
    }

    private void measure() {
        if (getWidth() == 0 || stage.getWidth() == 0 || rack.getWidth() == 0) return;
        RectF t = area(stage), k = area(rack);
        if (t.equals(T) && k.equals(K)) return;
        T = t;
        K = k;
        float m = (T.width() < 600 * dp ? 5 : 14) * dp, room = T.width() - 2 * m;
        W =
                Math.max(
                        8,
                        (float)
                                Math.floor(
                                        Math.min(
                                                Math.min(room / 10.63f, T.height() / 4.6f),
                                                130 * dp)));
        H = W * CardArt.RATIO;
        float step = Math.min(W * 1.3f, (room - W) / 9),
                x0 = T.left + (T.width() - step * 9 - W) / 2;
        for (int i = 0; i < 10; i++) colX[i] = x0 + i * step;
        float most = 0;
        for (Rack r : Rack.values()) {
            float size = Math.min(K.width() / r.across, (K.height() - 6 * dp) / r.down);
            if (size > most) {
                most = size;
                layout = r;
            }
        }
        mini = Math.max(8, Math.min(most, W)) / W;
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
        if (s.face[0] != null) {
            ready(s);
            return;
        }
        boolean[] need = new boolean[53];
        for (Card c : cards()) need[face(c)] = true;
        for (int i = 1; i < 53; i++) need[i] &= s.face[i] == null;
        need[0] = true;
        List<Integer> list = new ArrayList<>();
        for (int i = 0; i < 53; i++) if (need[i]) list.add(i);
        Art.WORK.execute(
                () -> {
                    list.parallelStream()
                            .forEach(
                                    i ->
                                            s.face[i] =
                                                    CardArt.card(
                                                            i == 0 ? 0 : (i - 1) % 13 + 1,
                                                            i == 0 ? 0 : (i - 1) / 13,
                                                            s.w,
                                                            s.four));
                    post(
                            () -> {
                                if (kept == s && s.w == W) ready(s);
                            });
                });
    }

    private void ready(Set s) {
        // the pictures on hand may be from a game with fewer suits
        for (Card c : cards())
            if (s.face[face(c)] == null)
                s.face[face(c)] = CardArt.card(c.rank, c.suit, s.w, s.four);
        set = s;
        if (dealing) dealOut();
        invalidate();
    }

    private static int face(Card c) {
        return 1 + c.suit * 13 + c.rank - 1;
    }

    private List<Card> cards() {
        List<Card> a = new ArrayList<>();
        for (List<List<Card>> q : Arrays.asList(g.cols, g.stock, g.done))
            for (List<Card> p : q) a.addAll(p);
        return a;
    }

    /** Works out where every card belongs. */
    private void place() {
        Arrays.fill(blocked, false);
        float m = margin(), avail = T.height() - m - 10 * dp - H;
        for (int i = 0; i < 10; i++) {
            List<Card> c = g.cols.get(i);
            int nd = 0;
            for (Card k : c) if (!k.up) nd++;
            int nu = Math.max(0, c.size() - nd - 1), run = Rules.runOf(c);
            float dn = W * .22f, open = W * .56f;
            if (nd * dn + nu * open > avail) {
                dn = Math.max(W * .1f, Math.min(dn, (avail - nu * open) / Math.max(1, nd)));
                if (nd * dn + nu * open > avail)
                    open = Math.max(W * .12f, (avail - nd * dn) / Math.max(1, nu));
            }
            float y = T.top + m;
            for (int j = 0; j < c.size(); j++) {
                Card k = c.get(j);
                spots[k.id] = new Spot(colX[i], y, 1, j);
                blocked[k.id] = k.up && j < c.size() - run;
                y += k.up ? open : dn;
            }
        }
        boolean above = layout == Rack.BELOW;
        float mw = W * mini, mh = mw * CardArt.RATIO;
        int n = g.stock.size();
        for (int i = 0; i < n; i++) {
            float x = above ? K.left + i * mw * .3f : K.right - mw - (n - 1 - i) * mw * .26f,
                    y = above ? K.top : K.top + (K.height() - mh) / 2;
            List<Card> p = g.stock.get(i);
            for (int j = 0; j < p.size(); j++)
                spots[p.get(j).id] = new Spot(x, y, mini, i * 10 + 9 - j);
        }
        for (int i = 0; i < g.done.size(); i++) {
            float[] a = doneSpot(i);
            List<Card> p = g.done.get(i);
            for (int j = 0; j < p.size(); j++)
                spots[p.get(j).id] = new Spot(a[0], a[1], mini, i * 13 + 12 - j);
        }
        for (Card c : cards()) up[c.id] = c.up;
    }

    private float[] doneSpot(int i) {
        float mw = W * mini, mh = mw * CardArt.RATIO;
        int rows = 8 / layout.per;
        float all = rows * mh + (rows - 1) * mw * .1f,
                y = layout == Rack.BELOW ? K.bottom - all : K.top + (K.height() - all) / 2;
        return new float[] {
            K.left + i % layout.per * mw * 1.1f, y + i / layout.per * (mh + mw * .1f)
        };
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
        return new Spot(
                v.x + (s.x - v.x) * q,
                v.y + (s.y - v.y) * q,
                v.scale + (s.scale - v.scale) * q,
                s.order);
    }

    /**
     * Lays the table again; every card that has a new place glides there. delay(id), in ms,
     * staggers them.
     */
    private void settle(int ms, IntUnaryOperator delay) {
        long t = now();
        Spot[] old = new Spot[104];
        for (int i = 0; i < 104; i++) old[i] = shown(i, t);
        boolean[] was = up.clone();
        place();
        for (int i = 0; i < 104; i++) {
            Spot o = old[i], s = spots[i];
            boolean flip = was[i] != up[i], grow = Math.abs(o.scale - s.scale) > .01;
            if (!flip && !grow && Math.abs(o.x - s.x) + Math.abs(o.y - s.y) <= .5) {
                glides[i] = null;
                continue;
            }
            Glide v = glides[i] = new Glide();
            v.x = o.x;
            v.y = o.y;
            v.scale = o.scale;
            v.t0 = t + Math.round(delay.applyAsInt(i) * PACE);
            v.ms = ms * PACE;
            v.flip = flip;
            v.far = grow || Math.abs(o.x - s.x) > W * .3;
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
        Spot a = spots[last(g.stock).get(0).id];
        for (int i = 0; i < 10; i++) {
            List<Card> c = g.cols.get(i);
            for (int j = 0; j < c.size(); j++) {
                Glide v = glides[c.get(j).id] = new Glide();
                v.x = a.x;
                v.y = a.y;
                v.scale = mini;
                v.t0 = t + Math.round((j * 10 + i) * 11 * PACE);
                v.ms = 240 * PACE;
                v.far = true;
                v.flip = c.get(j).up;
            }
        }
        on.play(DEAL);
        invalidate();
    }

    // ---------- drawing ----------
    private void slot(Canvas c, float x, float y, float w, float alpha) {
        float r = w * .1f;
        box.set(x, y, x + w, y + w * CardArt.RATIO);
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(0xFF041E14);
        pen.setAlpha(Math.round(alpha * 140));
        c.drawRoundRect(box, r, r, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setColor(CREAM);
        pen.setAlpha(Math.round(alpha * 255));
        pen.setStrokeWidth(Math.max(1, 1.5f * dp));
        c.drawRoundRect(box, r, r, pen);
    }

    private void ring(Canvas c, float x, float y, float w, float h, int col, float alpha) {
        ring(c, x, y, x + w, y + h, W * .1f, W * .07f, W * .112f, col, alpha);
    }

    private void paint(Canvas c, Card k, Spot p, long t, boolean plain) {
        Glide v = glides[k.id];
        float turn = 1;
        boolean face = k.up;
        if (v != null && v.flip) {
            double q = t <= v.t0 ? 0 : Math.min(1, (t - v.t0) / v.ms);
            turn = (float) Math.max(.04, Math.abs(1 - 2 * q));
            if (q < .5) face = !face;
        }
        Bitmap b = set.face[face ? face(k) : 0];
        pic.setColorFilter(!plain && save.dim && blocked[k.id] && face ? shade : null);
        float s = p.scale,
                pad = CardArt.pad(W) * s,
                w = b.getWidth() * s,
                x = p.x - pad,
                y = p.y - pad;
        if (shaking != null && shaking[k.id]) {
            float q = (t - shakeAt) / 320f;
            if (q < 1) x += Math.sin(q * 20) * W * .06 * (1 - q);
        }
        if (s == 1 && turn == 1) c.drawBitmap(b, Math.round(x), Math.round(y), pic);
        else {
            box.set(x + w * (1 - turn) / 2, y, x + w * (1 + turn) / 2, y + b.getHeight() * s);
            c.drawBitmap(b, null, box, pic);
        }
    }

    /** Draws a pile, leaving cards in flight for later. topOnly: the rest are hidden underneath. */
    private void pile(Canvas c, List<Card> p, boolean topOnly, long t, List<Card> flying) {
        for (int j = 0; j < p.size(); j++) {
            Card k = p.get(j);
            if (drag != null && drag.on && drag.cards.contains(k)) continue;
            if (going(glides[k.id], t) && glides[k.id].far) flying.add(k);
            else if (!topOnly || j == 0) paint(c, k, shown(k.id, t), t, false);
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (W == 0) return;
        long t = now();
        for (float x : colX) slot(c, x, T.top + margin(), W, .5f);
        for (int i = 0; i < 8; i++) {
            float[] a = doneSpot(i);
            slot(c, a[0], a[1], W * mini, .4f);
        }
        if (!ready()) return;
        List<Card> fly = new ArrayList<>();
        for (List<Card> p : g.stock) pile(c, p, true, t, fly);
        for (List<Card> p : g.done) pile(c, p, true, t, fly);
        for (List<Card> p : g.cols) pile(c, p, false, t, fly);
        float a = flash(hintAt);
        if (hintDeal) {
            Spot s = spots[last(g.stock).get(0).id];
            ring(c, s.x, s.y, W * mini, H * mini, ORANGE, a);
        } else if (hint != null) {
            List<Card> f = g.cols.get(hint.f), d = g.cols.get(hint.t);
            Spot s = spots[f.get(f.size() - hint.n).id];
            ring(c, s.x, s.y, W, spots[last(f).id].y - s.y + H, ORANGE, a);
            ring(
                    c,
                    colX[hint.t],
                    d.isEmpty() ? T.top + margin() : spots[last(d).id].y,
                    W,
                    H,
                    YELLOW,
                    a);
        }
        // a finished run stacks up in the order the cards land
        fly.sort(
                (p, q) -> {
                    Glide u = glides[p.id], v = glides[q.id];
                    return u.t0 != v.t0
                            ? Long.compare(v.t0, u.t0)
                            : spots[p.id].order - spots[q.id].order;
                });
        for (Card k : fly) paint(c, k, shown(k.id, t), t, true);
        if (drag != null && drag.on)
            for (int j = 0; j < drag.n; j++)
                paint(
                        c,
                        drag.cards.get(j),
                        new Spot(drag.x - drag.dx, drag.y - drag.dy + drag.off[j], 1, j),
                        t,
                        true);
        boolean live = (hint != null || hintDeal) && t - hintAt < 2700;
        for (int i = 0; i < 104; i++)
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
        hintDeal = false;
        invalidate();
    }

    /** After any move: glide the cards, celebrate a finished run, look for a win. */
    private void after(Step s, int[] delay) {
        int n = s.swept.size();
        if (n > 0) {
            for (int i = 0; i < n; i++) {
                List<Card> p = g.done.get(g.done.size() - n + i);
                for (int j = 0; j < 13; j++) delay[p.get(j).id] = 160 + i * 200 + (12 - j) * 38;
            }
            settle(300, id -> delay[id]);
            on.play(SUIT);
        } else settle(230, id -> delay[id]);
        if (Rules.won(g)) {
            on.busy = true;
            on.won();
        } else {
            on.moved();
            if (g.stock.isEmpty() && !Rules.anyMove(g)) {
                on.busy = true;
                on.stuckSoon();
            }
        }
    }

    private void move(int f, int t, int n) {
        noHint();
        Step s = Rules.move(g, f, t, n);
        if (s.swept.isEmpty()) on.play(Sound.DROP);
        after(s, new int[104]);
    }

    void dealRow() {
        if (on.busy || !ready() || drag != null || g.stock.isEmpty()) return;
        noHint();
        if (!Rules.canDeal(g)) {
            on.play(Sound.NO);
            on.toast("Put a card in every empty column first");
            return;
        }
        int[] delay = new int[104];
        List<Card> p = last(g.stock);
        for (int i = 0; i < 10; i++) delay[p.get(i).id] = i * 45;
        on.play(DEAL);
        after(Rules.dealRow(g), delay);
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
        // with cards still in the pack, dealing beats shuffling cards about for little gain
        if (!o.isEmpty()) hint = o.get(0);
        else if (Rules.canDeal(g)) {
            hintDeal = true;
            on.toast("Nothing better to move. Deal a new row");
        } else if (!g.stock.isEmpty()) {
            int t = -1, f = -1, most = -1;
            for (int i = 0; i < 10; i++) {
                List<Card> c = g.cols.get(i);
                if (c.isEmpty() && t < 0) t = i;
                int under = c.size() - Rules.runOf(c);
                if (c.size() > 1 && under > most) {
                    most = under;
                    f = i;
                }
            }
            if (f >= 0) {
                int n = Rules.runOf(g.cols.get(f));
                hint = new Rules.Idea(f, t, n < g.cols.get(f).size() ? n : 1, 0);
                on.toast("Fill the empty column, then deal");
            }
        }
        if (hint == null && !hintDeal) {
            on.play(Sound.NO);
            on.stuck();
            return;
        }
        hintAt = now();
        on.play(Sound.PICK);
        invalidate();
    }

    // ---------- touch: tap a card to send it to its best spot, or drag it anywhere ----------
    private static boolean inside(float x, float y, Spot a, float w, float h) {
        return x >= a.x && x <= a.x + w && y >= a.y && y <= a.y + h;
    }

    private void down(int pointer, float x, float y) {
        if (on.busy || !ready() || drag != null) return;
        for (List<Card> p : g.stock)
            if (inside(x, y, spots[p.get(0).id], W * mini, H * mini)) {
                dealRow();
                return;
            }
        float gap = W * .035f;
        for (int i = 0; i < 10; i++)
            if (x >= colX[i] - gap && x <= colX[i] + W + gap) {
                List<Card> c = g.cols.get(i);
                for (int j = c.size() - 1; j >= 0; j--) {
                    Spot a = spots[c.get(j).id];
                    if (y < a.y || y > a.y + H) continue;
                    Drag d = drag = new Drag();
                    d.pointer = pointer;
                    d.col = i;
                    d.n = c.size() - j;
                    d.ok = d.n <= Rules.runOf(c) && c.get(j).up;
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
                v.scale = 1;
                v.t0 = now() + 1000000;
                v.ms = 1;
            }
            float mid = d.x - d.dx, near = W * 1.15f;
            int best = -1;
            if (!cancel)
                for (int i = 0; i < 10; i++) {
                    float q = Math.abs(colX[i] - mid);
                    if (q < near && Rules.fits(g, d.col, i, d.n)) {
                        near = q;
                        best = i;
                    }
                }
            if (best >= 0 && Math.abs(colX[d.col] - mid) >= near) move(d.col, best, d.n);
            else settle(200, id -> 0);
            return;
        }
        if (cancel) return;
        int t = d.ok ? Rules.bestSpot(g, d.col, d.n) : -1;
        if (t >= 0) {
            move(d.col, t, d.n);
            return;
        }
        on.play(Sound.NO);
        shaking = new boolean[104];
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

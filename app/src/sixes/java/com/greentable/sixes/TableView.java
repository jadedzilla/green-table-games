package com.greentable.sixes;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import com.greentable.app.Art;
import com.greentable.app.Block;
import com.greentable.app.Chips;
import com.greentable.app.Pen;
import com.greentable.app.Sound;
import com.greentable.app.Surface;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The table: scores along the top, the tiles played so far, and the player's own tiles in the rack.
 * It lies under the whole screen, so tiles can be dragged from the rack to the table. The view
 * follows the game; a drag or pinch moves it by hand.
 */
final class TableView extends Surface {
    static final double[][] SIX = {
        {523, 0, .14, .16, 1},
        {587, .22, .14, .16, 1},
        {659, .44, .14, .16, 1},
        {784, .66, .14, .16, 1},
        {880, .88, .14, .16, 1},
        {1047, 1.1, .7, .17, 0},
        {1319, 1.1, .7, .14, 0},
        {1568, 1.1, .7, .11, 0}
    }; // a note for each tile
    private static final int HIDDEN = -1;
    private static final float FACE = .89f; // a tile's face, as a share of the space it has

    private static final int STEP = 220,
            POP = 680,
            FALL =
                    3400; // from one tile of a six to the next, how long each takes, and how long
                          // the confetti lasts
    static final int PARTY = 5 * STEP + POP + 260;

    /** A tile on its way: from this place and size to where it belongs. */
    private static final class Glide {
        float x, y, size;
        long t0;
        int ms;
    }

    /** A piece of confetti: how fast it sets off, how it tumbles, and what it looks like. */
    private static final class Scrap {
        float vx, vy, spin, flip, w, h;
        int color;
    }

    /**
     * A finished line of six, when its first tile pops, and its confetti, which sets off from x, y
     * once the last has.
     */
    private static final class Party {
        List<Integer> line;
        long t0;
        final List<Scrap> confetti = new ArrayList<>();
        boolean burst;
        float x, y;
    }

    /** Tile pictures of one size. Kept between games, so coming back to a table is instant. */
    private static final class Set {
        final float w;
        final boolean letters;
        final Bitmap[] pic = new Bitmap[Rules.KINDS + 1];
        volatile boolean ready;

        Set(float w, boolean letters) {
            this.w = w;
            this.letters = letters;
        }
    }

    private static final List<Set> KEPT = new ArrayList<>();

    private final MainActivity on;
    private final Save save;
    private final Rules.Game g;
    private final View stage, rack;
    private final Chips chips;
    private RectF T = new RectF(), K = new RectF();
    private final RectF B = new RectF();
    private float hand, hx, hy;
    private int cols = 6; // hand: the space for one tile in the rack
    private float size, ox, oy, size0, ox0, oy0;
    private long camAt;
    private boolean
            held; // the view: space for one tile, and where 0, 0 is; then where the view is coming
                  // from
    private Set big, small;
    private final Map<Integer, Glide> flying = new HashMap<>();
    private Glide[] slide = new Glide[Rules.HAND];
    private int sel = -1;
    private final List<Integer> picks = new ArrayList<>();
    private boolean swapping, dealing;
    private List<Integer> spots = new ArrayList<>();
    private Rules.Move hint;
    private long hintAt, shakeAt;
    private int shaken = -1;
    private int finger = -1;
    private float downX, downY, lastX, lastY, gap;
    private boolean moving, dragging, onRack; // the touch in progress
    private final List<Party> parties = new ArrayList<>();

    TableView(MainActivity on, Save save, Rules.Game g, View stage, View rack) {
        super(on, "Table");
        this.on = on;
        this.save = save;
        this.g = g;
        this.stage = stage;
        this.rack = rack;
        chips = new Chips(dp);
        watch(this::measure, stage, rack);
    }

    // ---------- where things go ----------
    private void measure() {
        if (getWidth() == 0 || stage.getWidth() == 0 || rack.getWidth() == 0) return;
        RectF t = area(stage), k = area(rack);
        if (t.equals(T) && k.equals(K)) return;
        T = t;
        K = k;
        B.set(T.left, chip(0).bottom + 8 * dp, T.right, T.bottom);
        hand = 0;
        for (int c = 1; c <= 6; c++) {
            float s = Math.min(K.width() / c, K.height() / (float) ((Rules.HAND + c - 1) / c));
            if (s > hand + .5f) {
                hand = s;
                cols = c;
            }
        }
        hand = (float) Math.floor(Math.min(hand, 118 * dp));
        int rows = (Rules.HAND + cols - 1) / cols;
        hx = K.centerX() - cols * hand / 2;
        hy = K.centerY() - rows * hand / 2;
        big = set(hand);
        held = false;
        aim(false);
    }

    private float[] rackAt(int i) {
        return new float[] {hx + i % cols * hand, hy + i / cols * hand};
    }

    /** Pictures for this much space per tile, made in the background unless they are ready. */
    private Set set(float space) {
        float w = (float) Math.floor(space * FACE);
        for (Set s : KEPT)
            if (s.w == w && s.letters == save.letters) {
                KEPT.remove(s);
                KEPT.add(s);
                return s;
            }
        Set s = new Set(w, save.letters);
        KEPT.add(s);
        if (KEPT.size() > 4) KEPT.remove(0);
        List<Integer> all = new ArrayList<>();
        for (int i = HIDDEN; i < Rules.KINDS; i++) all.add(i);
        Art.WORK.execute(
                () -> {
                    all.parallelStream().forEach(i -> s.pic[i + 1] = TileArt.tile(i, w, s.letters));
                    s.ready = true;
                    post(this::arrived);
                });
        return s;
    }

    private void arrived() {
        if (dealing && big != null && big.ready) dealt();
        invalidate();
    }

    // ---------- the view ----------
    private float[] view() {
        float q = Math.min(1, (now() - camAt) / 320f), e = 1 - (1 - q) * (1 - q) * (1 - q);
        return new float[] {size0 + (size - size0) * e, ox0 + (ox - ox0) * e, oy0 + (oy - oy0) * e};
    }

    private float[] tableAt(int at, float[] v) {
        return new float[] {v[1] + Rules.x(at) * v[0], v[2] + Rules.y(at) * v[0]};
    }

    /**
     * Shows the whole table with room around it, or, once it is too big for that, the part last
     * played on.
     */
    private void aim(boolean smooth) {
        if (B.isEmpty() || held) return;
        int x0 = 0, x1 = 0, y0 = 0, y1 = 0;
        boolean first = true;
        for (int a : g.table.keySet()) {
            int x = Rules.x(a), y = Rules.y(a);
            if (first) {
                x0 = x1 = x;
                y0 = y1 = y;
                first = false;
            }
            x0 = Math.min(x0, x);
            x1 = Math.max(x1, x);
            y0 = Math.min(y0, y);
            y1 = Math.max(y1, y);
        }
        float across = x1 - x0 + 3.2f,
                down = y1 - y0 + 3.2f,
                least = Math.min(40 * dp, hand),
                most = Math.max(least, Math.min(hand, 84 * dp)),
                s =
                        Math.max(
                                least,
                                Math.min(most, Math.min(B.width() / across, B.height() / down)));
        List<Integer> look = g.placed.isEmpty() ? g.last : g.placed;
        float fx = 0, fy = 0;
        for (int a : look) {
            fx += Rules.x(a) + .5f;
            fy += Rules.y(a) + .5f;
        }
        if (look.isEmpty()) {
            fx = (x0 + x1 + 1) / 2f;
            fy = (y0 + y1 + 1) / 2f;
        } else {
            fx /= look.size();
            fy /= look.size();
        }
        go(
                s,
                middle(B.left, B.width(), x0 - 1.1f, x1 + 2.1f, fx, s),
                middle(B.top, B.height(), y0 - 1.1f, y1 + 2.1f, fy, s),
                smooth);
    }

    /**
     * Where 0 goes on one axis, so that from..to is centered, or if it doesn't fit, is seen around
     * focus.
     */
    private static float middle(
            float start, float room, float from, float to, float focus, float s) {
        if ((to - from) * s <= room + 1) return start + room / 2 - (from + to) / 2 * s;
        return Math.max(
                start + room - to * s, Math.min(start - from * s, start + room / 2 - focus * s));
    }

    private void go(float s, float x, float y, boolean smooth) {
        float[] v = view();
        if (smooth && size > 0) {
            if (s == size && Math.abs(x - ox) + Math.abs(y - oy) < 1) return;
            size0 = v[0];
            ox0 = v[1];
            oy0 = v[2];
            camAt = now();
        } else {
            size0 = s;
            ox0 = x;
            oy0 = y;
            camAt = 0;
        }
        boolean other = small == null || s != size;
        size = s;
        ox = x;
        oy = y;
        if (other) small = set(s);
        invalidate();
    }

    /** Keeps some of the tiles in view, however far the table is pushed. */
    private void push(float s, float x, float y) {
        float x0 = 1e9f, x1 = -1e9f, y0 = 1e9f, y1 = -1e9f;
        for (int a : g.table.keySet()) {
            x0 = Math.min(x0, Rules.x(a));
            x1 = Math.max(x1, Rules.x(a) + 1);
            y0 = Math.min(y0, Rules.y(a));
            y1 = Math.max(y1, Rules.y(a) + 1);
        }
        if (g.table.isEmpty()) {
            x0 = y0 = 0;
            x1 = y1 = 1;
        }
        size0 = size = s;
        ox0 = ox = Math.max(B.left + 2 * s - x1 * s, Math.min(B.right - 2 * s - x0 * s, x));
        oy0 = oy = Math.max(B.top + 2 * s - y1 * s, Math.min(B.bottom - 2 * s - y0 * s, y));
        camAt = 0;
        held = true;
        invalidate();
    }

    // ---------- moving tiles ----------
    private static Glide glide(float x, float y, float size, int wait, int ms) {
        Glide v = new Glide();
        v.x = x;
        v.y = y;
        v.size = size;
        v.t0 = now() + wait;
        v.ms = ms;
        return v;
    }

    /** Where a tile is now, as x, y and size. */
    private static float[] on(Glide v, float x, float y, float size) {
        if (v == null) return new float[] {x, y, size};
        float q = Math.max(0, Math.min(1, (now() - v.t0) / (float) v.ms)),
                e = 1 - (1 - q) * (1 - q) * (1 - q);
        return new float[] {v.x + (x - v.x) * e, v.y + (y - v.y) * e, v.size + (size - v.size) * e};
    }

    /**
     * Changes the rack or table and lets every tile that ends up elsewhere glide there. New tiles
     * come in from the side.
     */
    void keep(Runnable change) {
        Rules.Player p = on.shown();
        if (p == null || big == null) {
            change.run();
            picks.clear();
            return;
        }
        float[] v = view();
        List<float[]> from = new ArrayList<>();
        for (int i = 0; i < p.hand.size(); i++) {
            float[] a = rackAt(i);
            a = on(slide[i], a[0], a[1], hand);
            from.add(new float[] {p.hand.get(i), a[0], a[1], a[2]});
        }
        Map<Integer, Integer> before = new HashMap<>(g.table);
        change.run();
        for (Map.Entry<Integer, Integer> e : before.entrySet())
            if (!g.table.containsKey(e.getKey())) {
                float[] a = tableAt(e.getKey(), v);
                from.add(new float[] {e.getValue(), a[0], a[1], v[0]});
                flying.remove(e.getKey());
            }
        slide = new Glide[Rules.HAND];
        int fresh = 0;
        for (int i = 0; i < p.hand.size(); i++) {
            float[] a = null;
            for (float[] f : from)
                if (f[0] == p.hand.get(i)) {
                    a = f;
                    break;
                }
            if (a == null)
                slide[i] = glide(getWidth() + hand, rackAt(i)[1], hand, fresh++ * 70, 420);
            else {
                from.remove(a);
                float[] b = rackAt(i);
                if (Math.abs(a[1] - b[0]) + Math.abs(a[2] - b[1]) > 1)
                    slide[i] = glide(a[1], a[2], a[3], 0, 240);
            }
        }
        sel = -1;
        spots.clear();
        picks.clear();
        hint = null;
        invalidate();
    }

    /** A computer player's tiles, sent over from its score. */
    void lay(Rules.Move m) {
        clear();
        int who = g.turn;
        for (int i = 0; i < m.at.length; i++) {
            Rules.put(g, m.tiles[i], m.at[i]);
            RectF c = chip(who);
            flying.put(m.at[i], glide(c.centerX(), c.top, size * .5f, i * 220, 460));
        }
        held = false;
        aim(true);
        invalidate();
    }

    /** Slides the first tiles in, as soon as their pictures are ready. */
    void dealt() {
        if (big == null || !big.ready) {
            dealing = true;
            return;
        }
        dealing = false;
        for (int i = 0; i < Rules.HAND; i++)
            slide[i] = glide(getWidth() + hand, rackAt(i)[1], hand, i * 70, 420);
        on.play(Sound.MIX);
        invalidate();
    }

    /** Makes the tiles of a finished line pop one after another, with confetti from the last. */
    void six(List<Integer> line) {
        if (!held) see(Rules.ints(line));
        Party p = new Party();
        p.line = line;
        p.t0 = now();
        parties.add(p);
        for (int i = 0; i < 64; i++) {
            Scrap k = new Scrap();
            double a = Math.random() * 2 * Math.PI, f = (.35 + .65 * Math.random()) * 620 * dp;
            k.vx = (float) (Math.cos(a) * f);
            k.vy = (float) (Math.sin(a) * f * .8 - 330 * dp);
            k.spin = (float) (Math.random() - .5) * 900;
            k.flip = 6 + (float) Math.random() * 9;
            k.w = (7 + (float) Math.random() * 5) * dp;
            k.h = k.w * (.55f + (float) Math.random() * .45f);
            k.color = TileArt.COLORS[i % 6];
            p.confetti.add(k);
        }
        invalidate();
    }

    /**
     * The line's tiles on top of their neighbours. Those that have popped stay marked for a moment.
     */
    private void pop(Canvas c, Party p, long t, float[] v) {
        if (t > p.t0 + PARTY) return;
        for (int i = 0; i < p.line.size(); i++) {
            int a = p.line.get(i);
            float q = (t - p.t0 - i * STEP) / (float) POP;
            if (q < 0 || !g.table.containsKey(a)) continue;
            float[] o = tableAt(a, v);
            float
                    k =
                            v[0]
                                    * (q >= 1
                                            ? 1
                                            : 1
                                                    + (i == 5 ? .75f : .5f)
                                                            * (float) Math.sin(q * Math.PI)
                                                            * (1 - q)),
                    x = o[0] - (k - v[0]) / 2,
                    y = o[1] - (k - v[0]) / 2;
            tile(c, g.table.get(a), x, y, k, 1);
            ring(c, x, y, k, GOLD, 1);
        }
    }

    private void confetti(Canvas c, Party p, long t, float[] v) {
        float q = (t - p.t0 - 5 * STEP - POP * .3f) / 2000f;
        if (q < 0) return;
        if (!p.burst) {
            float[] a = tableAt(p.line.get(5), v);
            p.x = a[0] + v[0] / 2;
            p.y = a[1] + v[0] / 2;
            p.burst = true;
        }
        float slow = (1 - (float) Math.exp(-2.6 * q)) / 2.6f,
                fall = 420 * dp * q * q,
                fade = Math.max(0, Math.min(1, (FALL / 2000f - q) / .4f));
        for (Scrap k : p.confetti) {
            c.save();
            c.translate(p.x + k.vx * slow, p.y + k.vy * slow + fall);
            c.rotate(k.spin * q);
            c.scale(1, (float) Math.cos(k.flip * q));
            pen.setStyle(Paint.Style.FILL);
            float o = 1.4f * dp;
            pen.setColor(Pen.INK);
            pen.setAlpha((int) (fade * 255));
            c.drawRect(-k.w / 2 - o, -k.h / 2 - o, k.w / 2 + o, k.h / 2 + o, pen);
            pen.setColor(k.color);
            pen.setAlpha((int) (fade * 255));
            c.drawRect(-k.w / 2, -k.h / 2, k.w / 2, k.h / 2, pen);
            c.restore();
        }
    }

    /** Someone else's turn has begun. */
    void turn() {
        clear();
        held = false;
        aim(true);
    }

    void clear() {
        sel = -1;
        spots.clear();
        picks.clear();
        swapping = false;
        hint = null;
        invalidate();
    }

    // ---------- drawing ----------
    private void tile(Canvas c, int tile, float x, float y, float space, float alpha) {
        Set s =
                small != null && small.ready && Math.abs(space - size) < Math.abs(space - hand)
                        ? small
                        : big != null && big.ready ? big : small;
        if (s == null || !s.ready) return;
        float face = space * FACE,
                k = face / s.w,
                pad = Block.pad(s.w) * k,
                off = (space - face * (1 + TileArt.DEPTH)) / 2;
        Bitmap b = s.pic[tile + 1];
        pic.setAlpha(Math.round(alpha * 255));
        x += off - pad;
        y += off - pad;
        if (Math.abs(k - 1) < .02f) c.drawBitmap(b, Math.round(x), Math.round(y), pic);
        else {
            box.set(x, y, x + b.getWidth() * k, y + b.getHeight() * k);
            c.drawBitmap(b, null, box, pic);
        }
    }

    private void ring(Canvas c, float x, float y, float space, int color, float alpha) {
        float face = space * FACE,
                off = (space - face * (1 + TileArt.DEPTH)) / 2,
                r = face * .14f,
                w = face * .06f;
        x += off;
        y += off;
        ring(c, x, y, x + face, y + face, r, w, w * 1.7f, color, alpha);
    }

    private void spot(Canvas c, float x, float y, float s) {
        float m = s * .08f;
        space(c, x + m, y + m, x + s - m, y + s - m, s * .13f, Math.max(2 * dp, s * .035f));
    }

    private RectF chip(int i) {
        return chips.along(T, getWidth() > getHeight(), i, g.players.size());
    }

    private void chips(Canvas c) {
        for (int i = 0; i < g.players.size(); i++)
            chips.draw(
                    c,
                    chip(i),
                    g.over ? Rules.winners(g).contains(i) : i == g.turn,
                    null,
                    1,
                    on.name(i),
                    null,
                    "" + g.players.get(i).score);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (B.isEmpty()) return;
        long t = now();
        float[] v = view();
        float s = v[0];
        flying.values().removeIf(f -> t >= f.t0 + f.ms);
        for (int i = 0; i < slide.length; i++)
            if (slide[i] != null && t >= slide[i].t0 + slide[i].ms) slide[i] = null;
        parties.removeIf(o -> t > o.t0 + 5 * STEP + POP + FALL);
        boolean more = t < camAt + 320 || !flying.isEmpty() || !parties.isEmpty();
        Rules.Player p = on.shown();
        float glow = glow(hintAt);
        List<Integer> all = new ArrayList<>(g.table.keySet());
        all.sort((a, b) -> Rules.x(a) + Rules.y(a) - Rules.x(b) - Rules.y(b));
        c.save();
        c.clipRect(B);
        if (g.table.isEmpty() && spots.isEmpty()) spot(c, v[1], v[2], s);
        for (int a : all)
            if (!flying.containsKey(a)) {
                float[] q = tableAt(a, v);
                if (q[0] > B.right || q[1] > B.bottom || q[0] < B.left - s || q[1] < B.top - s)
                    continue;
                tile(c, g.table.get(a), q[0], q[1], s, 1);
            }
        for (int a : g.placed.isEmpty() ? g.last : g.placed)
            if (!flying.containsKey(a)) {
                float[] q = tableAt(a, v);
                ring(c, q[0], q[1], s, g.placed.isEmpty() ? CREAM : GOLD, 1);
            }
        for (Party o : parties) pop(c, o, t, v);
        for (int a : spots) {
            float[] q = tableAt(a, v);
            spot(c, q[0], q[1], s);
        }
        if (hint != null) {
            more = true;
            for (int i = 0; i < hint.at.length; i++) {
                float[] q = tableAt(hint.at[i], v);
                tile(c, hint.tiles[i], q[0], q[1], s, .4f + .35f * glow);
                ring(c, q[0], q[1], s, ORANGE, .4f + .6f * glow);
            }
        }
        c.restore();
        chips(c);
        List<Integer> marked = new ArrayList<>();
        if (hint != null) for (int x : hint.tiles) marked.add(x);
        for (int i = 0; i < Rules.HAND; i++) {
            float[] a = rackAt(i);
            if (p == null) {
                tile(c, HIDDEN, a[0], a[1], hand, 1);
                continue;
            }
            if (i >= p.hand.size() || i == sel && dragging || dealing) continue;
            a = on(slide[i], a[0], a[1], hand);
            if (slide[i] != null) more = true;
            boolean up = i == sel || picks.contains(i);
            if (up) a[1] -= hand * .09f;
            if (i == shaken) {
                float q = (t - shakeAt) / 320f;
                if (q < 1) {
                    a[0] += Math.sin(q * 20) * hand * .06f * (1 - q);
                    more = true;
                }
            }
            tile(c, p.hand.get(i), a[0], a[1], a[2], 1);
            if (up) ring(c, a[0], a[1], a[2], GOLD, 1);
            else if (marked.remove(p.hand.get(i)))
                ring(c, a[0], a[1], a[2], ORANGE, .4f + .6f * glow);
        }
        for (int a : all) {
            Glide f = flying.get(a);
            if (f == null || t < f.t0) continue;
            float[] q = tableAt(a, v);
            q = on(f, q[0], q[1], s);
            tile(c, g.table.get(a), q[0], q[1], q[2], 1);
        }
        if (dragging && sel >= 0 && p != null && sel < p.hand.size()) {
            int near = near();
            if (near >= 0) {
                float[] q = tableAt(near, v);
                ring(c, q[0], q[1], s, GOLD, 1);
            }
            tile(c, p.hand.get(sel), lastX - hand / 2, lastY - hand * .8f, hand, 1);
        }
        for (Party o : parties) confetti(c, o, t, v);
        if (more) postInvalidateOnAnimation();
    }

    // ---------- playing ----------
    boolean swapping() {
        return swapping;
    }

    void swapping(boolean on) {
        clear();
        swapping = on;
    }

    List<Integer> picked() {
        Rules.Player p = on.shown();
        return p == null
                ? new ArrayList<>()
                : picks.stream()
                        .filter(i -> i < p.hand.size())
                        .map(p.hand::get)
                        .collect(Collectors.toList());
    }

    void undo() {
        if (swapping) {
            swapping(false);
            on.status();
            return;
        }
        if (!g.placed.isEmpty()) take(g.placed.get(g.placed.size() - 1));
    }

    private void take(int at) {
        keep(() -> Rules.take(g, at));
        aim(true);
        on.play(Sound.PICK);
        on.moved();
    }

    /** Shows a move on the table. Tiles already put down this turn go back first. */
    void hint(Rules.Move m) {
        clear();
        hint = m;
        hintAt = now();
        on.play(Sound.PICK);
        if (!held) see(m.at);
        invalidate();
    }

    /** Moves the view if any of these places is out of sight. */
    private void see(int[] at) {
        float x0 = 1e9f, x1 = -1e9f, y0 = 1e9f, y1 = -1e9f;
        for (int a : at) {
            x0 = Math.min(x0, Rules.x(a));
            x1 = Math.max(x1, Rules.x(a) + 1);
            y0 = Math.min(y0, Rules.y(a));
            y1 = Math.max(y1, Rules.y(a) + 1);
        }
        float x = Math.max(B.left - x0 * size, Math.min(B.right - x1 * size, ox)),
                y = Math.max(B.top - y0 * size, Math.min(B.bottom - y1 * size, oy));
        go(size, x, y, true);
    }

    private void choose(int i) {
        hint = null;
        sel = i;
        spots = i < 0 ? new ArrayList<>() : Rules.spots(g, on.shown().hand.get(i));
        invalidate();
    }

    private void shake(int i) {
        on.play(Sound.NO);
        shaken = i;
        shakeAt = now();
        invalidate();
    }

    private void put(int at, boolean dropped) {
        int i = sel, tile = on.shown().hand.get(i);
        float[] a = rackAt(i);
        if (dropped) a = new float[] {lastX - hand / 2, lastY - hand * .8f};
        float x = a[0], y = a[1];
        keep(() -> Rules.put(g, tile, at));
        flying.put(at, glide(x, y, hand, 0, dropped ? 120 : 260));
        aim(true);
        on.play(Sound.DROP);
        on.moved();
    }

    /** The free square nearest to the tile being dragged, or -1 if it is over none. */
    private int near() {
        float x = lastX, y = lastY - hand * .3f;
        int best = -1;
        double least = size * .85;
        if (!B.contains(x, y)) return -1;
        for (int a : spots) {
            float[] q = tableAt(a, view());
            double d = Math.hypot(q[0] + size / 2 - x, q[1] + size / 2 - y);
            if (d < least) {
                least = d;
                best = a;
            }
        }
        return best;
    }

    private int slot(float x, float y) {
        for (int i = 0; i < Rules.HAND; i++) {
            float[] a = rackAt(i);
            if (x >= a[0] && x < a[0] + hand && y >= a[1] - hand * .1f && y < a[1] + hand) return i;
        }
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                finger = e.getPointerId(0);
                downX = lastX = x;
                downY = lastY = y;
                moving = dragging = false;
                gap = 0;
                onRack = K.contains(x, y) || slot(x, y) >= 0;
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (!onRack && e.getPointerCount() == 2) {
                    gap = apart(e);
                    moving = true;
                    lastX = (e.getX(0) + e.getX(1)) / 2;
                    lastY = (e.getY(0) + e.getY(1)) / 2;
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (gap > 0) {
                    gap = 0;
                    int left = e.getActionIndex() == 0 ? 1 : 0;
                    finger = e.getPointerId(left);
                    lastX = e.getX(left);
                    lastY = e.getY(left);
                    small = set(size);
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                move(e);
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) drop();
                else if (!moving) tap(downX, downY);
                dragging = false;
                finger = -1;
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    dragging = false;
                    choose(-1);
                }
                finger = -1;
                return true;
            default:
                return true;
        }
    }

    private static float apart(MotionEvent e) {
        return Math.max(1, (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1)));
    }

    private void move(MotionEvent e) {
        if (gap > 0
                && e.getPointerCount() >= 2) { // two fingers: zoom around the point between them
            float d = apart(e),
                    mx = (e.getX(0) + e.getX(1)) / 2,
                    my = (e.getY(0) + e.getY(1)) / 2,
                    s = Math.max(26 * dp, Math.min(110 * dp, size * d / gap)),
                    k = s / size;
            push(s, mx - (lastX - ox) * k, my - (lastY - oy) * k);
            gap = d;
            lastX = mx;
            lastY = my;
            return;
        }
        int i = e.findPointerIndex(finger);
        if (i < 0) return;
        float x = e.getX(i), y = e.getY(i);
        if (!moving && Math.hypot(x - downX, y - downY) > 10 * dp) {
            moving = true;
            int s = slot(downX, downY);
            Rules.Player p = on.shown();
            if (onRack && on.mine() && !swapping && p != null && s >= 0 && s < p.hand.size()) {
                choose(s);
                dragging = true;
            }
        }
        if (dragging) invalidate();
        else if (moving && !onRack && B.contains(downX, downY))
            push(size, ox + x - lastX, oy + y - lastY);
        lastX = x;
        lastY = y;
    }

    private void drop() {
        int a = near();
        if (a >= 0 && on.mine()) {
            put(a, true);
            return;
        }
        int i = sel;
        dragging = false;
        slide[i] = glide(lastX - hand / 2, lastY - hand * .8f, hand, 0, 240);
        boolean none = spots.isEmpty(), out = B.contains(lastX, lastY);
        choose(-1);
        if (out) on.play(Sound.NO);
        if (none && out) on.toast("That tile doesn't fit anywhere");
    }

    private void tap(float x, float y) {
        if (on.shown() == null) {
            if (K.contains(x, y)) on.hidden();
            return;
        }
        if (!on.mine()) return;
        int i = slot(x, y);
        List<Integer> hand = on.shown().hand;
        if (i >= 0) {
            if (i >= hand.size()) return;
            if (swapping) {
                if (picks.contains(i)) picks.remove((Integer) i);
                else if (picks.size() < g.bag.size()) picks.add(i);
                else shake(i);
                on.play(Sound.PICK);
                on.status();
                invalidate();
                return;
            }
            if (i == sel) {
                choose(-1);
                return;
            }
            choose(i);
            if (spots.isEmpty()) {
                choose(-1);
                shake(i);
                on.toast("That tile doesn't fit anywhere");
            } else {
                on.play(Sound.PICK);
                int[] a = Rules.ints(spots);
                boolean any = false;
                float[] v = view();
                for (int k : a) {
                    float[] q = tableAt(k, v);
                    any |= B.contains(q[0] + v[0] / 2, q[1] + v[0] / 2);
                }
                if (!any) see(new int[] {a[0]});
            }
            return;
        }
        if (swapping || !B.contains(x, y)) return;
        float[] v = view();
        int at = Rules.at((int) Math.floor((x - v[1]) / v[0]), (int) Math.floor((y - v[2]) / v[0]));
        if (sel >= 0 && spots.contains(at)) put(at, false);
        else if (g.placed.contains(at)) take(at);
        else choose(-1);
    }
}

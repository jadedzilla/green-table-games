package com.greentable.dominoes;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import com.greentable.app.Block;
import com.greentable.app.Chips;
import com.greentable.app.Sound;
import com.greentable.app.Surface;
import com.greentable.versus.MatchActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The table: the players along the top, the line of dominoes, and the player's own in the rack. It
 * lies under the whole screen, so dominoes can be dragged from the rack to the line.
 */
final class TableView extends Surface {
    private static final float FACE = .94f;
    private static final int GLIDE = 380;
    private final MatchActivity<?> on;
    private final Rules.Game g;
    private final boolean color;
    private final View stage, rack;
    private final Chips chips;
    private RectF T = new RectF(), K = new RectF();
    private final RectF B = new RectF();
    private float half = 6, hand, hx, hy;
    private int cols = 7; // hand: the width of the space for one domino in the rack
    private float unit, ox, oy, unit0, ox0, oy0;
    private long
            camAt; // the view: a domino's short side and where 0, 0 is; then where the view is
                   // coming from
    private final Map<Integer, Bitmap> made = new HashMap<>();
    private float drawn; // pictures, all of one size
    private int sel = -1, hint = -1;
    private long hintAt, shakeAt, dealAt;
    private int shaken = -1;
    private int newest = -1;
    private float fromX, fromY, fromSize;
    private long flyAt, drewAt; // newest: the place in the line of a domino on its way
    private float downX, downY, x, y;
    private boolean moving, dragging;

    TableView(MatchActivity<?> on, Rules.Game g, boolean color, View stage, View rack) {
        super(on, "Table");
        this.on = on;
        this.g = g;
        this.color = color;
        this.stage = stage;
        this.rack = rack;
        chips = new Chips(dp);
        if (g.moves.isEmpty()) dealt();
        watch(this::measure, stage, rack);
    }

    private static float ease(long t0, int ms) {
        float q = Math.max(0, Math.min(1, (now() - t0) / (float) ms));
        return 1 - (1 - q) * (1 - q) * (1 - q);
    }

    // ---------- where things go ----------
    private void measure() {
        if (getWidth() == 0 || stage.getWidth() == 0 || rack.getWidth() == 0) return;
        RectF t = area(stage), k = area(rack);
        if (t.equals(T) && k.equals(K)) return;
        T = t;
        K = k;
        B.set(T.left + 10 * dp, chip(0).bottom + 8 * dp, T.right - 10 * dp, T.bottom - 6 * dp);
        half = (float) Math.max(4, Math.min(9, Math.sqrt(112 * B.width() / B.height()) / 2 - .5));
        drawn = Math.min(64 * dp, Math.max(B.width() / 12, 40 * dp));
        made.clear();
        aim(false);
        fit();
    }

    private List<Integer> hand() {
        int s = on.seer();
        return s < 0 ? null : g.hands.get(s);
    }

    /** Finds the largest size at which the whole hand fits in the rack. */
    private void fit() {
        List<Integer> h = hand();
        int n = Math.max(7, h == null ? 7 : h.size());
        hand = 0;
        for (int c = 1; c <= n; c++) {
            float s = Math.min(K.width() / c, K.height() / ((n + c - 1) / c) / 1.96f);
            if (s > hand + .5f) {
                hand = s;
                cols = c;
            }
        }
        hand = Math.min(hand, 70 * dp);
        int m = h == null ? g.hands.get(g.turn).size() : h.size(),
                across = Math.min(cols, Math.max(m, 1)),
                rows = Math.max(1, (m + cols - 1) / cols);
        hx = K.centerX() - across * hand / 2;
        hy = K.centerY() - rows * hand * .98f;
    }

    /** The middle of a place in the rack. */
    private float[] rackAt(int i) {
        return new float[] {hx + (i % cols + .5f) * hand, hy + (i / cols + .5f) * hand * 1.96f};
    }

    private float[] view() {
        float e = ease(camAt, 320);
        return new float[] {unit0 + (unit - unit0) * e, ox0 + (ox - ox0) * e, oy0 + (oy - oy0) * e};
    }

    /** Shows the whole line, with room for the next domino at both ends. */
    private void aim(boolean smooth) {
        if (B.isEmpty()) return;
        float x0 = -1.6f, x1 = 1.6f, y0 = -1.6f, y1 = 1.6f;
        List<Chain.Spot> all = Chain.lay(g.line, g.first, half);
        all.addAll(ends().values());
        for (Chain.Spot s : all) {
            float w = s.upright() ? .5f : 1, h = s.upright() ? 1 : .5f;
            x0 = Math.min(x0, s.x - w);
            x1 = Math.max(x1, s.x + w);
            y0 = Math.min(y0, s.y - h);
            y1 = Math.max(y1, s.y + h);
        }
        float[] v = view();
        float
                u =
                        Math.min(
                                drawn,
                                Math.min(
                                        B.width() / (x1 - x0 + .5f), B.height() / (y1 - y0 + .5f))),
                x = B.centerX() - (x0 + x1) / 2 * u,
                y = B.centerY() - (y0 + y1) / 2 * u;
        if (smooth && unit > 0) {
            if (u == unit && x == ox && y == oy) return;
            unit0 = v[0];
            ox0 = v[1];
            oy0 = v[2];
            camAt = now();
        } else {
            unit0 = u;
            ox0 = x;
            oy0 = y;
            camAt = 0;
        }
        unit = u;
        ox = x;
        oy = y;
        invalidate();
    }

    /** Where a domino would lie at either end: the largest spaces it could take, by side. */
    private Map<Integer, Chain.Spot> ends() {
        Map<Integer, Chain.Spot> o = new HashMap<>();
        if (g.line.isEmpty()) return o;
        o.put(0, spot(g.left(), (g.left() + 1) % 7, 0));
        o.put(1, spot(g.right(), (g.right() + 1) % 7, 1));
        return o;
    }

    private Chain.Spot spot(int near, int far, int side) {
        List<int[]> l = new ArrayList<>(g.line);
        int f = g.first;
        if (l.isEmpty()) return new Chain.Spot(0, 0, near == far ? 90 : 0);
        if (side == 1) l.add(new int[] {near, far});
        else {
            l.add(0, new int[] {far, near});
            f++;
        }
        List<Chain.Spot> s = Chain.lay(l, f, half);
        return s.get(side == 1 ? s.size() - 1 : 0);
    }

    private Chain.Spot spot(int move) {
        int t = move / 2, side = move % 2, a = Rules.LOW[t], b = Rules.HIGH[t];
        if (g.line.isEmpty()) return spot(a, b, 1);
        int e = side == 1 ? g.right() : g.left();
        return spot(e, a == e ? b : a, side);
    }

    private List<Integer> moves(int tile) {
        List<Integer> o = new ArrayList<>();
        for (int s = 0; s < 2; s++) if (g.legal(tile * 2 + s)) o.add(tile * 2 + s);
        return o;
    }

    // ---------- changes ----------
    void dealt() {
        dealAt = now();
        on.play(Sound.MIX);
    }

    int make(int m) {
        int who = g.turn;
        hint = -1;
        if (m >= 2 * Rules.TILES) {
            sel = -1;
            g.play(m);
            if (m == Rules.DRAW) drewAt = now();
            fit();
            invalidate();
            return 0;
        }
        List<Integer> h = hand();
        int i = h == null ? -1 : h.indexOf(m / 2);
        if (who == on.seer() && i >= 0) {
            float[] a = rackAt(i);
            fromX = dragging ? x : a[0];
            fromY = dragging ? y - hand * .6f : a[1];
            fromSize = hand;
        } else {
            RectF c = chip(who);
            fromX = c.centerX();
            fromY = c.centerY();
            fromSize = unit * .6f;
        }
        sel = -1;
        g.play(m);
        newest = m % 2 == 1 ? g.line.size() - 1 : 0;
        flyAt = now();
        aim(true);
        fit();
        invalidate();
        return GLIDE;
    }

    void refresh() {
        sel = hint = -1;
        dragging = false;
        if (now() - flyAt > GLIDE) newest = -1;
        if (!K.isEmpty()) fit();
        aim(true);
        invalidate();
    }

    void hint(int m) {
        sel = -1;
        hint = m;
        hintAt = now();
        invalidate();
    }

    // ---------- drawing ----------
    private Bitmap tile(int a, int b, boolean up) {
        int k = (a * 7 + b) * 2 + (up ? 1 : 0);
        Bitmap m = made.get(k);
        if (m == null)
            made.put(k, m = TileArt.tile(a, b, up, (float) Math.floor(drawn * FACE), color));
        return m;
    }

    private Bitmap back() {
        return made.computeIfAbsent(-1, k -> TileArt.back((float) Math.floor(drawn * FACE)));
    }

    /** Draws a picture with its middle here. size is the space for the short side. */
    private void put(Canvas c, Bitmap b, boolean up, float cx, float cy, float size, float alpha) {
        float w = (float) Math.floor(drawn * FACE),
                k = size * FACE / w,
                pad = Block.pad(up ? w : 2 * w),
                W = up ? w : 2 * w,
                H = up ? 2 * w : w,
                d = w * TileArt.DEPTH / 2,
                l = cx - (W / 2 + pad + d) * k,
                t = cy - (H / 2 + pad + d) * k;
        pic.setAlpha(Math.round(alpha * 255));
        box.set(l, t, l + b.getWidth() * k, t + b.getHeight() * k);
        c.drawBitmap(b, null, box, pic);
    }

    private void ring(Canvas c, boolean up, float cx, float cy, float size, int col, float alpha) {
        float w = size * FACE * (up ? .5f : 1),
                h = size * FACE * (up ? 1 : .5f),
                r = size * .16f,
                d = size * .05f;
        cx -= d;
        cy -= d;
        ring(c, cx - w, cy - h, cx + w, cy + h, r, size * .065f, size * .11f, col, alpha);
    }

    private void space(Canvas c, Chain.Spot s, float[] v) {
        float w = v[0] * (s.upright() ? .43f : .93f),
                h = v[0] * (s.upright() ? .93f : .43f),
                x = v[1] + s.x * v[0],
                y = v[2] + s.y * v[0],
                r = v[0] * .15f;
        space(c, x - w, y - h, x + w, y + h, r, Math.max(2 * dp, v[0] * .05f));
    }

    private RectF chip(int i) {
        return chips.along(T, getWidth() > getHeight(), i, g.person.length);
    }

    private void move(Canvas c, int m, float[] v, float alpha) {
        int t = m / 2;
        Chain.Spot s = spot(m);
        int near = g.line.isEmpty() ? Rules.LOW[t] : m % 2 == 1 ? g.right() : g.left(),
                far = Rules.LOW[t] == near ? Rules.HIGH[t] : Rules.LOW[t];
        boolean first = m % 2 == 1 == (s.turn < 180);
        put(
                c,
                first ? tile(near, far, s.upright()) : tile(far, near, s.upright()),
                s.upright(),
                v[1] + s.x * v[0],
                v[2] + s.y * v[0],
                v[0],
                alpha);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (B.isEmpty()) return;
        long t = now();
        float[] v = view();
        boolean more = t < camAt + 320, show = g.over || g.ended;
        float glow = glow(hintAt);
        List<Chain.Spot> all = Chain.lay(g.line, g.first, half);
        if (newest >= all.size() || t > flyAt + GLIDE) newest = -1;
        int last = g.moves.size() > g.floor && !show ? g.moves.get(g.moves.size() - 1) : -1;
        if (g.line.isEmpty() && sel < 0 && !show) space(c, new Chain.Spot(0, 0, 0), v);
        for (int i = 0; i < all.size(); i++) if (i != newest) line(c, all.get(i), i, v, 1);
        if (last >= 0 && last < 56 && newest < 0 && !all.isEmpty()) {
            Chain.Spot s = all.get(last % 2 == 1 ? all.size() - 1 : 0);
            ring(c, s.upright(), v[1] + s.x * v[0], v[2] + s.y * v[0], v[0], CREAM, 1);
        }
        if (sel >= 0) for (int m : moves(sel)) space(c, spot(m), v);
        if (hint >= 0) {
            more = true;
            Chain.Spot s = spot(hint);
            move(c, hint, v, .4f + .35f * glow);
            ring(
                    c,
                    s.upright(),
                    v[1] + s.x * v[0],
                    v[2] + s.y * v[0],
                    v[0],
                    ORANGE,
                    .4f + .6f * glow);
        }
        for (int i = 0; i < g.person.length; i++) {
            int n = g.hands.get(i).size();
            chips.draw(
                    c,
                    chip(i),
                    show ? i == g.winner : i == g.turn,
                    null,
                    1,
                    on.name(i),
                    n + (n == 1 ? " tile" : " tiles"),
                    "" + g.score[i]);
        }
        List<Integer> h = hand();
        if (h == null)
            for (int i = 0; i < g.hands.get(g.turn).size() && i < 7; i++) {
                float[] a = rackAt(i);
                put(c, back(), true, a[0], a[1], hand, 1);
            }
        else
            for (int i = 0; i < h.size(); i++) {
                int k = h.get(i);
                if (dragging && k == sel) continue;
                float[] a = rackAt(i);
                float e = ease(dealAt + i * 60, 420);
                if (e < 1) {
                    more = true;
                    a[0] += (1 - e) * (getWidth() + hand - a[0]);
                }
                if (i == h.size() - 1 && t < drewAt + 300) {
                    more = true;
                    a[1] -= (1 - ease(drewAt, 300)) * hand * 2;
                }
                boolean up = k == sel;
                if (up) a[1] -= hand * .12f;
                if (k == shaken) {
                    float q = (t - shakeAt) / 320f;
                    if (q < 1) {
                        a[0] += Math.sin(q * 20) * hand * .08f * (1 - q);
                        more = true;
                    }
                }
                put(c, tile(Rules.HIGH[k], Rules.LOW[k], true), true, a[0], a[1], hand, 1);
                if (up) ring(c, true, a[0], a[1], hand, GOLD, 1);
                else if (hint >= 0 && hint / 2 == k)
                    ring(c, true, a[0], a[1], hand, ORANGE, .4f + .6f * glow);
            }
        if (newest >= 0) {
            more = true;
            Chain.Spot s = all.get(newest);
            float e = ease(flyAt, GLIDE);
            line(
                    c,
                    new Chain.Spot(
                            (fromX + (v[1] + s.x * v[0] - fromX) * e - v[1]) / v[0],
                            (fromY + (v[2] + s.y * v[0] - fromY) * e - v[2]) / v[0],
                            s.turn),
                    newest,
                    v,
                    (fromSize + (v[0] - fromSize) * e) / v[0]);
        }
        if (dragging && sel >= 0) {
            int m = near();
            if (m >= 0) {
                Chain.Spot s = spot(m);
                ring(c, s.upright(), v[1] + s.x * v[0], v[2] + s.y * v[0], v[0], GOLD, 1);
            }
            put(c, tile(Rules.HIGH[sel], Rules.LOW[sel], true), true, x, y - hand * .6f, hand, 1);
        }
        if (more) postInvalidateOnAnimation();
    }

    private void line(Canvas c, Chain.Spot s, int i, float[] v, float size) {
        int[] t = g.line.get(i);
        boolean first = s.turn < 180;
        put(
                c,
                first ? tile(t[0], t[1], s.upright()) : tile(t[1], t[0], s.upright()),
                s.upright(),
                v[1] + s.x * v[0],
                v[2] + s.y * v[0],
                v[0] * size,
                1);
    }

    // ---------- playing ----------
    private int slot(float x, float y) {
        List<Integer> h = hand();
        if (h != null)
            for (int i = 0; i < h.size(); i++) {
                float[] a = rackAt(i);
                if (Math.abs(x - a[0]) <= hand / 2 && Math.abs(y - a[1]) <= hand) return h.get(i);
            }
        return -1;
    }

    private boolean choose(int tile) {
        hint = -1;
        if (moves(tile).isEmpty()) {
            sel = -1;
            shaken = tile;
            shakeAt = now();
            on.play(Sound.NO);
            on.toast(
                    g.can(g.turn)
                            ? "That one doesn't fit"
                            : g.stock.isEmpty()
                                    ? "Nothing fits. Press Pass"
                                    : "Nothing fits. Press Draw");
            invalidate();
            return false;
        }
        sel = tile;
        on.play(Sound.PICK);
        invalidate();
        return true;
    }

    /** The move whose space is nearest to the domino being dragged, or -1. */
    private int near() {
        float[] v = view();
        int best = -1;
        double least = Math.max(v[0] * 1.6, 60 * dp);
        for (int m : moves(sel)) {
            Chain.Spot s = spot(m);
            double d = Math.hypot(v[1] + s.x * v[0] - x, v[2] + s.y * v[0] - (y - hand * .6f));
            if (d < least) {
                least = d;
                best = m;
            }
        }
        return best;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        x = e.getX();
        y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = y;
                moving = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!moving && Math.hypot(x - downX, y - downY) > 10 * dp) {
                    moving = true;
                    int t = slot(downX, downY);
                    if (t >= 0 && on.mine()) dragging = choose(t);
                }
                if (dragging) invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    int m = on.mine() ? near() : -1;
                    if (m >= 0) on.act(m);
                    else sel = -1;
                    dragging = false;
                    invalidate();
                } else if (!moving) tap();
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    dragging = false;
                    sel = -1;
                    invalidate();
                }
                return true;
            default:
                return true;
        }
    }

    private void tap() {
        if (hand() == null) {
            if (K.contains(x, y)) on.hidden();
            return;
        }
        if (!on.mine()) return;
        int t = slot(x, y);
        if (t >= 0) {
            if (t == sel) {
                sel = -1;
                invalidate();
            } else choose(t);
            return;
        }
        if (sel < 0) return;
        float[] v = view();
        for (int m : moves(sel)) {
            Chain.Spot s = spot(m);
            float w = v[0] * (s.upright() ? .5f : 1) + 8 * dp,
                    h = v[0] * (s.upright() ? 1 : .5f) + 8 * dp;
            if (Math.abs(x - v[1] - s.x * v[0]) <= w && Math.abs(y - v[2] - s.y * v[0]) <= h) {
                on.act(m);
                return;
            }
        }
        sel = -1;
        invalidate();
    }
}

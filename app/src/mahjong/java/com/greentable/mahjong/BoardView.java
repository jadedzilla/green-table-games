package com.greentable.mahjong;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import com.greentable.app.Art;
import com.greentable.app.Pen;
import com.greentable.app.Sound;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** The table: draws the tiles, plays the animations and turns taps into moves. */
final class BoardView extends View {
    static final double[][] MATCH = {{659, 0, .3, .18, 0}, {988, .09, .42, .18, 0}}, MIX = {{300, 0, .09, .1, 1}, {360, .05, .09, .1, 1}, {430, .1, .09, .1, 1}, {510, .15, .09, .1, 1}};
    private static final class Anim { char kind; long t0; int ms, i, face; float[] a, b; }

    /** Tile pictures of one size. Kept between games, so coming back to a board is instant. */
    private static final class Set { final float w; final boolean corner; final Bitmap[] face = new Bitmap[Rules.FACES]; Set(float w, boolean corner) { this.w = w; this.corner = corner; } }

    private final Save save; private final Save.Game g; private final MainActivity on; private final float dp;
    private Rules.Links links; private final List<Integer> order = new ArrayList<>(); private final List<Anim> anims = new ArrayList<>();
    private int sel = -1; private int[] hint; private long hintAt;
    private float W, H, D, ox, oy; private static Set kept; private Set set; private boolean dealing;
    private final Paint tile = new Paint(Paint.FILTER_BITMAP_FLAG), pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final PorterDuffColorFilter shade = new PorterDuffColorFilter(0x850A1E22, PorterDuff.Mode.SRC_ATOP);

    BoardView(MainActivity on, Save save, Save.Game g) {
        super(on); this.save = save; this.g = g; this.on = on; dp = getResources().getDisplayMetrics().density; pen.setStyle(Paint.Style.STROKE); relink();
        setContentDescription("Mahjong board");
    }
    private boolean alive(int i) { return g.tiles.get(i).alive; }
    private boolean open(int i) { return links.open(i, this::alive); }
    private void relink() {
        links = new Rules.Links(g.tiles, true); order.clear(); for (int i = 0; i < g.tiles.size(); i++) order.add(i);
        Collections.sort(order, (a, b) -> { Rules.Tile p = g.tiles.get(a), q = g.tiles.get(b); return p.z != q.z ? p.z - q.z : Double.compare(p.x + p.y, q.x + q.y); });
    }

    // ---------- size ----------
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { fit(); }
    private void fit() {
        int w = getWidth(), h = getHeight(); if (w == 0 || h == 0) return;
        // board bounds in tile widths, including the lean of the upper layers
        double m = (w < 600 * dp ? 5 : 12) * dp, k = TileArt.DEPTH, q = 4 / 3.0, x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9;
        for (Rules.Tile t : g.tiles) { double x = t.x / 2 - t.z * k, y = t.y / 2 * q - t.z * k; x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y); }
        double bw = x1 - x0 + 1 + k, bh = y1 - y0 + q + k;
        W = Math.max(8, (float) Math.floor(Math.min(Math.min((w - 2 * m) / bw, (h - 2 * m) / bh), 125 * dp))); H = W * 4 / 3; D = W * TileArt.DEPTH;
        ox = (float) ((w - bw * W) / 2 - x0 * W); oy = (float) ((h - bh * W) / 2 - y0 * W); restyle();
    }
    /** Gets the tile pictures this board needs, in the background unless they are ready. Until then the old ones, or none, are shown. */
    private void restyle() {
        Set s = kept != null && kept.w == W && kept.corner == save.corner ? kept : new Set(W, save.corner); kept = s; if (set != null && set.w != W) set = null;
        List<Integer> need = g.tiles.stream().map(t -> t.face).distinct().filter(f -> s.face[f] == null).collect(Collectors.toList());
        if (need.isEmpty()) { ready(s); return; }
        Art.WORK.execute(() -> { need.parallelStream().forEach(f -> s.face[f] = TileArt.tile(f, s.w, s.corner)); post(() -> { if (s.w == W && s.corner == save.corner) ready(s); }); });
    }
    private void ready(Set s) { set = s; invalidate(); if (dealing) { dealing = false; anim('d', 1000); on.play(MIX); } }
    float[] at(int i) { Rules.Tile t = g.tiles.get(i); return new float[]{(float) (ox + t.x / 2 * W - t.z * D), (float) (oy + t.y / 2 * H - t.z * D)}; }

    // ---------- drawing ----------
    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }
    private void ring(Canvas c, float x, float y, int col, float w, float alpha) {
        float r = W * .13f; pen.setColor(Pen.INK); pen.setAlpha((int) (alpha * 255)); pen.setStrokeWidth(w * 1.6f); c.drawRoundRect(x, y, x + W, y + H, r, r, pen);
        pen.setColor(col); pen.setAlpha((int) (alpha * 255)); pen.setStrokeWidth(w); c.drawRoundRect(x, y, x + W, y + H, r, r, pen);
    }
    @Override protected void onDraw(Canvas c) {
        if (set == null || dealing) return;
        long now = SystemClock.uptimeMillis(); int pad = TileArt.pad(W); Anim deal = null, shake = null; anims.removeIf(a -> now >= a.t0 + a.ms);
        for (Anim a : anims) if (a.kind == 'd') deal = a; else if (a.kind == 's') shake = a;
        for (int i : order) {
            if (!alive(i)) continue;
            Rules.Tile t = g.tiles.get(i); float[] p = at(i); float x = p[0], y = p[1]; int alpha = 255;
            if (shake != null && shake.i == i) { float q = (now - shake.t0) / (float) shake.ms; x += Math.sin(q * 20) * W * .05 * (1 - q); }
            if (deal != null) { float q = clamp((float) ((now - deal.t0 - t.z * 110 - (t.x + t.y + 16) * 6) / 220)); if (q <= 0) continue; y -= (1 - q) * (1 - q) * H * .7f; alpha = (int) (q * 255); }
            boolean s = i == sel, h = hint != null && (hint[0] == i || hint[1] == i); if (s) { x -= D * .5f; y -= D * .8f; }
            tile.setAlpha(alpha); tile.setColorFilter(save.dim && !s && !open(i) ? shade : null); c.drawBitmap(set.face[t.face], Math.round(x - pad), Math.round(y - pad), tile);
            if (s) ring(c, x, y, 0xFFF3B340, W * .075f, 1);
            else if (h) { long e = now - hintAt; ring(c, x, y, 0xFFFF7A1A, W * .085f, e < 2600 ? .55f + .45f * (float) Math.cos(e / 150.0) : 1); }
        }
        tile.setColorFilter(null);
        for (Anim a : anims) if (a.kind == 'm') {
            float p = (now - a.t0) / (float) a.ms, mx = (a.a[0] + a.b[0]) / 2, my = (a.a[1] + a.b[1]) / 2, q = Math.min(1, p / .55f), e = q * q * (3 - 2 * q), o = p < .62f ? 1 : Math.max(0, 1 - (p - .62f) / .38f);
            for (float k = 0; k < .3f; k += .18f) { float u = (p - .5f - k) / .5f; if (u > 0) { pen.setColor(0xFFFDF8EC); pen.setAlpha((int) ((1 - u) * 204)); pen.setStrokeWidth(W * .05f); c.drawCircle(mx + W / 2, my + H / 2, W * (.5f + u * .9f), pen); } }
            tile.setAlpha((int) (o * 255));
            for (int z = -1; z < 2; z += 2) { float[] s = z < 0 ? a.a : a.b; c.drawBitmap(set.face[a.face], s[0] + (mx + z * W * .5f - s[0]) * e - pad, s[1] + (my - s[1]) * e - (float) Math.sin(q * Math.PI) * H * .12f - pad, tile); }
        }
        if (!anims.isEmpty() || hint != null && now - hintAt < 2700) postInvalidateOnAnimation();
    }
    private Anim anim(char kind, int ms) { Anim a = new Anim(); a.kind = kind; a.ms = ms; a.t0 = SystemClock.uptimeMillis(); anims.add(a); invalidate(); return a; }

    // ---------- playing ----------
    /** Lets the tiles drop in, as soon as their pictures are ready. */
    void dealt() { dealing = true; if (set != null) ready(set); }
    @Override public boolean onTouchEvent(MotionEvent e) { if (e.getActionMasked() == MotionEvent.ACTION_DOWN) tap(e.getX(), e.getY()); return true; }
    private void tap(float x, float y) {
        if (on.busy || set == null) return; int hit = -1;
        for (int i : order) if (alive(i)) { float[] p = at(i); if (x >= p[0] && x <= p[0] + W + D * .6f && y >= p[1] && y <= p[1] + H + D * .6f) hit = i; }
        hint = null; invalidate();
        if (hit < 0) sel = -1;
        else if (!open(hit)) { on.play(Sound.NO); anims.removeIf(a -> a.kind == 's'); anim('s', 320).i = hit; }
        else if (hit == sel) sel = -1;
        else if (sel >= 0 && g.tiles.get(sel).face == g.tiles.get(hit).face) match(sel, hit);
        else { sel = hit; on.play(Sound.PICK); }
    }
    private void match(int a, int b) {
        Anim m = anim('m', 620); m.a = at(a); m.b = at(b); if (m.a[0] > m.b[0]) { float[] t = m.a; m.a = m.b; m.b = t; } m.face = g.tiles.get(a).face;
        g.tiles.get(a).alive = g.tiles.get(b).alive = false; g.undo.add(new int[]{a, b}); sel = -1; save.pairs++; on.play(MATCH);
        if (g.left() == 0) { on.busy = true; on.won(); } else { on.moved(); check(); }
    }
    private List<int[]> pairs() {
        List<int[]> o = new ArrayList<>();
        for (int n = 0; n < order.size(); n++) { int i = order.get(n); if (alive(i) && open(i)) for (int m = 0; m < n; m++) { int j = order.get(m); if (alive(j) && g.tiles.get(i).face == g.tiles.get(j).face && open(j)) o.add(new int[]{j, i}); } }
        return o;
    }
    /** Says so when nothing can be matched. */
    void check() { if (g.left() > 0 && pairs().isEmpty()) { on.busy = true; on.stuck(); } }
    void undo() {
        if (on.busy || g.undo.isEmpty()) return;
        Object u = g.undo.remove(g.undo.size() - 1);
        if (u instanceof int[]) { for (int i : (int[]) u) g.tiles.get(i).alive = true; save.pairs--; } else g.tiles = Save.tiles(u);
        sel = -1; hint = null; anims.clear(); relink(); on.moved(); on.play(Sound.PICK); invalidate();
    }
    void hint() {
        if (on.busy) return; List<int[]> o = pairs(); if (o.isEmpty()) { check(); return; }
        o.sort((p, q) -> height(q) - height(p)); sel = -1; hint = o.get(0); hintAt = SystemClock.uptimeMillis(); on.play(Sound.PICK); invalidate();
    }
    private int height(int[] p) { return g.tiles.get(p[0]).z + g.tiles.get(p[1]).z; }
    boolean shuffle() {
        if (on.busy) return false;
        List<Rules.Tile> old = new ArrayList<>(); for (Rules.Tile t : g.tiles) old.add(t.copy()); g.undo.add(old);
        Rules.reshuffle(g.tiles, Math::random); sel = -1; hint = null; anims.clear(); relink(); on.moved(); dealt(); return true;
    }
}

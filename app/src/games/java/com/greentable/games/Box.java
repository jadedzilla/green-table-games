package com.greentable.games;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.Button;
import com.greentable.app.Key;
import com.greentable.app.Pen;

/** A game's box in the stack: its front, with the game's pieces and name, and as much of its lid as can be seen from slightly above. It slides out a little when pressed. */
final class Box extends View {
    /** Room around the box in the view, in dp: for the outline, and to slide. */
    static final int EDGE = 10;
    private static final int WHITE = 0xFFFFFFFE; private static final float LEAN = .8f; // how far the lid's back corners are set in, for its height
    private final Drawable pic; private final String name, game, players; private final int light, deep; private final float front, lid, dp; private final boolean top; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path path = new Path(); private final Key.Spring spring = new Key.Spring();
    /** front and lid: their heights in pixels. players is null where there is no room to print it. */
    Box(Context c, Drawable pic, String name, String game, String players, int light, int deep, float front, float lid, boolean top) {
        super(c); this.pic = pic; this.name = name; this.game = game; this.players = players; this.light = light; this.deep = deep; this.front = front; this.lid = lid; this.top = top; dp = getResources().getDisplayMetrics().density; setContentDescription(name); setClickable(true); setFocusable(true); setDefaultFocusHighlightEnabled(false);
    }
    Box tap(Runnable r) { setOnClickListener(v -> r.run()); return this; }
    @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
    @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
    private Path poly(boolean close, float... q) { path.rewind(); path.moveTo(q[0], q[1]); for (int i = 2; i < q.length; i += 2) path.lineTo(q[i], q[i + 1]); if (close) path.close(); return path; }
    private void fill(Canvas c, Path s, float w, int from, int to) { p.setStyle(Paint.Style.FILL); p.setColor(0xFF000000); p.setShader(new LinearGradient(0, 0, w, 0, from, to, Shader.TileMode.CLAMP)); c.drawPath(s, p); p.setShader(null); }
    private void line(Canvas c, Path s, float wide, int color) { p.setStyle(Paint.Style.STROKE); p.setStrokeJoin(Paint.Join.MITER); p.setStrokeWidth(wide); p.setColor(color); c.drawPath(s, p); }

    /** Drawn as one printed sheet folded over the front edge: the lid and the front share their colour, pattern and border, and only the outside has an ink outline. */
    @Override protected void onDraw(Canvas c) {
        float e = EDGE * dp, w = getWidth() - 2 * e, h = front, in = lid * LEAN, t = h * .022f + 1.1f * dp, m = h * .085f; int face = mix(light, deep, .3f), over = mix(light, deep, .04f), edge = mix(light, deep, .72f);
        c.translate(e + spring.at(this) * 7 * dp, e + lid); // the front's upper left corner
        fill(c, poly(true, 0, 0, in, -lid, w - in, -lid, w, 0), w, mix(over, 0xFFFFFFFF, .12f), mix(over, deep, .12f)); fill(c, poly(true, 0, 0, w, 0, w, h, 0, h), w, mix(face, light, .35f), mix(face, deep, .22f));
        c.save(); c.clipRect(0, 0, w, h); pattern(c, w - h * .12f, h * .17f, h); c.restore();
        // the front turns away from the light: bright along the fold, darker towards the bottom and the right end
        int dark = mix(deep, Pen.INK, .22f) & 0xFFFFFF; p.setStyle(Paint.Style.FILL); p.setColor(0xFF000000); p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0x42FFFFFF, 0x12FFFFFF, 0x00FFFFFF, dark, 0x94000000 | dark}, new float[]{0, .16f, .38f, .4f, 1}, Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, p);
        p.setShader(new LinearGradient(w - h * .9f, 0, w, 0, dark, 0x50000000 | dark, Shader.TileMode.CLAMP)); c.drawRect(w - h * .9f, 0, w, h, p); p.setShader(null);
        if (top) {
            c.save(); c.clipPath(poly(true, 0, 0, in, -lid, w - in, -lid, w, 0)); c.translate(0, -lid); c.scale(1, lid / h); pattern(c, w - h * .12f - in * .5f, h * .17f, h); c.restore();
            float a = m, near = in * .13f, far = in * .87f; line(c, poly(true, near + a, -lid * .13f, far + a, -lid * .87f, w - far - a, -lid * .87f, w - near - a, -lid * .13f), t * .75f, edge);
        }
        float g = t * .75f; line(c, poly(true, m + g, m + g, w - m + g, m + g, w - m + g, h - m + g, m + g, h - m + g), g, 0x40FFFFFF); // the border is pressed in: its lower right side catches the light
        line(c, poly(true, m, m, w - m, m, w - m, h - m, m, h - m), g, mix(edge, Pen.INK, .18f)); line(c, poly(false, 0, t * .7f, w, t * .7f), t * .8f, 0x73FFFFFF); line(c, poly(false, 0, 0, w, 0), t * .7f, edge); line(c, poly(false, 0, h, 0, 0, in, -lid, w - in, -lid, w, 0, w, h, 0, h, 0, 0), t, isFocused() ? 0xFFF0B93A : Pen.INK);
        float s = h * 1.08f, x = h * .64f, y = h * .5f; pic.setBounds(Math.round(x - s * .75f), Math.round(y - s * .75f), Math.round(x + s * .75f), Math.round(y + s * .75f)); pic.draw(c); // the icons are drawn in the middle two thirds
        float size = h * .44f, from = h * 1.27f, room = w - from - h * .2f; p.setTypeface(Pen.bold); p.setTextAlign(Paint.Align.LEFT); p.setTextSize(size); float wide = p.measureText(name); if (wide > room) p.setTextSize(size *= room / wide);
        float foot = h * .5f + size * .34f; p.setStyle(Paint.Style.STROKE); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeWidth(size * .2f); p.setColor(0x4D061410); c.drawText(name, from + size * .07f, foot + size * .09f, p); p.setColor(Pen.INK); c.drawText(name, from, foot, p); p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFFFFF); c.drawText(name, from, foot, p);
        if (players != null) {
            float q = Math.max(h * .17f, 12 * dp); p.setTextSize(q); p.setTextAlign(Paint.Align.CENTER); float half = p.measureText(players) / 2 + q * .7f, mid = w - h * .22f - half; p.setColor(0xC810231D); c.drawRoundRect(mid - half, h * .5f - q * .85f, mid + half, h * .5f + q * .85f, q * .85f, q * .85f, p); p.setColor(0xFFFFF6DF); c.drawText(players, mid, h * .5f + q * .35f, p);
        }
    }
    /** A quiet pattern in the shape of the game's pieces, fading out from the right end. */
    private void pattern(Canvas c, float right, float y, float h) {
        float s = h * .33f, q = s * .32f; p.setStyle(Paint.Style.FILL); p.setColor(WHITE);
        for (int r = 0; r < 3; r++) for (int k = 0; k < 8; k++) {
            float a = .26f - (k + (r % 2) * .5f) * .036f, cx = right - k * s * 1.5f - (r % 2) * s * .75f, cy = y + r * s * 1.15f; if (a <= 0) continue; p.setAlpha(Math.round(a * 255));
            switch (game) {
                case "spider": c.drawPath(poly(true, cx, cy - q * 1.3f, cx + q, cy, cx, cy + q * 1.3f, cx - q, cy), p); break;
                case "sixes": c.drawRect(cx - q, cy - q, cx + q, cy + q, p); break;
                case "mahjong": c.drawRect(cx - q * .8f, cy - q * 1.1f, cx + q * .8f, cy + q * 1.1f, p); break;
                case "dominoes": c.drawRect(cx - q * .6f, cy - q * 1.2f, cx + q * .6f, cy + q * 1.2f, p); break;
                case "catdoku": c.drawPath(poly(true, cx - q, cy + q * .8f, cx - q, cy - q, cx - q * .4f, cy - q * .4f, cx + q * .4f, cy - q * .4f, cx + q, cy - q, cx + q, cy + q * .8f), p); break;
                default: c.drawCircle(cx, cy, q, p);
            }
        }
    }
    private static int mix(int a, int b, float t) { int o = 0xFF; for (int s = 16; s >= 0; s -= 8) o = o << 8 | Math.round((a >> s & 255) * (1 - t) + (b >> s & 255) * t); return o; }

    /** The stack's shadow on the felt: a thin dark line where the lowest box touches it, and a soft one falling to the right and back from the box's own corner. */
    static final class Shade extends View {
        private final float left, right, base, h, lid; private Bitmap pic;
        /** left, right and base: the lowest box's front edge; h and lid: the heights of a box's front and of the lid on top. All in this view's pixels. */
        Shade(Context c, float left, float right, float base, float h, float lid) { super(c); this.left = left; this.right = right; this.base = base; this.h = h; this.lid = lid; }
        /** Painted once, into a picture, as graphics chips don't all blur. */
        @Override protected void onSizeChanged(int w, int height, int a, int b) {
            if (w <= 0 || height <= 0) return; pic = Bitmap.createBitmap(w, height, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(pic); float in = lid * LEAN, back = right - (right - left) * .3f;
            c.save(); c.clipRect(0, 0, w, base + h * .012f);
            soft(c, .1f, .62f, back, base - h * .02f, right, base - h * .02f, right + h * 1.25f, base - lid * .62f, right + h * 1.1f, base - lid * 1.12f, right - in, base - lid * 1.12f, back, base - lid);
            soft(c, .045f, .6f, back, base - h * .01f, right + h * .02f, base - h * .01f, right + h * .5f, base - lid * .42f, right + h * .3f, base - lid * .95f, back, base - lid);
            soft(c, .04f, .6f, left + in * .2f, base - h * .03f, left - h * .03f, base - h * .03f, left + in - h * .05f, base - lid, left + in + h * .2f, base - lid); c.restore();
            soft(c, .016f, .95f, left + h * .01f, base - h * .06f, left + h * .01f, base + h * .018f, right + h * .01f, base + h * .018f, right + h * .05f, base - h * .06f);
        }
        private void soft(Canvas c, float blur, float dark, float... q) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(0xFF030C09); p.setAlpha(Math.round(dark * 255)); p.setMaskFilter(new BlurMaskFilter(Math.max(.5f, h * blur * 1.73f), BlurMaskFilter.Blur.NORMAL));
            Path s = new Path(); s.moveTo(q[0], q[1]); for (int i = 2; i < q.length; i += 2) s.lineTo(q[i], q[i + 1]); s.close(); c.drawPath(s, p);
        }
        @Override protected void onDraw(Canvas c) { if (pic != null) c.drawBitmap(pic, 0, 0, null); }
    }
}

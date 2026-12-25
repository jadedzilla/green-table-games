package com.greentable.games;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.Button;
import com.greentable.app.Key;
import com.greentable.app.Pen;

/** A game's button in the menu: its pieces, large, over its name. It goes down when pressed, like the other buttons. */
final class Card extends View {
    private final Drawable pic; private final String name; private final int light, deep; private final boolean plain; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final float dp; private final Key.Spring spring = new Key.Spring();
    Card(Context c, Drawable pic, String name, int light, int deep, boolean plain) { super(c); this.pic = pic; this.name = name; this.light = light; this.deep = deep; this.plain = plain; dp = getResources().getDisplayMetrics().density; setContentDescription(name); setClickable(true); setFocusable(true); }
    Card tap(Runnable r) { setOnClickListener(v -> r.run()); return this; }
    @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
    @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
    private void slab(Canvas c, float y, float in, int color) { p.setColor(color); float r = 20 * dp - in, d = 7 * dp; c.drawRoundRect(in, y + in, getWidth() - in, y + getHeight() - d - in, r, r, p); }
    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), d = 7 * dp, h = getHeight() - d, line = 2.5f * dp, y = d * .7f * spring.at(this); p.setShader(null); p.setStyle(Paint.Style.FILL);
        for (float k = y; k <= d; k += dp / 2) slab(c, k, 0, Pen.INK); int low = plain ? 0xFFBDAF90 : mix(deep, Pen.INK, .35f); for (float k = d; k > y; k -= dp / 2) slab(c, k, line, low); slab(c, y, 0, Pen.INK);
        p.setColor(0xFF000000); p.setShader(new RadialGradient(w / 2, y + h * .38f, Math.max(w, h) * .72f, light, deep, Shader.TileMode.CLAMP)); c.drawRoundRect(line, y + line, w - line, y + h - line, 20 * dp - line, 20 * dp - line, p); p.setShader(null);
        // the name keeps its place at the bottom; the picture takes the rest
        p.setTypeface(Pen.bold); p.setTextAlign(Paint.Align.CENTER); float size = Math.min(Math.max(20 * dp, Math.min(h * .17f, 32 * dp)), h * .24f); p.setTextSize(size); float wide = p.measureText(name); if (wide > w - 24 * dp) p.setTextSize(size *= (w - 24 * dp) / wide);
        float foot = y + h - Math.max(size * .62f, 10 * dp), top = y + 5 * dp, room = foot - size * .85f - top, s = Math.min(room, w * .8f), x = w / 2 - s / 2; top += (room - s) / 2; c.save(); c.clipRect(line, y + line, w - line, foot);
        float grow = plain ? .1f : .335f; pic.setBounds(Math.round(x - s * grow), Math.round(top - s * grow), Math.round(x + s + s * grow), Math.round(top + s + s * grow)); if (plain) pic.setBounds(Math.round(x + s * .16f), Math.round(top + s * .16f), Math.round(x + s * .84f), Math.round(top + s * .84f)); pic.draw(c); c.restore();
        if (!plain) { p.setStyle(Paint.Style.STROKE); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeWidth(size * .2f); p.setColor(Pen.INK); c.drawText(name, w / 2, foot, p); p.setStyle(Paint.Style.FILL); } p.setColor(plain ? 0xFF16392B : 0xFFFFFFFF); c.drawText(name, w / 2, foot, p);
    }
    private static int mix(int a, int b, float t) { int o = 0xFF; for (int s = 16; s >= 0; s -= 8) o = o << 8 | Math.round((a >> s & 255) * (1 - t) + (b >> s & 255) * t); return o; }
}

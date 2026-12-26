package com.greentable.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.text.Layout;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A chunky button like the ones for the games in the menu of Green Table Games: lit from the middle, on a thick side that it sinks into when pressed. */
public final class Key extends LinearLayout {
    public static final int PAPER = 0xFFFDF8EC, DARK = 0xFF173A29;
    public enum Style {
        PAPER(0xFFFFFDF6, 0xFFE6D9BD, 0xFFBDAF90, DARK), TAN(0xFFF8EED6, 0xFFDDCDA6, 0xFFB3A27C, DARK), RED(0xFFE8604A, 0xFFA32717, 0xFF6F2519, 0xFFFFFFFF), GREEN(0xFF35AE6B, 0xFF13603A, 0xFF124B30, 0xFFFFFFFF);
        final int light, deep, side, text; Style(int l, int d, int s, int t) { light = l; deep = d; side = s; text = t; }
    }
    private static final int DEPTH = 6; // how thick the side is, in dp
    private final float dp; private Style style; private Shader shine; private Style shone; private int[] hue; private boolean grained; private int shoneW, shoneH; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); public TextView title, small; private Art.IconView icon;

    public Key(Context c, Style s, float minHeight, float padX, float padY) {
        super(c); dp = getResources().getDisplayMetrics().density; setOrientation(VERTICAL); setGravity(Gravity.CENTER); setClickable(true); setFocusable(true); setWillNotDraw(false);
        setMinimumHeight(px(minHeight + DEPTH)); setPadding(px(padX), px(padY), px(padX), px(padY + DEPTH)); setClipChildren(false); setClipToPadding(false); style = s; setDefaultFocusHighlightEnabled(false);
    }
    private int px(float v) { return Math.round(v * dp); }
    public Key style(Style s) { style = s; for (int i = 0; i < getChildCount(); i++) if (getChildAt(i) instanceof TextView) ((TextView) getChildAt(i)).setTextColor(s.text); invalidate(); return this; }
    /** A button of wood, like the table, with dark words on it. */
    Key grained() { grained = true; title.setTextColor(DARK); Art.Table.need(this, true); return this; }
    /** Colours of its own: in the light, away from it, and the side. */
    public Key hue(int... colors) { hue = colors; shine = null; invalidate(); return this; }
    public Key icon(Art.Icon i) { addView(icon = new Art.IconView(getContext(), i, grained ? DARK : style.text), 0, new LayoutParams(px(28), px(28))); return this; }
    public Key label(String s, float size) { title = set(new Name(getContext()), s, size, true, style.text); addView(title, new LayoutParams(-2, -2)); gap(title, 0, 0); return this; }
    public Key small(String s, float size) { small = set(new Name(getContext()), s, size, false, style.text); addView(small, new LayoutParams(-2, -2)); gap(small, 0, 2); return this; }
    private static int room(TextView t) { return (int) Math.ceil(t.getTextSize() * .1f) + 1; }
    /** Space before the words on a button, in dp. */
    void gap(TextView t, float left, float top) { int m = room(t); ((LayoutParams) t.getLayoutParams()).setMargins(px(left) - m, px(top) - m, -m, -m); t.requestLayout(); }
    public Key tap(Runnable r) { setOnClickListener(v -> r.run()); return this; }

    /** Makes this another button: a new colour, picture and name. */
    public void turn(Style s, Art.Icon i, String name) { if (style == s && title.getText().toString().equals(name)) return; removeView(icon); style(s).icon(i); title.setText(name); }

    /** Where a button's face is between up, 0, and pressed, 1. It goes down at once and comes back up softly. */
    public static final class Spring {
        private long let; private boolean down;
        public float at(View v) { if (v.isPressed()) { down = true; return 1; } long t = SystemClock.uptimeMillis(); if (down) { down = false; let = t; } float q = let == 0 || !ValueAnimator.areAnimatorsEnabled() ? 1 : Math.min(1, (t - let) / 130f); if (q < 1) v.postInvalidateOnAnimation(); else let = 0; return (1 - q) * (1 - q); }
    }
    private final Spring spring = new Spring();

    /** Greys the button out while there is nothing for it to do. */
    public void able(boolean on) { setEnabled(on); setAlpha(on ? 1 : .45f); }

    public static TextView text(Context c, String s, float dp, boolean bold, int color) {
        return set(new TextView(c), s, dp, bold, color);
    }
    private static TextView set(TextView t, String s, float dp, boolean bold, int color) {
        t.setText(s); t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, dp); t.setTypeface(bold ? Pen.bold : Pen.regular); t.setTextColor(color); t.setGravity(Gravity.CENTER); t.setIncludeFontPadding(false); t.setLineSpacing(0, 1.12f); return t;
    }
    @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
    @Override public void draw(Canvas c) {
        float d = DEPTH * dp, y = d * .7f * spring.at(this), line = 2.5f * dp, w = getWidth(), h = getHeight() - d, r = Math.min(20 * dp, h * .36f);
        if (shine == null || shone != style || shoneW != getWidth() || shoneH != getHeight()) { shine = new RadialGradient(w / 2, h * .38f, Math.max(w, h) * .72f, hue != null ? hue[0] : style.light, hue != null ? hue[1] : style.deep, Shader.TileMode.CLAMP); shone = style; shoneW = getWidth(); shoneH = getHeight(); }
        p.setStyle(Paint.Style.FILL); p.setColor(Pen.INK); c.drawRoundRect(0, y, w, h + d, r, r, p); p.setColor(hue != null ? hue[2] : style.side); c.drawRoundRect(line, y + line, w - line, h + d - line, r - line, r - line, p);
        c.save(); c.translate(0, y); p.setColor(isFocused() ? 0xFFF0B93A : Pen.INK); c.drawRoundRect(0, 0, w, h, r, r, p); p.setColor(0xFF000000); p.setShader(shine); c.drawRoundRect(line, line, w - line, h - line, r - line, r - line, p); if (grained && Art.grain() != null) { p.setShader(Art.grain()); p.setFilterBitmap(true); c.drawRoundRect(line, line, w - line, h - line, r - line, r - line, p); } p.setShader(null);
        super.draw(c); c.restore();
    }
    /** Words on a button. White ones have an ink outline, as on the games' buttons. The outline has room inside the view, so it can't be cut off at the ends; margins below zero make up for that room. */
    private static final class Name extends TextView {
        Name(Context c) { super(c); }
        @Override public void setTextSize(int unit, float size) { super.setTextSize(unit, size); int m = room(this); setPadding(m, m, m, m); }
        @Override protected void onDraw(Canvas c) {
            Layout l = getLayout(); if (l == null || getCurrentTextColor() != 0xFFFFFFFF) { super.onDraw(c); return; }
            Paint p = getPaint(); c.save(); c.translate(getCompoundPaddingLeft(), getExtendedPaddingTop());
            p.setColor(Pen.INK); p.setStyle(Paint.Style.STROKE); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeWidth(getTextSize() * .2f); l.draw(c); p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFFFFF); l.draw(c); c.restore();
        }
    }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(i); i.setClassName("android.widget.Button"); }
}

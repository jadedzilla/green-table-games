package com.greentable.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A chunky button: ink outline, flat colour and a solid edge below that it sinks onto when pressed. */
public final class Key extends LinearLayout {
    public static final int PAPER = 0xFFFDF8EC, DARK = 0xFF173A29;
    public enum Style {
        PAPER(Key.PAPER, 0xFFD9CCB0, DARK, 4), TAN(0xFFF1E6CC, 0xFFD9CCB0, DARK, 4), RED(0xFFBD2F1F, 0xFF7F1B10, 0xFFFFFFFF, 5), GREEN(0xFF1F7A4D, 0xFF125433, 0xFFFFFFFF, 4);
        final int face, edge, text, depth; Style(int f, int e, int t, int d) { face = f; edge = e; text = t; depth = d; }
    }
    private final float dp; private Style style; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); public TextView title, small; private Art.IconView icon;

    public Key(Context c, Style s, float minHeight, float padX, float padY) {
        super(c); dp = getResources().getDisplayMetrics().density; setOrientation(VERTICAL); setGravity(Gravity.CENTER); setClickable(true); setFocusable(true); setWillNotDraw(false);
        setMinimumHeight(px(minHeight + s.depth)); setPadding(px(padX), px(padY), px(padX), px(padY + s.depth)); style = s; setDefaultFocusHighlightEnabled(false);
    }
    private int px(float v) { return Math.round(v * dp); }
    public Key style(Style s) { style = s; for (int i = 0; i < getChildCount(); i++) if (getChildAt(i) instanceof TextView) ((TextView) getChildAt(i)).setTextColor(s.text); invalidate(); return this; }
    public Key icon(Art.Icon i) { addView(icon = new Art.IconView(getContext(), i, style.text), 0, new LayoutParams(px(28), px(28))); return this; }
    public Key label(String s, float size) { title = text(getContext(), s, size, true, style.text); addView(title, new LayoutParams(-2, -2)); return this; }
    public Key small(String s, float size) { small = text(getContext(), s, size, false, style.text); LayoutParams l = new LayoutParams(-2, -2); l.topMargin = px(2); addView(small, l); return this; }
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
        TextView t = new TextView(c); t.setText(s); t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, dp); t.setTypeface(bold ? Pen.bold : Pen.regular); t.setTextColor(color); t.setGravity(Gravity.CENTER); t.setIncludeFontPadding(false); t.setLineSpacing(0, 1.12f); return t;
    }
    @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
    @Override public void draw(Canvas c) {
        float edge = style.depth * dp, down = (edge - dp) * spring.at(this), line = 2.5f * dp, r = 14 * dp, w = getWidth(), h = getHeight() - edge;
        p.setStyle(Paint.Style.FILL); p.setColor(style.edge); c.drawRoundRect(0, edge, w, h + edge, r, r, p);
        c.save(); c.translate(0, down);
        p.setColor(isFocused() ? 0xFFF0B93A : Pen.INK); c.drawRoundRect(0, 0, w, h, r, r, p); p.setColor(style.face); c.drawRoundRect(line, line, w - line, h - line, r - line, r - line, p);
        super.draw(c); c.restore();
    }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(i); i.setClassName("android.widget.Button"); }
}

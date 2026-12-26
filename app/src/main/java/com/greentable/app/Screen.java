package com.greentable.app;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.RoundedCorner;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.WindowInsets;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.ScaleAnimation;
import android.view.animation.TranslateAnimation;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The felt, the edges of the screen, dialogs and settings: what every screen has. It is built again
 * whenever the size or safe area changes.
 */
public abstract class Screen extends Activity {
    // ---------- what each screen provides ----------
    /** Its settings, read once the fonts and outlines are there. */
    protected abstract Store settle();

    /** Fills the screen, from the start. */
    protected abstract void draw();

    /**
     * What Back does on a dialog that asks for an answer, and where there is something to go back
     * to.
     */
    protected abstract void leave();

    protected abstract boolean inside();

    /** Switches of its own for the settings. */
    protected void addSwitches(LinearLayout to) {}

    /** "mahjong" and so on: the last part of the package. */
    private String part() {
        String p = getClass().getPackage().getName();
        return p.substring(p.lastIndexOf('.') + 1);
    }

    /** Is this the app with all the games in it, rather than one game's own? */
    protected final boolean suite() {
        return getPackageName().equals("com.greentable.games");
    }

    // ---------- shared state ----------
    private static final String[][] LOOKS = {
        {"green", "Green"}, {"red", "Red"}, {"blue", "Blue"}, {"brown", "Wood"}
    }; // the wood was plain brown once, and is still saved as that
    private static final int WOOD = 3;
    private static final int[][] FELT = {
        {0xFF0F6A4E, 0xFF0B563F, 0xFF07402F},
        {0xFF9E2532, 0xFF7E1A27, 0xFF500E19},
        {0xFF1F5C9C, 0xFF17487D, 0xFF0C2B50},
        {0xFFE0B682, 0xFFCF9F68, 0xFFA87848}
    };
    private final Sound sound = new Sound();
    private Store save;
    protected Frame root;
    private FrameLayout veil;
    protected FrameLayout screen;
    protected int top, right, bottom, leftEdge;
    protected float dp;
    private Runnable dialog;
    private boolean locked; // rebuilds the open dialog, if there is one

    protected final class Frame extends FrameLayout {
        Frame(Context c) {
            super(c);
        }

        @Override
        protected void onSizeChanged(int w, int h, int a, int b) {
            post(Screen.this::rebuild);
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Pen.load(getAssets(), part());
        if (suite()) Store.common(getSharedPreferences("games", MODE_PRIVATE));
        save = settle();
        dp = getResources().getDisplayMetrics().density;
        root = new Frame(this);
        screen = new FrameLayout(this);
        veil = new FrameLayout(this);
        root.addView(screen);
        root.addView(veil);
        veil.setVisibility(View.GONE);
        veil.setBackgroundColor(0x9E061C12);
        veil.setOnClickListener(
                v -> {
                    if (!locked) close();
                });
        root.setOnApplyWindowInsetsListener(
                (v, in) -> {
                    keepClear(in);
                    return in.consumeSystemWindowInsets();
                });
        setContentView(root);
        bars();
        ready(Sound.CLICK);
    }

    /**
     * The background fills the screen; controls stay clear of the camera, system bars and corners.
     */
    private void keepClear(WindowInsets in) {
        int t = in.getSystemWindowInsetTop(),
                r = in.getSystemWindowInsetRight(),
                b = in.getSystemWindowInsetBottom(),
                l = in.getSystemWindowInsetLeft();
        DisplayCutout cut = in.getDisplayCutout();
        if (cut != null) {
            t = Math.max(t, cut.getSafeInsetTop());
            r = Math.max(r, cut.getSafeInsetRight());
            b = Math.max(b, cut.getSafeInsetBottom());
            l = Math.max(l, cut.getSafeInsetLeft());
        }
        if (Build.VERSION.SDK_INT >= 31) {
            int radius = 0;
            for (int i = 0; i < 4; i++) {
                RoundedCorner c = in.getRoundedCorner(i);
                if (c != null) radius = Math.max(radius, c.getRadius());
            }
            t = Math.max(t, Math.round(radius * .3f));
            b =
                    Math.max(
                            b,
                            Math.round(
                                    radius
                                            * .3f)); // a square corner clears a round one of radius
                                                     // R at 0.29 R from each edge
        }
        if (t == top && r == right && b == bottom && l == leftEdge) return;
        top = t;
        right = r;
        bottom = b;
        leftEdge = l;
        root.post(this::rebuild);
    }

    // ---------- layout helpers ----------
    protected final int px(double v) {
        return (int) Math.round(v * dp);
    }

    protected final double vw(double n) {
        return root.getWidth() / dp * n / 100;
    }

    protected final double vh(double n) {
        return root.getHeight() / dp * n / 100;
    }

    protected final boolean wide() {
        return root.getWidth() > root.getHeight();
    }

    protected final boolean narrow() {
        return vw(100) <= 480;
    }

    protected final boolean low() {
        return vh(100) <= 480;
    }

    /** Is the table made of wood? Then games are played on felt let into it. */
    protected final boolean wooden() {
        return look() == WOOD;
    }

    final View inlay(View... under) {
        return new Art.Inlay(this, FELT[0], under);
    }

    /** The color of words straight on the table: the wood is light, the felts are dark. */
    private int words() {
        return look() == WOOD ? Key.BURNT : Key.PAPER;
    }

    /**
     * Words straight on the table. On wood they get a soft light behind them, so that the grain
     * doesn't run into them.
     */
    protected final TextView onTable(String s, float size, boolean bold) {
        TextView t = Key.text(this, s, size, bold, words());
        if (wooden()) t.setShadowLayer(7 * dp, 0, 0, 0xE6FFE9C8);
        return t;
    }

    /**
     * On the wooden table, makes the buttons that are on it wooden too. Call it once they are all
     * in place.
     */
    protected final void carve() {
        if (wooden()) carve(screen);
    }

    private static void carve(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof Key) ((Key) v).wooden();
            else if (v instanceof ViewGroup) {
                ((ViewGroup) v).setClipChildren(false);
                ((ViewGroup) v).setClipToPadding(false);
                carve((ViewGroup) v);
            }
        }
    }

    /**
     * Which of LOOKS is chosen in Settings. Light and dark green, offered up to 1.0.4, are now
     * plain green.
     */
    private int look() {
        for (int i = 0; i < 4; i++) if (LOOKS[i][0].equals(save.look)) return i;
        return 0;
    }

    protected static final int FILL = ViewGroup.LayoutParams.MATCH_PARENT,
            WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    protected final LinearLayout stack(boolean across) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(across ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        return l;
    }

    protected final void add(LinearLayout to, View v, int w, int h, double gap) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = px(gap);
        to.addView(v, p);
    }

    /** Equal columns, all as tall as the tallest. */
    protected final LinearLayout across(double gap, View... v) {
        LinearLayout r = stack(true);
        for (int i = 0; i < v.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, FILL, 1);
            if (i > 0) p.leftMargin = px(gap);
            r.addView(v[i], p);
        }
        return r;
    }

    /** Reads the settings again, in case another screen changed them. */
    protected final void reload() {
        save = settle();
        rebuild();
    }

    protected final void rebuild() {
        if (root.getWidth() == 0) return;
        bars();
        draw();
        if (dialog != null) dialog.run();
    }

    protected final boolean tall() {
        return root.getHeight() > root.getWidth() * 1.75;
    }

    /** Has a sound worked out before it is first played. */
    protected final void ready(double[][] notes) {
        sound.ready(notes);
    }

    public final void play(double[][] notes) {
        if (save.sound) sound.play(notes);
    }

    // ---------- small movements ----------
    private Object place;
    private long came, closed;

    /**
     * True when this isn't where the player already was. Building the same screen again, say after
     * a setting has changed, moves nothing.
     */
    protected final boolean arriving(Object at) {
        long t = SystemClock.uptimeMillis();
        boolean other = !at.equals(place);
        if (other) {
            place = at;
            came = t;
        }
        return other || t - came < 250;
    } // the first moments include finding out where the camera and bars are

    /**
     * Fades a view in while it settles from this scale and this far below its place, in dp. Nothing
     * moves when animations are turned off in Android.
     */
    protected final void enter(View v, int wait, int ms, float scale, double below) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        AnimationSet a = new AnimationSet(true);
        a.setInterpolator(new DecelerateInterpolator(1.7f));
        a.addAnimation(new AlphaAnimation(0, 1));
        if (scale != 1)
            a.addAnimation(
                    new ScaleAnimation(
                            scale,
                            1,
                            scale,
                            1,
                            Animation.RELATIVE_TO_SELF,
                            .5f,
                            Animation.RELATIVE_TO_SELF,
                            .5f));
        if (below != 0) a.addAnimation(new TranslateAnimation(0, 0, px(below), 0));
        a.setDuration(ms);
        a.setStartOffset(wait);
        ViewParent p = v.getParent();
        for (int i = 0; i < 2 && p instanceof ViewGroup; i++, p = p.getParent())
            ((ViewGroup) p).setClipChildren(false);
        v.startAnimation(a); // nothing is cut off on its way
    }

    private static void fade(View v, float from, float to, int ms) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        AlphaAnimation a = new AlphaAnimation(from, to);
        a.setDuration(ms);
        v.startAnimation(a);
    }

    /** An empty table. light: how far down its brightest spot is. */
    protected final void clear(float light) {
        screen.removeAllViews();
        screen.addView(new Art.Table(this, FELT[look()], light, look() == WOOD));
    }

    /** One of a few choices side by side; the chosen one is green. small may be null. */
    protected final Key choice(String text, String small, boolean on, Key.Style off, Runnable r) {
        Key k =
                new Key(this, on ? Key.Style.GREEN : off, low() ? 46 : 56, 4, low() ? 5 : 10)
                        .label(text, low() ? 17 : 19);
        if (small != null) k.small(small, low() ? 15 : 17);
        k.setSelected(on);
        return k.tap(r);
    }

    // ---------- dialogs ----------
    protected interface Body {
        View make();
    }

    protected final GradientDrawable card(int color, double r, double line) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(px(r));
        d.setStroke(px(line), Pen.INK);
        return d;
    }

    /**
     * A view that is taken away while it fades is still drawn until it is gone, but no longer takes
     * taps.
     */
    protected final void close() {
        if (dialog != null) {
            closed = SystemClock.uptimeMillis();
            if (veil.getChildCount() > 0) fade(veil.getChildAt(0), 1, 0, 110);
            fade(veil, 1, 0, 150);
        }
        dialog = null;
        veil.setVisibility(View.GONE);
        bars();
        veil.removeAllViews();
    }

    private static View art(View v) {
        if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
        return v;
    }

    /**
     * Shows a dialog. art is one picture or null. Each button is {text, what to do or null}; with
     * main set the first is red.
     */
    protected final void show(
            boolean lock,
            View art,
            String title,
            String[] text,
            Body body,
            boolean main,
            Object[]... buttons) {
        locked = lock;
        boolean fresh = dialog == null;
        dialog =
                () -> {
                    boolean low = low();
                    LinearLayout b = stack(false);
                    b.setPadding(
                            px(low ? 22 : 28),
                            px(low ? 14 : 28),
                            px(low ? 22 : 28),
                            px(low ? 10 : 24));
                    if (art != null && !low)
                        add(b, art(art), px(Math.min(300, vw(100) - 100)), px(130), 0);
                    add(
                            b,
                            Key.text(this, title, low ? 25 : 32, true, Key.DARK),
                            WRAP,
                            WRAP,
                            art != null && !low ? 10 : 0);
                    for (String s : text) {
                        TextView t = Key.text(this, s, low ? 17 : 19, false, Key.DARK);
                        t.setLineSpacing(0, 1.2f);
                        add(b, t, FILL, WRAP, low ? 5 : 13);
                    }
                    if (body != null) add(b, body.make(), FILL, WRAP, low ? 2 : 6);
                    List<View> keys = new ArrayList<>();
                    for (int i = 0; i < buttons.length; i++) {
                        Runnable r = (Runnable) buttons[i][1];
                        keys.add(
                                new Key(
                                                this,
                                                main && i == 0 ? Key.Style.RED : Key.Style.TAN,
                                                low ? 46 : 56,
                                                14,
                                                low ? 6 : 12)
                                        .label((String) buttons[i][0], 19)
                                        .tap(
                                                () -> {
                                                    close();
                                                    if (r != null) r.run();
                                                }));
                    }
                    if (low)
                        for (int i = 0; i < keys.size(); i += 2)
                            add(
                                    b,
                                    i + 1 < keys.size()
                                            ? across(14, keys.get(i), keys.get(i + 1))
                                            : keys.get(i),
                                    FILL,
                                    WRAP,
                                    10);
                    else
                        for (int i = 0; i < keys.size(); i++)
                            add(b, keys.get(i), FILL, WRAP, i == 0 ? 20 : 10);
                    ScrollView s = new ScrollView(this);
                    s.setBackground(card(Key.PAPER, 24, 3));
                    s.addView(b);
                    s.setClickable(true);
                    s.setOverScrollMode(View.OVER_SCROLL_NEVER);
                    s.setVerticalScrollBarEnabled(false);
                    s.setPadding(px(3), px(3), px(3), px(3));
                    veil.removeAllViews();
                    veil.setPadding(
                            leftEdge + px(16), top + px(16), right + px(16), bottom + px(16));
                    veil.addView(
                            s,
                            new FrameLayout.LayoutParams(
                                    Math.min(
                                            px(low ? 620 : 500),
                                            root.getWidth() - leftEdge - right - px(32)),
                                    WRAP,
                                    Gravity.CENTER));
                    veil.setVisibility(View.VISIBLE);
                    bars();
                };
        dialog.run();
        if (fresh) {
            veil.clearAnimation();
            if (SystemClock.uptimeMillis() - closed > 60) fade(veil, 0, 1, 150);
            if (veil.getChildCount() > 0) enter(veil.getChildAt(0), 0, 200, .94f, 10);
        } // one dialog straight after another keeps the shade
    }

    /** Draws the open dialog again after something in it has changed. */
    protected final void redo() {
        if (dialog != null) dialog.run();
    }

    protected final void settings() {
        show(
                false,
                null,
                "Settings",
                new String[0],
                () -> {
                    LinearLayout b = stack(false);
                    addSwitch(b, "Sound", null, save.sound, v -> save.sound = v);
                    addSwitches(b);
                    Key[] k = new Key[4];
                    for (int i = 0; i < 4; i++) {
                        int n = i;
                        k[i] =
                                choice(
                                                LOOKS[i][1],
                                                null,
                                                look() == i,
                                                Key.Style.GREEN,
                                                () -> {
                                                    save.look = LOOKS[n][0];
                                                    save.save();
                                                    rebuild();
                                                })
                                        .hue(FELT[i]);
                        if (i == WOOD)
                            k[i]
                                    .grained(); // each in the color it gives the table, with a tick
                                                // on the one in use
                        if (look() == i) {
                            k[i].setOrientation(LinearLayout.HORIZONTAL);
                            k[i].icon(Art.Icon.DONE);
                            k[i].gap(k[i].title, 6, 0);
                            k[i].setContentDescription(LOOKS[i][1] + ", in use");
                        }
                    }
                    TextView t = Key.text(this, "Table", low() ? 18 : 20, true, Key.DARK);
                    t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                    if (low()) add(b, across(10, t, k[0], k[1], k[2], k[3]), FILL, WRAP, 8);
                    else {
                        add(b, t, FILL, WRAP, 12);
                        add(b, across(10, k[0], k[1]), FILL, WRAP, 8);
                        add(b, across(10, k[2], k[3]), FILL, WRAP, 10);
                    }
                    return b;
                },
                true,
                new Object[] {"Done", null});
    }

    protected final void addSwitch(
            LinearLayout to, String title, String about, boolean on, Consumer<Boolean> set) {
        LinearLayout r = stack(true), words = stack(false);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, px(low() ? 5 : 10), 0, px(low() ? 1 : 6));
        TextView t = Key.text(this, title, low() ? 18 : 20, true, Key.DARK);
        t.setGravity(Gravity.START);
        words.addView(t);
        if (about != null) {
            TextView a = Key.text(this, about, low() ? 15 : 16, false, Key.DARK);
            a.setGravity(Gravity.START);
            words.addView(a);
        }
        LinearLayout.LayoutParams w = new LinearLayout.LayoutParams(0, WRAP, 1);
        w.rightMargin = px(16);
        r.addView(words, w);
        Key k =
                new Key(this, on ? Key.Style.GREEN : Key.Style.TAN, low() ? 46 : 56, 14, 6)
                        .label(on ? "On" : "Off", 19)
                        .tap(
                                () -> {
                                    set.accept(!on);
                                    save.save();
                                    rebuild();
                                });
        k.setContentDescription(title + (on ? " on" : " off"));
        r.addView(k, new LinearLayout.LayoutParams(px(84), WRAP));
        to.addView(r);
        View line = new View(this);
        line.setBackgroundColor(0xFFD9CCB0);
        to.addView(line, new LinearLayout.LayoutParams(FILL, px(1)));
    }

    // ---------- system ----------
    @Override
    public void onBackPressed() {
        if (dialog != null) {
            boolean leave = locked;
            close();
            if (leave) leave();
        } else if (inside()) leave();
        else super.onBackPressed();
    }

    /** The status and navigation bars stay in view, with the table's color behind them. */
    private void bars() {
        int f =
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (look() == WOOD && dialog == null)
            f |=
                    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                            | (Build.VERSION.SDK_INT >= 29
                                    ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                                    : 0); // dark signs on light wood; before Android 10 the bottom
                                          // bar is dark itself
        View d = getWindow().getDecorView();
        if (d.getSystemUiVisibility() != f) d.setSystemUiVisibility(f);
    }

    @Override
    protected void onDestroy() {
        sound.close();
        super.onDestroy();
    }
}

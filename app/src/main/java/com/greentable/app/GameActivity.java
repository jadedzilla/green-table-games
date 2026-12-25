package com.greentable.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.RoundedCorner;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * Everything the games have in common: the home screen, the frame around the table, dialogs and settings.
 * Screens are built again whenever the size or safe area changes. G is a game in progress.
 */
public abstract class GameActivity<G> extends Activity {
    // ---------- what each game provides ----------
    protected abstract Store store();
    protected abstract View logo();
    /** Loose pieces along the bottom of the home screen, and the row of samples under the logo. */
    protected abstract View heap();
    protected abstract View samples();
    /** The main button's two lines. */
    protected abstract String[] mainButton();
    /** An extra row under the main button, or null. */
    protected View homeRow() { return null; }
    /** "puzzle" or "deal", and "board" or "deal". */
    protected abstract String dailyName();
    protected abstract String thing();
    protected abstract boolean dailyStarted();
    /** What to say under a daily game in progress, or null. */
    protected String dailyNote() { return null; }
    protected abstract String wins();
    /** Opens the current game, or a new one if there is none or again is set. */
    protected abstract void start(boolean daily, boolean again);
    protected abstract boolean isDaily(G g);
    protected abstract String title(G g);
    protected abstract String left(G g);
    protected abstract boolean canUndo(G g);
    /** The table for this game. Its area is stage; rack is spare room beside it, used when hasRack() says so. */
    protected abstract View table(G g, View stage, View rack);
    protected boolean hasRack() { return false; }
    protected abstract void undo();
    protected abstract void hint();
    /** Whether this game offers hints. */
    protected boolean hasHint(G g) { return true; }
    /** The third button under the table. */
    protected abstract Key tool();
    protected abstract void howTo();
    protected abstract void addSwitches(LinearLayout to);
    protected Object[][] menuExtras() { return new Object[0][]; }

    // ---------- shared state ----------
    private static final String[][] LOOKS = {{"green", "Green"}, {"light", "Light green"}, {"dark", "Dark green"}, {"brown", "Brown"}};
    private static final int[][] FELT = {{0xFF0F6A4E, 0xFF0B563F, 0xFF07402F}, {0xFF7FB48C, 0xFF6DA77E, 0xFF5C9A70}, {0xFF0B3D2E, 0xFF083024, 0xFF05231A}, {0xFF8F5631, 0xFF6F3F23, 0xFF452412}};
    private final Handler later = new Handler(Looper.getMainLooper()); private final Sound sound = new Sound();
    private Store save; private G game; private TextView left, toast; private Key undo;
    private Frame root; private FrameLayout screen, veil; private float dp; private int top, right, bottom, leftEdge;
    private Runnable dialog; private boolean locked; // rebuilds the open dialog, if there is one
    /** Set while the game waits for something, so taps on the table do nothing. */
    public boolean busy;

    private final class Frame extends FrameLayout {
        Frame(Context c) { super(c); }
        @Override protected void onSizeChanged(int w, int h, int a, int b) { post(GameActivity.this::rebuild); }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Pen.load(getAssets()); save = store(); dp = getResources().getDisplayMetrics().density;
        root = new Frame(this); screen = new FrameLayout(this); veil = new FrameLayout(this); root.addView(screen); root.addView(veil); veil.setVisibility(View.GONE); veil.setBackgroundColor(0x9E061C12); veil.setOnClickListener(v -> { if (!locked) close(); });
        root.setOnApplyWindowInsetsListener((v, in) -> { keepClear(in); return in.consumeSystemWindowInsets(); });
        setContentView(root); bars();
    }
    /** The background fills the screen; controls stay clear of the camera, system bars and corners. */
    private void keepClear(WindowInsets in) {
        int t = in.getSystemWindowInsetTop(), r = in.getSystemWindowInsetRight(), b = in.getSystemWindowInsetBottom(), l = in.getSystemWindowInsetLeft(); DisplayCutout cut = in.getDisplayCutout();
        if (cut != null) { t = Math.max(t, cut.getSafeInsetTop()); r = Math.max(r, cut.getSafeInsetRight()); b = Math.max(b, cut.getSafeInsetBottom()); l = Math.max(l, cut.getSafeInsetLeft()); }
        if (Build.VERSION.SDK_INT >= 31) {
            int radius = 0; for (int i = 0; i < 4; i++) { RoundedCorner c = in.getRoundedCorner(i); if (c != null) radius = Math.max(radius, c.getRadius()); }
            t = Math.max(t, Math.round(radius * .3f)); b = Math.max(b, Math.round(radius * .3f)); // a square corner clears a round one of radius R at 0.29 R from each edge
        }
        if (t == top && r == right && b == bottom && l == leftEdge) return;
        top = t; right = r; bottom = b; leftEdge = l; root.post(this::rebuild);
    }

    // ---------- layout helpers ----------
    private int px(double v) { return (int) Math.round(v * dp); }
    private double vw(double n) { return root.getWidth() / dp * n / 100; }
    private double vh(double n) { return root.getHeight() / dp * n / 100; }
    protected final boolean wide() { return root.getWidth() > root.getHeight(); }
    private boolean narrow() { return vw(100) <= 480; }
    protected final boolean low() { return vh(100) <= 480; }
    private int look() { for (int i = 0; i < 4; i++) if (LOOKS[i][0].equals(save.look)) return i; return 0; }
    private int onFelt() { return look() == 1 ? 0xFF0C2A1C : Key.PAPER; }
    protected static final int FILL = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    protected final LinearLayout stack(boolean across) { LinearLayout l = new LinearLayout(this); l.setOrientation(across ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL); return l; }
    protected final void add(LinearLayout to, View v, int w, int h, double gap) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h); p.gravity = Gravity.CENTER_HORIZONTAL; p.topMargin = px(gap); to.addView(v, p);
    }
    /** Equal columns, all as tall as the tallest. */
    protected final LinearLayout across(double gap, View... v) {
        LinearLayout r = stack(true); for (int i = 0; i < v.length; i++) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, FILL, 1); if (i > 0) p.leftMargin = px(gap); r.addView(v[i], p); } return r;
    }
    private void rebuild() {
        if (root.getWidth() == 0) return;
        bars();
        if (game == null) home(); else table(); if (dialog != null) dialog.run();
    }
    protected final G game() { return game; }
    protected final boolean tall() { return root.getHeight() > root.getWidth() * 1.75; }
    public final void play(double[][] notes) { if (save.sound) sound.play(notes); }

    // ---------- home ----------
    protected final void home() {
        game = null; busy = false; screen.removeAllViews(); screen.addView(new Art.Felt(this, FELT[look()], .3f)); screen.addView(heap());
        LinearLayout p = stack(false); p.setPadding(leftEdge, top + px(vh(wide() ? 3 : 6)), right, 0); screen.addView(p);
        double tall = low() ? vh(26) : wide() ? Math.min(vh(27), 230) : narrow() ? Math.min(vh(21), vw(42)) : Math.min(Math.min(vh(20), vw(34)), 210);
        add(p, logo(), px(Math.min(vw(90), 640)), px(tall), 0);
        if (!low()) { int k = save.streakNow(); TextView s = Key.text(this, k > 1 ? k + " days in a row" : wins(), 20, false, onFelt()); s.setMinHeight(px(28)); add(p, s, WRAP, WRAP, wide() ? 8 : narrow() ? 10 : 12); }
        boolean fan = !wide() && !narrow() && !low(); if (fan) { double m = Math.min(vw(100), vh(100)); add(p, samples(), px(Math.min(m * .74, 520)), px(Math.min(m * .26, 190)), vh(2.5)); }
        int min = low() ? 46 : 56, pad = low() ? 5 : 12, note = low() ? 15 : 17; double gap = (low() ? 10 : wide() ? 14 : 18) - 4; boolean on = dailyStarted(); String[] main = mainButton(); LinearLayout menu = stack(false); String part = on ? dailyNote() : null;
        add(menu, new Key(this, Key.Style.RED, low() ? 54 : 82, 22, low() ? 6 : 12).label(main[0], low() ? 22 : 27).small(main[1], note).tap(() -> { start(false, false); if (!save.seen) { save.seen = true; save.save(); howTo(); } }), FILL, WRAP, 0);
        View row = homeRow(); if (row != null) add(menu, row, FILL, WRAP, gap - 1);
        add(menu, new Key(this, Key.Style.PAPER, min, 22, pad).label((on ? "Continue daily " : "Daily ") + dailyName(), 19).small(part != null ? part : save.lastDaily.equals(Store.day(0)) ? "Finished today. Play it again" : "A new one every day", note).tap(() -> start(true, false)), FILL, WRAP, row != null ? gap : gap - 1);
        add(menu, across(14, new Key(this, Key.Style.PAPER, min, 8, pad).label("How to play", 19).tap(this::howTo), new Key(this, Key.Style.PAPER, min, 8, pad).label("Settings", 19).tap(this::settings)), FILL, WRAP, gap);
        add(p, menu, px(Math.min(wide() ? 560 : 400, vw(86))), WRAP, low() ? 8 : vh(fan ? 3 : wide() ? 1.5 : 2.5));
    }
    /** One of a few choices side by side; the chosen one is green. small may be null. */
    protected final Key choice(String text, String small, boolean on, Key.Style off, Runnable r) {
        Key k = new Key(this, on ? Key.Style.GREEN : off, low() ? 46 : 56, 4, low() ? 5 : 10).label(text, low() ? 17 : 19); if (small != null) k.small(small, low() ? 15 : 17); k.setSelected(on); return k.tap(r);
    }

    // ---------- the table ----------
    /** Shows this game's table. */
    protected final void open(G g) { game = g; busy = false; table(); }
    private void table() {
        screen.removeAllViews(); screen.addView(new Art.Felt(this, FELT[look()], .45f)); boolean wide = wide(); FrameLayout stage = new FrameLayout(this); View rack = new View(this);
        screen.addView(table(game, stage, rack), new FrameLayout.LayoutParams(FILL, FILL));
        toast = Key.text(this, "", 18, true, Key.DARK); toast.setBackground(card(Key.PAPER, 22, 2.5)); toast.setPadding(px(22), px(10), px(22), px(10)); toast.setAlpha(0); FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); tp.setMargins(px(12), 0, px(12), px(14)); stage.addView(toast, tp);

        TextView name = Key.text(this, title(game), 22, true, onFelt()); left = Key.text(this, "", low() ? 15 : 17, false, onFelt()); LinearLayout title = stack(false); title.setGravity(Gravity.CENTER); title.addView(name, new LinearLayout.LayoutParams(FILL, WRAP)); title.addView(left, new LinearLayout.LayoutParams(FILL, WRAP));
        Key back = new Key(this, Key.Style.PAPER, 56, 0, 0).icon(Art.Icon.HOME).tap(this::home), menu = new Key(this, Key.Style.PAPER, 56, 0, 0).icon(Art.Icon.MENU).tap(this::paused); back.setContentDescription("Home"); menu.setContentDescription("Game menu");
        LinearLayout bar = stack(true); bar.setGravity(Gravity.CENTER_VERTICAL); int sq = px(56); bar.addView(back, new LinearLayout.LayoutParams(sq, WRAP));
        bar.addView(wide ? new View(this) : title, new LinearLayout.LayoutParams(0, wide ? 1 : WRAP, 1)); bar.addView(menu, new LinearLayout.LayoutParams(sq, WRAP));

        undo = tool(Art.Icon.UNDO, "Undo", this::undo); Key third = tool(); Key[] keys = hasHint(game) ? new Key[]{undo, tool(Art.Icon.HINT, "Hint", this::hint), third} : new Key[]{undo, third}; LinearLayout all = stack(wide); all.setPadding(leftEdge, top, right, bottom);
        if (wide) {
            all.addView(stage, new LinearLayout.LayoutParams(0, FILL, 1)); LinearLayout side = stack(false); side.setPadding(0, px(low() ? 8 : 16), px(16), px(low() ? 4 : 16));
            add(side, bar, FILL, WRAP, 0); add(side, title, FILL, WRAP, low() ? 0 : 6); LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(FILL, 0, 1); rp.setMargins(0, px(low() ? 4 : 10), 0, 0); side.addView(rack, rp);
            for (Key k : keys) add(side, k, FILL, WRAP, low() ? 4 : 10); all.addView(side, new LinearLayout.LayoutParams(px(172), FILL));
        } else {
            bar.setPadding(px(16), px(12), px(16), px(8)); all.addView(bar, new LinearLayout.LayoutParams(FILL, WRAP)); all.addView(stage, new LinearLayout.LayoutParams(FILL, 0, 1));
            if (hasRack()) { LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(FILL, px(Math.max(56, Math.min(vh(10), 140)))); rp.setMargins(px(14), 0, px(14), 0); all.addView(rack, rp); }
            LinearLayout tools = across(narrow() ? 8 : 16, keys); double side = narrow() ? 8 : 14; add(all, tools, px(Math.min(662, (root.getWidth() - leftEdge - right) / dp - 2 * side)), WRAP, narrow() ? 8 : 10); ((LinearLayout.LayoutParams) tools.getLayoutParams()).bottomMargin = px(narrow() ? 4 : 16);
        }
        screen.addView(all); status();
    }
    protected final Key tool(Art.Icon i, String name, Runnable r) {
        boolean flat = low() || !wide() && !narrow(); Key k = new Key(this, Key.Style.PAPER, (float) (low() ? 50 : wide() ? Math.min(84, vh(17)) : 68), low() ? 2 : 6, low() ? 2 : 6).icon(i).label(name, !flat && !wide() ? 16 : 19).tap(r);
        if (flat) k.setOrientation(LinearLayout.HORIZONTAL); LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) k.title.getLayoutParams(); if (flat) p.leftMargin = px(low() ? 8 : 10); else p.topMargin = px(wide() ? 4 : 2); return k;
    }
    /** Brings the text and buttons around the table up to date. */
    protected void status() { left.setText(left(game)); undo.able(canUndo(game)); }
    /** Saves the game and brings the screen up to date after a move. */
    public final void moved() { save.save(); status(); }
    public final void toast(String s) { TextView t = toast; t.setText(s); t.animate().cancel(); t.animate().alpha(1).setStartDelay(0).setDuration(200).withEndAction(() -> t.animate().alpha(0).setStartDelay(2400).setDuration(200)); }
    /** Does this after a moment, unless the player has left this game by then. */
    protected final void soon(int ms, Runnable r) { G g = game; later.postDelayed(() -> { if (game == g) r.run(); }, ms); }

    // ---------- dialogs ----------
    protected interface Body { View make(); }
    private GradientDrawable card(int color, double r, double line) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(px(r)); d.setStroke(px(line), Pen.INK); return d; }
    private void close() { dialog = null; veil.setVisibility(View.GONE); bars(); veil.removeAllViews(); }
    private static View art(View v) { if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v); return v; }
    /** Shows a dialog. art is one picture or null. Each button is {text, what to do or null}; with main set the first is red. */
    protected final void show(boolean lock, View art, String title, String[] text, Body body, boolean main, Object[]... buttons) {
        locked = lock;
        dialog = () -> {
            boolean low = low(); LinearLayout b = stack(false); b.setPadding(px(low ? 22 : 28), px(low ? 14 : 28), px(low ? 22 : 28), px(low ? 10 : 24));
            if (art != null && !low) add(b, art(art), px(Math.min(300, vw(100) - 100)), px(130), 0);
            add(b, Key.text(this, title, low ? 25 : 32, true, Key.DARK), WRAP, WRAP, art != null && !low ? 10 : 0);
            for (String s : text) { TextView t = Key.text(this, s, low ? 17 : 19, false, Key.DARK); t.setLineSpacing(0, 1.2f); add(b, t, FILL, WRAP, low ? 5 : 13); }
            if (body != null) add(b, body.make(), FILL, WRAP, low ? 2 : 6);
            List<View> keys = new ArrayList<>();
            for (int i = 0; i < buttons.length; i++) { Runnable r = (Runnable) buttons[i][1]; keys.add(new Key(this, main && i == 0 ? Key.Style.RED : Key.Style.TAN, low ? 46 : 56, 14, low ? 6 : 12).label((String) buttons[i][0], 19).tap(() -> { close(); if (r != null) r.run(); })); }
            if (low) for (int i = 0; i < keys.size(); i += 2) add(b, i + 1 < keys.size() ? across(14, keys.get(i), keys.get(i + 1)) : keys.get(i), FILL, WRAP, 10); else for (int i = 0; i < keys.size(); i++) add(b, keys.get(i), FILL, WRAP, i == 0 ? 20 : 10);
            ScrollView s = new ScrollView(this); s.setBackground(card(Key.PAPER, 24, 3)); s.addView(b); s.setClickable(true); s.setOverScrollMode(View.OVER_SCROLL_NEVER); s.setVerticalScrollBarEnabled(false); s.setPadding(px(3), px(3), px(3), px(3));
            veil.removeAllViews(); veil.setPadding(leftEdge + px(16), top + px(16), right + px(16), bottom + px(16)); veil.addView(s, new FrameLayout.LayoutParams(Math.min(px(low ? 620 : 500), root.getWidth() - leftEdge - right - px(32)), WRAP, Gravity.CENTER)); veil.setVisibility(View.VISIBLE); bars();
        };
        dialog.run();
    }
    /** Draws the open dialog again after something in it has changed. */
    protected final void redo() { if (dialog != null) dialog.run(); }
    private void paused() {
        List<Object[]> b = new ArrayList<>(); b.add(new Object[]{"Keep playing", null}); b.add(new Object[]{"Restart this " + thing(), (Runnable) () -> start(isDaily(game), true)}); b.addAll(Arrays.asList(menuExtras()));
        b.add(new Object[]{"Settings", (Runnable) this::settings}); b.add(new Object[]{"How to play", (Runnable) this::howTo}); show(false, null, "Paused", new String[0], null, true, b.toArray(new Object[0][]));
    }
    private void settings() {
        show(false, null, "Settings", new String[0], () -> {
            LinearLayout b = stack(false); addSwitch(b, "Sound", null, save.sound, v -> save.sound = v); addSwitches(b); Key[] k = new Key[4];
            for (int i = 0; i < 4; i++) { int n = i; k[i] = choice(LOOKS[i][1], null, look() == i, Key.Style.TAN, () -> { save.look = LOOKS[n][0]; save.save(); rebuild(); }); }
            if (low()) add(b, across(10, k), FILL, WRAP, 8); else { add(b, across(10, k[0], k[1]), FILL, WRAP, 14); add(b, across(10, k[2], k[3]), FILL, WRAP, 6); }
            return b;
        }, true, new Object[]{"Done", null});
    }
    protected final void addSwitch(LinearLayout to, String title, String about, boolean on, Consumer<Boolean> set) {
        LinearLayout r = stack(true), words = stack(false); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(0, px(low() ? 5 : 10), 0, px(low() ? 1 : 6));
        TextView t = Key.text(this, title, low() ? 18 : 20, true, Key.DARK); t.setGravity(Gravity.START); words.addView(t); if (about != null) { TextView a = Key.text(this, about, low() ? 15 : 16, false, Key.DARK); a.setGravity(Gravity.START); words.addView(a); }
        LinearLayout.LayoutParams w = new LinearLayout.LayoutParams(0, WRAP, 1); w.rightMargin = px(16); r.addView(words, w);
        Key k = new Key(this, on ? Key.Style.GREEN : Key.Style.TAN, low() ? 46 : 56, 14, 6).label(on ? "On" : "Off", 19).tap(() -> { set.accept(!on); save.save(); rebuild(); }); k.setContentDescription(title + (on ? " on" : " off")); r.addView(k, new LinearLayout.LayoutParams(px(84), WRAP)); to.addView(r);
        View line = new View(this); line.setBackgroundColor(0xFFD9CCB0); to.addView(line, new LinearLayout.LayoutParams(FILL, px(1)));
    }

    // ---------- system ----------
    @Override public void onBackPressed() {
        if (dialog != null) { boolean leave = locked; close(); if (leave) home(); } else if (game != null) home(); else super.onBackPressed();
    }
    /** The status and navigation bars stay in view, with the table's colour behind them. Their icons turn dark on the light table. */
    private void bars() {
        int f = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (save.look.equals("light") && veil.getVisibility() != View.VISIBLE) f |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        View d = getWindow().getDecorView(); if (d.getSystemUiVisibility() != f) d.setSystemUiVisibility(f);
    }
    @Override protected void onDestroy() { later.removeCallbacksAndMessages(null); sound.close(); super.onDestroy(); }
}

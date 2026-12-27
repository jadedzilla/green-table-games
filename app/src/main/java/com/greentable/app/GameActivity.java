package com.greentable.app;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * What the games have in common: the home screen, the frame around the table and the pause menu. G
 * is a game in progress.
 */
public abstract class GameActivity<G> extends Screen {
    // ---------- what each game provides ----------
    protected abstract Art.Logo logo();

    /** Loose pieces along the bottom of the home screen, and the row of samples under the logo. */
    protected abstract View heap();

    protected abstract View samples();

    /** The main button's two lines. */
    protected abstract String[] mainButton();

    /** An extra row under the main button, or null. */
    protected View homeRow() {
        return null;
    }

    /** "puzzle" or "deal", and "board" or "deal". */
    protected abstract String dailyName();

    protected abstract String thing();

    protected abstract boolean dailyStarted();

    /** What to say under a daily game in progress, or null. */
    protected String dailyNote() {
        return null;
    }

    protected abstract String wins();

    /** Opens the current game, or a new one if there is none or again is set. */
    protected abstract void start(boolean daily, boolean again);

    protected abstract boolean isDaily(G g);

    protected abstract String title(G g);

    protected abstract String left(G g);

    protected abstract boolean canUndo(G g);

    /**
     * The table for this game. Its area is stage; rack is spare room beside it, used when hasRack()
     * says so.
     */
    protected abstract View table(G g, View stage, View rack);

    protected boolean hasRack() {
        return false;
    }

    protected abstract void undo();

    protected abstract void hint();

    /** Whether this game offers hints. */
    protected boolean hasHint(G g) {
        return true;
    }

    /** The third button under the table. */
    protected abstract Key tool();

    protected abstract void howTo();

    protected Object[][] menuExtras() {
        return new Object[0][];
    }

    // ---------- shared state ----------
    /** The most room the menu takes up on a wide home screen, in dp. */
    static final int MENU = 560;

    private final Handler later = new Handler(Looper.getMainLooper());
    private Store save;
    private G game;
    private TextView left, toast;
    private Key undo;
    private Runnable hide;

    /** Set while the game waits for something, so taps on the table do nothing. */
    public boolean busy;

    protected final G game() {
        return game;
    }

    // ---------- home ----------
    protected final void home() {
        game = null;
        busy = false;
        clear(.3f);
        View heap = heap();
        screen.addView(heap);
        LinearLayout p = stack(false);
        p.setPadding(leftEdge, top + px(vh(wide() ? 3 : 6)), right, 0);
        screen.addView(p);
        double tall =
                low()
                        ? vh(26)
                        : wide()
                                ? Math.min(vh(27), 230)
                                : narrow()
                                        ? Math.min(vh(21), vw(42))
                                        : Math.min(Math.min(vh(20), vw(34)), 210);
        Art.Logo logo = logo();
        double letters = Math.min(vw(90), 640) * Math.min(1, logo.width / 720);
        add(
                p,
                logo,
                px(letters),
                px(tall),
                0); // short names get letters about as large as the long ones

        if (!low()) {
            int k = save.streakNow();
            TextView s = onTable(k > 1 ? k + " days in a row" : wins(), 20, false);
            s.setMinHeight(px(28));
            add(p, s, WRAP, WRAP, wide() ? 8 : narrow() ? 10 : 12);
        }
        boolean fan = !wide() && !narrow() && !low();
        if (fan) {
            double m = Math.min(vw(100), vh(100));
            add(p, samples(), px(Math.min(m * .74, 520)), px(Math.min(m * .26, 190)), vh(2.5));
        }
        int min = low() ? 46 : 56, pad = low() ? 5 : 12, note = low() ? 15 : 17;
        double gap = (low() ? 10 : wide() ? 14 : 18) - 4;
        boolean on = dailyStarted();
        String[] main = mainButton();
        LinearLayout menu = stack(false);
        String part = on ? dailyNote() : null;
        add(
                menu,
                new Key(this, Key.Style.RED, low() ? 54 : 82, 22, low() ? 6 : 12)
                        .label(main[0], low() ? 22 : 27)
                        .small(main[1], note)
                        .tap(
                                () -> {
                                    start(false, false);
                                    if (!save.seen) {
                                        save.seen = true;
                                        save.save();
                                        howTo();
                                    }
                                }),
                FILL,
                WRAP,
                0);
        View row = homeRow();
        if (row != null) add(menu, row, FILL, WRAP, gap);
        add(
                menu,
                new Key(this, Key.Style.PAPER, min, 22, pad)
                        .label((on ? "Continue daily " : "Daily ") + dailyName(), 19)
                        .small(
                                part != null
                                        ? part
                                        : save.lastDaily.equals(Store.day(0))
                                                ? "Finished today. Play it again"
                                                : "A new one every day",
                                note)
                        .tap(() -> start(true, false)),
                FILL,
                WRAP,
                gap);
        Key
                help =
                        new Key(this, Key.Style.PAPER, min, 4, pad)
                                .label("How to play", 19)
                                .tap(this::howTo),
                set =
                        new Key(this, Key.Style.PAPER, min, 4, pad)
                                .label("Settings", 19)
                                .tap(this::settings);
        if (!suite()) add(menu, across(14, help, set), FILL, WRAP, gap);
        else {
            Key all =
                    new Key(this, Key.Style.PAPER, min, 4, pad)
                            .label("All games", 19)
                            .tap(this::menu);
            if (narrow()) {
                add(menu, across(14, help, set), FILL, WRAP, gap);
                add(menu, all, FILL, WRAP, gap);
            } else add(menu, across(14, all, help, set), FILL, WRAP, gap);
        }
        double across = Math.min(wide() ? MENU : 400, vw(86));
        add(p, menu, px(across), WRAP, low() ? 8 : vh(fan ? 3 : wide() ? 1.5 : 2.5));
        if (!wide()) { // a long menu moves up to stay clear of the heap, into the room at the logo
            int all = View.MeasureSpec.makeMeasureSpec(root.getWidth(), View.MeasureSpec.EXACTLY);
            p.measure(all, View.MeasureSpec.UNSPECIFIED);
            int over = p.getMeasuredHeight() + px(16) - heapTop(px(across));
            int up = Math.max(0, Math.min(over, px(tall - letters * 262 / logo.width)));
            logo.getLayoutParams().height -= up;
            up = Math.max(0, Math.min(over - up, px(vh(4))));
            p.setPadding(leftEdge, p.getPaddingTop() - up, right, 0);
        }
        carve();
        if (arriving("home")) {
            int n = 0;
            for (int i = 0; i < p.getChildCount(); i++)
                if (p.getChildAt(i) != menu) enter(p.getChildAt(i), 40 * n++, 240, 1, 12);
            for (int i = 0; i < menu.getChildCount(); i++)
                enter(menu.getChildAt(i), 40 * n++, 240, 1, 12);
            enter(heap, 0, 360, 1, 36);
        }
    }

    protected interface Piece {
        Bitmap draw(int kind, float w);
    }

    protected static Paint smooth() {
        return new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    }

    /** Pictures of these kinds of piece, worked on side by side. */
    private static Bitmap[] draw(Piece piece, float w, int... kinds) {
        return Arrays.stream(kinds)
                .parallel()
                .mapToObj(k -> piece.draw(k, w))
                .toArray(Bitmap[]::new);
    }

    /**
     * A few pieces side by side, tilted like a hand of cards. tall: their height as a share of
     * their width.
     */
    protected final View fan(String name, float tall, Piece piece, int... kinds) {
        return new Art.Picture(
                this,
                "fan" + name + Arrays.toString(kinds),
                (c, w, h) -> {
                    int n = kinds.length;
                    // the space above the tiles, and the larger one below for their thickness and
                    // shadow
                    float e = (n - 1) / 2f * .09f, above = .05f + e, below = .34f + e;
                    float pw = Math.min(h / (tall + above + below), w / (n * 1.14f + .5f));
                    int pad = Block.pad(pw);
                    Paint p = smooth();
                    Bitmap[] pics = draw(piece, pw, kinds);
                    for (int i = 0; i < n; i++) {
                        float u = i - (n - 1) / 2f;
                        c.save();
                        c.translate(
                                w / 2f - pw * .05f + u * pw * 1.14f,
                                h / 2f
                                        + pw * (above - below) / 2
                                        + (Math.abs(u) - (n - 1) / 4f) * pw * .08f);
                        c.rotate((float) Math.toDegrees(u * .07));
                        c.drawBitmap(pics[i], -pw / 2 - pad, -pw * tall / 2 - pad, p);
                        c.restore();
                    }
                });
    }

    /**
     * Loose pieces for the bottom of the home screen. The lowest row runs off the screen on
     * purpose. nested: each row lies in the gaps of the one below; across: how many fit side by
     * side on a wide and a tall screen; rows: how much of the usual height to fill; seed: which way
     * they happen to lie.
     */
    private float heapPiece, heapTall, heapStep, heapRows;

    private static final float[] CUTS = {.92f, .74f, .62f, .7f};

    private float columns(int w, float pw, int h, int i, float rows) {
        return (float) Math.ceil(Art.heapHigh(i, pw, w, h, dp, CUTS) * rows);
    }

    /** Where the heap begins in the middle of the screen, over this width. */
    private int heapTop(int wide) {
        if (heapPiece == 0) return Integer.MAX_VALUE; // the card games have a heap of their own
        int w = root.getWidth(), h = root.getHeight();
        float high = 0;
        for (int i = 0; i * heapPiece < w; i++)
            if ((i + 1) * heapPiece > (w - wide) / 2f && i * heapPiece < (w + wide) / 2f)
                high = Math.max(high, Math.min(4, columns(w, heapPiece, h, i, heapRows)));
        return (int) (h - heapStep * (high - 1) - heapPiece * heapTall * .92f);
    }

    protected final View heap(
            String name,
            float tall,
            boolean nested,
            float wide,
            float high,
            float rows,
            int kinds,
            float turn,
            int seed,
            Piece piece) {
        float room = root.getWidth();
        heapPiece = room / (room > root.getHeight() ? wide : high);
        heapTall = tall;
        heapStep = heapPiece * tall * (nested ? .9f : 1.01f);
        heapRows = rows;
        return new Art.Picture(
                this,
                "heap" + name,
                (c, w, h) -> {
                    float pw = w / (w > h ? wide : high), s = pw * .95f;
                    int cols = (int) Math.ceil(w / pw) + 1, pad = Block.pad(s);
                    DoubleSupplier r = Chance.rng(seed);
                    List<Integer> bag = new ArrayList<>();
                    for (int i = 0; i < kinds; i++) bag.add(i);
                    Chance.mix(bag, r);
                    Bitmap[] pics = draw(piece, s, bag.stream().mapToInt(k -> k).toArray());
                    Paint p = smooth();
                    int n = 0;
                    for (int j = 0; j < 4; j++)
                        for (int i = 0; i < cols; i++)
                            if (columns(w, pw, h, i, rows) > j) {
                                c.save();
                                c.translate(
                                        (i + .5f) * pw - pw * (nested ? .5f : .1f) * (j % 2),
                                        h
                                                - .42f * pw * tall
                                                - pw * tall * (nested ? .9f : 1.01f) * j);
                                c.rotate((float) Math.toDegrees((r.getAsDouble() - .5) * turn));
                                c.drawBitmap(
                                        pics[n++ % kinds], -s / 2 - pad, -s * tall / 2 - pad, p);
                                c.restore();
                            }
                });
    }

    // ---------- the table ----------
    /** Shows this game's table. */
    protected final void open(G g) {
        game = g;
        busy = false;
        table();
    }

    private void table() {
        clear(.45f);
        boolean wide = wide();
        FrameLayout stage = new FrameLayout(this);
        View rack = new View(this);
        if (wooden())
            screen.addView(
                    !wide && hasRack() ? inlay(stage, rack) : inlay(stage),
                    new FrameLayout.LayoutParams(FILL, FILL));
        View table = table(game, stage, rack);
        screen.addView(table, new FrameLayout.LayoutParams(FILL, FILL));
        toast = Key.text(this, "", 18, true, Key.DARK);
        toast.setBackground(card(Key.PAPER, 22, 2.5));
        toast.setPadding(px(22), px(10), px(22), px(10));
        toast.setAlpha(0);
        FrameLayout.LayoutParams tp =
                new FrameLayout.LayoutParams(
                        WRAP, WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        tp.setMargins(px(12), 0, px(12), px(14));
        stage.addView(toast, tp);

        TextView name = onTable(title(game), 22, true);
        left = onTable("", low() ? 15 : 17, false);
        LinearLayout title = stack(false);
        title.setGravity(Gravity.CENTER);
        title.addView(name, new LinearLayout.LayoutParams(FILL, WRAP));
        title.addView(left, new LinearLayout.LayoutParams(FILL, WRAP));
        Key back = new Key(this, Key.Style.PAPER, 56, 0, 0).icon(Art.Icon.HOME).tap(this::home),
                menu =
                        new Key(this, Key.Style.PAPER, 56, 0, 0)
                                .icon(Art.Icon.MENU)
                                .tap(this::paused);
        back.setContentDescription("Home");
        menu.setContentDescription("Game menu");
        LinearLayout bar = stack(true);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int sq = px(56);
        bar.addView(back, new LinearLayout.LayoutParams(sq, WRAP));
        bar.addView(
                wide ? new View(this) : title,
                new LinearLayout.LayoutParams(0, wide ? 1 : WRAP, 1));
        bar.addView(menu, new LinearLayout.LayoutParams(sq, WRAP));

        undo = tool(Art.Icon.UNDO, "Undo", this::undo);
        Key third = tool();
        Key[] keys =
                hasHint(game)
                        ? new Key[] {undo, tool(Art.Icon.HINT, "Hint", this::hint), third}
                        : new Key[] {undo, third};
        LinearLayout all = stack(wide);
        all.setPadding(leftEdge, top, right, bottom);
        if (wide) {
            all.addView(stage, new LinearLayout.LayoutParams(0, FILL, 1));
            LinearLayout side = stack(false);
            side.setPadding(0, px(low() ? 8 : 16), px(16), px(low() ? 4 : 16));
            add(side, bar, FILL, WRAP, 0);
            add(side, title, FILL, WRAP, low() ? 0 : 6);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(FILL, 0, 1);
            rp.setMargins(0, px(low() ? 4 : 10), 0, 0);
            side.addView(rack, rp);
            for (Key k : keys) add(side, k, FILL, WRAP, low() ? 4 : 10);
            all.addView(side, new LinearLayout.LayoutParams(px(low() ? 172 : 200), FILL));
        } else {
            bar.setPadding(px(16), px(12), px(16), px(8));
            all.addView(bar, new LinearLayout.LayoutParams(FILL, WRAP));
            all.addView(stage, new LinearLayout.LayoutParams(FILL, 0, 1));
            if (hasRack()) {
                LinearLayout.LayoutParams rp =
                        new LinearLayout.LayoutParams(
                                FILL, px(Math.max(56, Math.min(vh(10), 140))));
                rp.setMargins(px(14), 0, px(14), 0);
                all.addView(rack, rp);
            }
            LinearLayout tools = across(narrow() ? 8 : 16, keys);
            double side = narrow() ? 8 : 14;
            add(
                    all,
                    tools,
                    px(Math.min(662, (root.getWidth() - leftEdge - right) / dp - 2 * side)),
                    WRAP,
                    narrow() ? 8 : 10);
            ((LinearLayout.LayoutParams) tools.getLayoutParams()).bottomMargin =
                    px(narrow() ? 4 : 16);
        }
        if (wooden()) {
            int m = px(narrow() || low() ? 8 : 14);
            ((LinearLayout.LayoutParams) stage.getLayoutParams())
                    .setMargins(m, wide ? m : 0, m, wide ? m : 0);
            if (!wide && hasRack())
                ((LinearLayout.LayoutParams) rack.getLayoutParams())
                        .setMargins(px(14) + m, 0, px(14) + m, 0);
        } // room for the edge of the felt
        screen.addView(all);
        carve();
        status();
        if (arriving(game)) {
            enter(table, 0, 200, 1, 0);
            enter(all, 0, 200, 1, 0);
        }
    }

    protected final Key tool(Art.Icon i, String name, Runnable r) {
        boolean flat = low() || !wide() && !narrow();
        Key k =
                new Key(
                                this,
                                Key.Style.PAPER,
                                (float) (low() ? 50 : wide() ? Math.min(84, vh(17)) : 68),
                                low() ? 2 : 6,
                                low() ? 2 : 6)
                        .icon(i)
                        .label(name, !flat && !wide() ? 16 : 19)
                        .tap(r);
        if (flat) k.setOrientation(LinearLayout.HORIZONTAL);
        k.gap(k.title, !flat ? 0 : low() ? 8 : 10, flat ? 0 : wide() ? 4 : 2);
        return k;
    }

    /** Brings the text and buttons around the table up to date. */
    protected void status() {
        left.setText(left(game));
        undo.able(canUndo(game));
    }

    /** Saves the game and brings the screen up to date after a move. */
    public final void moved() {
        save.save();
        status();
    }

    /**
     * Shows a short message at the foot of the table for as long as it takes to read. Timed apart
     * from the fading, which Android skips when animations are turned off.
     */
    public final void toast(String s) {
        TextView t = toast;
        t.setText(s);
        t.animate().alpha(1).setDuration(200);
        later.removeCallbacks(hide);
        later.postDelayed(
                hide = () -> t.animate().alpha(0).setDuration(200), 2000 + 35 * s.length());
    }

    /** Does this after a moment, unless the player has left this game by then. */
    protected final void soon(int ms, Runnable r) {
        G g = game;
        later.postDelayed(
                () -> {
                    if (game == g) r.run();
                },
                ms);
    }

    private void paused() {
        List<Object[]> b = new ArrayList<>();
        b.add(new Object[] {"Keep playing", null});
        b.add(
                new Object[] {
                    "Restart this " + thing(), (Runnable) () -> start(isDaily(game), true)
                });
        b.addAll(Arrays.asList(menuExtras()));
        b.add(new Object[] {"Settings", (Runnable) this::settings});
        b.add(new Object[] {"How to play", (Runnable) this::howTo});
        show(false, null, "Paused", new String[0], null, true, b.toArray(new Object[0][]));
    }

    // ---------- system ----------
    /**
     * Back to the menu of all the games. Each game is a task of its own there, as it can be opened
     * from its own icon too.
     */
    private void menu() {
        startActivity(new Intent().setClassName(this, getPackageName() + ".MainActivity"));
        finishAndRemoveTask();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
    }

    /** Back goes to the menu if the game was opened there, and otherwise leaves. */
    @Override
    protected void exit() {
        if (suite() && !getIntent().hasCategory(Intent.CATEGORY_LAUNCHER)) menu();
        else super.exit();
    }

    @Override
    protected final Store settle() {
        return save = store();
    }

    protected abstract Store store();

    @Override
    protected final void draw() {
        if (game == null) home();
        else table();
    }

    @Override
    protected final void leave() {
        home();
    }

    @Override
    protected final boolean inside() {
        return game != null;
    }

    @Override
    protected void onDestroy() {
        later.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}

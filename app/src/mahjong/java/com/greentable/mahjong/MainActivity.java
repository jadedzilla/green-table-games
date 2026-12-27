package com.greentable.mahjong;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.greentable.app.Art;
import com.greentable.app.GameActivity;
import com.greentable.app.Key;
import com.greentable.app.Sound;
import com.greentable.app.Store;

import java.util.ArrayList;
import java.util.List;

/**
 * Green Table Mahjong. Keep this name and the save file's name: updates rely on them to find
 * shortcuts and saved games.
 */
public final class MainActivity extends GameActivity<Save.Game> {
    private Save save;
    private Table board;

    @Override
    protected Store store() {
        return save = new Save(getSharedPreferences("game", MODE_PRIVATE));
    }

    // ---------- home ----------
    @Override
    protected Art.Logo logo() {
        return new Art.Logo(
                this,
                "mahjong",
                811.9f,
                new int[] {0xFF43CF72, 0xFF23954A, 0xFF0A3D1D},
                g -> { // the O is a dot tile
                    Canvas c = g.c;
                    c.translate(117.7f, -57.5f);
                    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(9.4f);
                    p.setColor(0xFF14803C);
                    c.drawCircle(0, 0, 47.5f, p);
                    for (int i = 0; i < 10; i++) {
                        c.save();
                        c.rotate(i * 36);
                        g.oval(0, -31.3, 5.3, 8.4, 0xFF1F3F94);
                        c.restore();
                    }
                    g.dot(0, 0, 15.6, 0xFFD3221F);
                });
    }

    @Override
    protected View samples() {
        return fan(31, 0, 34, 9, 32);
    }

    private View fan(int... faces) {
        boolean corner = save.corner;
        return fan("" + corner, 4 / 3f, (f, w) -> TileArt.tile(f, w, corner), faces);
    }

    @Override
    protected View heap() {
        boolean corner = save.corner;
        return heap(
                "" + corner,
                4 / 3f,
                false,
                13,
                7.2f,
                1,
                Rules.FACES,
                .1f,
                8,
                (f, w) -> TileArt.tile(f, w, corner));
    }

    @Override
    protected String[] mainButton() {
        int n = save.level();
        Save.Game g = save.now(false);
        boolean on = g != null && g.key.equals("" + n) && !g.undo.isEmpty();
        return new String[] {(on ? "Continue level " : "Play level ") + n, board(n)};
    }

    /** What a level looks like, in a word or two. */
    private String board(int level) {
        if (!save.slide) return Rules.NAMES[Rules.layoutFor(level, save.hard)];
        int[] z = Slide.sizeFor(level, save.hard);
        return z[0] * z[1] + " tiles";
    }

    @Override
    protected View homeRow() {
        View[] hard = new View[Rules.HARD.length];
        for (int i = 0; i < hard.length; i++) {
            int h = i;
            hard[i] =
                    choice(
                            Rules.HARD[i],
                            null,
                            save.hard == i,
                            Key.Style.PAPER,
                            () -> way(save.slide, h));
        }
        LinearLayout both = stack(false);
        add(
                both,
                across(
                        14,
                        choice(
                                "Classic",
                                "Stacked tiles",
                                !save.slide,
                                Key.Style.PAPER,
                                () -> way(false, save.hard)),
                        choice(
                                "Slide",
                                "Flat board",
                                save.slide,
                                Key.Style.PAPER,
                                () -> way(true, save.hard))),
                FILL,
                WRAP,
                0);
        add(both, across(14, hard), FILL, WRAP, 12);
        return both;
    }

    /** Chooses a way of playing. Each has its own levels, and keeps its own game. */
    private void way(boolean slide, int hard) {
        save.slide = slide;
        save.hard = hard;
        save.save();
        home();
    }

    @Override
    protected String dailyName() {
        return "puzzle";
    }

    @Override
    protected String thing() {
        return "board";
    }

    @Override
    protected boolean dailyStarted() {
        Save.Game g = save.now(true);
        return g != null && g.key.equals(Store.day(0)) && !g.undo.isEmpty();
    }

    @Override
    protected String wins() {
        return save.pairs > 0 ? save.pairs + " pairs matched so far" : "";
    }

    // ---------- playing ----------
    @Override
    protected void start(boolean daily, boolean again) {
        Save.Game old = save.now(daily), g = save.open(daily, again, tall());
        save.save();
        open(g);
        if (g != old) board.dealt();
        board.check();
    }

    @Override
    protected boolean isDaily(Save.Game g) {
        return g.daily();
    }

    @Override
    protected String title(Save.Game g) {
        return g.name;
    }

    @Override
    protected String left(Save.Game g) {
        return g.left() + " tiles left";
    }

    @Override
    protected boolean canUndo(Save.Game g) {
        return !g.undo.isEmpty();
    }

    /** The board fills the stage itself, so there is nothing to put underneath. */
    @Override
    protected View table(Save.Game g, View stage, View rack) {
        board = g.slide() ? new SlideView(this, save, g) : new BoardView(this, save, g);
        ((FrameLayout) stage)
                .addView(
                        board,
                        new FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT));
        return new View(this);
    }

    @Override
    protected void undo() {
        board.undo();
    }

    @Override
    protected void hint() {
        board.hint();
    }

    @Override
    protected Key tool() {
        return tool(Art.Icon.SHUFFLE, "Shuffle", this::shuffle);
    }

    private void shuffle() {
        if (board.shuffle()) toast("Shuffled");
    }

    void stuck() {
        soon(
                700,
                () -> {
                    busy = false;
                    List<Object[]> b = new ArrayList<>();
                    b.add(new Object[] {"Shuffle and keep going", (Runnable) this::shuffle});
                    if (canUndo(game()))
                        b.add(new Object[] {"Undo last move", (Runnable) this::undo});
                    show(
                            true,
                            null,
                            "No pairs left",
                            new String[] {
                                (game().slide()
                                                ? "No tile can reach a match right now."
                                                : "No open tiles match right now.")
                                        + " Shuffle the tiles that are left, or step back and try"
                                        + " another pair."
                            },
                            null,
                            true,
                            b.toArray(new Object[0][]));
                });
    }

    void won() {
        Save.Game g = game();
        if (g.daily()) save.dailyWon(g.key);
        else save.level(save.level() + 1);
        save.now(g.daily(), null);
        moved();
        int next = save.level();
        int[] art = g.tiles.stream().mapToInt(t -> t.face).distinct().limit(3).toArray();
        soon(
                750,
                () -> {
                    play(Sound.WIN);
                    show(
                            true,
                            fan(art),
                            g.daily() ? "Daily puzzle done" : g.name + " cleared",
                            new String[] {
                                g.daily() ? save.comeBack("board") : "Next up: " + board(next) + "."
                            },
                            null,
                            true,
                            new Object[] {
                                "Play level " + next, (Runnable) () -> start(false, false)
                            },
                            new Object[] {"Home", (Runnable) this::home});
                });
    }

    // ---------- help and settings ----------
    @Override
    protected void howTo() {
        String[] text =
                save.slide
                        ? new String[] {
                            "Slide a tile along its row or column, pushing the others into the"
                                + " gaps. Line it up with a tile that has the same picture, with"
                                + " nothing between them, and let go to clear both. The tiles it"
                                + " pushes don't match. If your tile has no match, they all slide"
                                + " back.",
                            "When two tiles with the same picture already face each other, just tap"
                                    + " one."
                        }
                        : new String[] {
                            "Tap two tiles with the same picture to clear them. A tile can be"
                                    + " played when nothing sits on top of it and its left or right"
                                    + " side is open.",
                            "Clear every tile to finish the board."
                        };
        show(
                false,
                fan(34, 34),
                "How to play",
                new String[] {
                    text[0],
                    text[1],
                    "Easy has fewer tiles and more that look the same. Expert has the largest"
                            + " boards. Hints, undos and shuffles are free and never run out."
                },
                null,
                true,
                new Object[] {"Got it", null});
    }

    @Override
    protected void addSwitches(LinearLayout to) {
        addSwitch(
                to,
                "Shade blocked tiles",
                "In Classic, tiles you can play stay bright",
                save.dim,
                v -> save.dim = v);
        addSwitch(
                to,
                "Numbers on tiles",
                "Adds a small number or letter in the corner",
                save.corner,
                v -> save.corner = v);
    }
}

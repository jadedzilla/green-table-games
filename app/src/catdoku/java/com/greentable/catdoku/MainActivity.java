package com.greentable.catdoku;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.greentable.app.Art;
import com.greentable.app.GameActivity;
import com.greentable.app.Key;
import com.greentable.app.Pen;
import com.greentable.app.Sound;
import com.greentable.app.Store;

/**
 * Green Table Catdoku. Keep this name and the save file's name: updates rely on them to find
 * shortcuts and saved games.
 */
public final class MainActivity extends GameActivity<Save.Game> {
    private Save save;
    private BoardView board;

    @Override
    protected Store store() {
        return save = new Save(getSharedPreferences("catdoku", MODE_PRIVATE));
    }

    // ---------- home ----------
    @Override
    protected Art.Logo logo() {
        return new Art.Logo(
                this,
                "catdoku",
                775.1f,
                new int[] {0xFFFF9AC9, 0xFFD64A92, 0xFF571039},
                g -> { // the O is a cat
                    g.fill(Pen.outline("catdoku-ears"), 0xFFF59AB8);
                    g.fill(Pen.outline("catdoku-eyes"), Pen.INK);
                    g.fill(Pen.outline("catdoku-shine"), 0xFFFFFFFE);
                    g.fill(Pen.outline("catdoku-nose"), 0xFFE8557F);
                    g.line(Pen.outline("catdoku-mouth"), Pen.INK, 4.5f);
                });
    }

    private View fan(int... colors) {
        return fan("", 1, CatArt::tile, colors);
    }

    @Override
    protected View samples() {
        return fan(5, 2, 8, 6);
    }

    @Override
    protected View heap() {
        return heap("", 1, true, 13, 7, 1, CatArt.KINDS, .1f, 6, CatArt::tile);
    }

    private static boolean begun(Save.Game g, String key) {
        return g != null && g.key.equals(key) && !g.blank();
    }

    @Override
    protected String[] mainButton() {
        int n = Rules.size(save.level);
        return new String[] {
            (begun(save.levelGame, "" + save.level) ? "Continue level " : "Play level ")
                    + save.level,
            n + " by " + n + " squares"
        };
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
        return begun(save.dailyGame, Store.day(0));
    }

    @Override
    protected String wins() {
        return save.cats > 0 ? save.cats + " cats found so far" : "";
    }

    // ---------- playing ----------
    @Override
    protected void start(boolean daily, boolean again) {
        Save.Game g = save.open(daily, again);
        save.save();
        open(g);
    }

    @Override
    protected boolean isDaily(Save.Game g) {
        return g.daily;
    }

    @Override
    protected String title(Save.Game g) {
        return g.daily ? "Daily Puzzle" : "Level " + g.key;
    }

    @Override
    protected String left(Save.Game g) {
        return g.found() + " of " + g.size + " cats";
    }

    @Override
    protected boolean canUndo(Save.Game g) {
        return !g.undo.isEmpty() && !busy;
    }

    @Override
    protected View table(Save.Game g, View stage, View rack) {
        board = new BoardView(this, save, g);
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
        return tool(Art.Icon.CANCEL, "Clear", () -> board.wipe());
    }

    void won() {
        Save.Game g = game();
        busy = true;
        save.cats += g.size;
        if (g.daily) {
            save.dailyWon(g.key);
            save.dailyGame = null;
        } else {
            save.level++;
            save.levelGame = null;
        }
        moved();
        int n = Rules.size(save.level);
        soon(
                1300,
                () -> {
                    play(Sound.WIN);
                    show(
                            true,
                            fan(
                                    g.board.color[g.board.cats[0]],
                                    g.board.color[g.size + g.board.cats[1]],
                                    g.board.color[2 * g.size + g.board.cats[2]]),
                            g.daily ? "Daily puzzle done" : "Level " + g.key + " done",
                            new String[] {
                                g.daily
                                        ? save.comeBack("puzzle")
                                        : "Every cat has found its place. Next up: "
                                                + n
                                                + " by "
                                                + n
                                                + " squares."
                            },
                            null,
                            true,
                            new Object[] {
                                "Play level " + save.level, (Runnable) () -> start(false, false)
                            },
                            new Object[] {"Home", (Runnable) this::home});
                });
    }

    // ---------- help and settings ----------
    @Override
    protected void howTo() {
        show(
                false,
                fan(5, 1, 7),
                "How to play",
                new String[] {
                    "Place the cats so that there is one in every row, one in every column and one"
                        + " in every color. Cats never touch, not even at the corners.",
                    "Tap a square to cross it out, and tap again for a cat. Slide over squares to"
                        + " cross out several.",
                    "No guessing is needed. A hint shows the next step and why; press Hint again to"
                        + " have it filled in."
                },
                null,
                true,
                new Object[] {"Got it", null});
    }

    @Override
    protected void addSwitches(LinearLayout to) {
        addSwitch(
                to,
                "Point out clashes",
                "Marks cats that break a rule together",
                save.dim,
                v -> save.dim = v);
        addSwitch(
                to,
                "Cross out for me",
                "Placing a cat crosses out the squares it rules out",
                save.auto,
                v -> save.auto = v);
    }
}

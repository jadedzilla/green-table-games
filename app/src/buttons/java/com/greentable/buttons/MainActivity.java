package com.greentable.buttons;

import android.view.View;
import android.widget.LinearLayout;

import com.greentable.app.Art;
import com.greentable.app.GameActivity;
import com.greentable.app.Key;
import com.greentable.app.Pen;
import com.greentable.app.Sound;
import com.greentable.app.Store;

/**
 * Green Table Buttons. Keep this name and the save file's name: updates rely on them to find
 * shortcuts and saved games.
 */
public final class MainActivity extends GameActivity<Save.Game> {
    private static final int MORE = 5;
    private Save save;
    private BoardView board;

    @Override
    protected Store store() {
        return save = new Save(getSharedPreferences("buttons", MODE_PRIVATE));
    }

    // ---------- home ----------
    @Override
    protected Art.Logo logo() {
        return new Art.Logo(
                this,
                "buttons",
                737.9f,
                new int[] {0xFFFFE066, 0xFFD9A514, 0xFF5C4203},
                g -> { // the O is a button
                    g.line(Pen.outline("buttons-ring"), 0xFFB9281B, 6);
                    g.fill(Pen.outline("buttons-holes"), Pen.INK);
                });
    }

    private View fan(int... kinds) {
        return fan("", 1, ButtonArt::piece, kinds);
    }

    @Override
    protected View samples() {
        return fan(0, 3, 1, 4);
    }

    @Override
    protected View heap() {
        return heap("", 1, true, 13, 7, 1, Rules.KINDS, .5f, 6, ButtonArt::piece);
    }

    private boolean begun(Save.Game g, String key) {
        return g != null && g.key.equals(key) && g.played && !g.board.won();
    }

    @Override
    protected String[] mainButton() {
        return new String[] {
            (begun(save.levelGame, "" + save.level) ? "Continue level " : "Play level ")
                    + save.level,
            "Line up three to sew a quilt"
        };
    }

    @Override
    protected String dailyName() {
        return "quilt";
    }

    @Override
    protected String thing() {
        return "quilt";
    }

    @Override
    protected boolean dailyStarted() {
        return begun(save.dailyGame, Store.day(0));
    }

    @Override
    protected String wins() {
        int n = save.quilts;
        return n > 0 ? n + (n == 1 ? " quilt" : " quilts") + " finished so far" : "";
    }

    // ---------- playing ----------
    @Override
    protected void start(boolean daily, boolean again) {
        Save.Game g = save.open(daily, again);
        save.save();
        open(g);
        if (g.lost(save.count)) soon(400, this::lost);
    }

    @Override
    protected boolean isDaily(Save.Game g) {
        return g.daily;
    }

    @Override
    protected String title(Save.Game g) {
        return g.daily ? "Daily Quilt" : "Level " + g.key;
    }

    @Override
    protected String left(Save.Game g) {
        return Rules.sews(g.quilt) ? "Sew every gray square" : "Collect the buttons";
    }

    @Override
    protected boolean canUndo(Save.Game g) {
        return !g.undo.isEmpty() && !busy;
    }

    @Override
    protected View table(Save.Game g, View stage, View rack) {
        board = new BoardView(this, save, g, stage);
        return board;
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
        return tool(Art.Icon.SHUFFLE, "Mix", () -> board.mix());
    }

    /** A move has been made, and takes this long to show. */
    void played(int ms) {
        Save.Game g = game();
        busy = true;
        boolean won = g.board.won();
        if (won) {
            save.quilts++;
            if (g.daily) {
                save.dailyWon(g.key);
                save.dailyGame = null;
            } else {
                save.level++;
                save.levelGame = null;
            }
        }
        moved();
        soon(
                ms,
                () -> {
                    if (won) won(g);
                    else {
                        busy = false;
                        status();
                        if (g.lost(save.count)) lost();
                    }
                });
    }

    private void won(Save.Game g) {
        soon(
                500,
                () -> {
                    play(Sound.WIN);
                    show(
                            true,
                            new Art.Picture(
                                    this,
                                    "quilt" + g.quilt,
                                    (c, w, h) -> ButtonArt.quilt(c, g.quilt, g.board, w, h)),
                            g.daily ? "Daily quilt done" : "Level " + g.key + " done",
                            new String[] {
                                g.daily ? save.comeBack("quilt") : "Your quilt is finished."
                            },
                            null,
                            true,
                            new Object[] {
                                "Play level " + save.level, (Runnable) () -> start(false, false)
                            },
                            new Object[] {"Home", (Runnable) this::home});
                });
    }

    private void lost() {
        Save.Game g = game();
        show(
                false,
                null,
                "Out of moves",
                new String[] {"That's no trouble. Take a few more, or start this quilt again."},
                null,
                true,
                new Object[] {
                    "Take " + MORE + " more moves",
                    (Runnable)
                            () -> {
                                g.board.moves += MORE;
                                moved();
                                board.invalidate();
                            }
                },
                new Object[] {"Start again", (Runnable) () -> start(g.daily, true)});
    }

    // ---------- help and settings ----------
    @Override
    protected void howTo() {
        show(
                false,
                fan(Rules.SCISSORS, Rules.PINS, Rules.MAGNET),
                "How to play",
                new String[] {
                    "Slide a button to change places with the one beside it. Three or more of a"
                            + " kind in a row come off, and sew the squares below them.",
                    "Four in a row leave scissors, which cut a whole row and column. An L or a T"
                        + " leaves a pincushion, which clears all around it. Five leave a magnet,"
                        + " which collects one kind of button. Tap them, or slide them.",
                    "Yarn comes off when a match is made beside it."
                },
                null,
                true,
                new Object[] {"Got it", null});
    }

    @Override
    protected void addSwitches(LinearLayout to) {
        addSwitch(
                to,
                "Count moves",
                "Turn off to play without a limit",
                save.count,
                v -> {
                    save.count = v;
                    if (board != null) board.invalidate();
                });
    }
}

package com.greentable.checkers;

import android.view.View;
import android.widget.LinearLayout;

import com.greentable.app.Art;
import com.greentable.versus.MatchActivity;
import com.greentable.versus.MatchSave;

import java.util.Arrays;

/**
 * Green Table Checkers. Keep this name and the save file's name: updates rely on them to find
 * shortcuts and saved games.
 */
public final class MainActivity extends MatchActivity<Rules.Game> {
    private Board board;

    @Override
    protected MatchSave<Rules.Game> load() {
        return new MatchSave<>(
                getSharedPreferences("checkers", MODE_PRIVATE), 2, true, 0, 0, Rules.Game::new);
    }

    @Override
    protected String name() {
        return "Checkers";
    }

    @Override
    protected Art.Logo logo() {
        return new Art.Logo(
                this, "checkers", 768.2f, new int[] {0xFFFFB24A, 0xFFD0730F, 0xFF4F2703}, g -> {});
    }

    private View fan(int... kinds) {
        return fan("", 1, Board::piece, kinds);
    }

    @Override
    protected View samples() {
        return fan(1, 0, 3, 0);
    }

    @Override
    protected View prize() {
        return fan(2, 3);
    }

    @Override
    protected View heap() {
        return heap("", 1, true, 13, 7, 1, 4, .3f, 6, Board::piece);
    }

    @Override
    protected void rows(LinearLayout to, boolean computer) {
        if (computer)
            row(
                    to,
                    "Who starts, with the red pieces",
                    Arrays.asList(
                            pick("You", save.option != 1, () -> save.option = 0),
                            pick("Computer", save.option == 1, () -> save.option = 1)));
    }

    @Override
    protected View table(Rules.Game g, View stage, View rack) {
        return board = new Board(this, g, save.extra, stage, rack);
    }

    @Override
    protected int make(int move) {
        return board.make(move) + 150;
    }

    @Override
    protected void refresh() {
        if (board != null) board.refresh();
    }

    @Override
    protected void undo() {
        super.undo();
        board.undone();
    }

    @Override
    protected void showHint(int move) {
        board.hint(move);
    }

    @Override
    protected String left(Rules.Game g) {
        return mine() && g.jumping() ? super.left(g) + ": you have to jump" : super.left(g);
    }

    @Override
    protected String result(Rules.Game g) {
        int w = g.winner;
        return w < 0
                ? "Neither side took a piece or moved a plain one for 40 turns each, so it's a"
                      + " draw."
                : g.points(1 - w) == 0
                        ? name(w) + " took every piece."
                        : says(name(1 - w), "have", "has") + " no moves left.";
    }

    @Override
    protected void howTo() {
        show(
                false,
                prize(),
                "How to play",
                new String[] {
                    "Pieces move one square forward, diagonally, on the dark squares. Tap a piece,"
                        + " then tap a dot, or drag it there.",
                    "Jump over a piece of the other color to take it. When you can jump you have"
                        + " to, and you keep jumping while there is more to take.",
                    "A piece that reaches the far side becomes a king, which can also move and jump"
                        + " backwards.",
                    "You win by taking every piece, or by leaving the other player with no moves."
                },
                null,
                true,
                new Object[] {"Got it", null});
    }

    @Override
    protected void addSwitches(LinearLayout to) {
        addSwitch(
                to, "Show moves", "Marks the pieces you can move", save.extra, v -> save.extra = v);
    }
}

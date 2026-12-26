package com.greentable.reversi;

import android.view.View;
import android.widget.LinearLayout;

import com.greentable.app.Art;
import com.greentable.versus.MatchActivity;
import com.greentable.versus.MatchSave;

import java.util.Arrays;

/**
 * Green Table Reversi. Keep this name and the save file's name: updates rely on them to find
 * shortcuts and saved games.
 */
public final class MainActivity extends MatchActivity<Rules.Game> {
    private Board board;

    @Override
    protected MatchSave<Rules.Game> load() {
        return new MatchSave<>(
                getSharedPreferences("reversi", MODE_PRIVATE), 2, true, 0, 0, Rules.Game::new);
    }

    @Override
    protected String name() {
        return "Reversi";
    }

    @Override
    protected Art.Logo logo() {
        return new Art.Logo(
                this, "reversi", 666.4f, new int[] {0xFF8A979E, 0xFF434F56, 0xFF12181B}, g -> {});
    }

    @Override
    protected View samples() {
        return fan("", 1, Board::disc, 0, 1, 0, 1);
    }

    @Override
    protected View prize() {
        return samples();
    }

    @Override
    protected View heap() {
        return heap("", 1, true, 13, 7, 1, 2, 0, 6, Board::disc);
    }

    @Override
    protected void rows(LinearLayout to, boolean computer) {
        if (computer)
            row(
                    to,
                    "Who starts, with the dark discs",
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
        Rules.Game g = game();
        int ms = board.make(move);
        if (!g.passed) return ms + 150;
        String who = name(1 - g.turn);
        then(
                ms + 100,
                () ->
                        toast(
                                says(
                                        who,
                                        "can't move, so it's "
                                                + name(g.turn).toLowerCase()
                                                + " again",
                                        "can't move, so "
                                                + (name(g.turn).equals("You")
                                                        ? "it's your turn again"
                                                        : name(g.turn) + " goes again"))));
        return ms + 1500;
    }

    @Override
    protected void refresh() {
        if (board != null) {
            board.clear();
            board.refresh();
        }
    }

    @Override
    protected void showHint(int move) {
        board.hint(move);
    }

    @Override
    protected String result(Rules.Game g) {
        return scores(g);
    }

    @Override
    protected void howTo() {
        show(
                false,
                samples(),
                "How to play",
                new String[] {
                    "Put a disc down so that a row of the other color is trapped between it and"
                        + " another of your discs. Rows can run across, down or diagonally.",
                    "Every trapped disc turns over and becomes yours. Each move has to turn over at"
                        + " least one.",
                    "If you can't move, the other player goes again. When nobody can move, whoever"
                        + " has the most discs wins.",
                    "Corners are worth having: a disc in a corner can never be turned over."
                },
                null,
                true,
                new Object[] {"Got it", null});
    }

    @Override
    protected void addSwitches(LinearLayout to) {
        addSwitch(
                to,
                "Show moves",
                "Marks the squares where you can play",
                save.extra,
                v -> save.extra = v);
    }
}

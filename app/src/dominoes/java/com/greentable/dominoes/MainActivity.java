package com.greentable.dominoes;

import android.view.View;
import android.widget.LinearLayout;

import com.greentable.app.Art;
import com.greentable.app.Key;
import com.greentable.app.Pen;
import com.greentable.app.Sound;
import com.greentable.versus.MatchActivity;
import com.greentable.versus.MatchSave;

import java.util.ArrayList;
import java.util.List;

/**
 * Green Table Dominoes. Keep this name and the save file's name: updates rely on them to find
 * shortcuts and saved games.
 */
public final class MainActivity extends MatchActivity<Rules.Game> {
    private static final String[] GOALS = {"One round", "50 points", "100 points"};
    private TableView table;
    private Key third;

    @Override
    protected MatchSave<Rules.Game> load() {
        return new MatchSave<>(
                getSharedPreferences("dominoes", MODE_PRIVATE), 4, false, 1, 1, Rules.Game::new);
    }

    @Override
    protected String name() {
        return "Dominoes";
    }

    @Override
    protected Art.Logo logo() {
        return new Art.Logo(
                this,
                "dominoes",
                859.1f,
                new int[] {0xFFB98CFF, 0xFF6D3FC0, 0xFF26104C},
                g -> g.fill(Pen.outline("dominoes-dot"), Pen.INK));
    } // the I is a whole domino

    private View fan(int... t) {
        boolean color = save.extra;
        return fan("" + color, 2, (k, w) -> TileArt.upright(k, w, color), t);
    }

    @Override
    protected View samples() {
        return fan(27, 18, 9, 16, 5);
    }

    @Override
    protected View prize() {
        return fan(14, 27, 20);
    }

    @Override
    protected View heap() {
        boolean color = save.extra;
        return heap(
                "" + color,
                2,
                false,
                18,
                9,
                .5f,
                Rules.TILES,
                .1f,
                6,
                (k, w) -> TileArt.upright(k, w, color));
    }

    @Override
    protected boolean hides() {
        return true;
    }

    @Override
    protected void rows(LinearLayout to, boolean computer) {
        List<View> k = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            int n = i;
            k.add(
                    pick(
                            low() ? new String[] {"1 round", "50", "100"}[i] : GOALS[i],
                            save.option == i,
                            () -> save.option = n));
        }
        row(to, "Play to", k);
    }

    @Override
    protected boolean hasRack() {
        return true;
    }

    @Override
    protected View table(Rules.Game g, View stage, View rack) {
        return table = new TableView(this, g, save.extra, stage, rack);
    }

    @Override
    protected int make(int move) {
        Rules.Game g = game();
        String who = name(g.turn);
        boolean person = g.person[g.turn];
        if (move == Rules.NEXT) {
            g.play(move);
            return 0;
        }
        boolean before = !g.moves.isEmpty() && g.moves.get(g.moves.size() - 1) == Rules.DRAW;
        int ms = table.make(move);
        if (move == Rules.DRAW) {
            play(Sound.PICK);
            if (!person) {
                if (!before) toast(who + " can't play, and draws");
                return 550;
            }
            if (!g.can(g.turn)) {
                if (g.stock.isEmpty()) toast("Nothing fits. Press Pass");
            } else toast("That one fits");
            return 350;
        }
        if (move == Rules.PASS) {
            play(Sound.PICK);
            toast(says(who, "pass", "passes"));
            return 1100;
        }
        play(Sound.DROP);
        return ms + 250;
    }

    /** Between rounds: how the last one went. */
    @Override
    protected boolean pause(Rules.Game g) {
        if (!g.ended) return false;
        refresh();
        then(
                900,
                () -> {
                    play(Sound.SCORE);
                    show(
                            true,
                            null,
                            g.winner < 0
                                    ? "Nobody wins this round"
                                    : says(name(g.winner), "win this round", "wins this round"),
                            new String[] {
                                (g.stuck ? "Nobody can go on. " : "") + how(g), scores(g)
                            },
                            null,
                            true,
                            new Object[] {
                                "Next round",
                                (Runnable)
                                        () -> {
                                            if (game() == g && g.ended) {
                                                g.play(Rules.NEXT);
                                                moved();
                                                refresh();
                                                table.dealt();
                                                next();
                                            }
                                        }
                            });
                });
        return true;
    }

    private String how(Rules.Game g) {
        return g.winner < 0
                ? "The lightest hands are equal, so no points."
                : says(name(g.winner), "score ", "scores ")
                        + g.gain
                        + (g.gain == 1 ? " point" : " points")
                        + (g.stuck
                                ? " for the lightest hand."
                                : " for the spots left in the other hands.");
    }

    @Override
    protected String result(Rules.Game g) {
        return (g.stuck ? "Nobody can go on. " : "") + how(g) + "\n\n" + scores(g);
    }

    @Override
    protected void refresh() {
        if (table != null) table.refresh();
    }

    @Override
    protected void showHint(int move) {
        if (move == Rules.DRAW) toast("Nothing fits. Draw a tile");
        else if (move == Rules.PASS) toast("Nothing fits. Press Pass");
        else table.hint(move);
    }

    private boolean stuck() {
        return mine() && !game().can(game().turn);
    }

    @Override
    protected String left(Rules.Game g) {
        if (g.over || g.ended) return g.over ? "Game over" : "Round over";
        String pile = g.stock.isEmpty() ? "no tiles left to draw" : g.stock.size() + " to draw";
        if (!g.person[g.turn]) return super.left(g);
        return stuck()
                ? g.stock.isEmpty() ? "Nothing fits. Press Pass" : "Nothing fits. Draw a tile"
                : super.left(g) + ", " + pile;
    }

    @Override
    protected Key tool() {
        return third =
                tool(
                        Art.Icon.DEAL,
                        "Draw",
                        () -> {
                            if (stuck()) act(game().stock.isEmpty() ? Rules.PASS : Rules.DRAW);
                        });
    }

    @Override
    protected void status() {
        super.status();
        boolean pass = game().stock.isEmpty(), on = stuck();
        third.turn(
                on ? Key.Style.GREEN : Key.Style.PAPER,
                pass ? Art.Icon.DONE : Art.Icon.DEAL,
                pass ? "Pass" : "Draw");
        third.able(on);
    }

    @Override
    protected void howTo() {
        show(
                false,
                fan(20, 26, 23),
                "How to play",
                new String[] {
                    "Take turns adding a domino to either end of the line. The halves that touch"
                        + " must have the same number of spots.",
                    "Tap a domino, then tap a light space, or drag it there.",
                    "If nothing fits, draw until something does. When there are none left to draw,"
                        + " pass.",
                    "Whoever plays their last domino wins the round, and scores the spots left in"
                        + " the other hands. If nobody can go on, the hand with the fewest spots"
                        + " wins."
                },
                null,
                true,
                new Object[] {"Got it", null});
    }

    @Override
    protected void addSwitches(LinearLayout to) {
        addSwitch(
                to,
                "Colored spots",
                "A different color for each number",
                save.extra,
                v -> save.extra = v);
    }
}

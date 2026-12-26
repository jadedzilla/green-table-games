package com.greentable.spider;

import android.view.View;
import android.widget.LinearLayout;

import com.greentable.app.Art;
import com.greentable.app.Key;
import com.greentable.app.Pen;
import com.greentable.app.Store;
import com.greentable.cards.CardActivity;

/**
 * Green Table Spider. Keep this name and the save file's name: updates rely on them to find
 * shortcuts and saved games.
 */
public final class MainActivity extends CardActivity<Rules.Game> {
    private static final String[] COUNT = {"", "One suit", "Two suits", "", "Four suits"},
            HARD = {"", "Easy", "Medium", "", "Hard"};
    private Save save;
    private TableView table;
    private Key deal;

    @Override
    protected Store store() {
        Rules.loadDeals(deals("deals.txt"));
        return save = new Save(getSharedPreferences("spider", MODE_PRIVATE));
    }

    // ---------- home ----------
    @Override
    protected Art.Logo logo() {
        return new Art.Logo(
                this,
                "spider",
                554.9f,
                new int[] {0xFFF0604A, 0xFFC5321F, 0xFF4F0D06},
                g -> { // a spider sits on the lettering
                    g.c.translate(-47.9f, -95);
                    g.c.scale(1.15f, 1.15f);
                    int black = 0xFF16202B;
                    g.line(Pen.outline("spider-legs"), black, 2.7f);
                    g.fill(Pen.outline("spider-body"), black);
                    g.fill(Pen.outline("spider-head"), black);
                    g.fill(Pen.outline("spider-mark"), 0xFFD3221F);
                });
    }

    @Override
    protected View samples() {
        return fan(
                new int[] {1, 0},
                new int[] {13, 1},
                new int[] {12, save.suits > 2 ? 2 : 0},
                new int[] {11, save.suits > 2 ? 3 : 1},
                new int[] {10, 0});
    }

    @Override
    protected View heap() {
        return heap(0, 11);
    }

    @Override
    protected boolean four() {
        return save.four;
    }

    @Override
    protected String[] mainButton() {
        int n = save.level.get(save.suits);
        Rules.Game g = save.games.get("s" + save.suits);
        boolean on = g != null && g.key.equals("" + n) && !g.undo.isEmpty();
        return new String[] {
            (on ? "Continue deal " : "Play deal ") + n,
            COUNT[save.suits] + ", " + HARD[save.suits].toLowerCase()
        };
    }

    @Override
    protected View homeRow() {
        Key[] k = new Key[3];
        for (int i = 0; i < 3; i++) {
            int n = Save.SUITS[i];
            k[i] =
                    choice(
                            COUNT[n],
                            HARD[n],
                            save.suits == n,
                            Key.Style.PAPER,
                            () -> {
                                save.suits = n;
                                save.save();
                                home();
                            });
        }
        return across(10, k);
    }

    @Override
    protected String dailyName() {
        return "deal";
    }

    @Override
    protected String thing() {
        return "deal";
    }

    @Override
    protected boolean dailyStarted() {
        Rules.Game g = save.games.get("daily");
        return g != null && g.key.equals(Store.day(0)) && !g.undo.isEmpty();
    }

    @Override
    protected String dailyNote() {
        return COUNT[save.games.get("daily").suits];
    }

    @Override
    protected String wins() {
        return save.won > 0
                ? save.won + (save.won > 1 ? " games won so far" : " game won so far")
                : "";
    }

    // ---------- playing ----------
    @Override
    protected void start(boolean daily, boolean again) {
        Rules.Game old = save.games.get(daily ? "daily" : "s" + save.suits),
                g = save.open(daily, again ? game() : null);
        save.save();
        open(g);
        if (g != old) table.dealt();
    }

    @Override
    protected boolean isDaily(Rules.Game g) {
        return g.daily();
    }

    @Override
    protected String title(Rules.Game g) {
        return g.name;
    }

    @Override
    protected String left(Rules.Game g) {
        return g.done.size() + " of 8 runs done";
    }

    @Override
    protected boolean canUndo(Rules.Game g) {
        return !g.undo.isEmpty();
    }

    @Override
    protected boolean hasRack() {
        return true;
    }

    @Override
    protected View table(Rules.Game g, View stage, View rack) {
        return table = new TableView(this, save, g, stage, rack);
    }

    @Override
    protected void undo() {
        table.undo();
    }

    @Override
    protected void hint() {
        table.hint();
    }

    @Override
    protected Key tool() {
        return deal = tool(Art.Icon.DEAL, "Deal", () -> table.dealRow());
    }

    @Override
    protected void status() {
        super.status();
        int n = game().stock.size();
        deal.title.setText(n > 0 ? "Deal (" + n + ")" : "Deal");
        deal.able(n > 0);
    }

    void won() {
        Rules.Game g = game();
        save.games.remove(g.slot);
        save.won++;
        if (g.daily()) save.dailyWon(g.key);
        else save.level.put(g.suits, Integer.parseInt(g.key) + 1);
        moved();
        int[][] art = new int[4][];
        for (int i = 0; i < 4; i++) art[i] = new int[] {13 - i, g.done.get(i).get(0).suit};
        party(
                (int) (1150 * TableView.PACE),
                () ->
                        show(
                                true,
                                fan(art),
                                g.daily() ? "Daily deal done" : g.name + " won",
                                new String[] {
                                    g.daily()
                                            ? save.comeBack("deal")
                                            : "All eight runs, King to Ace. " + total(save.won)
                                },
                                null,
                                true,
                                new Object[] {
                                    "Play deal " + save.level.get(save.suits),
                                    (Runnable) () -> start(false, false)
                                },
                                new Object[] {"Home", (Runnable) this::home}));
    }

    // ---------- help and settings ----------
    @Override
    protected void howTo() {
        show(
                false,
                fan(
                        new int[] {13, 0},
                        new int[] {12, 0},
                        new int[] {11, 0},
                        new int[] {10, 0},
                        new int[] {9, 0}),
                "How to play",
                new String[] {
                    "Stack cards in order going down, like a 7 on an 8. Tap a card to move it to"
                        + " the best spot, or drag it where you like. Cards of the same suit in"
                        + " order move together.",
                    "A full run from King to Ace in one suit leaves the table. Finish eight runs to"
                        + " win. When you run out of moves, tap Deal for a new row.",
                    "Hints and undos are free and never run out."
                },
                null,
                true,
                new Object[] {"Got it", null});
    }

    @Override
    protected void addSwitches(LinearLayout to) {
        addSwitch(
                to,
                "Shade blocked cards",
                "Cards you can move stay bright",
                save.dim,
                v -> save.dim = v);
        addSwitch(
                to,
                "Four-color suits",
                "Green clubs and orange diamonds",
                save.four,
                v -> save.four = v);
    }

    @Override
    protected Object[][] menuExtras() {
        Rules.Game g = game();
        return g.daily()
                ? super.menuExtras()
                : new Object[][] {
                    {
                        "Skip to the next deal",
                        (Runnable)
                                () -> {
                                    save.games.remove(g.slot);
                                    save.suits = g.suits;
                                    save.level.put(g.suits, Integer.parseInt(g.key) + 1);
                                    start(false, false);
                                }
                    }
                };
    }
}

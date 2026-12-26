package com.greentable.solitaire;

import android.view.View;
import android.widget.LinearLayout;

import com.greentable.app.Art;
import com.greentable.app.Key;
import com.greentable.app.Pen;
import com.greentable.app.Store;
import com.greentable.cards.CardActivity;

/**
 * Green Table Solitaire. Keep this name and the save file's name: updates rely on them to find
 * shortcuts and saved games.
 */
public final class MainActivity extends CardActivity<Rules.Game> {
    private static final String[] COUNT = {"", "Draw one", "", "Draw three"},
            HARD = {"", "Easy", "", "Hard"};
    private Save save;
    private TableView table;
    private Key draw;
    private int finishes;

    @Override
    protected Store store() {
        Rules.loadDeals(deals("solitaire-deals.txt"));
        return save = new Save(getSharedPreferences("solitaire", MODE_PRIVATE));
    }

    // ---------- home ----------
    @Override
    protected Art.Logo logo() {
        return new Art.Logo(
                this,
                "solitaire",
                820.7f,
                new int[] {0xFF3473CB, 0xFF2A66B8, 0xFF153E78},
                g -> g.fill(Pen.outline("solitaire-ace"), 0xFF16202B));
    }

    @Override
    protected View samples() {
        return fan(
                new int[] {1, 0},
                new int[] {13, 1},
                new int[] {12, 2},
                new int[] {11, 3},
                new int[] {10, 0});
    }

    @Override
    protected View heap() {
        return heap(1, 23);
    }

    @Override
    protected boolean four() {
        return save.four;
    }

    @Override
    protected String[] mainButton() {
        int n = save.level.get(save.draw);
        Rules.Game g = save.games.get("d" + save.draw);
        boolean on = g != null && g.key.equals("" + n) && !g.undo.isEmpty();
        return new String[] {
            (on ? "Continue deal " : "Play deal ") + n,
            COUNT[save.draw] + ", " + HARD[save.draw].toLowerCase()
        };
    }

    @Override
    protected View homeRow() {
        Key[] k = new Key[2];
        for (int i = 0; i < 2; i++) {
            int n = Save.DRAWS[i];
            k[i] =
                    choice(
                            COUNT[n],
                            HARD[n],
                            save.draw == n,
                            Key.Style.PAPER,
                            () -> {
                                save.draw = n;
                                save.save();
                                home();
                            });
        }
        return across(14, k);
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
        return COUNT[save.games.get("daily").draw];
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
        Rules.Game old = save.games.get(daily ? "daily" : "d" + save.draw),
                g = save.open(daily, again ? game() : null);
        save.save();
        open(g);
        if (g != old) table.dealt();
        else if (Rules.finishing(g)) finishUp();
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
        return g.home() + " of 52 cards home";
    }

    @Override
    protected boolean canUndo(Rules.Game g) {
        return !g.undo.isEmpty();
    }

    @Override
    protected View table(Rules.Game g, View stage, View rack) {
        return table = new TableView(this, save, g, stage);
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
        return draw = tool(Art.Icon.DEAL, "Draw", () -> table.draw());
    }

    @Override
    protected void status() {
        super.status();
        int n = game().pack().size();
        draw.title.setText(n > 0 || !Rules.canDraw(game()) ? "Draw" : "Turn over");
        draw.able(Rules.canDraw(game()));
    }

    /** Every card is turned over, so the rest plays itself. */
    void finishUp() {
        busy = true;
        int id = ++finishes;
        toast("All the cards are turned over. Finishing for you");
        soon(700, () -> finishOn(id));
    }

    private void finishOn(int id) {
        if (id != finishes || Rules.won(game())) return;
        int ms = table.finish();
        if (ms > 0) soon(ms, () -> finishOn(id));
    }

    void won() {
        Rules.Game g = game();
        save.games.remove(g.slot);
        save.won++;
        if (g.daily()) save.dailyWon(g.key);
        else save.level.put(g.draw, Integer.parseInt(g.key) + 1);
        moved();
        party(
                (int) (550 * TableView.PACE),
                () ->
                        show(
                                true,
                                fan(
                                        new int[] {13, 0},
                                        new int[] {13, 1},
                                        new int[] {13, 2},
                                        new int[] {13, 3}),
                                g.daily() ? "Daily deal done" : g.name + " won",
                                new String[] {
                                    g.daily()
                                            ? save.comeBack("deal")
                                            : "All 52 cards are home. " + total(save.won)
                                },
                                null,
                                true,
                                new Object[] {
                                    "Play deal " + save.level.get(save.draw),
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
                        new int[] {12, 1},
                        new int[] {11, 2},
                        new int[] {10, 3},
                        new int[] {9, 0}),
                "How to play",
                new String[] {
                    "Bring every card home: each suit has its own place at the top, from Ace up to"
                        + " King.",
                    "On the table, stack cards going down in turns of red and black, like a red 7"
                        + " on a black 8. Only a King can go in an empty column. Tap a card to move"
                        + " it to the best spot, or drag it where you like.",
                    "Tap the pack to open more cards. You can go through it as often as you like."
                        + " Hints and undos are free and never run out."
                },
                null,
                true,
                new Object[] {"Got it", null});
    }

    @Override
    protected void addSwitches(LinearLayout to) {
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
                                    save.draw = g.draw;
                                    save.level.put(g.draw, Integer.parseInt(g.key) + 1);
                                    start(false, false);
                                }
                    }
                };
    }
}

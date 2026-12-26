package com.greentable.solitaire;

import com.greentable.app.FakePrefs;

import java.nio.file.*;
import java.util.*;

/**
 * Plays every shipped Solitaire deal to its known win and undoes it back, follows the hints, plays
 * at random, and saves and loads along the way.
 */
public class SolitaireGames {
    static void must(boolean ok, String what) {
        if (!ok) throw new Error(what);
    }

    static String show(Rules.Game g) {
        StringBuilder b = new StringBuilder();
        for (List<Rules.Card> p : g.piles) {
            for (Rules.Card c : p) b.append(c.id).append(c.up ? 'u' : 'd').append(' ');
            b.append('/');
        }
        return b.toString();
    }

    /**
     * The table must always hold every card once, with open cards in order and homes from the Ace
     * up.
     */
    static void sound(Rules.Game g) {
        boolean[] seen = new boolean[52];
        for (int i = 0; i < Rules.PILES; i++) {
            List<Rules.Card> c = g.piles.get(i);
            for (int j = 0; j < c.size(); j++) {
                Rules.Card k = c.get(j);
                must(!seen[k.id] && k.id == k.suit * 13 + k.rank - 1, "cards");
                seen[k.id] = true;
                if (Rules.isHome(i))
                    must(k.up && k.suit == i - Rules.HOME && k.rank == j + 1, "home");
                else if (i == Rules.PACK) must(!k.up, "pack");
                else if (i == Rules.OPEN) must(k.up, "open");
                else {
                    must(j < c.size() - 1 || k.up, "covered end");
                    if (j > 0 && c.get(j - 1).up)
                        must(
                                k.up
                                        && c.get(j - 1).rank == k.rank + 1
                                        && c.get(j - 1).red() != k.red(),
                                "order");
                }
            }
        }
        for (boolean s : seen) must(s, "a card is missing");
    }

    static void end(Rules.Game g) {
        int n = 0;
        while (!Rules.won(g)) {
            must(n++ < 1500, "the ending never ends");
            Rules.finish(g);
            sound(g);
        }
        must(!Rules.finishing(g), "finishing a won game");
    }

    public static void main(String[] a) throws Exception {
        Rules.loadDeals(Files.readAllLines(Paths.get(a[1])));
        int won = 0, hints = 0, ends = 0, all = 0, saves = 0;
        long steps = 0;
        Random r = new Random(7);
        for (int draw : new int[] {1, 3}) {
            int row = 0;
            for (String line : Files.readAllLines(Paths.get(a[0], "deals-" + draw + ".txt"))) {
                all++;
                String[] m = line.split(" ");
                long seed = Long.parseLong(m[0]);
                must(Rules.levelSeed(draw, ++row) == seed, "order");
                Rules.Game g = Rules.deal(seed, draw);
                String first = show(g);
                sound(g);
                must(g.pack().size() == 24, "pack");
                for (int i = 1; i < m.length; i++) {
                    if (Rules.finishing(g)) {
                        Rules.Game h = copy(g);
                        end(h);
                        ends++;
                    }
                    must(Rules.anyMove(g), "called stuck on the way to a win");
                    if (m[i].equals("D")) {
                        must(Rules.canDraw(g), line);
                        Rules.draw(g);
                    } else {
                        String[] q = m[i].split(",");
                        int f = Integer.parseInt(q[0]),
                                t = Integer.parseInt(q[1]),
                                n = Integer.parseInt(q[2]);
                        must(Rules.fits(g, f, t, n), m[i]);
                        Rules.move(g, f, t, n);
                    }
                    sound(g);
                }
                must(Rules.won(g), "deal " + seed + " isn't won");
                won++;
                while (!g.undo.isEmpty()) {
                    Rules.undo(g);
                    sound(g);
                }
                must(show(g).equals(first), "undo");
                // the hints: each one can be played, and they never go round in circles
                int turns = 0;
                for (int n = 0; ; n++) {
                    must(n < 900, "the hints go round in circles on deal " + seed);
                    if (Rules.won(g)) {
                        hints++;
                        break;
                    }
                    List<Rules.Idea> o = Rules.ideas(g);
                    if (!o.isEmpty()) {
                        Rules.Idea i = o.get(0);
                        must(Rules.fits(g, i.f, i.t, i.n), "hint");
                        Rules.move(g, i.f, i.t, i.n);
                        turns = 0;
                    } else if (Rules.drawHelps(g)) {
                        must(turns++ < 60, "told to draw for nothing on deal " + seed);
                        Rules.draw(g);
                    } else break;
                }
                // at random, by the moves a tap makes, with undos and saving
                g = Rules.deal(seed, draw);
                g.slot = "d" + draw;
                g.key = "" + row;
                g.name = "Deal " + row;
                for (int n = 0; n < 250 && !Rules.won(g); n++, steps++) {
                    int p = r.nextInt(10);
                    if (p == 0 && !g.undo.isEmpty()) Rules.undo(g);
                    else if (p < 4 && Rules.canDraw(g)) Rules.draw(g);
                    else {
                        int f = r.nextInt(12), run = Rules.runOf(g, f);
                        if (run > 0) {
                            int k = 1 + r.nextInt(run), t = Rules.bestSpot(g, f, k);
                            if (t >= 0) {
                                must(Rules.fits(g, f, t, k), "tap");
                                Rules.move(g, f, t, k);
                            }
                        }
                    }
                    sound(g);
                    if (n % 50 == 49) {
                        g = copy(g);
                        saves++;
                    }
                }
                while (!g.undo.isEmpty()) Rules.undo(g);
                must(show(g).equals(first), "undo after saving");
            }
        }
        FakePrefs bad =
                new FakePrefs(
                        "{\"draw\":3,\"level\":{\"3\":5},\"games\":{\"d3\":{\"key\":\"5\",\"name\":\"Deal"
                            + " 5\",\"draw\":3,\"piles\":[[1,1]],\"undo\":[]}}}");
        Save s = new Save(bad.prefs);
        must(s.games.isEmpty() && s.level.get(3) == 5 && s.draw == 3, "broken save");
        for (int d = 1; d <= 28; d++)
            must(
                    Rules.dailySeed(1, String.format("2027-02-%02d", d))
                            != Rules.dailySeed(1, String.format("2027-03-%02d", d)),
                    "daily");
        System.out.println(
                "Solitaire: "
                        + won
                        + " of "
                        + all
                        + " deals won and undone, "
                        + hints
                        + " by the hints alone, "
                        + ends
                        + " endings played out, "
                        + steps
                        + " random moves, "
                        + saves
                        + " saves");
    }

    static Rules.Game copy(Rules.Game g) throws Exception {
        String slot = g.slot;
        if (slot == null) {
            g.slot = "d1";
            g.key = "1";
            g.name = "Deal 1";
        }
        FakePrefs p = new FakePrefs("{}");
        Save s = new Save(p.prefs);
        s.games.put(g.slot, g);
        s.save();
        Rules.Game h = new Save(p.prefs).games.get(g.slot);
        must(
                h != null
                        && show(h).equals(show(g))
                        && h.undo.size() == g.undo.size()
                        && h.draw == g.draw
                        && h.key.equals(g.key)
                        && h.name.equals(g.name),
                "saving");
        return h;
    }
}

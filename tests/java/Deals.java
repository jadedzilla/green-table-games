package com.greentable.spider;

import java.nio.file.*;
import java.util.*;

/**
 * Plays every shipped deal to its known win and undoes it back, then prints what the hints do on
 * each deal for check.sh.
 */
public class Deals {
    static String show(Rules.Game g) {
        StringBuilder b = new StringBuilder();
        for (List<List<Rules.Card>> q : Arrays.asList(g.cols, g.stock, g.done)) {
            for (List<Rules.Card> p : q) {
                for (Rules.Card c : p)
                    b.append(c.rank)
                            .append('.')
                            .append(c.suit)
                            .append(c.up ? 'u' : 'd')
                            .append(c.id)
                            .append(' ');
                b.append('/');
            }
            b.append('|');
        }
        return b.toString();
    }

    public static void main(String[] a) throws Exception {
        Rules.loadDeals(Files.readAllLines(Paths.get(a[1])));
        int won = 0, back = 0, all = 0;
        for (int k : new int[] {1, 2, 4}) {
            int row = 0;
            for (String line : Files.readAllLines(Paths.get(a[0], "deals-" + k + ".txt"))) {
                if (line.isEmpty()) continue;
                all++;
                String[] m = line.split(" ");
                long seed = Long.parseLong(m[0]);
                if (Rules.levelSeed(k, ++row) != seed) throw new Error("order");
                Rules.Game g = Rules.deal(seed, k);
                String first = show(g);
                for (int i = 1; i < m.length; i++) {
                    if (m[i].equals("D")) {
                        if (!Rules.canDeal(g)) throw new Error(line);
                        Rules.dealRow(g);
                    } else {
                        String[] q = m[i].split(",");
                        int f = Integer.parseInt(q[0]),
                                t = Integer.parseInt(q[1]),
                                n = Integer.parseInt(q[2]);
                        if (!Rules.fits(g, f, t, n)) throw new Error(m[i]);
                        Rules.move(g, f, t, n);
                    }
                }
                if (Rules.won(g)) won++;
                while (!g.undo.isEmpty()) Rules.undo(g);
                if (show(g).equals(first)) back++;
                int h = first.hashCode(), n = 0;
                for (; n < 600; n++) {
                    StringBuilder b = new StringBuilder();
                    List<Rules.Idea> o = Rules.ideas(g);
                    for (Rules.Idea i : o) b.append(i.f).append(i.t).append(i.n).append(' ');
                    for (int f = 0; f < 10; f++)
                        b.append(Rules.bestSpot(g, f, Math.max(1, Rules.runOf(g.cols.get(f)))))
                                .append(',');
                    b.append(Rules.anyMove(g));
                    h = h * 31 + b.toString().hashCode();
                    if (!o.isEmpty()) Rules.move(g, o.get(0).f, o.get(0).t, o.get(0).n);
                    else if (Rules.canDeal(g)) Rules.dealRow(g);
                    else break;
                    if (Rules.won(g)) break;
                }
                System.out.println(k + " " + seed + " " + n + " " + (h * 31 + show(g).hashCode()));
            }
        }
        for (int d = 1; d <= 28; d++)
            for (int k : new int[] {1, 2, 4})
                System.out.println(
                        "daily "
                                + k
                                + " "
                                + d
                                + " "
                                + Rules.dailySeed(k, String.format("2027-02-%02d", d)));
        System.err.println(won + " deals won, " + back + " undone back to the start, of " + all);
        if (won < all || back < all) System.exit(1);
    }
}

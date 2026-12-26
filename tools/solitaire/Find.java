package com.greentable.solitaire;
import java.io.PrintWriter;
import java.util.*;
import java.util.stream.*;
/**
 * Finds Solitaire deals that can be won, by winning them: it plays each one many times over with
 * the game's own hints and some chance.
 * Usage: Find <folder> <first seed> <last seed> <games per deal> <how many to keep>. Writes
 * deals-1.txt and deals-3.txt: each line a deal and a full solution, as from,to,n or D for the
 * pack.
 * The deals won most often are kept, so there is more than one way through them. The first twenty
 * are the easiest.
 */
public class Find {
    /** One game; its moves if it was won, or null. */
    static List<String> play(long seed, int draw, Random r) {
        Rules.Game g = Rules.deal(seed, draw); List<String> m = new ArrayList<>(); int idle = 0; double skip = r.nextDouble() * .25, noise = r.nextDouble() * 30;
        while (m.size() < 700) {
            if (Rules.won(g)) return m; List<Rules.Idea> o = Rules.ideas(g); Rules.Idea best = null; double top = -1e9;
            for (Rules.Idea i : o) { double v = i.v + r.nextDouble() * noise; if (v > top) { top = v; best = i; } }
            if (best != null && best.v < 100 && Rules.canDraw(g) && r.nextDouble() < skip) best = null;
            if (best != null) { m.add(best.f + "," + best.t + "," + best.n); Rules.move(g, best.f, best.t, best.n); idle = 0; }
            else { if (!Rules.canDraw(g) && o.isEmpty() || ++idle > 60 || o.isEmpty() && !Rules.drawHelps(g)) return null; if (Rules.canDraw(g)) { m.add("D"); Rules.draw(g); } }
        }
        return null;
    }
    public static void main(String[] a) throws Exception {
        int games = Integer.parseInt(a[3]), keep = Integer.parseInt(a[4]);
        for (int draw : new int[]{1, 3}) {
            List<Object[]> won = LongStream.rangeClosed(Long.parseLong(a[1]), Long.parseLong(a[2])).parallel().mapToObj(seed -> {
                Random r = new Random(seed * 31 + draw); int n = 0; List<String> best = null; for (int i = 0; i < games; i++) { List<String> m = play(seed, draw, r); if (m == null) continue; n++; if (best == null || m.size() < best.size()) best = m; }
                return new Object[]{seed, n, best};
            }).filter(x -> (int) x[1] > 0).collect(Collectors.toList());
            int all = won.size(); won.sort((x, y) -> (int) y[1] != (int) x[1] ? (int) y[1] - (int) x[1] : Long.compare((long) x[0], (long) y[0])); won = new ArrayList<>(won.subList(0, Math.min(keep, all)));
            System.out.println("draw " + draw + ": " + all + " deals won at least once; kept " + won.size() + ", won between " + won.get(0)[1] + " and " + won.get(won.size() - 1)[1] + " times in " + games);
            List<Object[]> rest = won.subList(20, won.size()); rest.sort(Comparator.comparing(x -> (Long) x[0]));
            try (PrintWriter w = new PrintWriter(a[0] + "/deals-" + draw + ".txt")) { for (Object[] x : won) w.println(x[0] + " " + String.join(" ", (List<String>) x[2])); }
        }
    }
}

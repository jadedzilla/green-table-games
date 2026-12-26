package com.greentable.catdoku;

import java.util.HashSet;
import java.util.Set;

/**
 * Makes many boards: one answer each, found without guessing, colors in one piece, and quick to
 * make.
 */
public final class CatdokuBoards {
    private static int answers(Rules.Board b, int row, int[] at) {
        if (row == b.n) return 1;
        int k = 0;
        for (int c = 0; c < b.n; c++) {
            int q = row * b.n + c;
            boolean ok = true;
            for (int r = 0; r < row && ok; r++) ok = !Rules.clash(b, at[r], q);
            if (ok) {
                at[row] = q;
                k += answers(b, row + 1, at);
            }
        }
        return k;
    }

    public static void main(String[] a) {
        Set<String> seen = new HashSet<>();
        long worst = 0, sum = 0;
        int count = 0;
        int[] sizes = new int[11];
        Rules.make(8, 1);
        for (int i = 1; i <= 400; i++) {
            int n = i <= 300 ? Rules.size(i) : 8 + i % 2;
            long t = System.nanoTime();
            Rules.Board b = Rules.make(n, i <= 300 ? i * 7919L : 20270000L + i);
            t = System.nanoTime() - t;
            worst = Math.max(worst, t);
            sum += t;
            count++;
            sizes[n]++;
            if (answers(b, 0, new int[n]) != 1) throw new AssertionError("answers of " + i);
            for (int r = 0; r < n; r++)
                for (int s = 0; s < r; s++)
                    if (Rules.clash(b, r * n + b.cats[r], s * n + b.cats[s]))
                        throw new AssertionError("the answer of " + i + " breaks the rules");
            int[] m = new int[n * n];
            int cats = 0;
            for (Rules.Step s; (s = Rules.step(b, m)) != null; )
                for (int q : s.squares) {
                    if (s.cat != b.cat(q))
                        throw new AssertionError("a wrong hint in " + i + ": " + s.text);
                    m[q] = s.cat ? Rules.CAT : Rules.CROSS;
                    if (s.cat) cats++;
                }
            if (cats != n) throw new AssertionError("needs a guess: " + i);
            seen.add(java.util.Arrays.toString(b.color));
        }
        System.out.println(
                "Catdoku: "
                        + count
                        + " boards with one answer each and hints that hold, "
                        + seen.size()
                        + " different, made in "
                        + sum / count / 1000000
                        + " ms, at most "
                        + worst / 1000000
                        + " ms");
        if (seen.size() != count) throw new AssertionError("the same board twice");
    }
}

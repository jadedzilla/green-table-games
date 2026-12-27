package com.greentable.mahjong;

import java.util.*;

/** Prints boards for check.sh, and checks that shuffles stay solvable. */
public class Boards {
    static void print(int l, long s, int h, boolean e, boolean t) {
        StringBuilder b = new StringBuilder(l + "," + s + "," + e + "," + t);
        for (Rules.Tile q : Rules.deal(l, s, h, e, t))
            b.append(' ')
                    .append((int) q.x)
                    .append(',')
                    .append((int) q.y)
                    .append(',')
                    .append(q.z)
                    .append(',')
                    .append(q.face);
        System.out.println(b);
    }

    public static void main(String[] a) {
        int h = Integer.parseInt(a[0]);
        for (int n = 1; n <= 300; n++)
            print(Rules.layoutFor(n, h), Rules.seed(n * 7919L, h), h, n < 6, n % 2 == 0);
        for (int d = 1; d <= 28; d++) {
            long n = 20270100 + d;
            print(Rules.layoutOn(n, h), Rules.seed(n, h), h, false, d % 2 == 0);
        }
        int ok = 0;
        Random R = new Random(5);
        int lucky = 0;
        for (int n = 1; n <= 200; n++) {
            if (Rules.luck(Rules.deal(Rules.layoutFor(n, h), n, h, false, false), R::nextDouble))
                lucky++;
            List<Rules.Tile> T = Rules.deal(Rules.layoutFor(n, h), n, h, false, false);
            int gone = R.nextInt(T.size() / 2);
            for (int k = 0; k < gone; k++) {
                Rules.Links L = new Rules.Links(T, true);
                Map<Integer, Integer> seen = new HashMap<>();
                boolean hit = false;
                for (int i = 0; i < T.size() && !hit; i++)
                    if (T.get(i).alive && L.open(i, j -> T.get(j).alive)) {
                        Integer p = seen.put(T.get(i).face, i);
                        if (p != null) {
                            T.get(i).alive = T.get(p).alive = false;
                            hit = true;
                        }
                    }
                if (!hit) break;
            }
            Rules.reshuffle(T, Math::random);
            if (Rules.peel(T, Math::random) != null) ok++;
        }
        System.err.println(
                Rules.HARD[h]
                        + ": shuffles solvable: "
                        + ok
                        + " of 200; cleared by matching at random: "
                        + lucky
                        + " of 200");
        if (ok < 200) System.exit(1);
    }
}

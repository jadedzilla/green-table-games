package com.greentable.mahjong;

import java.util.*;

/** Prints boards for check.sh, and checks that shuffles stay solvable. */
public class Boards {
    static void print(int l, long s, boolean e, boolean t) {
        StringBuilder b = new StringBuilder(l + "," + s + "," + e + "," + t);
        for (Rules.Tile q : Rules.deal(l, s, e, t))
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
        for (int n = 1; n <= 300; n++) print(Rules.layoutFor(n), n * 7919L, n < 6, n % 2 == 0);
        for (int d = 1; d <= 28; d++) {
            long n = 20270100 + d;
            print(4 + (int) (n % (Rules.NAMES.length - 4)), n, false, d % 2 == 0);
        }
        int ok = 0;
        Random R = new Random(5);
        for (int n = 1; n <= 200; n++) {
            List<Rules.Tile> T = Rules.deal(Rules.layoutFor(n), n, false, false);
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
        System.err.println("shuffles solvable: " + ok + " of 200");
    }
}

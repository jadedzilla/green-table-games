package com.greentable.reversi;

import com.greentable.app.Chance;
import com.greentable.versus.Match;

import java.util.function.DoubleSupplier;

/**
 * The rules and computer players. Plain Java.
 * Each color's discs are the bits of one number, bit 0 being the top left square. Dark is player 0
 * and starts. A move is a square.
 */
final class Rules {
    private static final long NOT_A = 0xfefefefefefefefeL,
            NOT_H = 0x7f7f7f7f7f7f7f7fL,
            CORNERS = 0x8100000000000081L;
    private static final int[] WAYS = {1, -1, 8, -8, 9, -9, 7, -7};
    private static final long[] MASK = {NOT_A, NOT_H, -1L, -1L, NOT_A, NOT_H, NOT_H, NOT_A};

    private static long go(long b, int w) {
        int d = WAYS[w];
        return (d > 0 ? b << d : b >>> -d) & MASK[w];
    }

    /** Every square where me may play. */
    static long moves(long me, long you) {
        long free = ~(me | you), o = 0;
        for (int w = 0; w < 8; w++) {
            long x = go(me, w) & you;
            for (int i = 0; i < 5; i++) x |= go(x, w) & you;
            o |= go(x, w) & free;
        }
        return o;
    }

    /** The discs that turn over when me plays here. */
    static long flips(long me, long you, int at) {
        long o = 0;
        for (int w = 0; w < 8; w++) {
            long run = 0, x = go(1L << at, w);
            while ((x & you) != 0) {
                run |= x;
                x = go(x, w);
            }
            if ((x & me) != 0) o |= run;
        }
        return o;
    }

    static final class Game extends Match {
        long[] discs;
        boolean passed; // passed: the next player couldn't move, so the same one goes again

        @Override
        protected void begin() {
            DoubleSupplier r = Chance.rng(seed);
            do { // a daily game starts a few moves in, from a position that is fair to both
                discs = new long[] {1L << 28 | 1L << 35, 1L << 27 | 1L << 36};
                turn = 0;
                passed = false;
                if (!daily()) return;
                for (int i = 0; i < 8 && !over; i++) {
                    long m = open();
                    int n = (int) (r.getAsDouble() * Long.bitCount(m));
                    while (n-- > 0) m &= m - 1;
                    apply(Long.numberOfTrailingZeros(m));
                }
            } while (fresh()
                    || turn != 0
                    || (discs[0] | discs[1]) == 0
                    || ((discs[0] | discs[1]) & CORNERS) != 0
                    || Math.abs(search(discs[0], discs[1], 4, -INF, INF, false)) > 12);
        }

        private boolean fresh() {
            boolean was = over;
            over = false;
            return was;
        }

        long open() {
            return moves(discs[turn], discs[1 - turn]);
        }

        @Override
        public boolean legal(int m) {
            return m >= 0 && m < 64 && (open() >>> m & 1) != 0;
        }

        @Override
        protected void apply(int m) {
            long f = flips(discs[turn], discs[1 - turn], m);
            discs[turn] |= f | 1L << m;
            discs[1 - turn] &= ~f;
            passed = false;
            turn = 1 - turn;
            if (open() == 0) {
                turn = 1 - turn;
                if (open() == 0) over = true;
                else passed = true;
            }
        }

        @Override
        public int points(int p) {
            return Long.bitCount(discs[p]);
        }

        @Override
        public int choose(int level, DoubleSupplier r) {
            return Rules.choose(discs[turn], discs[1 - turn], level, r);
        }
    }

    // ---------- computer players ----------
    private static final int INF = 1 << 28;
    private static final int[] WORTH = {
        60, -18, 8, 4, -30, -2, -1, 3, 1, 0
    }; // corner, beside it, ... one eighth of the board
    private static final long[] SAME = new long[WORTH.length];

    static {
        int k = 0;
        int[][] at = {
            {0, 0}, {1, 0}, {2, 0}, {3, 0}, {1, 1}, {2, 1}, {3, 1}, {2, 2}, {3, 2}, {3, 3}
        };
        for (int[] q : at) {
            long b = 0;
            for (int f = 0; f < 8; f++) {
                int x = f % 2 == 0 ? q[0] : 7 - q[0], y = f / 2 % 2 == 0 ? q[1] : 7 - q[1];
                b |= 1L << (f < 4 ? y * 8 + x : x * 8 + y);
            }
            SAME[k++] = b;
        }
    }

    private static final int[] ORDER = {0, 2, 3, 7, 8, 6, 5, 9, 1, 4};

    static int choose(long me, long you, int level, DoubleSupplier r) {
        long all = moves(me, you);
        int free = 64 - Long.bitCount(me | you);
        if (level == Match.EASY) {
            int n = (int) (r.getAsDouble() * Long.bitCount(all));
            while (n-- > 0) all &= all - 1;
            return Long.numberOfTrailingZeros(all);
        }
        boolean end = level == Match.HARD && free <= 11;
        int depth = end ? free : level == Match.HARD ? 6 : 1;
        double noise = end ? 0 : level == Match.HARD ? 2 : 16, most = -INF;
        int pick = -1;
        for (int k : ORDER)
            for (long m = all & SAME[k]; m != 0; m &= m - 1) {
                int at = Long.numberOfTrailingZeros(m);
                long f = flips(me, you, at);
                int floor = most <= -INF ? -INF : (int) (most - noise) - 1;
                double v =
                        -search(you & ~f, me | f | 1L << at, depth - 1, -INF, -floor, end)
                                + r.getAsDouble() * noise;
                if (v > most) {
                    most = v;
                    pick = at;
                }
            }
        return pick;
    }

    /**
     * How good things are for me, looking this many moves ahead. end: only the final count matters.
     */
    private static int search(long me, long you, int depth, int low, int high, boolean end) {
        long all = moves(me, you);
        if (all == 0) {
            if (moves(you, me) == 0) {
                int d = Long.bitCount(me) - Long.bitCount(you);
                return end ? d : d * 1000;
            }
            return -search(you, me, depth, -high, -low, end);
        }
        if (depth <= 0 && !end) return look(me, you, all);
        int best = -INF;
        for (int k : ORDER)
            for (long m = all & SAME[k]; m != 0; m &= m - 1) {
                int at = Long.numberOfTrailingZeros(m);
                long f = flips(me, you, at);
                int v =
                        -search(
                                you & ~f,
                                me | f | 1L << at,
                                depth - 1,
                                -high,
                                -Math.max(low, best),
                                end);
                if (v > best) {
                    best = v;
                    if (best >= high) return best;
                }
            }
        return best;
    }

    private static int look(long me, long you, long mine) {
        int v = 6 * (Long.bitCount(mine) - Long.bitCount(moves(you, me)));
        for (int k = 0; k < WORTH.length; k++)
            v += WORTH[k] * (Long.bitCount(me & SAME[k]) - Long.bitCount(you & SAME[k]));
        for (long c = CORNERS; c != 0; c &= c - 1)
            if ((c & -c & (me | you)) != 0) {
                long next = around(c & -c);
                v += 20 * (Long.bitCount(me & next) - Long.bitCount(you & next));
            } // beside a taken corner is no longer a risk
        return v;
    }

    private static long around(long b) {
        long o = 0;
        for (int w = 0; w < 8; w++) o |= go(b, w);
        return o;
    }
}

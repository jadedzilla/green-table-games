package com.greentable.checkers;

import com.greentable.app.Chance;
import com.greentable.versus.Match;

import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * American checkers and its computer players. Plain Java.
 * Player 0 starts at the bottom and moves up. On the board 1 is a man and 2 a king, below zero for
 * player 1.
 * A move holds the starting square, the number of hops and each hop's direction, two bits apiece.
 * Jumping is compulsory, and so is finishing a run of jumps.
 */
final class Rules {
    private static final int[] DOWN = {-1, -1, 1, 1}, ALONG = {-1, 1, -1, 1};

    /** So many turns in a row without a jump or a man moving end the game in a draw: 40 each. */
    static final int QUIET = 80;

    static int from(int m) {
        return m & 63;
    }

    static int hops(int m) {
        return m >> 6 & 15;
    }

    private static int way(int m, int i) {
        return m >> 10 + 2 * i & 3;
    }

    /** The square this way at this distance, or -1 off the board. */
    private static int step(int at, int way, int far) {
        int r = (at >> 3) + DOWN[way] * far, c = (at & 7) + ALONG[way] * far;
        return r < 0 || r > 7 || c < 0 || c > 7 ? -1 : r * 8 + c;
    }

    static boolean jump(int[] b, int m) {
        return b[step(from(m), way(m, 0), 1)] != 0;
    }

    /** Every square a move touches, from the first to the last. */
    static int[] path(int[] b, int m) {
        int n = hops(m), far = jump(b, m) ? 2 : 1;
        int[] o = new int[n + 1];
        o[0] = from(m);
        for (int i = 0; i < n; i++) o[i + 1] = step(o[i], way(m, i), far);
        return o;
    }

    /** The pieces a move takes, in order. */
    static int[] taken(int[] b, int m) {
        if (!jump(b, m)) return new int[0];
        int[] p = path(b, m), o = new int[p.length - 1];
        for (int i = 0; i < o.length; i++) o[i] = (p[i] + p[i + 1]) / 2;
        return o;
    }

    /** A list of numbers without the wrapping, since the computer makes millions of them. */
    private static final class Ints {
        int[] a = new int[24];
        int n;

        void add(int v) {
            if (n == a.length) a = Arrays.copyOf(a, n * 2);
            a[n++] = v;
        }

        int[] done() {
            return Arrays.copyOf(a, n);
        }
    }

    static int[] moves(int[] b, int side) {
        Ints o = new Ints();
        int s = side == 0 ? 1 : -1;
        for (int i = 0; i < 64; i++)
            if (b[i] * s > 0) {
                int p = b[i];
                b[i] = 0;
                jumps(b, p, s, i, i, 0, o);
                b[i] = p;
            }
        if (o.n > 0) return o.done();
        for (int i = 0; i < 64; i++)
            if (b[i] * s > 0)
                for (int w = 0; w < 4; w++)
                    if (may(b[i], s, w)) {
                        int t = step(i, w, 1);
                        if (t >= 0 && b[t] == 0) o.add(i | 1 << 6 | w << 10);
                    }
        return o.done();
    }

    private static boolean may(int piece, int s, int way) {
        return piece == 2 * s || DOWN[way] == -s;
    }

    /**
     * m holds the hops so far. The piece itself is off the board meanwhile, and so are the ones
     * already taken.
     */
    private static void jumps(int[] b, int piece, int s, int at, int m, int n, Ints o) {
        boolean more = false;
        if (n == 0 || piece == 2 * s || at >> 3 != (s > 0 ? 0 : 7))
            for (int w = 0; w < 4; w++)
                if (may(piece, s, w)) { // a man that is crowned stops there
                    int over = step(at, w, 1), to = step(at, w, 2);
                    if (to < 0 || b[to] != 0 || b[over] * s >= 0) continue;
                    int was = b[over];
                    b[over] = 0;
                    more = true;
                    jumps(b, piece, s, to, m | w << 10 + 2 * n, n + 1, o);
                    b[over] = was;
                }
        if (!more && n > 0) o.add(m | n << 6);
    }

    /** Makes a move on this board. */
    static void make(int[] b, int m) {
        int[] p = path(b, m), t = taken(b, m);
        int piece = b[p[0]], end = p[p.length - 1];
        b[p[0]] = 0;
        for (int q : t) b[q] = 0;
        b[end] = piece == 1 && end < 8 || piece == -1 && end >= 56 ? 2 * piece : piece;
    }

    static final class Game extends Match {
        int[] board;
        int[] open;
        int quiet, winner; // open: the moves there are now. winner: -1 for a draw

        @Override
        protected void begin() {
            DoubleSupplier r = Chance.rng(seed);
            int tries = 0;
            do { // a daily game starts two moves each in, with nothing won or lost yet
                board = new int[64];
                for (int i = 0; i < 64; i++)
                    if ((i / 8 + i) % 2 == 1) board[i] = i < 24 ? -1 : i >= 40 ? 1 : 0;
                turn = quiet = 0;
                winner = -1;
                open = moves(board, 0);
                if (!daily()) return;
                for (int i = 0; i < 4; i++) apply(open[(int) (r.getAsDouble() * open.length)]);
            } while (points(0) < 12
                    || points(1) < 12
                    || jump(board, open[0])
                    || tries++ < 200 && Math.abs(search(board, 0, 6, -INF, INF)) > 25);
            quiet = 0;
        }

        @Override
        public boolean legal(int m) {
            for (int o : open) if (o == m) return true;
            return false;
        }

        @Override
        protected void apply(int m) {
            quiet = jump(board, m) || Math.abs(board[from(m)]) == 1 ? 0 : quiet + 1;
            make(board, m);
            turn = 1 - turn;
            open = moves(board, turn);
            if (open.length == 0) {
                over = true;
                winner = 1 - turn;
            } else if (quiet >= QUIET) over = true;
        }

        /** Must the next move be a jump? */
        boolean jumping() {
            return open.length > 0 && jump(board, open[0]);
        }

        @Override
        public int points(int p) {
            int n = 0;
            for (int q : board) if (p == 0 ? q > 0 : q < 0) n++;
            return n;
        }

        @Override
        public List<Integer> winners() {
            return winner < 0 ? Arrays.asList(0, 1) : Arrays.asList(winner);
        }

        @Override
        public int choose(int level, DoubleSupplier r) {
            return Rules.choose(board.clone(), turn, level, r);
        }
    }

    // ---------- computer players ----------
    private static final int INF = 1 << 28, WON = 1 << 20;

    static int choose(int[] b, int side, int level, DoubleSupplier r) {
        int[] all = moves(b, side);
        if (all.length == 1) return all[0];
        if (level == Match.EASY && r.getAsDouble() < .5)
            return all[(int) (r.getAsDouble() * all.length)];
        int depth = level == Match.EASY ? 1 : level == Match.MEDIUM ? 2 : 6;
        double noise = level == Match.EASY ? 60 : level == Match.MEDIUM ? 20 : 3, most = -INF;
        int pick = all[0];
        for (int m : all) {
            int[] n = b.clone();
            make(n, m);
            int floor = most <= -INF ? -INF : (int) (most - noise) - 1;
            double v = -search(n, 1 - side, depth - 1, -INF, -floor) + r.getAsDouble() * noise;
            if (v > most) {
                most = v;
                pick = m;
            }
        }
        return pick;
    }

    private static int search(int[] b, int side, int depth, int low, int high) {
        int[] all = moves(b, side);
        if (all.length == 0) return -WON - depth;
        boolean jump = jump(b, all[0]);
        if (depth <= 0 && !jump) return look(b, side); // never stops in the middle of an exchange
        int best = -INF;
        int[] n = new int[64];
        for (int m : all) {
            System.arraycopy(b, 0, n, 0, 64);
            make(n, m);
            int v =
                    -search(
                            n,
                            1 - side,
                            all.length == 1 && jump ? depth : depth - 1,
                            -high,
                            -Math.max(low, best));
            if (v > best) {
                best = v;
                if (best >= high) break;
            }
        }
        return best;
    }

    private static int look(int[] b, int side) {
        int v = 0, up = 0, down = 0, kings = 0;
        for (int i = 0; i < 64; i++) {
            int p = b[i];
            if (p == 0) continue;
            int r = i >> 3, c = i & 7, s = p > 0 ? 1 : -1, mid = c > 1 && c < 6 ? 3 : 0;
            if (p > 0) up++;
            else down++;
            if (p == s) {
                int gone = s > 0 ? 7 - r : r;
                v += s * (100 + gone * 3 + mid + (gone == 0 && (c & 3) != 0 ? 9 : 0));
            } else {
                kings++;
                v += s * (150 + mid * 3 + (r > 1 && r < 6 ? 6 : 0));
            }
        }
        int lead = Integer.signum(up - down);
        if (lead != 0) { // ahead: swap pieces off, and close in once there are kings
            v += lead * 240 / (up + down) * Math.min(3, Math.abs(up - down));
            if (kings > 0 && up + down <= 10) {
                int far = 0;
                for (int i = 0; i < 64; i++)
                    if (b[i] * lead == 2)
                        for (int j = 0; j < 64; j++)
                            if (b[j] * lead < 0)
                                far +=
                                        Math.max(
                                                Math.abs((i >> 3) - (j >> 3)),
                                                Math.abs((i & 7) - (j & 7)));
                v -= lead * far;
            }
        }
        return side == 0 ? v : -v;
    }
}

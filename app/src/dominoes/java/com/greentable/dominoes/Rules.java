package com.greentable.dominoes;

import com.greentable.app.Chance;
import com.greentable.versus.Match;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * Draw dominoes and its computer players. Plain Java.
 * Tiles are numbered 0 to 27, LOW and HIGH being their two halves. A move is tile * 2, plus 1 for
 * the right end of the line, or one of DRAW, PASS and NEXT.
 */
final class Rules {
    static final int TILES = 28, DRAW = 60, PASS = 61, NEXT = 62;
    static final int[] LOW = new int[TILES],
            HIGH = new int[TILES],
            WITH = new int[7]; // WITH: for each number, the tiles that have it, as bits

    static {
        int k = 0;
        for (int b = 0; b < 7; b++)
            for (int a = 0; a <= b; a++) {
                LOW[k] = a;
                HIGH[k] = b;
                WITH[a] |= 1 << k;
                WITH[b] |= 1 << k;
                k++;
            }
    }

    /** Points to play for, by option. The first is a single round. */
    static final int[] GOAL = {1, 50, 100};

    static int sum(int t) {
        return LOW[t] + HIGH[t];
    }

    static boolean twin(int t) {
        return LOW[t] == HIGH[t];
    }

    static int pips(List<Integer> hand) {
        int n = 0;
        for (int t : hand) n += sum(t);
        return n;
    }

    static final class Game extends Match {
        List<List<Integer>> hands;
        List<Integer> stock;
        int[] score, lacks;
        int round, passes, floor;
        List<int[]> line;
        int
                first; // the tiles on the table from left to right as {left half, right half}, and
                       // which was played first
        boolean ended, stuck;
        int winner,
                gain; // the round just finished: who took it, or -1, and for how much. stuck:
                      // nobody could go on

        @Override
        protected void begin() {
            round = floor = 0;
            score = new int[person.length];
            winner = -1;
            deal();
        }

        private void deal() {
            stock = new ArrayList<>();
            for (int i = 0; i < TILES; i++) stock.add(i);
            Chance.mix(stock, Chance.rng(seed + round * 7919L));
            int n = person.length;
            hands = new ArrayList<>();
            lacks = new int[n];
            line = new ArrayList<>();
            first = passes = 0;
            ended = stuck = false;
            for (int i = 0; i < n; i++) {
                List<Integer> h = new ArrayList<>();
                hands.add(h);
                for (int k = 0; k < (n == 2 ? 7 : 5); k++) h.add(stock.remove(stock.size() - 1));
            }
            if (winner >= 0) turn = winner;
            else {
                int most = -1;
                for (int i = 0; i < n; i++)
                    for (int t : hands.get(i)) {
                        int v = sum(t) + (twin(t) ? 100 : 0);
                        if (v > most) {
                            most = v;
                            turn = i;
                        }
                    }
            } // the highest double starts, later the last winner
        }

        List<Integer> hand() {
            return hands.get(turn);
        }

        int left() {
            return line.get(0)[0];
        }

        int right() {
            return line.get(line.size() - 1)[1];
        }

        boolean fits(int t, boolean right) {
            if (line.isEmpty()) return right;
            int e = right ? right() : left();
            return LOW[t] == e || HIGH[t] == e;
        }

        boolean fits(int t) {
            return fits(t, true) || fits(t, false);
        }

        boolean can(int p) {
            for (int t : hands.get(p)) if (fits(t)) return true;
            return false;
        }

        @Override
        public boolean legal(int m) {
            if (m == NEXT) return ended;
            if (ended) return false;
            if (m == DRAW) return !can(turn) && !stock.isEmpty();
            if (m == PASS) return !can(turn) && stock.isEmpty();
            return m >= 0 && m < 2 * TILES && hand().contains(m / 2) && fits(m / 2, m % 2 == 1);
        }

        @Override
        protected void apply(int m) {
            if (m == NEXT) {
                round++;
                floor = moves.size();
                deal();
                return;
            }
            if (m == DRAW) {
                hand().add(stock.remove(stock.size() - 1));
                return;
            }
            int who = turn;
            if (m == PASS) lacks[who] |= 1 << left() | 1 << right();
            else {
                int t = m / 2;
                hand().remove((Integer) t);
                if (line.isEmpty()) line.add(new int[] {LOW[t], HIGH[t]});
                else if (m % 2 == 1) {
                    int e = right();
                    line.add(new int[] {e, LOW[t] == e ? HIGH[t] : LOW[t]});
                } else {
                    int e = left();
                    line.add(0, new int[] {LOW[t] == e ? HIGH[t] : LOW[t], e});
                    first++;
                }
                if (hand().isEmpty()) {
                    end(who, false);
                    return;
                }
            }
            turn = (turn + 1) % person.length;
            if (!stock.isEmpty()) return;
            for (int i = 0; i < person.length; i++) if (can(i)) return;
            int low = 999, pick = -1;
            for (int i = 0; i < person.length; i++) {
                int n = pips(hands.get(i));
                if (n < low) {
                    low = n;
                    pick = i;
                } else if (n == low) pick = -1;
            }
            end(pick, true); // nobody can go on: the lightest hand wins
        }

        private void end(int who, boolean stuck) {
            this.stuck = stuck;
            winner = who;
            gain = 0;
            if (who >= 0) {
                for (int i = 0; i < person.length; i++)
                    gain += (i == who ? -1 : 1) * pips(hands.get(i));
                gain = Math.max(gain, 1);
                score[who] += gain;
                turn = who;
            }
            if (option == 0 || who >= 0 && score[who] >= GOAL[option]) over = true;
            else ended = true;
        }

        @Override
        public int points(int p) {
            return score[p];
        }

        /**
         * Only against the computer, and not back into an earlier round: between people it would
         * show hidden tiles.
         */
        @Override
        public int back() {
            int b = people() > 1 ? -1 : super.back();
            return b < floor ? -1 : b;
        }

        @Override
        public int choose(int level, DoubleSupplier r) {
            return Rules.choose(this, level, r);
        }
    }

    // ---------- computer players. They know only their own tiles, the table, and who has passed on
    // what ----------
    static int choose(Game g, int level, DoubleSupplier r) {
        List<Integer> all = new ArrayList<>();
        for (int t : g.hand())
            for (int s = 0; s < 2; s++) if (g.fits(t, s == 1)) all.add(t * 2 + s);
        if (all.isEmpty()) return g.stock.isEmpty() ? PASS : DRAW;
        if (all.size() == 1) return all.get(0);
        if (level == Match.EASY || level == Match.MEDIUM && r.getAsDouble() < .2)
            return all.get((int) (r.getAsDouble() * all.size()));
        if (level == Match.MEDIUM) {
            int best = -1, pick = 0;
            for (int m : all) {
                int v = weight(m / 2) * 4 + (int) (r.getAsDouble() * 4);
                if (v > best) {
                    best = v;
                    pick = m;
                }
            }
            return pick;
        }
        // hard: deals the hidden tiles at random many times over, plays each of those rounds out,
        // and takes the move that did best
        int n = g.person.length, me = g.turn;
        int[] sizes = new int[n];
        long[] total = new long[all.size()];
        List<Integer> hidden = new ArrayList<>(g.stock);
        for (int i = 0; i < n; i++) {
            sizes[i] = g.hands.get(i).size();
            if (i != me) hidden.addAll(g.hands.get(i));
        }
        hidden.sort(null);
        int mine = 0;
        for (int t : g.hand()) mine |= 1 << t;
        int[] hands = new int[n], pile = new int[hidden.size()];
        for (int k = 0; k < 300; k++) {
            for (int tries = 0; ; tries++) {
                Chance.mix(hidden, r);
                int at = 0;
                boolean ok = true;
                for (int i = 0; i < n; i++) {
                    hands[i] = 0;
                    if (i == me) {
                        hands[i] = mine;
                        continue;
                    }
                    for (int j = 0; j < sizes[i]; j++) {
                        int t = hidden.get(at++);
                        hands[i] |= 1 << t;
                        ok &= (g.lacks[i] >> LOW[t] & 1) == 0 && (g.lacks[i] >> HIGH[t] & 1) == 0;
                    }
                }
                int left = 0;
                while (at < hidden.size()) pile[left++] = hidden.get(at++);
                if (ok || tries > 20) {
                    total(g, all, hands, pile, left, me, total);
                    break;
                }
            }
        }
        int best = 0;
        for (int i = 1; i < total.length; i++) if (total[i] > total[best]) best = i;
        return all.get(best);
    }

    private static int weight(int t) {
        return sum(t) + (twin(t) ? 4 : 0);
    }

    private static void total(
            Game g, List<Integer> all, int[] hands, int[] pile, int left, int me, long[] total) {
        for (int i = 0; i < total.length; i++)
            total[i] += playOut(g, all.get(i), hands.clone(), pile, left, me);
    }

    private static int playOut(Game g, int move, int[] h, int[] pile, int left, int me) {
        int l, r, t = move / 2, n = h.length, who = me, passes = 0;
        if (g.line.isEmpty()) {
            l = LOW[t];
            r = HIGH[t];
        } else {
            l = g.left();
            r = g.right();
            if (move % 2 == 1) r = other(t, r);
            else l = other(t, l);
        }
        h[who] &= ~(1 << t);
        while (true) {
            if (h[who] == 0) break;
            who = (who + 1) % n;
            int can = h[who] & (WITH[l] | WITH[r]);
            while (can == 0 && left > 0) {
                h[who] |= 1 << pile[--left];
                can = h[who] & (WITH[l] | WITH[r]);
            }
            if (can == 0) {
                if (++passes >= n) {
                    who = -1;
                    break;
                }
                continue;
            }
            passes = 0;
            int best = -1;
            t = 0;
            for (int m = can; m != 0; m &= m - 1) {
                int q = Integer.numberOfTrailingZeros(m), v = weight(q);
                if (v > best) {
                    best = v;
                    t = q;
                }
            }
            h[who] &= ~(1 << t);
            if ((WITH[r] >> t & 1) != 0) r = other(t, r);
            else l = other(t, l);
        }
        int sum = 0, low = 999, win = who;
        int[] p = new int[n];
        for (int i = 0; i < n; i++) {
            for (int m = h[i]; m != 0; m &= m - 1) p[i] += sum(Integer.numberOfTrailingZeros(m));
            sum += p[i];
            if (who < 0) {
                if (p[i] < low) {
                    low = p[i];
                    win = i;
                } else if (p[i] == low) win = -1;
            }
        }
        return win < 0 ? 0 : win == me ? 8 + sum - 2 * p[me] : -8 - (sum - 2 * p[win]);
    }

    private static int other(int t, int e) {
        return LOW[t] == e ? HIGH[t] : LOW[t];
    }
}

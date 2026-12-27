package com.greentable.buttons;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Two neighbors change places if that lines up three or more equal buttons. Those come off, the
 * rest drop, and new ones fall in from above. Each button that comes off sews the square below it.
 * Four in a row leave scissors, an L or a T a pincushion, and five a magnet. Plain Java. A level or
 * day always begins with the same board.
 */
final class Rules {
    private Rules() {}

    /** Kinds of button are 0 to 5; the rest can lie among them. */
    static final int KINDS = 6, SCISSORS = 6, PINS = 7, MAGNET = 8, YARN = 9, HOLE = -1;

    /** Something used, where, and the kind of button a magnet collects. */
    static final class Use {
        final int at, tool, kind;

        Use(int at, int tool, int kind) {
            this.at = at;
            this.tool = tool;
            this.kind = kind;
        }
    }

    /** One round of a move, for showing: what comes off, then how the rest drops. */
    static final class Step {
        int[] before, after, patch, need;

        /** Where each piece comes from: a square, or -1, -2... for the first, second... new one. */
        int[] from;

        /** The tool left on each square, or HOLE. */
        int[] made;

        boolean[] gone;
        boolean mixed;
        final List<Use> uses = new ArrayList<>();
    }

    static final class Board {
        final int w, h, kinds;
        final int[] at;

        /** How often each square must still be sewn, and how many of each button are wanted. */
        final int[] patch, need;

        int moves;
        private long luck;

        Board(int w, int h, int kinds, int[] at, int[] patch, int[] need, int moves, long seed) {
            this.w = w;
            this.h = h;
            this.kinds = kinds;
            this.at = at;
            this.patch = patch;
            this.need = need;
            this.moves = moves;
            luck = seed % 2147483646L + 1;
            for (int i = 0; i < 3; i++) chance(2);
        }

        Board copy() {
            Board b = new Board(w, h, kinds, at.clone(), patch.clone(), need.clone(), moves, 0);
            b.luck = luck;
            return b;
        }

        /** A whole number from 0 up to, but not including, n. */
        int chance(int n) {
            luck = luck * 48271 % 2147483647L;
            return (int) (luck * n / 2147483647L);
        }

        int unsewn() {
            int n = 0;
            for (int p : patch) if (p > 0) n++;
            return n;
        }

        boolean won() {
            for (int n : need) if (n > 0) return false;
            return unsewn() == 0;
        }

        // ---------- saving ----------
        String text() {
            StringBuilder s = new StringBuilder();
            for (int k : at) s.append(k == HOLE ? '-' : (char) ('0' + k));
            s.append(' ');
            for (int p : patch) s.append(p);
            for (int n : need) s.append(' ').append(n);
            return s.append(' ').append(moves).append(' ').append(luck).toString();
        }

        /** Puts back what text() gave. Throws IllegalArgumentException if it isn't that. */
        void read(String text) {
            String[] s = text.split(" ");
            int n = at.length;
            if (s.length != KINDS + 4 || s[0].length() != n || s[1].length() != n)
                throw new IllegalArgumentException();
            for (int i = 0; i < n; i++) {
                int k = s[0].charAt(i) == '-' ? HOLE : s[0].charAt(i) - '0', p = s[1].charAt(i);
                if ((k == HOLE) != (at[i] == HOLE) || k < HOLE || k > YARN || p < '0' || p > '2')
                    throw new IllegalArgumentException();
            }
            long[] v = new long[KINDS + 2];
            for (int i = 0; i < v.length; i++) {
                v[i] = Long.parseLong(s[i + 2]);
                if (v[i] < 0 || v[i] >= 2147483647L) throw new IllegalArgumentException();
            }
            if (v[KINDS + 1] == 0) throw new IllegalArgumentException();
            for (int i = 0; i < n; i++) {
                at[i] = s[0].charAt(i) == '-' ? HOLE : s[0].charAt(i) - '0';
                patch[i] = s[1].charAt(i) - '0';
            }
            for (int i = 0; i < KINDS; i++) need[i] = (int) v[i];
            moves = (int) v[KINDS];
            luck = v[KINDS + 1];
        }

        // ---------- what can be done ----------
        static boolean button(int k) {
            return k >= 0 && k < KINDS;
        }

        static boolean tool(int k) {
            return k >= SCISSORS && k <= MAGNET;
        }

        boolean beside(int a, int b) {
            return Math.abs(a % w - b % w) + Math.abs(a / w - b / w) == 1;
        }

        /** How many equal buttons lie in a row through this square, counting itself. */
        private int row(int q, int dx, int dy) {
            int n = 1;
            for (int s = -1; s < 2; s += 2)
                for (int x = q % w + s * dx, y = q / w + s * dy;
                        x >= 0 && y >= 0 && x < w && y < h && at[y * w + x] == at[q];
                        x += s * dx, y += s * dy) n++;
            return n;
        }

        private boolean lined(int q) {
            return button(at[q]) && (row(q, 1, 0) > 2 || row(q, 0, 1) > 2);
        }

        private void trade(int a, int b) {
            int k = at[a];
            at[a] = at[b];
            at[b] = k;
        }

        /** May these two change places? */
        boolean can(int a, int b) {
            if (!beside(a, b) || at[a] < 0 || at[b] < 0 || at[a] == YARN || at[b] == YARN)
                return false;
            if (tool(at[a]) || tool(at[b])) return true;
            trade(a, b);
            boolean ok = lined(a) || lined(b);
            trade(a, b);
            return ok;
        }

        /** Every move: two squares, or the same one twice for a tool used where it lies. */
        List<int[]> all() {
            List<int[]> out = new ArrayList<>();
            for (int q = 0; q < at.length; q++) {
                if (tool(at[q])) out.add(new int[] {q, q});
                if (q % w < w - 1 && can(q, q + 1)) out.add(new int[] {q, q + 1});
                if (q + w < at.length && can(q, q + w)) out.add(new int[] {q, q + w});
            }
            return out;
        }

        // ---------- playing ----------
        /** Plays a move from all(), and gives back what happened, round by round. */
        List<Step> play(int a, int b, boolean count) {
            List<Step> out = new ArrayList<>();
            out.add(first(a, b));
            for (Step s; (s = round(new ArrayList<>(), -1, -1)) != null; ) out.add(s);
            if (count && moves > 0) moves--;
            if (!won() && all().isEmpty()) out.add(mix());
            return out;
        }

        private Step first(int a, int b) {
            List<Use> use = new ArrayList<>();
            if (a != b) trade(a, b);
            int[] two = a == b ? new int[] {a} : new int[] {a, b};
            for (int q : two)
                if (tool(at[q])) {
                    int o = at[a + b - q];
                    use.add(new Use(q, at[q], button(o) ? o : HOLE));
                }
            return round(use, a, b);
        }

        /** The button that lies there most often, among those that stay so far. */
        private int most(boolean[] gone) {
            int[] n = new int[KINDS];
            int best = 0;
            for (int q = 0; q < at.length; q++) if (button(at[q]) && !gone[q]) n[at[q]]++;
            for (int k = 1; k < KINDS; k++) if (n[k] > n[best]) best = k;
            return best;
        }

        /** Does a tool used on q reach r? */
        private boolean reaches(Use u, int r) {
            int x = Math.abs(u.at % w - r % w), y = Math.abs(u.at / w - r / w);
            if (u.tool == SCISSORS) return x == 0 || y == 0;
            if (u.tool == PINS) return x + y <= 2;
            return u.at == r || at[r] == u.kind;
        }

        /** Buttons that lie in line come off, and so does what the tools reach. Null if nothing. */
        private Step round(List<Use> use, int a, int b) {
            int n = at.length;
            Step s = new Step();
            s.before = at.clone();
            s.gone = new boolean[n];
            s.made = new int[n];
            Arrays.fill(s.made, HOLE);
            boolean any = !use.isEmpty();
            for (int q = 0; q < n; q++) if (lined(q)) s.gone[q] = any = true;
            if (!any) return null;
            leave(s, a, b);
            for (int q = 0; q < n; q++)
                if (at[q] == YARN)
                    for (int d : new int[] {-1, 1, -w, w})
                        if (q + d >= 0
                                && q + d < n
                                && beside(q, q + d)
                                && s.gone[q + d]
                                && button(at[q + d])) s.gone[q] = true;
            for (Use u : use) s.gone[u.at] = true;
            while (!use.isEmpty()) {
                Use u = use.remove(0);
                if (u.tool == MAGNET && u.kind == HOLE) u = new Use(u.at, MAGNET, most(s.gone));
                s.uses.add(u);
                for (int q = 0; q < n; q++)
                    if (at[q] != HOLE && !s.gone[q] && reaches(u, q)) {
                        s.gone[q] = true;
                        if (tool(at[q])) use.add(new Use(q, at[q], HOLE));
                    }
            }
            for (int q = 0; q < n; q++)
                if (s.gone[q]) {
                    if (patch[q] > 0) patch[q]--;
                    if (button(at[q]) && need[at[q]] > 0) need[at[q]]--;
                }
            drop(s);
            return s;
        }

        /** Works out which tools the lines leave behind, and where. */
        private void leave(Step s, int a, int b) {
            boolean[] seen = new boolean[at.length];
            for (int q = 0; q < at.length; q++) {
                if (!s.gone[q] || seen[q]) continue;
                List<Integer> group = new ArrayList<>();
                group.add(q);
                seen[q] = true;
                int long_ = 0, corner = -1, middle = q;
                for (int i = 0; i < group.size(); i++) {
                    int c = group.get(i), across = row(c, 1, 0), down = row(c, 0, 1);
                    if (across > 2 && down > 2) corner = c;
                    long_ = Math.max(long_, Math.max(across, down));
                    for (int d = 0; d < 2; d++) {
                        if ((d == 0 ? across : down) < 3) continue;
                        for (int e = -1; e < 2; e += 2) {
                            int o = c + e * (d == 0 ? 1 : w);
                            if (o < 0 || o >= at.length || !beside(c, o) || seen[o]) continue;
                            if (at[o] != at[c]) continue;
                            seen[o] = true;
                            group.add(o);
                        }
                    }
                }
                int tool = long_ > 4 ? MAGNET : corner >= 0 ? PINS : long_ == 4 ? SCISSORS : HOLE;
                if (tool == HOLE) continue;
                group.sort(null);
                middle = corner >= 0 ? corner : group.get(group.size() / 2);
                s.made[group.contains(a) ? a : group.contains(b) ? b : middle] = tool;
            }
        }

        private void drop(Step s) {
            for (int q = 0; q < at.length; q++) if (s.made[q] != HOLE) at[q] = s.made[q];
            s.from = new int[at.length];
            for (int x = 0; x < w; x++) {
                int from = h - 1, fresh = 0;
                for (int y = h - 1; y >= 0; y--) {
                    int q = y * w + x;
                    if (s.before[q] == HOLE) {
                        s.from[q] = q;
                        continue;
                    }
                    while (from >= 0 && !stays(s, from * w + x)) from--;
                    if (from >= 0) {
                        s.from[q] = from * w + x;
                        at[q] = at[from-- * w + x];
                    } else {
                        s.from[q] = --fresh;
                        at[q] = chance(kinds);
                    }
                }
            }
            s.after = at.clone();
            s.patch = patch.clone();
            s.need = need.clone();
        }

        private static boolean stays(Step s, int q) {
            return s.before[q] != HOLE && (!s.gone[q] || s.made[q] != HOLE);
        }

        /** Lays the pieces out afresh, so that nothing is in line yet and something can be. */
        Step mix() {
            Step s = new Step();
            s.mixed = true;
            s.before = at.clone();
            s.gone = new boolean[at.length];
            s.from = new int[at.length];
            List<Integer> free = new ArrayList<>();
            for (int q = 0; q < at.length; q++) {
                s.from[q] = q;
                if (at[q] != HOLE && at[q] != YARN) free.add(q);
            }
            for (int tries = 0; ; tries++) {
                for (int i = free.size() - 1; i > 0; i--) {
                    int p = free.get(i), q = free.get(chance(i + 1)), f = s.from[p];
                    trade(p, q);
                    s.from[p] = s.from[q];
                    s.from[q] = f;
                }
                if (tidy() && !all().isEmpty()) break;
                // too few of a kind left to line up: scissors always give a way on
                if (tries == 200) {
                    at[free.get(0)] = SCISSORS;
                    if (tidy()) break;
                }
                if (tries > 200) for (int q : free) if (lined(q)) at[q] = chance(kinds);
            }
            s.after = at.clone();
            s.patch = patch.clone();
            s.need = need.clone();
            return s;
        }

        private boolean tidy() {
            for (int q = 0; q < at.length; q++) if (lined(q)) return false;
            return true;
        }

        // ---------- hints ----------
        /** What a move is worth: only what can be seen now, not which buttons will fall in. */
        double worth(int[] m) {
            Board b = copy();
            Step s = b.first(m[0], m[1]);
            double v = 0;
            for (int q = 0; q < at.length; q++) {
                if (!s.gone[q]) continue;
                v += .1 + .02 * (q / w);
                if (patch[q] > 0) v += 3;
                if (s.before[q] == YARN) v += 1.5;
            }
            for (int k = 0; k < KINDS; k++) v += 2 * (need[k] - b.need[k]);
            for (int t : s.made) if (t != HOLE) v += t == MAGNET ? 8 : t == PINS ? 5 : 4;
            for (Use u : s.uses) v -= u.tool == MAGNET ? 9 : 6;
            return b.won() ? v + 1000 : v;
        }

        int[] hint() {
            int[] best = null;
            double top = -1e9;
            for (int[] m : all()) {
                double v = worth(m);
                if (v > top) {
                    top = v;
                    best = m;
                }
            }
            return best;
        }
    }

    // ---------- levels ----------
    /** How the quilt of a level looks: which of four cloths lies on a square. */
    static int cloth(int level, int w, int h, int q) {
        int x = Math.min(q % w, w - 1 - q % w), y = Math.min(q / w, h - 1 - q / w);
        switch (level * 5 % 7) {
            case 0:
                return (x + y) % 4;
            case 1:
                return Math.min(x, y) % 4;
            case 2:
                return x % 2 * 2 + y % 2;
            case 3:
                return (x * y + x) % 4;
            case 4:
                return (Math.abs(x - y)) % 4;
            case 5:
                return (x + 2 * y) % 4;
            default:
                return (x + y) % 2 == 0 ? x % 2 : 2 + y % 2;
        }
    }

    /** Is there a square here? Most boards are whole; some lack corners or have gaps. */
    private static boolean there(int shape, int w, int h, int x, int y) {
        int a = Math.min(x, w - 1 - x), b = Math.min(y, h - 1 - y);
        switch (shape) {
            case 1:
                return a + b > 0;
            case 2:
                return a + b > 1;
            case 3:
                return a != w / 2 || b > 0;
            case 4:
                return a != w / 2 || b != h / 2 - (h % 2 == 0 ? 1 : 0);
            case 5:
                return a != 1 || b != 1;
            default:
                return true;
        }
    }

    /** Has this square to be sewn? */
    private static boolean sewn(int style, int w, int h, int x, int y) {
        int a = Math.min(x, w - 1 - x), b = Math.min(y, h - 1 - y);
        switch (style) {
            case 0:
                return a > 0 && b > 0;
            case 1:
                return (x + y) % 2 == 0;
            case 2:
                return a + b >= w / 2;
            case 3:
                return a == w / 2 || a == w / 2 - 1 || b == h / 2 - 1;
            case 4:
                return b > 0 && (a + b) % 3 != 0;
            case 5:
                return Math.min(a, b) % 2 == 0;
            default:
                return true;
        }
    }

    /** Levels go on for ever; after the last with a number of moves of its own, some come again. */
    private static int plan(int level) {
        int n = Moves.LIST.length;
        return level <= n ? level : n - 199 + (level - n - 1) % 200;
    }

    static Board level(int level) {
        int p = plan(level);
        return deal(p, level * 7919L + 5, Moves.LIST[p - 1]);
    }

    /** Which level's quilt a day has. */
    static int planFor(long day) {
        return 21 + (int) (day * 31 % (Moves.LIST.length - 20));
    }

    static Board daily(long day) {
        int p = planFor(day);
        return deal(p, day, Moves.LIST[p - 1] + 2);
    }

    private static int kinds(int p) {
        return p < 5 ? 4 : p > 30 && p % 4 == 2 ? 6 : 5;
    }

    /** Some levels are about collecting buttons, and have nothing to sew. */
    private static boolean collects(int p) {
        return p > 3 && p % 5 == 4;
    }

    static boolean sews(int level) {
        return !collects(plan(level));
    }

    /** Which buttons a level asks for. */
    static boolean[] wants(int level) {
        int p = plan(level), first = p % kinds(p);
        boolean[] out = new boolean[KINDS];
        out[first] = collects(p) || p > 10 && p % 5 == 1;
        if (collects(p) && p > 8) out[(first + 2) % kinds(p)] = true;
        return out;
    }

    static Board deal(int p, long seed, int moves) {
        int w = p < 4 ? 6 : 7, h = p < 4 ? 6 : p < 11 ? 7 : p < 41 || p % 3 > 0 ? 8 : 9;
        int kinds = kinds(p);
        int shape = p < 6 ? 0 : p % 2 == 0 ? 0 : 1 + p / 2 % 5;
        int style = p == 1 ? 0 : p * 3 % 7;
        boolean collect = collects(p);
        int[] at = new int[w * h], patch = new int[w * h], need = new int[KINDS];
        for (int q = 0; q < at.length; q++) {
            int x = q % w, y = q / w, a = Math.min(x, w - 1 - x), b = Math.min(y, h - 1 - y);
            if (!there(shape, w, h, x, y)) {
                at[q] = HOLE;
                continue;
            }
            if (!collect && sewn(style, w, h, x, y))
                patch[q] = p > 12 && p % 4 == 3 && a > 1 && b > 1 ? 2 : 1;
            // rows of yarn in the way, never at the very top, where it would only fall
            if (p > 14 && p % 6 == 5 && y == h - 2 && x % 2 == 0) at[q] = YARN;
            if (p > 30 && p % 6 == 2 && y == h / 2 && (x == 1 || x == w - 2)) at[q] = YARN;
        }
        boolean[] want = wants(p);
        for (int k = 0; k < KINDS; k++)
            if (want[k]) need[k] = collect ? 14 + Math.min(p / 8, 10) : 10;
        Board b = new Board(w, h, kinds, at, patch, need, moves, seed);
        do {
            for (int q = 0; q < at.length; q++)
                if (at[q] != HOLE && at[q] != YARN) at[q] = HOLE - 1;
            for (int q = 0; q < at.length; q++)
                if (at[q] < HOLE) do at[q] = b.chance(kinds); while (b.lined(q));
        } while (b.all().isEmpty());
        return b;
    }
}

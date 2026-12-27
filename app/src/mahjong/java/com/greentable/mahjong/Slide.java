package com.greentable.mahjong;

import static com.greentable.app.Chance.mix;
import static com.greentable.app.Chance.rng;

import com.greentable.mahjong.Rules.Tile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * The sliding game: the tiles lie flat on a grid, x and y being their column and row. A tile
 * slides along its row or column, pushing the tiles ahead of it into the gaps,
 * and clears together with an equal tile that it faces, with nothing between them. Without a match
 * everything slides back. Plain Java. A level or day always gives the same board.
 */
final class Slide {
    private Slide() {}

    /** Columns and rows of the first boards in Easy, Normal and Expert. */
    private static final int[][][] SIZES = {
        {{4, 4}, {4, 5}, {4, 6}, {5, 6}, {6, 6}, {6, 7}, {6, 8}},
        {{4, 5}, {4, 6}, {5, 6}, {6, 6}, {6, 7}, {6, 8}, {7, 8}, {8, 8}, {8, 9}, {8, 10}},
        {{6, 8}, {7, 8}, {8, 8}, {8, 9}, {8, 10}, {9, 10}, {10, 10}, {10, 11}, {10, 12}}
    };

    static final int[] DX = {-1, 1, 0, 0}, DY = {0, 0, -1, 1};

    /** After the first boards, the four largest sizes take turns. */
    static int[] sizeFor(int level, int hard) {
        int[][] all = SIZES[hard];
        int n = all.length;
        return all[level <= n ? level - 1 : n - 4 + level * 3 % 4];
    }

    static int[] sizeOn(long day, int hard) {
        int[][] all = SIZES[hard];
        return all[all.length - 3 + (int) (day % 3)];
    }

    /**
     * Tile i slides n places in direction d, or stays where it is when n is 0, and clears with tile
     * j.
     */
    static final class Move {
        final int i, j, d, n;

        Move(int i, int j, int d, int n) {
            this.i = i;
            this.j = j;
            this.d = d;
            this.n = n;
        }
    }

    /** Which tile lies where; -1 for a gap. */
    static final class Grid {
        final List<Tile> T;
        final int cols, rows;
        final int[] at;

        Grid(List<Tile> T, int cols, int rows) {
            this.T = T;
            this.cols = cols;
            this.rows = rows;
            at = new int[cols * rows];
            Arrays.fill(at, -1);
            for (int i = 0; i < T.size(); i++) if (T.get(i).alive) at[cell(i)] = i;
        }

        int cell(int i) {
            Tile t = T.get(i);
            return (int) t.y * cols + (int) t.x;
        }

        boolean in(int x, int y) {
            return x >= 0 && y >= 0 && x < cols && y < rows;
        }

        /** How far tile i can go: the number of gaps ahead of it. */
        int room(int i, int d) {
            int n = 0, x = (int) T.get(i).x + DX[d], y = (int) T.get(i).y + DY[d];
            for (; in(x, y); x += DX[d], y += DY[d]) if (at[y * cols + x] < 0) n++;
            return n;
        }

        /**
         * The tiles that move when i goes n places, i first. How far each one goes is n less the
         * gaps between, which may be a part of a place.
         */
        List<Integer> pushed(int i, int d, double n) {
            List<Integer> out = new ArrayList<>();
            int x = (int) T.get(i).x, y = (int) T.get(i).y;
            for (; in(x, y) && n > 0; x += DX[d], y += DY[d]) {
                int k = at[y * cols + x];
                if (k < 0) n--;
                else out.add(k);
            }
            return out;
        }

        double goes(int i, int k, int d, double n) {
            int gaps = 0, x = (int) T.get(i).x, y = (int) T.get(i).y, end = cell(k);
            for (; y * cols + x != end; x += DX[d], y += DY[d]) if (at[y * cols + x] < 0) gaps++;
            return Math.max(0, n - gaps);
        }

        /** The first tile seen from a place, or -1. */
        int look(int x, int y, int d) {
            for (x += DX[d], y += DY[d]; in(x, y); x += DX[d], y += DY[d])
                if (at[y * cols + x] >= 0) return at[y * cols + x];
            return -1;
        }

        /** The nearest equal tile that tile i faces, or -1. */
        int match(int i) {
            Tile t = T.get(i);
            int best = -1;
            double near = 1e9;
            for (int d = 0; d < 4; d++) {
                int j = look((int) t.x, (int) t.y, d);
                if (j < 0 || T.get(j).face != t.face) continue;
                double q = Math.abs(T.get(j).x - t.x) + Math.abs(T.get(j).y - t.y);
                if (q < near) {
                    near = q;
                    best = j;
                }
            }
            return best;
        }

        /**
         * Moves the tiles, and gives back each one that moved with the place it came from: tile,
         * place, tile, place.
         */
        int[] slide(int i, int d, int n) {
            List<Integer> p = pushed(i, d, n);
            int[] from = new int[2 * p.size()], far = new int[p.size()];
            for (int k = 0; k < far.length; k++) {
                from[2 * k] = p.get(k);
                from[2 * k + 1] = cell(p.get(k));
                far[k] = (int) goes(i, p.get(k), d, n);
            }
            for (int k = 0; k < far.length; k++) at[from[2 * k + 1]] = -1;
            for (int k = 0; k < far.length; k++) {
                Tile t = T.get(p.get(k));
                t.x += DX[d] * far[k];
                t.y += DY[d] * far[k];
                at[cell(p.get(k))] = p.get(k);
            }
            return from;
        }

        void back(int[] from, int start) {
            for (int k = start; k < from.length; k += 2) at[cell(from[k])] = -1;
            for (int k = start; k < from.length; k += 2) {
                Tile t = T.get(from[k]);
                t.x = from[k + 1] % cols;
                t.y = from[k + 1] / cols;
                at[from[k + 1]] = from[k];
            }
        }

        void clear(int i, int j) {
            at[cell(i)] = at[cell(j)] = -1;
            T.get(i).alive = T.get(j).alive = false;
        }

        /**
         * The pair that would clear if i went n places: i itself and the equal tile it then faces.
         * Null if there is none; the tiles it pushes never clear.
         */
        int[] tryOut(int i, int d, int n) {
            int[] from = slide(i, d, n);
            int j = match(i);
            back(from, 0);
            return j < 0 ? null : new int[] {i, j};
        }

        /**
         * Plays a move, and gives back what undoes it: the two tiles, then those that moved and
         * where from. Null, with nothing changed, if it doesn't clear a pair.
         */
        int[] play(int i, int d, int n) {
            int[] pair = tryOut(i, d, n);
            if (pair == null) return null;
            int[] from = slide(i, d, n), out = new int[from.length + 2];
            out[0] = pair[0];
            out[1] = pair[1];
            System.arraycopy(from, 0, out, 2, from.length);
            clear(pair[0], pair[1]);
            return out;
        }

        void undo(int[] u) {
            for (int k = 0; k < 2; k++) {
                T.get(u[k]).alive = true;
                at[cell(u[k])] = u[k];
            }
            back(u, 2);
        }

        /**
         * Every way for a tile to clear, those without sliding first. With any set, tiles count as
         * equal whatever is on them.
         */
        List<Move> moves(boolean any) {
            List<Move> out = new ArrayList<>();
            for (int i = 0; i < T.size(); i++)
                if (T.get(i).alive)
                    for (int d = 1; d < 4; d += 2) {
                        int j = look((int) T.get(i).x, (int) T.get(i).y, d);
                        if (j >= 0 && (any || T.get(j).face == T.get(i).face))
                            out.add(new Move(i, j, d, 0));
                    }
            // sliding changes nothing about what a tile faces ahead or behind, only what it faces
            // to its sides
            for (int i = 0; i < T.size(); i++)
                if (T.get(i).alive)
                    for (int d = 0; d < 4; d++)
                        for (int n = 1, r = room(i, d); n <= r; n++)
                            for (int s = d < 2 ? 2 : 0, e = s + 2; s < e; s++) {
                                int j =
                                        look(
                                                (int) T.get(i).x + DX[d] * n,
                                                (int) T.get(i).y + DY[d] * n,
                                                s);
                                if (j >= 0 && (any || T.get(j).face == T.get(i).face))
                                    out.add(new Move(i, j, d, n));
                            }
            return out;
        }
    }

    // ---------- dealing ----------
    static List<Tile> copy(List<Tile> T) {
        List<Tile> out = new ArrayList<>();
        for (Tile t : T) out.add(t.copy());
        return out;
    }

    static List<Tile> deal(int[] size, long seed, int hard, boolean first) {
        List<Tile> T = new ArrayList<>();
        for (int y = 0; y < size[1]; y++)
            for (int x = 0; x < size[0]; x++) T.add(new Tile(x, y, 0));
        DoubleSupplier r = rng(seed);
        // how many pairs have the same picture: the fewer, the harder a match is to find
        int alike = hard == Rules.EASY ? 4 : hard == Rules.EXPERT ? 1 : first ? 3 : 2;
        int pairs = T.size() / 2, kinds = Rules.kinds(pairs, alike);
        List<Integer> use = new ArrayList<>(), bag = new ArrayList<>();
        for (int i = 0; i < Rules.FACES; i++) use.add(i);
        mix(use, r);
        for (int i = 0; i < pairs; i++) bag.add(use.get(i % kinds));
        paint(T, size[0], size[1], bag, r);
        return T;
    }

    static void reshuffle(List<Tile> T, int cols, int rows, DoubleSupplier r) {
        List<Integer> bag = new ArrayList<>();
        boolean[] odd = new boolean[Rules.FACES];
        for (Tile t : T)
            if (t.alive) {
                if (odd[t.face]) bag.add(t.face);
                odd[t.face] = !odd[t.face];
            }
        paint(T, cols, rows, bag, r);
    }

    /**
     * Puts pictures on the tiles so that the board can be cleared: it is played through with blank
     * tiles first, and each pair that clears on the way gets one picture.
     */
    private static void paint(
            List<Tile> T, int cols, int rows, List<Integer> bag, DoubleSupplier r) {
        for (int tries = 0; ; tries++) {
            List<Tile> t = copy(T);
            Grid g = new Grid(t, cols, rows);
            List<Move> way = new ArrayList<>();
            for (int k = 0; k < bag.size(); k++) {
                List<Move> all = g.moves(true), slid = new ArrayList<>();
                for (Move m : all) if (m.n > 0) slid.add(m);
                List<Move> from = !slid.isEmpty() && r.getAsDouble() < .7 ? slid : all;
                Move m = from.get((int) (r.getAsDouble() * from.size()));
                way.add(m);
                if (m.n > 0) g.slide(m.i, m.d, m.n);
                g.clear(m.i, m.j);
            }
            // where another equal tile would get in the way, swap pictures and look again
            mix(bag, r);
            for (int fix = 0; fix < 400; fix++) {
                for (int k = 0; k < way.size(); k++)
                    T.get(way.get(k).i).face = T.get(way.get(k).j).face = bag.get(k);
                int bad = follow(T, cols, rows, way);
                if (bad < 0) return;
                int o = (int) (r.getAsDouble() * bag.size()), f = bag.get(bad);
                bag.set(bad, bag.get(o));
                bag.set(o, f);
            }
            if (tries == 20)
                return; // too few pictures to tell the pairs apart, so nearly anything will do
        }
    }

    /**
     * Plays these moves by the rules of the game; the first one that doesn't clear the pair it
     * should, or -1.
     */
    private static int follow(List<Tile> T, int cols, int rows, List<Move> way) {
        Grid g = new Grid(copy(T), cols, rows);
        for (int k = 0; k < way.size(); k++) {
            Move m = way.get(k);
            int[] u = g.play(m.i, m.d, m.n);
            if (u == null || u[0] != m.i || u[1] != m.j) return k;
        }
        return -1;
    }

    // ---------- hints ----------
    /**
     * The move to suggest: the simplest one after which a quick try still clears the whole board,
     * or just the simplest. Null if nothing can clear.
     */
    static Move hint(List<Tile> T, int cols, int rows, DoubleSupplier r) {
        Grid now = new Grid(T, cols, rows);
        List<Move> all = now.moves(false);
        if (all.isEmpty()) return null;
        all.replaceAll(
                m ->
                        new Move(
                                m.i,
                                now.tryOut(m.i, m.d, m.n)[1],
                                m.d,
                                m.n)); // of two equal tiles, the one that will clear
        all.sort((a, b) -> a.n - b.n);
        int left = 60;
        for (Move m : all)
            for (int k = 0; k < 6 && left > 0; k++, left--) {
                Grid g = new Grid(copy(T), cols, rows);
                g.play(m.i, m.d, m.n);
                if (runs(g, r)) return m;
            }
        return all.get(0);
    }

    /** Plays on by chance; whether that cleared the board. */
    static boolean runs(Grid g, DoubleSupplier r) {
        for (; ; ) {
            List<Move> o = g.moves(false);
            if (o.isEmpty()) {
                for (Tile t : g.T) if (t.alive) return false;
                return true;
            }
            Move m = o.get((int) (r.getAsDouble() * o.size()));
            g.play(m.i, m.d, m.n);
        }
    }
}

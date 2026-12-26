package com.greentable.versus;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * A game between two or more players, each a person or the computer. Plain Java.
 * A move is one number, and a game is its starting point plus the moves so far: that is all that
 * is saved, and undo plays the moves again.
 */
public abstract class Match {
    public static final int EASY = 0, MEDIUM = 1, HARD = 2;
    public String mode = "free", key = "free";
    public long seed;
    public int level, option, turn;
    public boolean over;
    public boolean[] person;
    public final List<Integer> moves = new ArrayList<>();
    protected final List<Integer> by = new ArrayList<>(); // by: who made each move

    /** Sets everything up for the first move, from the seed. */
    protected abstract void begin();

    protected abstract void apply(int move);

    public abstract boolean legal(int move);

    /** The number shown beside a player's name. */
    public abstract int points(int player);

    /**
     * What the computer would do now. Must leave the game as it is, since it runs in the
     * background.
     */
    public abstract int choose(int level, DoubleSupplier r);

    public final boolean daily() {
        return mode.equals("daily");
    }

    public final int people() {
        int n = 0;
        for (boolean p : person) if (p) n++;
        return n;
    }

    public final void start() {
        moves.clear();
        by.clear();
        over = false;
        turn = 0;
        begin();
    }

    public final void play(int move) {
        if (over || !legal(move)) throw new IllegalArgumentException("move " + move);
        moves.add(move);
        by.add(turn);
        apply(move);
    }

    /** Goes back to how things were after this many moves. */
    public final void rewind(int n) {
        List<Integer> keep = new ArrayList<>(moves.subList(0, n));
        start();
        for (int m : keep) play(m);
    }

    /**
     * Where undo goes back to, or -1: a person alone takes back their own last move and all that
     * followed it.
     */
    public int back() {
        for (int i = moves.size() - 1; i >= 0; i--) if (person[by.get(i)]) return i;
        return -1;
    }

    /** Everyone who came first. */
    public List<Integer> winners() {
        int most = Integer.MIN_VALUE;
        for (int i = 0; i < person.length; i++) most = Math.max(most, points(i));
        List<Integer> o = new ArrayList<>();
        for (int i = 0; i < person.length; i++) if (points(i) == most) o.add(i);
        return o;
    }
}

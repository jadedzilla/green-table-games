package com.greentable.dominoes;

import java.util.ArrayList;
import java.util.List;

/**
 * Where each tile of the line lies. Plain Java. A tile is 2 by 1, and the first one lies around 0,
 * 0.
 * The line runs out to both sides and folds back at the edges: the right half downwards, the left
 * half upwards, so the two never meet and tiles never move once they lie.
 */
final class Chain {
    /**
     * The middle of a tile, and how far it is turned: at 0 its first half is on the left, at 90 on
     * top.
     */
    static final class Spot {
        final float x, y;
        final int turn;

        Spot(float x, float y, int turn) {
            this.x = x;
            this.y = y;
            this.turn = turn;
        }

        boolean upright() {
            return turn % 180 != 0;
        }
    }

    /**
     * The spots of all tiles from left to right. half: how far the line may run from the middle
     * before it folds.
     */
    static List<Spot> lay(List<int[]> line, int first, float half) {
        List<Spot> o = new ArrayList<>();
        if (line.isEmpty()) return o;
        boolean twin = line.get(first)[0] == line.get(first)[1];
        List<Boolean> left = new ArrayList<>(), right = new ArrayList<>();
        for (int i = first - 1; i >= 0; i--) left.add(line.get(i)[0] == line.get(i)[1]);
        for (int i = first + 1; i < line.size(); i++) right.add(line.get(i)[0] == line.get(i)[1]);
        List<Spot> a = arm(left, twin, half), b = arm(right, twin, half);
        for (int i = a.size() - 1; i >= 0; i--)
            o.add(
                    new Spot(
                            -a.get(i).x,
                            -a.get(i).y,
                            a.get(i).turn)); // the left half is the right one turned around
        o.add(new Spot(0, 0, twin ? 90 : 0));
        o.addAll(b);
        return o;
    }

    private static List<Spot> arm(List<Boolean> twins, boolean start, float half) {
        List<Spot> o = new ArrayList<>();
        int way = 1;
        float edge = start ? .5f : 1,
                end = start ? 0 : .5f,
                y = 0,
                low =
                        start
                                ? 1
                                : .5f; // where the next tile joins on, the middle of the open half,
                                       // and how far down that reaches
        for (boolean twin : twins) {
            if (twin) {
                end = edge + way * .5f;
                o.add(new Spot(end, y, 90));
                edge += way;
                low = 1;
            } // doubles lie across the line
            else if ((edge + way * 2) * way <= half) {
                o.add(new Spot(edge + way, y, way > 0 ? 0 : 180));
                edge += way * 2;
                end = edge - way * .5f;
                low = .5f;
            } else {
                o.add(new Spot(end, y + low + 1, 90));
                y += low + 1.5f;
                way = -way;
                edge = end + way * .5f;
                low = .5f;
            } // round the corner
        }
        return o;
    }
}

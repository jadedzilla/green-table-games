package com.greentable.app;

import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * Repeatable chance: a seed always gives the same sequence, so levels and daily games are the same
 * for everyone. Plain Java.
 */
public final class Chance {
    /** Lehmer generator. */
    public static DoubleSupplier rng(long seed) {
        long[] s = {seed % 2147483646L + 1};
        DoubleSupplier f = () -> (s[0] = s[0] * 48271 % 2147483647L) / 2147483647.0;
        f.getAsDouble();
        f.getAsDouble();
        f.getAsDouble();
        return f;
    }

    public static <T> List<T> mix(List<T> a, DoubleSupplier r) {
        for (int i = a.size() - 1; i > 0; i--) {
            int j = (int) (r.getAsDouble() * (i + 1));
            T t = a.get(i);
            a.set(i, a.get(j));
            a.set(j, t);
        }
        return a;
    }
}

package io.github.halty323.tsukumogami.core;

import java.util.random.RandomGenerator;

/** A wait of {@code min} to {@code max} ticks, both included. 20 ticks are one second. */
public record Timing(long min, long max) {
    public Timing {
        if (min < 1 || max < min) throw new IllegalArgumentException("Bad timing: " + min + " to " + max);
    }

    public long next(RandomGenerator rng) {
        return rng.nextLong(min, max + 1);
    }
}

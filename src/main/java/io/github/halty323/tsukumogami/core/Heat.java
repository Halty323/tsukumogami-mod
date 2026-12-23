package io.github.halty323.tsukumogami.core;

/**
 * How hot a tatara is. It gets hotter while it runs, and cools down half as fast.
 *
 * @param warmth   0 is cold, {@link #FULL_WARMTH} is fully hot
 * @param airTicks how long the air from the bellows still lasts
 */
public record Heat(float warmth, int airTicks) {
    /** Three minutes of running. */
    public static final int FULL_WARMTH = 3_600;
    public static final int TICKS_PER_STEP = 100;
    public static final int MOST_AIR = 600;
    public static final Heat COLD = new Heat(0, 0);
    private static final float COOLING = 0.5F;
    private static final float WITH_AIR = 2;

    public Heat {
        warmth = Math.clamp(warmth, 0, FULL_WARMTH);
        airTicks = Math.clamp(airTicks, 0, MOST_AIR);
    }

    /** One tick later. */
    public Heat next(boolean running) {
        return new Heat(running ? warmth + 1 : warmth - COOLING, airTicks - 1);
    }

    /** Somebody has stepped on the bellows. */
    public Heat step() {
        return new Heat(warmth, airTicks + TICKS_PER_STEP);
    }

    /** From 0 to 1. */
    public float share() {
        return warmth / FULL_WARMTH;
    }

    public boolean isFull() {
        return warmth >= FULL_WARMTH;
    }

    /** From 1 when it's cold to 4 when it's hot and somebody works the bellows. */
    public float speed() {
        return (1 + share()) * (airTicks > 0 ? WITH_AIR : 1);
    }
}

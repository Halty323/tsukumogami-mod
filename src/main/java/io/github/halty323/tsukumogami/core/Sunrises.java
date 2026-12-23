package io.github.halty323.tsukumogami.core;

/**
 * Counts the mornings of a player, with or without sleep.
 *
 * @param day  the last one that was seen, or {@link #NONE}
 * @param seen how many sunrises there were
 */
public record Sunrises(long day, int seen) {
    private static final long NONE = Long.MIN_VALUE;
    public static final Sunrises BEFORE_THE_FIRST = new Sunrises(NONE, 0);

    /** @param clock the time of the world in ticks. It can be set back. */
    public Sunrises at(long clock) {
        long today = Math.floorDiv(clock, Mood.TICKS_PER_DAY);
        if (today == day) return this;
        return new Sunrises(today, day != NONE && today > day ? seen + 1 : seen);
    }
}

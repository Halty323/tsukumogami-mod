package io.github.halty323.tsukumogami.core;

/** Picks the frame of each layer. Every spirit moves at its own time. */
public final class LookAnimation {
    private static final int BLINK_FRAME = MoodLevel.values().length;
    private static final int BLINK_TICKS = 3;

    /** Six seconds: long enough to read a line in the chat and then look at the item. */
    private static final int CREEPY_TICKS = 120;
    public static final long NOT_CREEPY = -1;

    private LookAnimation() {}

    /**
     * @param seed the same number for the same spirit
     * @param creepyFor ticks since the spirit started to do something creepy, or {@link #NOT_CREEPY}
     */
    public static int frame(LookLayer layer, MoodLevel mood, long time, long seed, long creepyFor) {
        if (isUncanny(creepyFor)) return layer.uncannyFrame();
        // The eyes close just before and after, as if nothing had happened.
        if (layer == LookLayer.EYES && creepyFor >= 0 && creepyFor < CREEPY_TICKS) return BLINK_FRAME;
        long t = time + Math.floorMod(seed, 10_007);
        return switch (layer) {
            case BODY, PATTERN, FRAME -> 0;
            case EYES -> t % (60 + Math.floorMod(seed, 61)) < BLINK_TICKS ? BLINK_FRAME : mood.ordinal();
            // Wags three times, then rests.
            case MOUTH -> t % 140 < 48 ? (int) (t % 140 / 8 % 2) : 0;
            case CHARM -> (int) (t / 14 % 2);
            case WISP -> (int) (t / 5 % 4);
        };
    }

    public static boolean isUncanny(long creepyFor) {
        return creepyFor >= BLINK_TICKS && creepyFor < CREEPY_TICKS - BLINK_TICKS;
    }
}

package io.github.halty323.tsukumogami.core;

/** Picks the frame of each layer. Every spirit moves at its own time. */
public final class LookAnimation {
    private static final int BLINK_FRAME = MoodLevel.values().length;
    private static final int BLINK_TICKS = 3;

    private LookAnimation() {}

    /** @param seed the same number for the same spirit */
    public static int frame(LookLayer layer, MoodLevel mood, long time, long seed) {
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
}

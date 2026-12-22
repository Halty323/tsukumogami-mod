package io.github.halty323.tsukumogami.core;

/** Picks the frame of each layer. Every spirit moves at its own time. */
public final class LookAnimation {
    private static final int BLINK_FRAME = MoodLevel.values().length;
    private static final int TREMBLE_TICKS = 2;

    private LookAnimation() {}

    /** @param seed the same number for the same spirit */
    public static int frame(LookLayer layer, MoodLevel mood, long time, long seed) {
        long t = time + Math.floorMod(seed, 10_007);
        return switch (layer) {
            case BODY, PATTERN, FRAME -> 0;
            case EYES -> t % (60 + Math.floorMod(seed, 61)) < Expression.BLINK_TICKS ? BLINK_FRAME : mood.ordinal();
            // Wags three times, then rests.
            case MOUTH -> t % 140 < 48 ? (int) (t % 140 / 8 % 2) : 0;
            case CHARM -> (int) (t / 14 % 2);
            case WISP -> (int) (t / 5 % 4);
        };
    }

    /** Closed eyes, and nothing moves. */
    public static int sleepingFrame(LookLayer layer) {
        return layer == LookLayer.EYES ? BLINK_FRAME : 0;
    }

    /** The frame while the expression lasts. */
    public static int frame(LookLayer layer, Expression expression, long time) {
        if (expression.blinksAt(time)) return layer == LookLayer.EYES ? BLINK_FRAME : 0;
        return switch (expression.type()) {
            case UNCANNY -> layer.uncannyFrame();
            case SCARED -> layer.scaredFrame((int) ((time - expression.since()) / TREMBLE_TICKS));
        };
    }
}

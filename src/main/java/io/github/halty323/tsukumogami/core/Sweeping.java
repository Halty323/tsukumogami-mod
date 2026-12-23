package io.github.halty323.tsukumogami.core;

/**
 * What one player sees of a broom that thinks it's alone: at night it sweeps. When it notices the player's look, it drops
 * and pretends to be a broom. A little later than it should.
 */
public final class Sweeping {
    /** How long it takes the broom to notice that somebody looks. */
    static final int NOTICES_AFTER = 12;
    static final int FALLS_FOR = 6;
    /** It waits until it's really safe. */
    static final int GETS_UP_AFTER = 50;
    private static final int GETS_UP_FOR = 16;
    private static final int STROKE_TICKS = 14;

    private int watched;
    private int unwatched;
    private boolean sweeps;
    private int strokes;
    private float up;
    private float upBefore;

    /**
     * Runs 20 times per second.
     *
     * @return whether the broom has just begun a stroke, which can be heard
     */
    public boolean tick(boolean night, boolean isSeen) {
        watched = isSeen ? watched + 1 : 0;
        unwatched = isSeen ? 0 : unwatched + 1;
        if (!night || watched >= NOTICES_AFTER) sweeps = false;
        else if (unwatched >= GETS_UP_AFTER) sweeps = true;
        upBefore = up;
        up = Math.clamp(up + (sweeps ? 1F / GETS_UP_FOR : -1F / FALLS_FOR), 0, 1);
        if (up < 1) return false;
        return strokes++ % STROKE_TICKS == 0;
    }

    /** 0 lies on the ground, 1 stands. */
    public float up(float partialTicks) {
        return upBefore + (up - upBefore) * partialTicks;
    }

    /** From -1 to 1 and back, where the broom is in its stroke. */
    public float stroke(float partialTicks) {
        return (float) Math.sin((strokes + (up == 1 ? partialTicks : 0)) * Math.PI / STROKE_TICKS);
    }
}

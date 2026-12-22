package io.github.halty323.tsukumogami.core;

/** The layers of a spirit item, drawn in this order. */
public enum LookLayer {
    // These belong to the item.
    BODY(false, 1, 0),
    PATTERN(false, 1, 0),
    FRAME(false, 1, 0),
    // These belong to the spirit, and move with it.
    /** Frames: one for each {@link MoodLevel}, the blink, uncanny. */
    EYES(true, 7, 6),
    MOUTH(true, 3, 2),
    CHARM(true, 2, 0),
    WISP(true, 5, 4);

    private final boolean bySpirit;
    private final int frames;
    private final int uncannyFrame;

    LookLayer(boolean bySpirit, int frames, int uncannyFrame) {
        this.bySpirit = bySpirit;
        this.frames = frames;
        this.uncannyFrame = uncannyFrame;
    }

    public boolean bySpirit() {
        return bySpirit;
    }

    /** How many pictures stand side by side in a sheet of this layer. */
    public int frames() {
        return frames;
    }

    /** The picture shown while the spirit does something creepy. */
    public int uncannyFrame() {
        return uncannyFrame;
    }
}

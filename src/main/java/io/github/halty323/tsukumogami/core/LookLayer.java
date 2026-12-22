package io.github.halty323.tsukumogami.core;

/** The layers of a spirit item, drawn in this order. */
public enum LookLayer {
    // These belong to the item.
    BODY(false, 1),
    PATTERN(false, 1),
    FRAME(false, 1),
    // These belong to the spirit, and move with it.
    /** Frames: one for each {@link MoodLevel}, then the blink. */
    EYES(true, 6),
    MOUTH(true, 2),
    CHARM(true, 2),
    WISP(true, 4);

    private final boolean bySpirit;
    private final int frames;

    LookLayer(boolean bySpirit, int frames) {
        this.bySpirit = bySpirit;
        this.frames = frames;
    }

    public boolean bySpirit() {
        return bySpirit;
    }

    /** How many pictures stand side by side in a sheet of this layer. */
    public int frames() {
        return frames;
    }
}

package io.github.halty323.tsukumogami.core;

/** The layers of a spirit item, drawn in this order. */
public enum LookLayer {
    // These belong to the item.
    BODY(false, 1, false),
    PATTERN(false, 1, false),
    FRAME(false, 1, false),
    // These belong to the spirit, and move with it.
    /** Usual frames: one for each {@link MoodLevel}, then the blink. */
    EYES(true, 6, true),
    MOUTH(true, 2, true),
    CHARM(true, 2, false),
    WISP(true, 4, true);

    /** Uncanny, and two that take turns while scared. */
    private static final int EXPRESSION_FRAMES = 3;

    private final boolean bySpirit;
    private final int usualFrames;
    private final boolean drawsExpressions;

    LookLayer(boolean bySpirit, int usualFrames, boolean drawsExpressions) {
        this.bySpirit = bySpirit;
        this.usualFrames = usualFrames;
        this.drawsExpressions = drawsExpressions;
    }

    public boolean bySpirit() {
        return bySpirit;
    }

    /** How many pictures stand side by side in a sheet of this layer. */
    public int frames() {
        return usualFrames + (drawsExpressions ? EXPRESSION_FRAMES : 0);
    }

    /** Shown while the spirit does something creepy. */
    public int uncannyFrame() {
        return drawsExpressions ? usualFrames : 0;
    }

    /**
     * Shown while the spirit is scared. A layer without pictures for it uses its usual ones.
     *
     * @param step counts up, and the frames take turns
     */
    public int scaredFrame(int step) {
        return drawsExpressions ? usualFrames + 1 + step % 2 : step % usualFrames;
    }
}

package io.github.halty323.tsukumogami.core;

/** How strong a spirit's power is. A happier spirit helps more, but even a furious one helps. */
public final class PowerLevel {
    private PowerLevel() {}

    /** @return 1 to 3 */
    public static int of(MoodLevel mood) {
        return switch (mood) {
            case FURIOUS, UPSET -> 1;
            case CALM -> 2;
            case HAPPY, DEVOTED -> 3;
        };
    }
}

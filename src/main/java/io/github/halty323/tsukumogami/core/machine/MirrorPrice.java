package io.github.halty323.tsukumogami.core.machine;

/**
 * What a mirror wants for one copy.
 *
 * @param items      how much the things together have to be worth. One kind pays at most half of it
 * @param kinds      how many different creatures have to die
 * @param dimensions from how many dimensions they have to come
 */
public record MirrorPrice(double items, int kinds, int dimensions) {
    /** From this value on, copies are never quite ordinary. */
    public static final double VALUABLE = 256;
    public static final double DEAR = 1_024;
    public static final double PRECIOUS = 4_096;
    public static final double TREASURE = 16_384;
    /** Copying never pays for itself. */
    private static final double TIMES_VALUE = 2;
    /** Each further copy on the same day costs a quarter more. */
    private static final double GREED = 1.25;
    /** Even the cheapest thing costs something. */
    private static final double LEAST = 1;

    /** @param factor from the settings */
    public static MirrorPrice of(double value, int copiesToday, double factor) {
        double items = Math.ceil(Math.max(LEAST, value * TIMES_VALUE * factor * Math.pow(GREED, copiesToday)) - 1e-6);
        return new MirrorPrice(items, kinds(value), value >= TREASURE ? 2 : 1);
    }

    private static int kinds(double value) {
        if (value < VALUABLE) return 0;
        if (value < DEAR) return 1;
        if (value < PRECIOUS) return 3;
        return value < TREASURE ? 5 : 7;
    }

    /** How much one kind of thing can pay. */
    public double mostOfOneKind() {
        return items / 2;
    }
}

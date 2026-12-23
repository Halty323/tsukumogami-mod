package io.github.halty323.tsukumogami.core;

/** How to look at something as if it were several times nearer. */
public final class Zoom {
    // How Minecraft turns the mouse setting into speed: the third power of 0.6 * setting + 0.2.
    private static final double FASTER = 0.6;
    private static final double SLOWEST = 0.2;

    private Zoom() {}

    /** The angle of view in which everything looks {@code times} as large as at {@code degrees}. */
    public static double angle(double degrees, double times) {
        return Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(degrees / 2)) / times));
    }

    /** The mouse setting that turns the player {@code times} slower, so that a movement looks as fast as before. */
    public static double mouseSetting(double setting, double times) {
        return ((setting * FASTER + SLOWEST) / Math.cbrt(times) - SLOWEST) / FASTER;
    }
}

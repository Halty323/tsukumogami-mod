package io.github.halty323.tsukumogami.core;

import java.util.Optional;

/**
 * The three streets around the square in Kakuriyo. Whoever walks into the fog of one of them comes out of another one, and keeps walking.
 * It works because the last houses are there twice, so both places look the same. The city's building plan in {@code city/square.json} has to
 * fit to these numbers.
 */
public final class Streets {
    /** The middle of the square, between two blocks. */
    private static final double MIDDLE_X = 0.5;
    private static final double MIDDLE_Z = 10.5;
    /** From there to the first house of a street. */
    private static final double SQUARE = 43.5;
    /** Half of a street, with its houses. */
    private static final double HALF_WIDTH = 11.5;
    /** So far the streets in the west and the east go before they lead into each other. They are short, so that the game always knows both ends. */
    private static final double SIDE_LENGTH = 32;
    /** The one in the south leads back to itself, so it can be longer. */
    private static final double SOUTH_LENGTH = 48;
    /** From where to where somebody goes: into the west out of the east, for example. */
    private static final double ACROSS = 2 * (SQUARE + SIDE_LENGTH);

    private static final float FAR = 260;
    private static final float ON_THE_SQUARE = 150;
    private static final float IN_THE_DARK = 9;
    /** Nobody sees more than their own feet when it happens. */
    private static final float AT_THE_TURN = 2.5F;
    private static final double TURN_FOG = 4;
    /** Beyond the houses, there is nothing. */
    private static final double EDGE = 30;
    private static final double LOWEST = 46;
    private static final double HIGHEST = 130;

    private Streets() {}

    /**
     * Add this to the place of a player.
     *
     * @param turns whether they look in the opposite direction afterwards
     */
    public record Step(double x, double z, boolean turns) {}

    /** @return empty as long as nobody has gone too far */
    public static Optional<Step> at(double x, double z) {
        double east = x - MIDDLE_X;
        double south = z - MIDDLE_Z;
        if (Math.abs(south) <= HALF_WIDTH && Math.abs(east) > SQUARE + SIDE_LENGTH) return Optional.of(new Step(-Math.copySign(ACROSS, east), 0, false));
        double beyond = south - SQUARE - SOUTH_LENGTH;
        if (Math.abs(east) <= HALF_WIDTH && beyond > 0) return Optional.of(new Step(-2 * east, -2 * beyond, true));
        return Optional.empty();
    }

    /** How far somebody can see. */
    public static float sight(double x, double z) {
        double east = Math.abs(x - MIDDLE_X);
        double south = z - MIDDLE_Z;
        if (Math.abs(south) <= HALF_WIDTH + 1 && east > SQUARE - 8) return in(east - SQUARE, SIDE_LENGTH);
        if (east <= HALF_WIDTH + 1 && south > SQUARE - 8) return in(south - SQUARE, SOUTH_LENGTH);
        return FAR;
    }

    /** @param deep how far into the street. It begins a little before the first house */
    private static float in(double deep, double length) {
        double left = Math.abs(length - deep);
        if (left < TURN_FOG) return (float) (AT_THE_TURN + (IN_THE_DARK - AT_THE_TURN) * left / TURN_FOG);
        double part = Math.clamp((deep + 8) / (length - 8 + 8 - TURN_FOG), 0, 1);
        // Half as far after every few steps
        return (float) (ON_THE_SQUARE * Math.pow(IN_THE_DARK / ON_THE_SQUARE, Math.pow(part, 0.7))) + (float) ((FAR - ON_THE_SQUARE) * Math.pow(1 - part, 6));
    }

    /** Whether somebody has climbed out of the city, or fallen out of it. */
    public static boolean isOutside(double x, double y, double z) {
        double east = Math.abs(x - MIDDLE_X);
        double south = z - MIDDLE_Z;
        return y < LOWEST || y > HIGHEST || east > SQUARE + SIDE_LENGTH + EDGE || south > SQUARE + SOUTH_LENGTH + EDGE || -south > SQUARE + EDGE;
    }
}

package io.github.halty323.tsukumogami.core;

/** How Minecraft's gravity works for a player in the air. */
public final class Jump {
    private static final double GRAVITY = 0.08;
    private static final double AIR = 0.98;
    /** To land on blocks and not only touch them. A usual jump of 1 block has the same reserve. */
    private static final double RESERVE = 0.2;
    private static final double STEP = 0.005;

    private Jump() {}

    /** How fast somebody must leave the ground to get just above {@code blocks} blocks. */
    public static double speedFor(double blocks) {
        double speed = 0;
        while (highestPoint(speed) < blocks + RESERVE) speed += STEP;
        return speed;
    }

    private static double highestPoint(double speed) {
        double height = 0;
        for (double rising = speed; rising > 0; rising = (rising - GRAVITY) * AIR) height += rising;
        return height;
    }
}

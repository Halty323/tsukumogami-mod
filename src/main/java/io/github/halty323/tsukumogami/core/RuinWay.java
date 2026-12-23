package io.github.halty323.tsukumogami.core;

import java.util.Optional;

/**
 * What the living book knows about the way to an abandoned farm.
 *
 * @param ruin       the farm that it leads to, until the player has been there
 * @param searchedAt where it has looked for one the last time
 */
public record RuinWay(Optional<Place> ruin, Optional<Place> searchedAt) {
    public static final RuinWay UNKNOWN = new RuinWay(Optional.empty(), Optional.empty());
    /** Looking again nearby would find nothing again, and take as long. */
    private static final int BLOCKS_BEFORE_SEARCHING_AGAIN = 1_000;
    static final int NEAR = 48;

    public boolean isWorthSearching(Place here) {
        return ruin.isEmpty() && searchedAt.filter(place -> place.isWithin(BLOCKS_BEFORE_SEARCHING_AGAIN, here)).isEmpty();
    }

    /** From there, everything looks new again. */
    public RuinWay afterVisit() {
        return UNKNOWN;
    }

    /** How the page describes the way: 0 is north, and 90 is east. */
    public record Direction(float degrees, int blocks) {
        private static final String[] NAMES = {"north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west"};

        public static Direction of(double x, double z, Place to) {
            double dx = to.x() - x;
            double dz = to.z() - z;
            return new Direction((float) Math.toDegrees(Math.atan2(dx, -dz)), (int) Math.hypot(dx, dz));
        }

        public String name() {
            return NAMES[Math.floorMod(Math.round(degrees / 45), NAMES.length)];
        }

        public boolean isNear() {
            return blocks < NEAR;
        }

        /** The book only smells it. It can't count steps. */
        public int roundedBlocks() {
            int step = blocks < 200 ? 10 : blocks < 1_000 ? 50 : 100;
            return Math.round((float) blocks / step) * step;
        }
    }
}

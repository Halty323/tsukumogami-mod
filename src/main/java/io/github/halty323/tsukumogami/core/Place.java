package io.github.halty323.tsukumogami.core;

/**
 * Where something happened.
 *
 * @param dimension its id, such as {@code minecraft:overworld}
 */
public record Place(String dimension, int x, int y, int z) {
    /** Measured without height, because the place itself may be in the void or inside a wall. */
    public boolean isWithin(int blocks, Place other) {
        return dimension.equals(other.dimension) && Math.hypot((double) x - other.x, (double) z - other.z) <= blocks;
    }
}

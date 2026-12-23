package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class RuinWayTest {
    private static Place at(int x, int z) {
        return new Place("minecraft:overworld", x, 64, z);
    }

    private static RuinWay.Direction from(double x, double z, int toX, int toZ) {
        return RuinWay.Direction.of(x, z, at(toX, toZ));
    }

    @Test void directionsHaveTheirNames() {
        assertEquals("north", from(0, 0, 10, -500).name());
        assertEquals("north_east", from(0, 0, 300, -300).name());
        assertEquals("east", from(0, 0, 500, 0).name());
        assertEquals("south_east", from(0, 0, 300, 250).name());
        assertEquals("south", from(0, 0, 0, 500).name());
        assertEquals("south_west", from(0, 0, -300, 300).name());
        assertEquals("west", from(0, 0, -500, 20).name());
        assertEquals("north_west", from(0, 0, -300, -300).name());
        assertEquals("north", from(1_000, 1_000, 1_000, 0).name());
    }

    @Test void distancesAreRounded() {
        assertEquals(130, from(0, 0, 132, 0).roundedBlocks());
        assertEquals(650, from(0, 0, 0, -637).roundedBlocks());
        assertEquals(2_100, from(0, 0, 2_140, 0).roundedBlocks());
    }

    @Test void nearIsNotAWay() {
        assertTrue(from(0, 0, 30, 30).isNear());
        assertFalse(from(0, 0, 40, 40).isNear());
    }

    @Test void searchingAgainNeedsALongWay() {
        assertTrue(RuinWay.UNKNOWN.isWorthSearching(at(0, 0)));
        var nothingThere = new RuinWay(Optional.empty(), Optional.of(at(0, 0)));
        assertFalse(nothingThere.isWorthSearching(at(900, 0)));
        assertTrue(nothingThere.isWorthSearching(at(1_100, 0)));
        assertFalse(new RuinWay(Optional.of(at(300, 0)), Optional.of(at(0, 0))).isWorthSearching(at(5_000, 0)));
    }
}

package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class PowersTest {
    private static final float CLOSE_ENOUGH = 0.0001F;

    @Test void severalBroomsSweepMoreArrows() {
        assertEquals(0, Powers.sweepChance(List.of()));
        assertEquals(0.07F, Powers.sweepChance(List.of(2)), CLOSE_ENOUGH);
        assertEquals(0.27F, Powers.sweepChance(List.of(2, 3, 3)), CLOSE_ENOUGH);
        assertEquals(0.4F, Powers.sweepChance(List.of(3, 3, 3, 3)), CLOSE_ENOUGH);
    }

    /** Four happy brooms with two lenses each would sweep 64% aside. */
    @Test void someArrowsAlwaysHit() {
        assertEquals(0.6F, Powers.sweepChance(List.of(5, 5, 5, 5)), CLOSE_ENOUGH);
    }

    @Test void lanternsSeeFurtherWithLenses() {
        assertEquals(11, Powers.oreRadius(5));
        assertEquals(24, Powers.monsterRadius(5, 1));
        assertEquals(30, Powers.monsterRadius(5, 4));
    }
}

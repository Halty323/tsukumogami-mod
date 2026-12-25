package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HeatTest {
    private static Heat after(Heat heat, int ticks, boolean running) {
        for (int i = 0; i < ticks; i++) heat = heat.next(running);
        return heat;
    }

    @Test void coldHeatIsNeverSlowerThanNormal() {
        for (int warmth = 0; warmth <= Heat.FULL_WARMTH; warmth += 100) {
            for (int air = 0; air <= Heat.MOST_AIR; air += 50) {
                assertTrue(new Heat(warmth, air).speed() >= 1, warmth + " " + air);
            }
        }
        assertEquals(1, Heat.COLD.speed());
    }

    @Test void fullSpeed() {
        assertEquals(4, new Heat(3_600, 1).speed());
        assertEquals(2, new Heat(3_600, 0).speed());
        assertEquals(2, Heat.COLD.step().speed());
    }

    @Test void hotAfterThreeMinutesAndColdAfterSix() {
        assertFalse(after(Heat.COLD, 3_599, true).isFull());
        var hot = after(Heat.COLD, 3_600, true);
        assertTrue(hot.isFull());
        assertEquals(hot, after(hot, 1_000, true));
        assertTrue(after(hot, 7_199, false).warmth() > 0);
        assertEquals(Heat.COLD, after(hot, 7_200, false));
        assertEquals(Heat.COLD, after(Heat.COLD, 10, false));
    }

    @Test void airStopsAt600Ticks() {
        var heat = Heat.COLD;
        for (int steps = 1; steps <= 10; steps++) {
            heat = heat.step();
            assertEquals(Math.min(600, 100 * steps), heat.airTicks());
        }
        assertEquals(0, after(heat, 600, true).airTicks());
        assertEquals(1, after(heat, 599, true).airTicks());
    }
}

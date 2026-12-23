package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SweepingTest {
    private final Sweeping broom = new Sweeping();

    private int tick(int ticks, boolean night, boolean seen) {
        int strokes = 0;
        for (int i = 0; i < ticks; i++) if (broom.tick(night, seen)) strokes++;
        return strokes;
    }

    @Test void sweepsAtNightWhenNobodyLooks() {
        assertTrue(tick(200, true, false) > 5);
        assertEquals(1, broom.up(1));
    }

    @Test void liesStillDuringTheDay() {
        assertEquals(0, tick(200, false, false));
        assertEquals(0, broom.up(1));
    }

    @Test void noticesTheLookALittleTooLate() {
        tick(200, true, false);
        tick(Sweeping.NOTICES_AFTER - 1, true, true);
        assertEquals(1, broom.up(1), "It hasn't noticed yet");
        tick(1 + Sweeping.FALLS_FOR, true, true);
        assertEquals(0, broom.up(1), 0.01F, "It pretends to be a broom");
        assertEquals(0, tick(500, true, true));
    }

    @Test void waitsUntilItIsSafe() {
        tick(200, true, false);
        tick(40, true, true);
        assertEquals(0, tick(Sweeping.GETS_UP_AFTER - 1, true, false));
        assertFalse(broom.up(1) > 0);
        assertTrue(tick(60, true, false) > 0);
    }
}

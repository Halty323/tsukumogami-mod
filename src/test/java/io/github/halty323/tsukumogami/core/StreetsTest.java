package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StreetsTest {
    private static final double ALONG = 10.5;

    @Test
    void nothingHappensOnTheSquare() {
        for (int x = -43; x <= 43; x++) for (int z = -33; z <= 53; z++) assertTrue(Streets.at(x, z).isEmpty(), x + " " + z);
    }

    @Test
    void eastLeadsIntoTheWestAndBack() {
        for (double x = 76.01; x < 80; x += 0.5) {
            var step = Streets.at(x, ALONG).orElseThrow();
            assertTrue(Streets.at(x + step.x(), ALONG + step.z()).isEmpty(), "They change places again and again");
            assertTrue(x + step.x() < -70);
        }
        assertEquals(-Streets.at(76.5, ALONG).orElseThrow().x(), Streets.at(-75.5, ALONG).orElseThrow().x());
    }

    @Test
    void southTurnsAround() {
        var step = Streets.at(3, 102.5).orElseThrow();
        assertTrue(step.turns());
        assertEquals(-2, 3 + step.x(), 1e-9);
        assertEquals(101.5, 102.5 + step.z(), 1e-9);
    }

    @Test
    void itGetsDarkerAndNeverJumps() {
        for (boolean isSouth : new boolean[]{false, true}) {
            float before = Streets.sight(0.5, ALONG);
            for (double away = 0; away < (isSouth ? 91.5 : 75.5); away += 0.1) {
                float now = isSouth ? Streets.sight(0.5, ALONG + away) : Streets.sight(0.5 + away, ALONG);
                assertTrue(now <= before + 0.01F, "They see further " + away + " blocks away: " + before + " " + now);
                assertTrue(before - now < 12, "The fog comes suddenly " + away + " blocks away: " + before + " " + now);
                before = now;
            }
            assertTrue(before < 4, "They see " + before + " blocks far where they change places");
        }
        assertEquals(Streets.sight(76, ALONG), Streets.sight(-75, ALONG), 0.1F);
    }

    @Test
    void onlyThoseWhoLeaveAreOutside() {
        assertFalse(Streets.isOutside(0, 64, 0));
        assertFalse(Streets.isOutside(76, 64, ALONG));
        assertFalse(Streets.isOutside(0, 64, 102));
        assertFalse(Streets.isOutside(15, 51, -22));
        assertTrue(Streets.isOutside(0, 40, 0));
        assertTrue(Streets.isOutside(150, 64, 0));
    }
}

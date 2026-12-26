package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OwnBackTest {
    /** Looks along z, away from somebody who stands at z = -3. */
    private static final float SOUTH = 0;
    /** From the middle of Minecraft's head to the face, in blocks. */
    private static final double FACE = 0.25;

    @Test void stillAtFirst() {
        var back = new OwnBack(SOUTH);
        back.turnTowards(0, -3, 20);
        for (int tick = 0; tick <= OwnBack.STILL_TICKS; tick++) assertEquals(SOUTH, back.headYaw(tick), "after " + tick + " ticks");
        assertTrue(back.headYaw(OwnBack.STILL_TICKS + 1) != SOUTH, "it never starts");
    }

    @Test void turnsEvenlyAndNotFar() {
        var back = new OwnBack(SOUTH);
        back.turnTowards(0, -3, 20);
        float step = back.headYaw(OwnBack.STILL_TICKS + 1);
        for (int tick = OwnBack.STILL_TICKS; tick < OwnBack.SEEN_TICKS; tick++) assertEquals(step, back.headYaw(tick + 1) - back.headYaw(tick), 0.01);
        assertEquals(60, Math.abs(back.headYaw(OwnBack.SEEN_TICKS)), 0.01);
        assertEquals(60, Math.abs(back.headYaw(OwnBack.SEEN_TICKS + 5)), 0.01);
    }

    /** In Minecraft, larger angles are further to the right. */
    @Test void turnsToWhereThePlayerLooks() {
        for (float bodyYaw : new float[] {0, 170, -170}) {
            var radians = Math.toRadians(bodyYaw);
            // Straight behind it, so only the view counts: whoever sees it on the left looks past it on the right.
            var left = new OwnBack(bodyYaw);
            left.turnTowards(3 * Math.sin(radians), -3 * Math.cos(radians), bodyYaw + 25);
            assertEquals(bodyYaw + 60, left.headYaw(OwnBack.SEEN_TICKS), 0.01);
            var right = new OwnBack(bodyYaw);
            right.turnTowards(3 * Math.sin(radians), -3 * Math.cos(radians), bodyYaw - 25);
            assertEquals(bodyYaw - 60, right.headYaw(OwnBack.SEEN_TICKS), 0.01);
        }
    }

    @Test void turnsToWhereThePlayerStands() {
        var back = new OwnBack(SOUTH);
        back.turnTowards(-2, -3, 30); // -x is on the right of somebody who looks along z.
        assertTrue(back.headYaw(OwnBack.SEEN_TICKS) > 0);
        back.turnTowards(2, -3, -30);
        assertTrue(back.headYaw(OwnBack.SEEN_TICKS) < 0);
    }

    @Test void neverShowsItsFace() {
        int hidden = 0;
        for (float side : new float[] {-20, 20}) {
            var back = new OwnBack(SOUTH);
            back.turnTowards(0, -3, side);
            for (int tick = 0; tick <= OwnBack.SEEN_TICKS; tick++) {
                for (double x = -6; x <= 6; x += 0.25) {
                    for (double z = -6; z <= 6; z += 0.25) {
                        if (!back.hidesItsFace(tick, x, z)) continue;
                        hidden++;
                        double yaw = Math.toRadians(back.headYaw(tick));
                        double inFront = -Math.sin(yaw) * x + Math.cos(yaw) * z;
                        assertTrue(inFront < FACE, "its face can be seen from " + x + ", " + z + " after " + tick + " ticks");
                    }
                }
            }
        }
        assertTrue(hidden > 10_000, "it's hardly ever seen");
    }

    @Test void blackWhenThePlayerWalksAround() {
        var back = new OwnBack(SOUTH);
        back.turnTowards(0, -3, 20);
        for (int tick = 0; tick <= OwnBack.SEEN_TICKS; tick++) assertTrue(back.hidesItsFace(tick, 0, -3), "black too early after " + tick + " ticks");
        assertTrue(back.hidesItsFace(0, 3, -2));
        assertFalse(back.hidesItsFace(0, 3, 0.5));
        assertFalse(back.hidesItsFace(0, 0, 3));
        assertFalse(back.hidesItsFace(0, 0, -0.4), "somebody walks through it");
    }
}

package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ZoomTest {
    /** How large a part of the screen something one block wide takes at a distance of one block. */
    private static double size(double degrees) {
        return 1 / (2 * Math.tan(Math.toRadians(degrees / 2)));
    }

    @Test
    void everythingLooksAsManyTimesLarger() {
        for (int angle = 30; angle <= 110; angle += 20) {
            for (int times : new int[] {3, 8}) assertEquals(times * size(angle), size(Zoom.angle(angle, times)), 1e-6, angle + " degrees");
        }
    }

    /** Minecraft doesn't make the view smaller than a tenth of what the player has set. */
    @Test
    void minecraftAllowsTheStrongestZoom() {
        for (int angle = 30; angle <= 110; angle++) assertTrue(Zoom.angle(angle, 8) / angle > 0.1, angle + " degrees");
    }

    /** The third power, as Minecraft does it. */
    private static double turned(double setting) {
        return Math.pow(setting * 0.6 + 0.2, 3);
    }

    @Test
    void mouseTurnsThePlayerAsManyTimesSlower() {
        for (double setting = 0; setting <= 1; setting += 0.25) {
            for (int times : new int[] {3, 8}) {
                assertEquals(turned(setting) / times, turned(Zoom.mouseSetting(setting, times)), 1e-9, "setting " + setting);
            }
        }
    }
}

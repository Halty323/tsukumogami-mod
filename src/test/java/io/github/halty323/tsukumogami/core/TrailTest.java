package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TrailTest {
    private static Trail straight(int blocks) {
        var trail = new Trail();
        for (int i = 0; i <= blocks * 4; i++) trail.add(i * 0.25, 64, 0);
        return trail;
    }

    @Test void remembersTheWay() {
        var trail = straight(10);
        assertEquals(10, trail.length(), 1E-6);
        assertEquals(7, trail.at(3).x(), 1E-6);
        assertEquals(6.9, trail.at(3.1).x(), 1E-6);
    }

    @Test void remembersOnlyFiftyBlocks() {
        assertEquals(50, straight(80).length(), 0.5);
    }

    /** Fast players leave gaps between two ticks. */
    @Test void fillsGaps() {
        var trail = new Trail();
        trail.add(0, 64, 0);
        trail.add(3, 64, 0);
        assertEquals(3, trail.length(), 1E-6);
        assertEquals(1, trail.at(2).x(), 1E-6);
    }

    /** What lies before the first known place is guessed. */
    @Test void goesOnStraightBeforeItsStart() {
        assertEquals(-5, straight(10).at(15).x(), 1E-6);
    }

    @Test void walkingBackMakesItShorter() {
        var trail = straight(20);
        double before = trail.length();
        double change = 0;
        for (int i = 1; i <= 32; i++) change += trail.add(20 - i * 0.25, 64, 0.2);
        assertEquals(12, trail.length(), 1);
        assertEquals(trail.length() - before, change, 1E-6);
    }

    /** Upstairs is another place than downstairs. */
    @Test void aSpiralStaircaseIsNoWayBack() {
        var trail = new Trail();
        for (int i = 0; i < 100; i++) trail.add(Math.cos(i * 0.2), 64 + i * 0.1, Math.sin(i * 0.2));
        assertEquals(20, trail.length(), 3);
    }

    @Test void startsAnewAfterATeleport() {
        var trail = straight(10);
        trail.add(500, 64, 0);
        assertEquals(0, trail.length(), 1E-6);
    }
}

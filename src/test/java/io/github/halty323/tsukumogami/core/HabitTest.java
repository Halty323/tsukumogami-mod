package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HabitTest {
    @Test void onlyTheRightQuirkHelps() {
        for (var quirk : Quirk.values()) {
            assertEquals(quirk == Quirk.AFRAID_OF_THE_DARK ? 0.4F : 0, Habit.workFaster(quirk, 4), "work of " + quirk);
            assertEquals(quirk == Quirk.HATES_RAIN ? 0.5F : 0, Habit.moreDamage(quirk, true), "damage of " + quirk);
            assertEquals(quirk == Quirk.SLEEPWALKS ? 0.15F : 0, Habit.walkFaster(quirk, true), "walking of " + quirk);
            assertEquals(quirk == Quirk.HOARDS_SHINY_THINGS ? 1 : 0, Habit.luck(quirk), "luck of " + quirk);
        }
    }

    @Test void onlyAtTheRightTime() {
        assertEquals(0, Habit.workFaster(Quirk.AFRAID_OF_THE_DARK, 5));
        assertEquals(0, Habit.moreDamage(Quirk.HATES_RAIN, false));
        assertEquals(0, Habit.walkFaster(Quirk.SLEEPWALKS, false));
    }

    @Test void everyHundredthPays() {
        assertFalse(Habit.paysAt(0));
        assertFalse(Habit.paysAt(99));
        assertTrue(Habit.paysAt(100));
        assertFalse(Habit.paysAt(101));
        assertTrue(Habit.paysAt(200));
    }
}

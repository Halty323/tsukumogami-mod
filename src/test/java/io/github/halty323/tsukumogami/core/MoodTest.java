package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.Spirits.spirit;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class MoodTest {
    @Test void neglectCostsTwenty() {
        Spirit s = Mood.afterReunion(spirit(), 72_001);
        assertEquals(-20, s.mood());
        assertEquals(72_001, s.lastCarried());
    }

    @Test void neglectIsRememberedInDays() {
        Spirit s = Mood.afterReunion(spirit(), 24_000 * 5 + 10);
        assertEquals(List.of(new Memory(MemoryType.NEGLECTED, "5", 24_000 * 5 + 10)), s.memories());
        assertEquals(List.of(), Mood.afterReunion(spirit(), 72_000).memories());
    }

    @Test void shortBreakCostsNothing() {
        Spirit s = Mood.afterReunion(spirit(), 72_000);
        assertEquals(0, s.mood());
        assertEquals(72_000, s.lastCarried());
    }

    @Test void carryingHelps() {
        assertEquals(1, Mood.afterCarriedMinute(spirit()).mood());
    }

    @Test void carryingStopsHelpingAtSixty() {
        assertEquals(60, Mood.afterCarriedMinute(spirit().withMood(60)).mood());
        assertEquals(80, Mood.afterCarriedMinute(spirit().withMood(80)).mood());
    }
}

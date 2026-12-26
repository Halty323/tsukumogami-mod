package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WellDoorTest {
    private static final long DAY_40 = 40 * Mood.TICKS_PER_DAY;

    @Test
    void theFirstTimeOnlyAtDusk() {
        for (long day : List.of(0L, DAY_40)) {
            assertFalse(WellDoor.isOpen(day + 11_999, false));
            assertTrue(WellDoor.isOpen(day + 12_000, false));
            assertTrue(WellDoor.isOpen(day + 14_500, false));
            assertFalse(WellDoor.isOpen(day + 14_501, false));
        }
    }

    @Test
    void laterAllNight() {
        for (long day : List.of(0L, DAY_40)) {
            assertFalse(WellDoor.isOpen(day + 11_999, true));
            assertTrue(WellDoor.isOpen(day + 12_000, true));
            assertTrue(WellDoor.isOpen(day + 23_000, true));
            assertFalse(WellDoor.isOpen(day + 23_001, true));
        }
    }

    @Test
    void aCalmSpiritRefuses() {
        assertEquals(Optional.of(LineUse.WELL_NOT_WITH_YOU), WellDoor.says(13_000, false, MoodLevel.CALM));
        assertEquals(Optional.of(LineUse.WELL_NOT_WITH_YOU), WellDoor.says(13_000, false, MoodLevel.HAPPY));
        assertEquals(Optional.of(LineUse.WELL_NOT_WITH_YOU), WellDoor.says(13_000, true, MoodLevel.HAPPY));
        assertEquals(Optional.of(LineUse.WELL_NOW), WellDoor.says(13_000, false, MoodLevel.DEVOTED));
        assertEquals(Optional.of(LineUse.WELL_BY_DAY), WellDoor.says(6_000, false, MoodLevel.DEVOTED));
        assertEquals(Optional.empty(), WellDoor.says(6_000, false, MoodLevel.HAPPY));
    }

    @Test
    void thoseWhoHaveBeenThereNeedNoHints() {
        assertEquals(Optional.empty(), WellDoor.says(6_000, true, MoodLevel.DEVOTED));
        assertEquals(Optional.empty(), WellDoor.says(13_000, true, MoodLevel.DEVOTED));
    }

    @Test
    void nobodySaysAnythingAtNight() {
        for (var mood : MoodLevel.values()) {
            for (long time : List.of(14_501L, 18_000L, 23_000L)) {
                assertEquals(Optional.empty(), WellDoor.says(DAY_40 + time, false, mood));
                assertEquals(Optional.empty(), WellDoor.says(DAY_40 + time, true, mood));
            }
        }
    }
}

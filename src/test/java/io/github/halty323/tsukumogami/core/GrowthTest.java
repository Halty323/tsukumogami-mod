package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GrowthTest {
    private static final int MINUTE = 1_200;

    private static Growth usedFor(Rarity rarity, int ticks) {
        return new Growth(rarity, 0).afterUse(ticks);
    }

    @Test void socketsMatchTheRarity() {
        assertEquals(List.of(1, 2, 3, 4, 5), Arrays.stream(Rarity.values()).map(Rarity::sockets).toList());
    }

    @Test void raritiesFollowEachOther() {
        assertEquals(Optional.of(Rarity.UNCOMMON), Rarity.COMMON.next());
        assertEquals(Optional.of(Rarity.LEGENDARY), Rarity.EPIC.next());
        assertEquals(Optional.empty(), Rarity.LEGENDARY.next());
    }

    @Test void readyNeedsUseAndMood() {
        assertTrue(usedFor(Rarity.COMMON, 15 * MINUTE).isReady(MoodLevel.CALM));
        assertTrue(usedFor(Rarity.COMMON, 15 * MINUTE).isReady(MoodLevel.DEVOTED));
        assertFalse(usedFor(Rarity.COMMON, 15 * MINUTE).isReady(MoodLevel.UPSET));
        assertFalse(usedFor(Rarity.COMMON, 15 * MINUTE - 1).isReady(MoodLevel.CALM));
    }

    @Test void laterStepsNeedMore() {
        assertTrue(usedFor(Rarity.UNCOMMON, 30 * MINUTE).isReady(MoodLevel.CALM));
        assertFalse(usedFor(Rarity.UNCOMMON, 30 * MINUTE - 1).isReady(MoodLevel.CALM));
        assertTrue(usedFor(Rarity.RARE, 60 * MINUTE).isReady(MoodLevel.HAPPY));
        assertFalse(usedFor(Rarity.RARE, 60 * MINUTE).isReady(MoodLevel.CALM));
        assertTrue(usedFor(Rarity.EPIC, 90 * MINUTE).isReady(MoodLevel.HAPPY));
        assertFalse(usedFor(Rarity.EPIC, 90 * MINUTE - 1).isReady(MoodLevel.HAPPY));
    }

    @Test void legendaryIsNeverReady() {
        var legendary = usedFor(Rarity.LEGENDARY, 1_000 * MINUTE);
        assertFalse(legendary.isReady(MoodLevel.DEVOTED));
        assertEquals(0, legendary.usedTicks());
    }

    /** Otherwise the first minutes of the next step would be free. */
    @Test void useBeyondWhatIsNeededIsNotCounted() {
        assertEquals(15 * MINUTE, usedFor(Rarity.COMMON, 20 * MINUTE).usedTicks());
        assertEquals(15 * MINUTE, usedFor(Rarity.COMMON, 20 * MINUTE).afterUse(Integer.MAX_VALUE).usedTicks());
    }
}

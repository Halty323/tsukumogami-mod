package io.github.halty323.tsukumogami.core.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.halty323.tsukumogami.core.machine.FightLevel.ItemRarity;
import org.junit.jupiter.api.Test;

class FightLevelTest {
    @Test
    void dearerIsNeverEasier() {
        for (var rarity : ItemRarity.values()) {
            var before = FightLevel.FINE;
            for (double value = 1; value < 200_000; value *= 1.3) {
                var level = FightLevel.of(value, rarity);
                assertTrue(level.compareTo(before) >= 0, value + " " + rarity);
                assertTrue(level.health() >= before.health() && level.share() >= before.share() && level.fewestHits() >= before.fewestHits());
                before = level;
            }
        }
    }

    @Test
    void valuesFromThePlan() {
        assertEquals(FightLevel.FINE, FightLevel.of(1_024, ItemRarity.COMMON));
        assertEquals(FightLevel.FINE, FightLevel.of(4_095, ItemRarity.COMMON));
        assertEquals(FightLevel.PRECIOUS, FightLevel.of(4_096, ItemRarity.COMMON));
        assertEquals(FightLevel.PRECIOUS, FightLevel.of(16_383, ItemRarity.UNCOMMON));
        assertEquals(FightLevel.TREASURE, FightLevel.of(16_384, ItemRarity.COMMON));
    }

    @Test
    void rarityCountsWhenItIsHigher() {
        assertEquals(FightLevel.TREASURE, FightLevel.of(10, ItemRarity.EPIC));
        assertEquals(FightLevel.PRECIOUS, FightLevel.of(1_024, ItemRarity.RARE));
        assertEquals(FightLevel.PRECIOUS, FightLevel.of(5_000, ItemRarity.UNCOMMON));
    }

    /** Nobody gets through faster than this, whatever they hit with. */
    @Test
    void onlyTreasuresHaveASecondHalf() {
        assertFalse(FightLevel.FINE.hasSecondHalf() || FightLevel.PRECIOUS.hasSecondHalf());
        assertTrue(FightLevel.TREASURE.hasSecondHalf());
        assertFalse(FightLevel.FINE.callsSpirits());
        assertEquals(17.5, FightLevel.TREASURE.fewestHits() * FightLevel.TICKS_PER_HIT / 20.0);
    }
}

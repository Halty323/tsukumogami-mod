package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.BodyType.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.halty323.tsukumogami.game.gear.GearMaterials;
import org.junit.jupiter.api.Test;

/** Uses the real materials, so it also checks their numbers. */
class GearStatsTest {
    private static GearStats stats(BodyType type, String main, String second, String binding) {
        return GearStats.of(type, new GearParts(main, second, binding), GearMaterials.all());
    }

    @Test void plainIronPickaxeMatchesMinecraft() {
        var s = stats(PICKAXE, "iron", "wood", "string");
        assertEquals(250, s.durability());
        assertEquals(6F, s.speed());
        assertEquals(2F, s.damage());
        assertEquals(0, s.armor());
    }

    @Test void partsMultiply() { // 250 * 0.85 * 1.2, and 6 * 1.1
        var s = stats(PICKAXE, "iron", "bamboo", "leather");
        assertEquals(255, s.durability());
        assertEquals(6.6F, s.speed(), 0.001F);
    }

    @Test void boneHitsHarderButWearsOutSooner() {
        var s = stats(SWORD, "diamond", "bone", "string");
        assertEquals(4F, s.damage());
        assertEquals(1405, s.durability());
    }

    @Test void diamondChestplate() {
        var s = stats(CHESTPLATE, "diamond", "leather", "string");
        assertEquals(8, s.armor());
        assertEquals(2F, s.toughness());
        assertEquals(0.05F, s.knockbackResistance());
        assertEquals(33 * 16, s.durability());
        assertEquals(0F, s.damage());
    }

    @Test void everyArmorPieceHasItsOwnNumbers() {
        BodyType[] pieces = {HELMET, CHESTPLATE, LEGGINGS, BOOTS};
        int[] armor = {2, 4, 3, 1};
        int[] durability = {11 * 11, 11 * 16, 11 * 15, 11 * 13};
        for (int i = 0; i < pieces.length; i++) {
            var s = stats(pieces[i], "copper", "wool", "string");
            assertEquals(armor[i], s.armor(), pieces[i] + " armor");
            assertEquals(durability[i], s.durability(), pieces[i] + " durability");
            assertEquals(-0.08F, s.fallDamage());
        }
    }

    @Test void bambooLiningMakesFasterAndVineRepairs() {
        var s = stats(BOOTS, "gold", "bamboo", "vine");
        assertEquals(0.02F, s.moveSpeed());
        assertEquals(400, s.repairEveryTicks());
        assertEquals(7 * 13, s.durability(), "bamboo weakens only tools");
        assertEquals(0, stats(BOOTS, "gold", "bamboo", "string").repairEveryTicks());
    }

    @Test void unknownMaterialCountsAsTheFirstOne() {
        assertEquals(stats(PICKAXE, "copper", "wood", "string"), stats(PICKAXE, "mithril", "ghost", "spaghetti"));
    }

    @Test void aMaterialInTheWrongPlaceCountsAsUnknown() { // Wood has no use as a lining.
        assertEquals(stats(HELMET, "iron", "bamboo", "string"), stats(HELMET, "iron", "wood", "iron"));
    }
}

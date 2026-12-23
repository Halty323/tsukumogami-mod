package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class UpgradeTest {
    private static Installed with(BodyType body, Rarity rarity, Upgrade... upgrades) {
        var installed = Installed.NOTHING;
        for (var upgrade : upgrades) installed = installed.add(upgrade, body, rarity).orElseThrow();
        return installed;
    }

    @Test void commonHasOneSocket() {
        var hammer = with(BodyType.PICKAXE, Rarity.COMMON, Upgrade.SPRING_HAMMER);
        assertEquals(1, hammer.level(Upgrade.SPRING_HAMMER));
        assertTrue(hammer.add(Upgrade.OIL_CAN, BodyType.PICKAXE, Rarity.COMMON).isEmpty());
        assertTrue(hammer.add(Upgrade.OIL_CAN, BodyType.PICKAXE, Rarity.UNCOMMON).isPresent());
    }

    @Test void legendaryHasFiveSockets() {
        var full = with(BodyType.PICKAXE, Rarity.LEGENDARY, Upgrade.SPRING_HAMMER, Upgrade.OIL_CAN, Upgrade.FLYWHEEL, Upgrade.OIL_CAN,
                Upgrade.EXTENDING_ARM);
        assertEquals(5, full.sockets().size());
        assertTrue(full.add(Upgrade.SPIRIT_LENS, BodyType.PICKAXE, Rarity.LEGENDARY).isEmpty());
    }

    @Test void sameUpgradeRaisesTheLevel() {
        var hammers = with(BodyType.PICKAXE, Rarity.RARE, Upgrade.SPRING_HAMMER, Upgrade.SPRING_HAMMER, Upgrade.SPRING_HAMMER);
        assertEquals(3, hammers.level(Upgrade.SPRING_HAMMER));
        assertTrue(hammers.add(Upgrade.SPRING_HAMMER, BodyType.PICKAXE, Rarity.EPIC).isEmpty());
        assertTrue(hammers.add(Upgrade.OIL_CAN, BodyType.PICKAXE, Rarity.EPIC).isPresent());
        assertEquals(0, hammers.level(Upgrade.OIL_CAN));
    }

    @Test void lensStopsAtTwo() {
        var lenses = with(BodyType.HELMET, Rarity.LEGENDARY, Upgrade.SPIRIT_LENS, Upgrade.SPIRIT_LENS);
        assertTrue(lenses.add(Upgrade.SPIRIT_LENS, BodyType.HELMET, Rarity.LEGENDARY).isEmpty());
        for (var upgrade : Upgrade.values()) assertEquals(upgrade == Upgrade.SPIRIT_LENS ? 2 : 3, upgrade.maxLevel(), upgrade.toString());
    }

    @Test void hammerDoesNotFitASword() {
        assertTrue(Installed.NOTHING.add(Upgrade.SPRING_HAMMER, BodyType.SWORD, Rarity.LEGENDARY).isEmpty());
    }

    /** The table in the design, so that a mistake in the code can't go unnoticed. */
    @Test void everythingFitsWhereItShould() {
        var tools = "OIL_CAN, EXTENDING_ARM, FLYWHEEL";
        var armor = "OIL_CAN, GYROSCOPE, TEA_SERVER";
        assertEquals("[SPRING_HAMMER, SPIRIT_LENS, " + tools + "]", fittingInto(BodyType.PICKAXE));
        assertEquals("[CLOCKWORK_SAW, SPIRIT_LENS, " + tools + "]", fittingInto(BodyType.AXE));
        assertEquals("[DRILL, SPIRIT_LENS, " + tools + "]", fittingInto(BodyType.SHOVEL));
        assertEquals("[LIGHTNING_COIL, SPIRIT_LENS, " + tools + "]", fittingInto(BodyType.SWORD));
        assertEquals("[CLOCKWORK_EYE, SPIRIT_LENS, " + armor + "]", fittingInto(BodyType.HELMET));
        assertEquals("[STEAM_HEART, SPIRIT_LENS, " + armor + "]", fittingInto(BodyType.CHESTPLATE));
        assertEquals("[PISTONS, SPIRIT_LENS, " + armor + "]", fittingInto(BodyType.LEGGINGS));
        assertEquals("[WIND_UP_DASH, SPIRIT_LENS, " + armor + "]", fittingInto(BodyType.BOOTS));
        for (var relic : List.of(BodyType.LANTERN, BodyType.BROOM, BodyType.POTATO)) assertEquals("[]", fittingInto(relic));
    }

    private static String fittingInto(BodyType body) {
        return Arrays.stream(Upgrade.values()).filter(upgrade -> upgrade.fits(body)).toList().toString();
    }

    @Test void takingOneOutLeavesTheOthers() {
        var installed = with(BodyType.AXE, Rarity.EPIC, Upgrade.OIL_CAN, Upgrade.CLOCKWORK_SAW, Upgrade.OIL_CAN);
        assertEquals(List.of(Upgrade.OIL_CAN, Upgrade.OIL_CAN), installed.remove(1).sockets());
        assertEquals(List.of(Upgrade.OIL_CAN, Upgrade.CLOCKWORK_SAW), installed.remove(2).sockets());
        assertEquals(3, installed.sockets().size(), "it changed the old one");
    }

    @Test void nobodyCanChangeTheSocketsFromOutside() {
        var list = new java.util.ArrayList<>(List.of(Upgrade.OIL_CAN));
        var installed = new Installed(list);
        list.add(Upgrade.FLYWHEEL);
        assertEquals(List.of(Upgrade.OIL_CAN), installed.sockets());
    }
}

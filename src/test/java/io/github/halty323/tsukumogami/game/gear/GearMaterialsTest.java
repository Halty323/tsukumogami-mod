package io.github.halty323.tsukumogami.game.gear;

import static io.github.halty323.tsukumogami.core.BodyType.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.PartSlot;
import java.util.List;
import org.junit.jupiter.api.Test;

class GearMaterialsTest {
    private static List<String> fitting(PartSlot slot, BodyType type) {
        return GearMaterials.all().entrySet().stream()
                .filter(e -> e.getValue().fits(slot, type)).map(java.util.Map.Entry::getKey).toList();
    }

    @Test void everyPlaceHasItsMaterialsInTheOrderOfTheFile() {
        for (var type : List.of(PICKAXE, HELMET)) {
            assertEquals(List.of("copper", "iron", "gold", "diamond", "jewel_steel"), fitting(PartSlot.MAIN, type));
            assertEquals(List.of("string", "leather", "vine"), fitting(PartSlot.BINDING, type));
        }
        assertEquals(List.of("wood", "bamboo", "bone"), fitting(PartSlot.SECOND, SWORD));
        assertEquals(List.of("bamboo", "leather", "wool"), fitting(PartSlot.SECOND, BOOTS));
    }

    @Test void amountsFollowMinecraftsRecipes() {
        BodyType[] types = {PICKAXE, AXE, SHOVEL, SWORD, HELMET, CHESTPLATE, LEGGINGS, BOOTS};
        int[] main = {3, 3, 1, 2, 5, 8, 7, 4};
        for (int i = 0; i < types.length; i++) {
            assertEquals(main[i], PartSlot.MAIN.amount(types[i]), types[i].toString());
            assertEquals(2, PartSlot.SECOND.amount(types[i]));
            assertEquals(2, PartSlot.BINDING.amount(types[i]));
        }
    }
}

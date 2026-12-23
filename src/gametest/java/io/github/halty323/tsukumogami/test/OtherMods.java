package io.github.halty323.tsukumogami.test;

import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Items as other mods have them, with their common tags in the data pack {@code test_metals}. "Alpha" and "zeta" are nobody we know. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class OtherMods {
    private static final List<String> ITEMS = List.of("mekanism:dust_iron", "immersiveengineering:dust_iron", "occultism:iron_dust",
            "zeta:unobtainium_dust", "alpha:dust_unobtainium", "alpha:raw_unobtainium", "alpha:unobtainium_ore", "alpha:unobtainium_ingot",
            "alpha:raw_unobtainium_block", "alpha:raw_lonely", "alpha:raw_special");

    private OtherMods() {}

    static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
    }

    @SubscribeEvent
    static void register(RegisterEvent event) {
        for (var name : ITEMS) {
            var id = Identifier.parse(name);
            event.register(Registries.ITEM, id, () -> new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id))));
        }
    }

    @SubscribeEvent
    static void addPack(AddPackFindersEvent event) {
        event.addPackFinders(Tsukumogami.id("test_metals"), PackType.SERVER_DATA, Component.literal("Metals of other mods"),
                PackSource.BUILT_IN, true, Pack.Position.TOP);
    }
}

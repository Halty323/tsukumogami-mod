package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.SpiritKind;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(modid = Tsukumogami.ID)
public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Tsukumogami.ID);

    public static final DeferredItem<SpiritItem> OLD_LANTERN = relic("old_lantern", SpiritKind.LANTERN);
    public static final DeferredItem<SpiritItem> OLD_BROOM = relic("old_broom", SpiritKind.BROOM);
    public static final DeferredItem<SpiritItem> OLD_UMBRELLA = relic("old_umbrella", SpiritKind.UMBRELLA);
    public static final DeferredItem<SpiritItem> OLD_MIRROR = relic("old_mirror", SpiritKind.MIRROR);
    public static final DeferredItem<SpiritItem> OLD_LUTE = relic("old_lute", SpiritKind.LUTE);
    public static final DeferredItem<SpiritItem> OLD_SANDALS = relic("old_sandals", SpiritKind.SANDALS);

    /** Where a spirit lands when a transfer goes completely wrong. */
    public static final DeferredItem<SpiritPotato> POTATO = ITEMS.registerItem("spirit_potato",
            properties -> new SpiritPotato(properties.stacksTo(1).fireResistant()));

    private ModItems() {}

    private static DeferredItem<SpiritItem> relic(String name, SpiritKind kind) {
        return ITEMS.registerItem(name, properties -> new SpiritItem(kind, properties.stacksTo(1)));
    }

    public static DeferredItem<SpiritItem> of(SpiritKind kind) {
        return switch (kind) {
            case LANTERN -> OLD_LANTERN;
            case BROOM -> OLD_BROOM;
            case UMBRELLA -> OLD_UMBRELLA;
            case MIRROR -> OLD_MIRROR;
            case LUTE -> OLD_LUTE;
            case SANDALS -> OLD_SANDALS;
            case BOOK -> throw new IllegalArgumentException("The living book is no relic");
        };
    }

    @SubscribeEvent
    static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) return;
        for (var kind : SpiritKind.relics()) {
            event.accept(new ItemStack(of(kind).get()), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }
}

package io.github.halty323.tsukumogami.game.kakuriyo;

import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.List;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What the city needs besides ordinary blocks. Nobody can take them with them. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class CityBlocks {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Tsukumogami.ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Tsukumogami.ID);

    public static final DeferredBlock<PaperLantern> PAPER_LANTERN = BLOCKS.registerBlock("paper_lantern", PaperLantern::new, () -> BlockBehaviour.Properties.of()
            .instabreak().noLootTable().noOcclusion().sound(BlockSoundSets.SCAFFOLDING).lightLevel(state -> 14));
    public static final DeferredBlock<PaperScreen> PAPER_SCREEN = BLOCKS.registerBlock("paper_screen", PaperScreen::new, () -> BlockBehaviour.Properties.of()
            .strength(0.4F).noLootTable().sound(BlockSoundSets.SCAFFOLDING).lightLevel(state -> state.getValue(PaperScreen.LIT) ? 9 : 0));
    private static final List<DeferredItem<?>> FOR_BUILDERS = List.of(ITEMS.registerSimpleBlockItem(PAPER_LANTERN), ITEMS.registerSimpleBlockItem(PAPER_SCREEN));

    private CityBlocks() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
    }

    /** Only builders need them. */
    @SubscribeEvent
    static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.OP_BLOCKS && event.hasPermissions()) FOR_BUILDERS.forEach(item -> event.accept(item.get()));
    }
}

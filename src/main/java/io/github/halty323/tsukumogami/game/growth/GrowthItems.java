package io.github.halty323.tsukumogami.game.growth;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.book.NotebookItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What players need for rituals. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class GrowthItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Tsukumogami.ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Tsukumogami.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Tsukumogami.ID);

    public static final DeferredBlock<Tofu> TOFU = BLOCKS.registerBlock("tofu", Tofu::new, () -> BlockBehaviour.Properties.of()
            .mapColor(MapColor.SNOW).strength(0.2F).sound(BlockSoundSets.HONEY_BLOCK).noOcclusion());
    private static final DeferredItem<?> TOFU_ITEM = ITEMS.registerSimpleBlockItem(TOFU);
    /** The knowledge in it is saved with the player. */
    public static final DeferredItem<NotebookItem> NOTEBOOK = ITEMS.registerItem("notebook", properties -> new NotebookItem(properties.stacksTo(1)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TofuBlockEntity>> TOFU_ENTITY =
            BLOCK_ENTITIES.register("tofu", () -> new BlockEntityType<>(TofuBlockEntity::new, TOFU.get()));

    private GrowthItems() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }

    @SubscribeEvent
    static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) event.accept(TOFU_ITEM.get());
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) event.accept(NOTEBOOK.get());
    }
}

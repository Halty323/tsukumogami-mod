package io.github.halty323.tsukumogami.game.shrine;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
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

/** The blocks where players talk to a spirit and move it to another body. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Shrines {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Tsukumogami.ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Tsukumogami.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Tsukumogami.ID);

    public static final DeferredBlock<SmallShrine> SMALL_SHRINE = BLOCKS.registerBlock("small_shrine", SmallShrine::new, Shrines::wooden);
    private static final DeferredItem<?> SMALL_SHRINE_ITEM = ITEMS.registerSimpleBlockItem(SMALL_SHRINE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmallShrineBlockEntity>> SMALL_SHRINE_ENTITY =
            BLOCK_ENTITIES.register("small_shrine", () -> new BlockEntityType<>(SmallShrineBlockEntity::new, SMALL_SHRINE.get()));

    public static final DeferredBlock<TransferShrine> TRANSFER_SHRINE = BLOCKS.registerBlock("transfer_shrine", TransferShrine::new,
            () -> wooden().lightLevel(state -> state.getValue(TransferShrine.LIT) ? 12 : 0));
    private static final DeferredItem<?> TRANSFER_SHRINE_ITEM = ITEMS.registerSimpleBlockItem(TRANSFER_SHRINE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TransferShrineBlockEntity>> TRANSFER_SHRINE_ENTITY =
            BLOCK_ENTITIES.register("transfer_shrine", () -> new BlockEntityType<>(TransferShrineBlockEntity::new, TRANSFER_SHRINE.get()));

    private Shrines() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }

    private static BlockBehaviour.Properties wooden() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2, 3).sound(BlockSoundSets.WOOD).noOcclusion();
    }

    @SubscribeEvent
    static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != CreativeModeTabs.FUNCTIONAL_BLOCKS) return;
        event.accept(SMALL_SHRINE_ITEM.get());
        event.accept(TRANSFER_SHRINE_ITEM.get());
    }
}

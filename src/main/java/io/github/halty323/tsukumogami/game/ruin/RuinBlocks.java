package io.github.halty323.tsukumogami.game.ruin;

import com.mojang.serialization.MapCodec;
import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What ruins need besides ordinary blocks. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class RuinBlocks {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Tsukumogami.ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Tsukumogami.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Tsukumogami.ID);
    private static final DeferredRegister<MapCodec<? extends StructureProcessor>> PROCESSORS =
            DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, Tsukumogami.ID);

    /** It can't be broken, moved or blown up, so no spirit gets lost. Any click takes it. */
    public static final DeferredBlock<RelicSpot> RELIC_SPOT = BLOCKS.registerBlock("relic_spot", RelicSpot::new, () -> BlockBehaviour.Properties.of()
            .strength(-1, 3_600_000).noLootTable().noOcclusion().noCollision().pushReaction(PushReaction.IMMOVEABLE)
            .lightLevel(state -> state.getValue(RelicSpot.LIT) ? RelicSpot.LIGHT : 0));
    public static final DeferredBlock<RelicMarker> RELIC_MARKER = BLOCKS.registerBlock("relic_marker", RelicMarker::new, () -> BlockBehaviour.Properties.of()
            .instabreak().noLootTable().noOcclusion().noCollision());
    private static final DeferredItem<?> RELIC_MARKER_ITEM = ITEMS.registerSimpleBlockItem(RELIC_MARKER);
    public static final DeferredItem<FoundWriting> FOUND_WRITING = ITEMS.registerItem("found_writing", FoundWriting::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RelicSpotBlockEntity>> RELIC_SPOT_ENTITY =
            BLOCK_ENTITIES.register("relic_spot", () -> new BlockEntityType<>(RelicSpotBlockEntity::new, RELIC_SPOT.get()));

    static {
        PROCESSORS.register("relics", () -> RelicPlacer.CODEC);
    }

    private RuinBlocks() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        PROCESSORS.register(modBus);
    }

    /** Only builders need the marker. */
    @SubscribeEvent
    static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) event.accept(FOUND_WRITING.get());
        if (event.getTabKey() == CreativeModeTabs.OP_BLOCKS && event.hasPermissions()) event.accept(RELIC_MARKER_ITEM.get());
    }
}

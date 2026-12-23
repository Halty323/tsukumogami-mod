package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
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

/** The core of the upgrading machine, and what upgrades are made of. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class UpgradeItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Tsukumogami.ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Tsukumogami.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Tsukumogami.ID);

    public static final DeferredBlock<UpgradingCore> UPGRADING_CORE = BLOCKS.registerBlock("upgrading_core", UpgradingCore::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2, 3).sound(BlockSoundSets.WOOD).noOcclusion()
                    .lightLevel(state -> state.getValue(UpgradingCore.LIT) ? 7 : 0));
    private static final DeferredItem<?> UPGRADING_CORE_ITEM = ITEMS.registerSimpleBlockItem(UPGRADING_CORE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<UpgradingCoreBlockEntity>> UPGRADING_CORE_ENTITY =
            BLOCK_ENTITIES.register("upgrading_core", () -> new BlockEntityType<>(UpgradingCoreBlockEntity::new, UPGRADING_CORE.get()));

    public static final DeferredItem<Item> WOODEN_GEAR = ITEMS.registerSimpleItem("wooden_gear");
    public static final DeferredItem<Item> COIL_SPRING = ITEMS.registerSimpleItem("coil_spring");

    private UpgradeItems() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }

    @SubscribeEvent
    static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) event.accept(UPGRADING_CORE_ITEM.get());
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(WOODEN_GEAR.get());
            event.accept(COIL_SPRING.get());
        }
    }
}

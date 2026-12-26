package io.github.halty323.tsukumogami.game.kakuriyo;

import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What the city needs besides ordinary blocks. Nobody can take them with them. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class CityBlocks {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Tsukumogami.ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Tsukumogami.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Tsukumogami.ID);

    public static final DeferredBlock<PaperLantern> PAPER_LANTERN = BLOCKS.registerBlock("paper_lantern", PaperLantern::new, () -> BlockBehaviour.Properties.of()
            .instabreak().noLootTable().noOcclusion().sound(BlockSoundSets.SCAFFOLDING).lightLevel(state -> 14));
    public static final DeferredBlock<PaperScreen> PAPER_SCREEN = BLOCKS.registerBlock("paper_screen", PaperScreen::new, () -> BlockBehaviour.Properties.of()
            .strength(0.4F).noLootTable().sound(BlockSoundSets.SCAFFOLDING).lightLevel(state -> state.getValue(PaperScreen.LIT) ? 9 : 0));
    public static final DeferredBlock<Dish> DISH = BLOCKS.registerBlock("dish", Dish::new, () -> BlockBehaviour.Properties.of()
            .instabreak().noLootTable().noOcclusion().sound(BlockSoundSets.DECORATED_POT));
    public static final DeferredBlock<PaperFish> PAPER_FISH = BLOCKS.registerBlock("paper_fish", PaperFish::new, () -> BlockBehaviour.Properties.of()
            .instabreak().noLootTable().noOcclusion().noCollision().sound(BlockSoundSets.SCAFFOLDING));
    public static final DeferredBlock<RollingCup> ROLLING_CUP = BLOCKS.registerBlock("rolling_cup", RollingCup::new, () -> BlockBehaviour.Properties.of()
            .instabreak().noLootTable().noOcclusion().noCollision().sound(BlockSoundSets.DECORATED_POT));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RollingCup.Rolling>> ROLLING_CUP_ENTITY =
            BLOCK_ENTITIES.register("rolling_cup", () -> new BlockEntityType<>(RollingCup.Rolling::new, ROLLING_CUP.get()));
    private static final List<DeferredItem<?>> FOR_BUILDERS = Stream.of(PAPER_LANTERN, PAPER_SCREEN, DISH, PAPER_FISH, ROLLING_CUP)
            .<DeferredItem<?>>map(ITEMS::registerSimpleBlockItem).toList();

    private CityBlocks() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }

    /** Only builders need them. */
    @SubscribeEvent
    static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.OP_BLOCKS && event.hasPermissions()) FOR_BUILDERS.forEach(item -> event.accept(item.get()));
    }
}

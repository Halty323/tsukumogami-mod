package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.machine.copy.RepairRecipe;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The machines that the living book explains, and what comes out of them. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class MachineItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Tsukumogami.ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Tsukumogami.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Tsukumogami.ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Tsukumogami.ID);
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, Tsukumogami.ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Tsukumogami.ID);

    /** It burns twice as long in a tatara. */
    public static final TagKey<Item> CHARCOAL = TagKey.create(Registries.ITEM, Tsukumogami.id("charcoal"));

    public static final DeferredBlock<TataraBlock> TATARA = block("tatara", TataraBlock::new,
            () -> clay().lightLevel(state -> state.getValue(TataraBlock.LIT) ? 14 : 0).pushReaction(PushReaction.IMMOVEABLE));
    public static final DeferredBlock<Bellows> BELLOWS = block("bellows", Bellows::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 3).sound(BlockSoundSets.WOOD).noOcclusion());
    public static final DeferredBlock<MortarBlock> MORTAR = block("mortar", MortarBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2, 6).sound(BlockSoundSets.STONE).noOcclusion()
                    .requiresCorrectToolForDrops().pushReaction(PushReaction.IMMOVEABLE));
    public static final DeferredBlock<PounderBeam> POUNDER_BEAM = block("pounder_beam", PounderBeam::new, MachineItems::beam);
    public static final DeferredBlock<Trough> POUNDER_TROUGH = block("pounder_trough", Trough::new, MachineItems::beam);

    /** Free-form machines: a spirit on a stand, and a rope around the room. */
    public static final DeferredBlock<Yorishiro> YORISHIRO = block("yorishiro", Yorishiro::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 3).sound(BlockSoundSets.WOOD).noOcclusion()
                    .pushReaction(PushReaction.IMMOVEABLE));
    public static final DeferredBlock<Ema> EMA = BLOCKS.registerBlock("ema", Ema::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.5F).sound(BlockSoundSets.WOOD).noOcclusion().noCollision()
                    .pushReaction(PushReaction.POPPED));
    public static final DeferredItem<EmaItem> EMA_ITEM = ITEMS.registerItem("ema", properties -> new EmaItem(EMA.get(), properties.useBlockDescriptionPrefix()));
    public static final DeferredItem<Shimenawa> SHIMENAWA = ITEMS.registerItem("shimenawa", Shimenawa::new, properties -> properties.stacksTo(1));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<YorishiroBlockEntity>> YORISHIRO_ENTITY =
            BLOCK_ENTITIES.register("yorishiro", () -> new BlockEntityType<>(YorishiroBlockEntity::new, YORISHIRO.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EmaBlockEntity>> EMA_ENTITY =
            BLOCK_ENTITIES.register("ema", () -> new BlockEntityType<>(EmaBlockEntity::new, EMA.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TataraBlockEntity>> TATARA_ENTITY =
            BLOCK_ENTITIES.register("tatara", () -> new BlockEntityType<>(TataraBlockEntity::new, TATARA.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MortarBlockEntity>> MORTAR_ENTITY =
            BLOCK_ENTITIES.register("mortar", () -> new BlockEntityType<>(MortarBlockEntity::new, MORTAR.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<TataraMenu>> TATARA_MENU =
            MENUS.register("tatara", () -> IMenuTypeExtension.create(TataraMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<MortarMenu>> MORTAR_MENU =
            MENUS.register("mortar", () -> IMenuTypeExtension.create(MortarMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<YorishiroMenu>> YORISHIRO_MENU =
            MENUS.register("yorishiro", () -> IMenuTypeExtension.create(YorishiroMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<EmaMenu>> EMA_MENU =
            MENUS.register("ema", () -> IMenuTypeExtension.create(EmaMenu::new));

    public static final DeferredHolder<RecipeType<?>, RecipeType<PoundingRecipe>> POUNDING =
            RECIPE_TYPES.register("pounding", id -> RecipeType.simple(id));

    static {
        RECIPE_SERIALIZERS.register("pounding", () -> PoundingRecipe.SERIALIZER);
        RECIPE_SERIALIZERS.register("repair_item", () -> RepairRecipe.SERIALIZER);
    }

    public static final DeferredItem<Item> IRON_DUST = ITEMS.registerSimpleItem("iron_dust");
    public static final DeferredItem<Item> GOLD_DUST = ITEMS.registerSimpleItem("gold_dust");
    public static final DeferredItem<Item> COPPER_DUST = ITEMS.registerSimpleItem("copper_dust");
    public static final DeferredItem<Item> WHEAT_FLOUR = ITEMS.registerSimpleItem("wheat_flour");
    /** What luck leaves in a hot tatara. */
    public static final DeferredItem<Item> JEWEL_STEEL_LUMP = ITEMS.registerSimpleItem("jewel_steel_lump");
    public static final DeferredItem<Item> JEWEL_STEEL_INGOT = ITEMS.registerSimpleItem("jewel_steel_ingot");
    /** It takes twice as long to chew as anything else. */
    public static final DeferredItem<Item> MOCHI = ITEMS.registerSimpleItem("mochi", properties -> properties.food(
            new FoodProperties.Builder().nutrition(8).saturationModifier(0.6F).build(), Consumables.defaultFood().consumeSeconds(3.2F).build()));

    private MachineItems() {}

    private static BlockBehaviour.Properties clay() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_LIGHT_GRAY).strength(1.5F, 3).sound(BlockSoundSets.MUD_BRICKS);
    }

    private static BlockBehaviour.Properties beam() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 3).sound(BlockSoundSets.WOOD).noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE);
    }

    private static <B extends Block> DeferredBlock<B> block(String name, Function<BlockBehaviour.Properties, B> block,
                                                            Supplier<BlockBehaviour.Properties> properties) {
        var registered = BLOCKS.registerBlock(name, block, properties);
        ITEMS.registerSimpleBlockItem(registered);
        return registered;
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
    }

    /** So that hoppers and the pipes of other mods work with the cores. */
    @SubscribeEvent
    static void addCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, TATARA_ENTITY.get(), BookMachineBlockEntity::side);
        event.registerBlockEntity(Capabilities.Item.BLOCK, MORTAR_ENTITY.get(), BookMachineBlockEntity::side);
    }

    @SubscribeEvent
    static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(TATARA);
            event.accept(BELLOWS);
            event.accept(MORTAR);
            event.accept(POUNDER_BEAM);
            event.accept(POUNDER_TROUGH);
            event.accept(YORISHIRO);
            event.accept(SHIMENAWA);
            event.accept(EMA_ITEM);
        }
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(IRON_DUST);
            event.accept(GOLD_DUST);
            event.accept(COPPER_DUST);
            event.accept(JEWEL_STEEL_LUMP);
            event.accept(JEWEL_STEEL_INGOT);
            event.accept(WHEAT_FLOUR);
        }
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) event.accept(MOCHI);
    }
}

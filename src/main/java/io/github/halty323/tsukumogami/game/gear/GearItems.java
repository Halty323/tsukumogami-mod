package io.github.halty323.tsukumogami.game.gear;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.GearMaterial;
import io.github.halty323.tsukumogami.core.GearParts;
import io.github.halty323.tsukumogami.core.GearStats;
import io.github.halty323.tsukumogami.core.Look;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.LookFile;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.random.RandomGenerator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockTransformers;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The eight kinds of gear and the bench that builds them. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class GearItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Tsukumogami.ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Tsukumogami.ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Tsukumogami.ID);
    private static final Map<BodyType, DeferredItem<GearItem>> GEAR = new EnumMap<>(BodyType.class);

    public static final DeferredBlock<CraftsmansBench> BENCH = BLOCKS.registerBlock("craftsmans_bench", CraftsmansBench::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.SMITHING_TABLE));
    private static final DeferredItem<?> BENCH_ITEM = ITEMS.registerSimpleBlockItem(BENCH);
    public static final DeferredHolder<MenuType<?>, MenuType<CraftsmansBenchMenu>> BENCH_MENU = MENUS.register("craftsmans_bench",
            () -> new MenuType<>(CraftsmansBenchMenu::new, FeatureFlags.DEFAULT_FLAGS));

    static {
        for (var type : BodyType.values()) {
            if (type.isTool() || type.isArmor()) {
                GEAR.put(type, ITEMS.registerItem(Codecs.lowerCase(type), properties -> new GearItem(type, withDefaults(type, properties))));
            }
        }
    }

    private GearItems() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        MENUS.register(modBus);
    }

    /** Only what is the same for every material. */
    private static Item.Properties withDefaults(BodyType type, Item.Properties properties) {
        properties.durability(100);
        return switch (type) {
            case AXE -> properties.component(DataComponents.WEAPON, new Weapon(2, 5))
                    .delayedComponent(DataComponents.BLOCK_TRANSFORMER, context -> context.getOrThrow(BlockTransformers.AXE));
            case SHOVEL -> properties.component(DataComponents.WEAPON, new Weapon(2))
                    .delayedComponent(DataComponents.BLOCK_TRANSFORMER, context -> context.getOrThrow(BlockTransformers.SHOVEL));
            case PICKAXE -> properties.component(DataComponents.WEAPON, new Weapon(2));
            case SWORD -> properties.component(DataComponents.WEAPON, new Weapon(1));
            default -> properties.dispensed(DispenseBehaviorIds.EQUIPMENT);
        };
    }

    public static Item of(BodyType type) {
        return GEAR.get(type).get();
    }

    public static ItemStack create(BodyType type, GearParts parts, RandomGenerator rng) {
        var stack = new ItemStack(of(type));
        setParts(stack, parts, rng);
        return stack;
    }

    /** The materials of a piece of gear. Gear that nobody built counts as made of the first ones. */
    public static GearParts partsOf(ItemStack stack) {
        var parts = stack.get(ModComponents.GEAR_PARTS.get());
        return parts != null ? parts : new GearParts(firstFor(stack, PartSlot.MAIN), firstFor(stack, PartSlot.SECOND),
                firstFor(stack, PartSlot.BINDING));
    }

    private static String firstFor(ItemStack stack, PartSlot slot) {
        return GearMaterials.all().entrySet().stream()
                .filter(entry -> entry.getValue().fits(slot, typeOf(stack)))
                .findFirst().orElseThrow().getKey();
    }

    static BodyType typeOf(ItemStack stack) {
        return ((GearItem) stack.getItem()).body();
    }

    public static GearStats statsOf(ItemStack stack) {
        return GearStats.of(typeOf(stack), partsOf(stack), GearMaterials.all());
    }

    /** Changes the parts and everything that depends on them. Parts that stay the same keep their look. */
    static void setParts(ItemStack stack, GearParts parts, RandomGenerator rng) {
        var before = Optional.ofNullable(stack.get(ModComponents.GEAR_PARTS.get()));
        stack.set(ModComponents.GEAR_PARTS.get(), parts);
        var type = typeOf(stack);
        var look = new EnumMap<LookLayer, Look.Part>(LookLayer.class);
        look.putAll(stack.getOrDefault(ModComponents.BODY_LOOK.get(), Look.EMPTY).parts());
        for (var slot : PartSlot.values()) {
            var layer = layer(slot, type);
            if (look.containsKey(layer) && before.filter(old -> old.get(slot).equals(parts.get(slot))).isPresent()) continue;
            int color = GearStats.known(slot, type, parts, GearMaterials.all()).color();
            look.put(layer, new Look.Part(LookFile.book().randomStyle(type, layer, rng), color));
        }
        stack.set(ModComponents.BODY_LOOK.get(), new Look(look));
        refresh(stack);
    }

    /** Writes everything that Minecraft needs to know about the parts, and keeps the worn-out percentage. */
    public static void refresh(ItemStack stack) {
        double wornOut = stack.getDamageValue() / (double) stack.getMaxDamage();
        var type = typeOf(stack);
        GearComponents.write(stack, type, statsOf(stack), GearStats.known(PartSlot.MAIN, type, partsOf(stack), GearMaterials.all()),
                SpiritItems.isAsleep(stack));
        stack.setDamageValue((int) Math.round(wornOut * stack.getMaxDamage()));
    }

    /** Which picture shows a part. The main part of a tool is on top of its handle. */
    private static LookLayer layer(PartSlot slot, BodyType type) {
        return switch (slot) {
            case MAIN -> type.isTool() ? LookLayer.PATTERN : LookLayer.BODY;
            case SECOND -> type.isTool() ? LookLayer.BODY : LookLayer.PATTERN;
            case BINDING -> LookLayer.FRAME;
        };
    }

    /** The name of the material that is paid with this item, if it fits there. */
    static Optional<String> materialOf(ItemStack paid, PartSlot slot, BodyType type) {
        if (paid.isEmpty()) return Optional.empty();
        return GearMaterials.all().entrySet().stream()
                .filter(entry -> entry.getValue().fits(slot, type) && isPaidWith(entry.getValue(), paid))
                .map(Map.Entry::getKey).findFirst();
    }

    private static boolean isPaidWith(GearMaterial material, ItemStack paid) {
        return paid.is(GearComponents.items(material.item()));
    }

    /** Whether this item could pay for this part of the gear. */
    public static boolean isMadeOf(ItemStack gear, PartSlot slot, ItemStack paid) {
        return !paid.isEmpty() && isPaidWith(GearStats.known(slot, typeOf(gear), partsOf(gear), GearMaterials.all()), paid);
    }

    /** Such as "Handle: Wood". */
    public static MutableComponent partName(ItemStack gear, PartSlot slot) {
        return Component.translatable("tsukumogami.part." + (typeOf(gear).isTool() ? "tool." : "armor.") + Codecs.lowerCase(slot),
                materialName(partsOf(gear).get(slot)));
    }

    /** What to look for when this part is asked for, such as "Oak Planks (any kind), for its handle". */
    public static Component wanted(ItemStack gear, PartSlot slot) {
        var material = GearStats.known(slot, typeOf(gear), partsOf(gear), GearMaterials.all());
        Component item = Component.translatable(returned(gear, slot).getItem().getDescriptionId());
        if (material.item().startsWith("#")) item = Component.translatable("tsukumogami.any_kind", item);
        return Component.translatable("tsukumogami.for_its_part", item, shortName(typeOf(gear), slot));
    }

    /** Such as "handle". */
    public static Component shortName(BodyType type, PartSlot slot) {
        return Component.translatable("tsukumogami.part_name." + (type.isTool() ? "tool." : "armor.") + Codecs.lowerCase(slot));
    }

    /** What comes back when this part is taken out. */
    static ItemStack returned(ItemStack gear, PartSlot slot) {
        var type = typeOf(gear);
        var material = GearStats.known(slot, type, partsOf(gear), GearMaterials.all());
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(material.returns())), slot.amount(type));
    }

    public static Component materialName(String material) {
        return Component.translatable("tsukumogami.material." + material);
    }

    @SubscribeEvent
    static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        boolean tools = event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES;
        boolean combat = event.getTabKey() == CreativeModeTabs.COMBAT;
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) event.accept(BENCH_ITEM.get());
        if (!tools && !combat) return;
        for (var type : GEAR.keySet()) {
            boolean belongs = type.isArmor() || type == BodyType.SWORD ? combat : tools;
            if (!belongs) continue;
            GearMaterials.all().forEach((name, material) -> {
                if (material.main().isEmpty()) return;
                var parts = partsOf(new ItemStack(of(type))).with(PartSlot.MAIN, name);
                event.accept(create(type, parts, new Random(name.hashCode())), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            });
        }
    }
}

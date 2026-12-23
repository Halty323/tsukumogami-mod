package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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

    private static final Map<Upgrade, DeferredItem<UpgradeItem>> UPGRADES = new EnumMap<>(Upgrade.class);

    static {
        for (var upgrade : Upgrade.values()) {
            UPGRADES.put(upgrade, ITEMS.registerItem(Codecs.lowerCase(upgrade), properties -> new UpgradeItem(upgrade, properties)));
        }
    }

    private UpgradeItems() {}

    public static UpgradeItem of(Upgrade upgrade) {
        return UPGRADES.get(upgrade).get();
    }

    public static Installed installedIn(ItemStack gear) {
        return gear.getOrDefault(ModComponents.UPGRADES.get(), Installed.NOTHING);
    }

    static void setInstalled(ItemStack gear, Installed upgrades) {
        if (upgrades.sockets().isEmpty()) gear.remove(ModComponents.UPGRADES.get());
        else gear.set(ModComponents.UPGRADES.get(), upgrades);
    }

    /** How strong an upgrade is right now. They rest while no spirit is awake in the gear. */
    public static int activeLevel(ItemStack gear, Upgrade upgrade) {
        int level = installedIn(gear).level(upgrade);
        return level > 0 && SpiritItems.spiritOf(gear).isPresent() && !SpiritItems.isAsleep(gear) && ServerConfig.isEnabled(upgrade) ? level : 0;
    }

    /** What the upgrade does at its level right now, or 0 while it rests. */
    public static int activeAmount(ItemStack gear, Upgrade upgrade) {
        int level = activeLevel(gear, upgrade);
        return level == 0 ? 0 : upgrade.amount(level);
    }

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
            UPGRADES.values().forEach(upgrade -> event.accept(upgrade.get()));
        }
    }
}

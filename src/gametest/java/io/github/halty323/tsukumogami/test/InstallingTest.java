package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.RitualGameTest.used;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.upgrade.Sockets;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItem;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import io.github.halty323.tsukumogami.game.upgrade.UpgradingCoreBlockEntity;
import io.github.halty323.tsukumogami.test.UpgradingMachineTest.Scene;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.TriState;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Upgrades go into gear on a finished machine, and come out again. */
final class InstallingTest {
    private static final int LONG_ENOUGH = 80;

    private InstallingTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        add(tests, "installing_takes_four_seconds", InstallingTest::installingTakesFourSeconds);
        add(tests, "same_upgrade_again_makes_it_stronger", InstallingTest::sameUpgradeAgain);
        add(tests, "installing_needs_the_whole_machine", InstallingTest::installingNeedsTheWholeMachine);
        add(tests, "core_refuses_upgrades_that_do_not_fit", InstallingTest::coreRefusesWhatDoesNotFit);
        add(tests, "interrupted_installing_costs_nothing", InstallingTest::interruptedInstallingCostsNothing);
        add(tests, "gear_removed_by_a_command_gives_the_upgrade_back", InstallingTest::gearRemovedByACommand);
        add(tests, "broken_core_drops_the_upgrade_too", InstallingTest::brokenCoreDropsTheUpgradeToo);
        add(tests, "installing_goes_on_after_a_restart", InstallingTest::installingGoesOnAfterARestart);
        add(tests, "gear_stays_while_the_machine_works", InstallingTest::gearStaysWhileTheMachineWorks);
        add(tests, "taken_out_upgrade_comes_back", InstallingTest::takenOutUpgradeComesBack);
        add(tests, "taken_out_upgrade_finds_the_last_free_slot", InstallingTest::takenOutUpgradeInAFullInventory);
        add(tests, "sneaking_with_a_full_off_hand_takes_out_too", InstallingTest::sneakingWithAFullOffHand);
        add(tests, "sneaking_without_upgrades_takes_the_gear", InstallingTest::sneakingWithoutUpgrades);
        add(tests, "core_respects_protection_while_sneaking", InstallingTest::coreRespectsProtection);
        tests.put("every_upgrade_can_be_crafted", InstallingTest::everyUpgradeCanBeCrafted);
        tests.put("tooltip_shows_a_picture_of_each_socket", InstallingTest::tooltipShowsTheSockets);
        tests.put("tooltip_keeps_details_behind_shift", InstallingTest::tooltipKeepsDetailsBehindShift);
    }

    private static void add(Map<String, Consumer<GameTestHelper>> tests, String name, Consumer<Scene> test) {
        tests.put(name, UpgradingMachineTest.inScene(test));
    }

    private static UpgradingCoreBlockEntity finishedMachine(Scene scene, BodyType body, Rarity rarity) {
        var core = scene.coreWith(used(body, rarity));
        scene.build(core);
        return core;
    }

    private static ItemStack item(Upgrade upgrade) {
        return new ItemStack(UpgradeItems.of(upgrade));
    }

    /** Waits and lets the core work, like a running world does. */
    private static void run(Scene scene, UpgradingCoreBlockEntity core, int ticks) {
        for (int i = 0; i < ticks; i++) {
            scene.wait(1);
            tick(scene, core);
        }
    }

    @SuppressWarnings("unchecked")
    private static void tick(Scene scene, UpgradingCoreBlockEntity core) {
        var level = scene.helper().getLevel();
        var state = level.getBlockState(scene.center());
        state.getTicker(level, UpgradeItems.UPGRADING_CORE_ENTITY.get()).tick(level, scene.center(), state, core);
    }

    private static void install(Scene scene, UpgradingCoreBlockEntity core, Upgrade... upgrades) {
        for (var upgrade : upgrades) {
            scene.wait(20);
            scene.use(item(upgrade));
            run(scene, core, LONG_ENOUGH + 10);
        }
    }

    private static List<Upgrade> sockets(UpgradingCoreBlockEntity core) {
        return UpgradeItems.installedIn(core.item()).sockets();
    }

    private static void sneakAndUse(Scene scene, ItemStack held) {
        scene.wait(20);
        scene.player().setShiftKeyDown(true);
        scene.use(held);
        scene.player().setShiftKeyDown(false);
    }

    private static int onTheGround(Scene scene, Upgrade upgrade) {
        return scene.helper().getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(scene.center()).inflate(4)).stream()
                .map(ItemEntity::getItem).filter(stack -> stack.is(UpgradeItems.of(upgrade))).mapToInt(ItemStack::getCount).sum();
    }

    private static void tooltipShowsTheSockets(GameTestHelper helper) {
        var pickaxe = used(BodyType.PICKAXE, Rarity.RARE);
        assertPicture(helper, new Sockets(Rarity.RARE, List.of(), 3, false), pickaxe);
        pickaxe.set(ModComponents.UPGRADES.get(), new Installed(List.of(Upgrade.OIL_CAN, Upgrade.SPRING_HAMMER)));
        assertPicture(helper, new Sockets(Rarity.RARE, List.of(Upgrade.OIL_CAN, Upgrade.SPRING_HAMMER), 1, false), pickaxe);
        pickaxe.set(ModComponents.ASLEEP.get(), Unit.INSTANCE);
        assertPicture(helper, new Sockets(Rarity.RARE, List.of(Upgrade.OIL_CAN, Upgrade.SPRING_HAMMER), 1, true), pickaxe);
        // A command can take away the rarity, but not the upgrades.
        var common = used(BodyType.PICKAXE, Rarity.COMMON);
        common.set(ModComponents.UPGRADES.get(), new Installed(List.of(Upgrade.OIL_CAN, Upgrade.OIL_CAN)));
        assertPicture(helper, new Sockets(Rarity.COMMON, List.of(Upgrade.OIL_CAN, Upgrade.OIL_CAN), 0, false), common);
        common.set(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT.withHidden(ModComponents.UPGRADES.get(), true));
        helper.assertTrue(common.getTooltipImage().isEmpty(), "A map maker hid the upgrades, but the pictures are still there");
        helper.succeed();
    }

    /** All of it at once would be taller than the screen. */
    private static void tooltipKeepsDetailsBehindShift(GameTestHelper helper) {
        var pickaxe = used(BodyType.PICKAXE, Rarity.LEGENDARY);
        SpiritItems.update(pickaxe, spirit -> spirit.withWishesKnown(3));
        pickaxe.set(ModComponents.UPGRADES.get(), new Installed(List.of(Upgrade.OIL_CAN)));
        var play = List.of("tsukumogami.rarity.legendary", "tsukumogami.sockets.list", "tsukumogami.mood.happy");
        var details = List.of("tsukumogami.wish", "tsukumogami.wish.hates", "tsukumogami.part.tool.main", "tsukumogami.stat.durability");
        assertLines(helper, pickaxe, false, play, details);
        assertLines(helper, pickaxe, true, details, play);
        // Fresh from the bench there's room for everything.
        pickaxe.remove(ModComponents.SPIRIT.get());
        assertLines(helper, pickaxe, false, List.of("tsukumogami.rarity.legendary", "tsukumogami.sockets.list",
                "tsukumogami.part.tool.main", "tsukumogami.stat.durability"), List.of("tsukumogami.tooltip.shift"));
        helper.succeed();
    }

    private static void assertLines(GameTestHelper helper, ItemStack stack, boolean shift, List<String> shown, List<String> missing) {
        var flag = new TooltipFlag() {
            @Override
            public boolean isAdvanced() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }

            @Override
            public boolean hasShiftDown() {
                return shift;
            }
        };
        var keys = stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, flag).stream()
                .map(line -> line.getContents() instanceof TranslatableContents text ? text.getKey() : "").toList();
        helper.assertTrue(keys.containsAll(shown), "Shift " + shift + ": " + shown + " should be in " + keys);
        helper.assertTrue(Collections.disjoint(keys, missing), "Shift " + shift + ": " + missing + " shouldn't be in " + keys);
    }

    private static void assertPicture(GameTestHelper helper, Sockets expected, ItemStack gear) {
        helper.assertValueEqual(gear.getTooltipImage().orElse(null), expected, "sockets in the tooltip");
    }

    private static void installingTakesFourSeconds(Scene scene) {
        var helper = scene.helper();
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.UNCOMMON);
        var hammers = item(Upgrade.SPRING_HAMMER).copyWithCount(2);
        scene.use(hammers);
        helper.assertValueEqual(hammers.getCount(), 1, "hammers left");
        run(scene, core, LONG_ENOUGH - 1);
        helper.assertValueEqual(sockets(core), List.of(), "sockets too early");
        run(scene, core, 1);
        helper.assertValueEqual(sockets(core), List.of(Upgrade.SPRING_HAMMER), "sockets after 4 seconds");
        helper.assertValueEqual(UpgradeItems.activeLevel(core.item(), Upgrade.SPRING_HAMMER), 1, "level");
        run(scene, core, 200);
        helper.assertValueEqual(sockets(core), List.of(Upgrade.SPRING_HAMMER), "sockets later");
        helper.assertValueEqual(onTheGround(scene, Upgrade.SPRING_HAMMER), 0, "on the ground");
    }

    private static void sameUpgradeAgain(Scene scene) {
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.RARE);
        install(scene, core, Upgrade.OIL_CAN, Upgrade.SPRING_HAMMER, Upgrade.OIL_CAN);
        scene.helper().assertValueEqual(sockets(core), List.of(Upgrade.OIL_CAN, Upgrade.SPRING_HAMMER, Upgrade.OIL_CAN), "sockets");
        scene.helper().assertValueEqual(UpgradeItems.activeLevel(core.item(), Upgrade.OIL_CAN), 2, "level");
    }

    private static void refuses(Scene scene, UpgradingCoreBlockEntity core, Upgrade upgrade, String why) {
        var before = sockets(core);
        var stack = item(upgrade);
        scene.use(stack);
        run(scene, core, LONG_ENOUGH + 10);
        scene.helper().assertValueEqual(stack.getCount(), 1, "left in the hand, " + why);
        scene.helper().assertValueEqual(sockets(core), before, "sockets, " + why);
    }

    private static void installingNeedsTheWholeMachine(Scene scene) {
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.RARE);
        var missing = core.machine().keySet().iterator().next();
        scene.helper().getLevel().setBlock(missing, Blocks.AIR.defaultBlockState(), 2 | 16);
        refuses(scene, core, Upgrade.SPRING_HAMMER, "with a missing block");
        core.setItem(ItemStack.EMPTY);
        scene.build(core);
        refuses(scene, core, Upgrade.SPRING_HAMMER, "without any gear");
    }

    private static void coreRefusesWhatDoesNotFit(Scene scene) {
        var core = finishedMachine(scene, BodyType.SWORD, Rarity.EPIC);
        refuses(scene, core, Upgrade.SPRING_HAMMER, "a hammer for a sword");
        install(scene, core, Upgrade.SPIRIT_LENS, Upgrade.SPIRIT_LENS);
        refuses(scene, core, Upgrade.SPIRIT_LENS, "the third lens");
        install(scene, core, Upgrade.OIL_CAN, Upgrade.LIGHTNING_COIL);
        scene.helper().assertValueEqual(sockets(core).size(), 4, "used sockets");
        refuses(scene, core, Upgrade.OIL_CAN, "the fifth upgrade in an epic sword");
    }

    private static void interruptedInstallingCostsNothing(Scene scene) {
        var helper = scene.helper();
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.RARE);
        scene.use(item(Upgrade.SPRING_HAMMER));
        run(scene, core, LONG_ENOUGH / 2);
        var broken = core.machine().keySet().iterator().next();
        helper.getLevel().setBlock(broken, Blocks.AIR.defaultBlockState(), 2 | 16);
        run(scene, core, 10);
        helper.assertValueEqual(onTheGround(scene, Upgrade.SPRING_HAMMER), 1, "hammers that came back at once");
        run(scene, core, LONG_ENOUGH);
        helper.assertValueEqual(sockets(core), List.of(), "sockets");
        scene.build(core);
        install(scene, core, Upgrade.SPRING_HAMMER);
        helper.assertValueEqual(sockets(core), List.of(Upgrade.SPRING_HAMMER), "sockets after another try");
        helper.assertValueEqual(onTheGround(scene, Upgrade.SPRING_HAMMER), 1, "hammers on the ground at the end");
    }

    private static void gearRemovedByACommand(Scene scene) {
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.RARE);
        scene.use(item(Upgrade.SPRING_HAMMER));
        run(scene, core, 10);
        core.setItem(ItemStack.EMPTY);
        run(scene, core, LONG_ENOUGH);
        scene.helper().assertTrue(core.upgrade().isEmpty(), "still installing into nothing");
        scene.helper().assertValueEqual(onTheGround(scene, Upgrade.SPRING_HAMMER), 1, "hammers that came back");
    }

    private static void brokenCoreDropsTheUpgradeToo(Scene scene) {
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.RARE);
        scene.use(item(Upgrade.SPRING_HAMMER));
        run(scene, core, 10);
        scene.helper().getLevel().destroyBlock(scene.center(), false);
        scene.helper().assertValueEqual(onTheGround(scene, Upgrade.SPRING_HAMMER), 1, "hammers on the ground");
    }

    private static void installingGoesOnAfterARestart(Scene scene) {
        var level = scene.helper().getLevel();
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.RARE);
        scene.use(item(Upgrade.SPRING_HAMMER));
        run(scene, core, 10);
        var saved = core.saveWithFullMetadata(level.registryAccess());
        var loaded = (UpgradingCoreBlockEntity) BlockEntity.loadStatic(scene.center(), core.getBlockState(), saved, level.registryAccess());
        loaded.setLevel(level);
        run(scene, loaded, LONG_ENOUGH);
        scene.helper().assertValueEqual(sockets(loaded), List.of(Upgrade.SPRING_HAMMER), "sockets");
    }

    private static void gearStaysWhileTheMachineWorks(Scene scene) {
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.RARE);
        scene.use(item(Upgrade.SPRING_HAMMER));
        run(scene, core, 30);
        scene.use(ItemStack.EMPTY);
        scene.helper().assertTrue(scene.player().getMainHandItem().isEmpty(), "took " + scene.player().getMainHandItem());
        sneakAndUse(scene, ItemStack.EMPTY);
        scene.helper().assertTrue(scene.player().getMainHandItem().isEmpty(), "sneaking took " + scene.player().getMainHandItem());
        var second = item(Upgrade.OIL_CAN);
        scene.wait(20);
        scene.use(second);
        scene.helper().assertValueEqual(second.getCount(), 1, "a second upgrade at the same time");
        run(scene, core, LONG_ENOUGH);
        scene.helper().assertValueEqual(sockets(core), List.of(Upgrade.SPRING_HAMMER), "sockets");
    }

    private static int carried(Scene scene, Upgrade upgrade) {
        return scene.player().getInventory().countItem(UpgradeItems.of(upgrade));
    }

    private static void takenOutUpgradeComesBack(Scene scene) {
        var helper = scene.helper();
        var player = scene.player();
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.RARE);
        install(scene, core, Upgrade.SPRING_HAMMER, Upgrade.OIL_CAN, Upgrade.SPRING_HAMMER);
        player.getInventory().clearContent();

        sneakAndUse(scene, ItemStack.EMPTY);
        helper.assertValueEqual(sockets(core), List.of(Upgrade.SPRING_HAMMER, Upgrade.OIL_CAN), "sockets after the first");
        helper.assertValueEqual(carried(scene, Upgrade.SPRING_HAMMER), 1, "hammers");
        // With the hammer in the hand, the next click would put it in again.
        helper.assertTrue(player.getMainHandItem().isEmpty(), "in the hand: " + player.getMainHandItem());
        sneakAndUse(scene, item(Upgrade.FLYWHEEL));
        helper.assertValueEqual(sockets(core), List.of(Upgrade.SPRING_HAMMER), "sockets after the second, with another upgrade in the hand");
        sneakAndUse(scene, ItemStack.EMPTY);
        helper.assertValueEqual(sockets(core), List.of(), "sockets at the end");
        helper.assertFalse(core.item().has(ModComponents.UPGRADES.get()), "an empty list stays on the gear");
        helper.assertValueEqual(carried(scene, Upgrade.SPRING_HAMMER), 2, "hammers at the end");
        helper.assertValueEqual(carried(scene, Upgrade.OIL_CAN), 1, "oil cans at the end");
        sneakAndUse(scene, item(Upgrade.FLYWHEEL));
        helper.assertTrue(core.item().getItem() instanceof GearItem, "the gear is gone");
        scene.wait(20);
        scene.use(ItemStack.EMPTY);
        helper.assertTrue(player.getMainHandItem().getItem() instanceof GearItem, "in the hand at the end: " + player.getMainHandItem());
    }

    private static void takenOutUpgradeInAFullInventory(Scene scene) {
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.RARE);
        install(scene, core, Upgrade.SPRING_HAMMER);
        var inventory = scene.player().getInventory();
        for (int slot = 0; slot < inventory.getNonEquipmentItems().size(); slot++) inventory.setItem(slot, new ItemStack(Items.STONE_PICKAXE));
        sneakAndUse(scene, ItemStack.EMPTY);
        scene.helper().assertTrue(scene.player().getMainHandItem().is(UpgradeItems.of(Upgrade.SPRING_HAMMER)),
                "in the hand: " + scene.player().getMainHandItem());
    }

    private static void sneakingWithAFullOffHand(Scene scene) {
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.RARE);
        install(scene, core, Upgrade.SPRING_HAMMER);
        scene.player().getInventory().clearContent();
        scene.player().setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        sneakAndUse(scene, ItemStack.EMPTY);
        scene.helper().assertValueEqual(carried(scene, Upgrade.SPRING_HAMMER), 1, "hammers");
        // Other things in the hand work as usual, so a sneaking player can still build beside the core.
        install(scene, core, Upgrade.SPRING_HAMMER);
        sneakAndUse(scene, new ItemStack(Items.STICK));
        scene.helper().assertValueEqual(sockets(core), List.of(Upgrade.SPRING_HAMMER), "sockets after sneaking with a stick");
    }

    private static void sneakingWithoutUpgrades(Scene scene) {
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.RARE);
        sneakAndUse(scene, ItemStack.EMPTY);
        scene.helper().assertTrue(core.item().isEmpty(), "the gear is still on the core");
        scene.helper().assertTrue(SpiritItems.spiritOf(scene.player().getMainHandItem()).isPresent(), "no gear in the hand");
    }

    /** Mods that protect land often forbid only the block, not the whole click. */
    private static void coreRespectsProtection(Scene scene) {
        var core = finishedMachine(scene, BodyType.PICKAXE, Rarity.RARE);
        install(scene, core, Upgrade.SPRING_HAMMER);
        Consumer<PlayerInteractEvent.RightClickBlock> claim = event -> {
            if (event.getPos().equals(scene.center())) event.setUseBlock(TriState.FALSE);
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, PlayerInteractEvent.RightClickBlock.class, claim);
        try {
            sneakAndUse(scene, ItemStack.EMPTY);
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        scene.helper().assertValueEqual(sockets(core), List.of(Upgrade.SPRING_HAMMER), "sockets in a protected machine");
    }

    private static void everyUpgradeCanBeCrafted(GameTestHelper helper) {
        var level = helper.getLevel();
        var results = level.recipeAccess().getRecipes().stream().filter(recipe -> recipe.value().getType() == RecipeType.CRAFTING)
                .filter(recipe -> recipe.id().identifier().getNamespace().equals("tsukumogami"))
                .flatMap(recipe -> recipe.value().display().stream())
                .map(display -> display.result().resolveForFirstStack(net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(level)))
                .filter(result -> result.getItem() instanceof UpgradeItem).map(result -> ((UpgradeItem) result.getItem()).upgrade()).sorted().toList();
        helper.assertValueEqual(results, Arrays.asList(Upgrade.values()), "upgrades with one recipe each");
        helper.succeed();
    }
}

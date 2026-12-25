package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.MachineStage.count;
import static io.github.halty323.tsukumogami.test.MachineStage.inputs;
import static io.github.halty323.tsukumogami.test.MachineStage.put;
import static io.github.halty323.tsukumogami.test.MachineStage.results;
import static io.github.halty323.tsukumogami.test.MachineStage.tick;

import io.github.halty323.tsukumogami.core.BookMachines;
import io.github.halty323.tsukumogami.core.Heat;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.machine.Bellows;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.MachineStatus;
import io.github.halty323.tsukumogami.game.machine.TataraBlock;
import io.github.halty323.tsukumogami.game.machine.TataraBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The big clay furnace. */
final class TataraTest {
    private static final Heat HOT_WITH_AIR = new Heat(Heat.FULL_WARMTH, Heat.MOST_AIR);
    private static final int FUEL = TataraBlockEntity.INPUTS;
    private static final int RESULT = FUEL + TataraBlockEntity.FUELS;
    /** Where the bellows are, seen from the core. */
    private static final int BELLOWS_X = 3;
    private static final int BELLOWS_Z = 1;

    private TataraTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        add(tests, "smelts_8_at_once", TataraTest::smelts8AtOnce);
        add(tests, "every_slot_gets_its_turn", TataraTest::everySlotGetsItsTurn);
        add(tests, "every_furnace_recipe_works", TataraTest::everyFurnaceRecipeWorks);
        add(tests, "full_results_use_no_fuel", TataraTest::fullResultsUseNoFuel);
        add(tests, "charcoal_lasts_twice", TataraTest::charcoalLastsTwice);
        add(tests, "experience_matches_a_furnace", TataraTest::experienceMatchesAFurnace);
        add(tests, "reload_loses_nothing", TataraTest::reloadLosesNothing);
        add(tests, "hopper_feeds_and_empties_it", TataraTest::hopperFeedsAndEmptiesIt);
        add(tests, "front_sorts_fuel_from_ore", TataraTest::frontSortsFuelFromOre);
        add(tests, "chicken_presses_the_bellows", TataraTest::chickenPressesTheBellows);
        add(tests, "redstone_presses_the_bellows", TataraTest::redstonePressesTheBellows);
        add(tests, "two_players_and_a_hopper", TataraTest::twoPlayersAndAHopper);
        add(tests, "shift_click_finds_the_right_slots", TataraTest::shiftClickFindsTheRightSlots);
        add(tests, "lava_gives_the_bucket_back", TataraTest::lavaGivesTheBucketBack);
        add(tests, "another_item_starts_again", TataraTest::anotherItemStartsAgain);
        add(tests, "server_can_switch_it_off", TataraTest::serverCanSwitchItOff);
    }

    private static void add(Map<String, Consumer<GameTestHelper>> tests, String name, Consumer<MachineStage> test) {
        tests.put("tatara." + name, MachineStage.with(test));
    }

    private static TataraBlockEntity tatara(MachineStage stage) {
        return stage.complete(TataraBlockEntity.class, MachineItems.TATARA.get());
    }

    private static void smelts8AtOnce(MachineStage stage) {
        var tatara = tatara(stage);
        put(tatara, 0, Items.RAW_IRON, 64);
        put(tatara, 5, Items.SAND, 3);
        put(tatara, FUEL, Items.COAL, 2);
        tick(tatara, 95);
        stage.equal(results(tatara, Items.IRON_INGOT) + results(tatara, Items.GLASS), 0, "results after 95 ticks");
        stage.equal(inputs(tatara, Items.RAW_IRON), 64, "raw iron before it's done");
        stage.equal(tatara.status(), MachineStatus.RUNNING, "status");
        stage.helper.assertTrue(tatara.getBlockState().getValue(TataraBlock.LIT), "there is no fire");
        tick(tatara, 5);
        stage.equal(results(tatara, Items.IRON_INGOT), 5, "ingots");
        stage.equal(results(tatara, Items.GLASS), 3, "glass");
        stage.equal(inputs(tatara, Items.RAW_IRON), 59, "raw iron");
        tatara.setHeat(HOT_WITH_AIR);
        tick(tatara, 25);
        stage.equal(results(tatara, Items.IRON_INGOT), 13, "ingots after 25 hot ticks with air");
        // Two pieces of coal are 16 items.
        tick(tatara, 200);
        stage.equal(results(tatara, Items.IRON_INGOT), 13, "ingots without fuel");
        stage.equal(tatara.status(), MachineStatus.NO_FUEL, "status");
        stage.helper.assertFalse(tatara.getBlockState().getValue(TataraBlock.LIT), "it burns without fuel");
    }

    private static void everySlotGetsItsTurn(MachineStage stage) {
        var tatara = tatara(stage);
        for (int slot = 0; slot < TataraBlockEntity.INPUTS; slot++) put(tatara, slot, Items.RAW_COPPER, 4);
        put(tatara, FUEL, Items.COAL_BLOCK, 1);
        tick(tatara, 210);
        stage.equal(results(tatara, Items.COPPER_INGOT), 16, "ingots");
        for (int slot = 0; slot < TataraBlockEntity.INPUTS; slot++) {
            int left = MachineStage.inSlot(tatara, slot).getCount();
            stage.helper.assertTrue(left < 4, "slot " + slot + " had to wait");
        }
        tick(tatara, 300);
        stage.equal(results(tatara, Items.COPPER_INGOT), 36, "ingots at the end");
        stage.equal(tatara.status(), MachineStatus.IDLE, "status at the end");
    }

    private static void everyFurnaceRecipeWorks(MachineStage stage) {
        var tatara = tatara(stage);
        var level = stage.helper.getLevel();
        int tried = 0;
        for (var recipe : level.recipeAccess().recipeMap().byType(RecipeType.SMELTING)) {
            var ingredient = recipe.value().input().items().findFirst();
            if (ingredient.isEmpty()) continue;
            var input = new ItemStack(ingredient.get());
            // More than one recipe can take the same item. The first one counts, like in a furnace.
            var first = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(input), level).orElseThrow().value();
            var result = first.assemble(new SingleRecipeInput(input));
            for (int slot = 0; slot < tatara.slots().size(); slot++) tatara.slots().set(slot, ItemResource.EMPTY, 0);
            put(tatara, FUEL, Items.COAL, 1);
            tatara.slots().set(4, ItemResource.of(input), 1);
            tatara.setHeat(HOT_WITH_AIR);
            tick(tatara, first.cookingTime() / 8 + 1);
            stage.equal(results(tatara, result.getItem()), result.getCount(), "results of " + recipe.id().identifier());
            stage.helper.assertTrue(MachineStage.inSlot(tatara, 4).isEmpty(), "the input is still there: " + recipe.id().identifier());
            tried++;
        }
        stage.helper.assertTrue(tried > 50, "only " + tried + " recipes");
    }

    private static void fullResultsUseNoFuel(MachineStage stage) {
        var tatara = tatara(stage);
        put(tatara, 0, Items.RAW_IRON, 64);
        put(tatara, FUEL, Items.COAL, 10);
        for (int slot = RESULT; slot < tatara.slots().size(); slot++) put(tatara, slot, Items.DIRT, 64);
        tick(tatara, 300);
        stage.equal(count(tatara, Items.COAL, FUEL, RESULT), 10, "coal");
        stage.equal(inputs(tatara, Items.RAW_IRON), 64, "raw iron");
        stage.equal(tatara.status(), MachineStatus.FULL, "status");
        // Room for five.
        put(tatara, RESULT + 3, Items.IRON_INGOT, 59);
        tick(tatara, 300);
        stage.equal(results(tatara, Items.IRON_INGOT), 64, "ingots");
        stage.equal(inputs(tatara, Items.RAW_IRON), 59, "raw iron later");
        stage.equal(count(tatara, Items.COAL, FUEL, RESULT), 9, "coal later");
        put(tatara, RESULT, Items.AIR, 0);
        tick(tatara, 100);
        stage.equal(results(tatara, Items.IRON_INGOT), 72, "ingots with an empty slot");
    }

    private static int smeltedWith(MachineStage stage, Item fuel) {
        var tatara = tatara(stage);
        put(tatara, 0, Items.RAW_IRON, 64);
        put(tatara, FUEL + 1, fuel, 1);
        tick(tatara, 1_500);
        return results(tatara, Items.IRON_INGOT);
    }

    private static void charcoalLastsTwice(MachineStage stage) {
        stage.equal(smeltedWith(stage, Items.COAL), 8, "ingots with coal");
        stage.equal(smeltedWith(stage, Items.CHARCOAL), 16, "ingots with charcoal");
    }

    private static int experience(MachineStage stage) {
        return stage.helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, new AABB(stage.center).inflate(8)).stream()
                .mapToInt(orb -> orb.getValue()).sum();
    }

    private static void experienceMatchesAFurnace(MachineStage stage) {
        var tatara = tatara(stage);
        put(tatara, 0, Items.RAW_IRON, 20);
        put(tatara, FUEL, Items.COAL, 3);
        tick(tatara, 400);
        stage.equal(results(tatara, Items.IRON_INGOT), 20, "ingots");
        stage.equal(Math.round(tatara.experience() * 10), 140, "experience × 10");
        var menu = open(stage, tatara);
        menu.clicked(RESULT, 0, ContainerInput.PICKUP, stage.player);
        stage.equal(menu.getCarried().getCount(), 20, "ingots in the hand");
        stage.equal(experience(stage), 14, "experience");
        stage.equal(tatara.experience(), 0F, "experience left");
    }

    private static AbstractContainerMenu open(MachineStage stage, TataraBlockEntity tatara) {
        return tatara.createMenu(7, stage.player.getInventory(), stage.player);
    }

    private static void reloadLosesNothing(MachineStage stage) {
        var tatara = tatara(stage);
        var level = stage.helper.getLevel();
        put(tatara, 0, Items.RAW_IRON, 20);
        put(tatara, FUEL, Items.COAL, 3);
        tatara.setHeat(new Heat(1_000, 0));
        tick(tatara, 50);
        for (int i = 0; i < 5; i++) {
            var saved = tatara.saveWithFullMetadata(level.registryAccess());
            var loaded = (TataraBlockEntity) BlockEntity.loadStatic(stage.center, tatara.getBlockState(), saved, level.registryAccess());
            stage.equal(loaded.heat(), tatara.heat(), "heat");
            level.removeBlockEntity(stage.center);
            level.setBlockEntity(loaded);
            tatara = loaded;
            stage.helper.assertTrue(tatara.wasComplete(), "it has forgotten that it's complete");
            stage.equal(inputs(tatara, Items.RAW_IRON) + results(tatara, Items.IRON_INGOT), 20, "iron after reload " + i);
            tick(tatara, 40);
        }
        // 250 ticks at more than 1.27 times the speed.
        stage.equal(results(tatara, Items.IRON_INGOT), 20, "ingots");
        stage.equal(count(tatara, Items.COAL, FUEL, RESULT), 0, "coal");
        stage.equal(Math.round(tatara.experience() * 10), 140, "experience × 10");
    }

    private static HopperBlockEntity hopper(MachineStage stage, int x, int y, int z, Direction facing) {
        stage.helper.getLevel().setBlock(stage.at(x, y, z), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing), 2 | 16);
        return (HopperBlockEntity) stage.helper.getLevel().getBlockEntity(stage.at(x, y, z));
    }

    private static void push(HopperBlockEntity hopper, int ticks) {
        for (int i = 0; i < ticks; i++) HopperBlockEntity.pushItemsTick(hopper.getLevel(), hopper.getBlockPos(), hopper.getBlockState(), hopper);
    }

    private static void hopperFeedsAndEmptiesIt(MachineStage stage) {
        var tatara = tatara(stage);
        // The front of the tatara faces north.
        var feeder = hopper(stage, 0, 0, -1, Direction.SOUTH);
        var below = hopper(stage, 0, -1, 0, Direction.DOWN);
        feeder.setItem(0, new ItemStack(Items.RAW_IRON, 10));
        feeder.setItem(1, new ItemStack(Items.COAL, 2));
        for (int i = 0; i < 400; i++) {
            push(feeder, 1);
            push(below, 1);
            tick(tatara, 1);
        }
        int ingots = 0;
        for (int slot = 0; slot < below.getContainerSize(); slot++) {
            var stack = below.getItem(slot);
            stage.helper.assertTrue(stack.isEmpty() || stack.is(Items.IRON_INGOT), "the lower hopper took " + stack);
            ingots += stack.getCount();
        }
        stage.equal(ingots, 10, "ingots in the lower hopper");
        stage.helper.assertTrue(feeder.isEmpty(), "the upper hopper isn't empty");
    }

    private static ResourceHandler<ItemResource> side(MachineStage stage, Direction side) {
        return stage.helper.getLevel().getCapability(Capabilities.Item.BLOCK, stage.center, side);
    }

    private static int insert(ResourceHandler<ItemResource> into, Item item, int count) {
        try (var transaction = Transaction.openRoot()) {
            int inserted = ResourceHandlerUtil.insertStacking(into, ItemResource.of(item), count, transaction);
            transaction.commit();
            return inserted;
        }
    }

    private static int extract(ResourceHandler<ItemResource> from, Item item, int count) {
        try (var transaction = Transaction.openRoot()) {
            int extracted = from.extract(ItemResource.of(item), count, transaction);
            transaction.commit();
            return extracted;
        }
    }

    private static void frontSortsFuelFromOre(MachineStage stage) {
        var tatara = tatara(stage);
        var front = side(stage, Direction.NORTH);
        var bottom = side(stage, Direction.DOWN);
        stage.equal(insert(front, Items.RAW_IRON, 10), 10, "raw iron");
        stage.equal(insert(front, Items.COAL, 10), 10, "coal");
        stage.equal(insert(front, Items.OAK_LOG, 10), 10, "logs");
        stage.equal(insert(front, Items.DIAMOND, 10), 0, "diamonds");
        stage.equal(inputs(tatara, Items.RAW_IRON), 10, "raw iron to smelt");
        stage.equal(inputs(tatara, Items.OAK_LOG), 10, "logs to smelt");
        stage.equal(count(tatara, Items.COAL, FUEL, RESULT), 10, "coal to burn");
        stage.equal(extract(front, Items.COAL, 10), 0, "coal taken from the front");
        stage.equal(insert(bottom, Items.COAL, 10), 0, "coal from below");
        stage.equal(extract(bottom, Items.COAL, 10), 0, "coal taken from below");
        put(tatara, RESULT, Items.IRON_INGOT, 5);
        stage.equal(extract(bottom, Items.IRON_INGOT, 10), 5, "ingots");
        put(tatara, RESULT, Items.IRON_INGOT, 5);
        var everything = side(stage, null);
        stage.equal(everything.size(), 21, "slots without a side");
        stage.equal(extract(everything, Items.IRON_INGOT, 10) + extract(everything, Items.COAL, 10), 15, "taken without a side");
        // Fuel doesn't fill up the slots for things to smelt, and the other way round.
        stage.equal(insert(front, Items.COAL, 1_000), 192, "coal that fits");
    }

    private static void chickenPressesTheBellows(MachineStage stage) {
        var tatara = tatara(stage);
        var chicken = EntityTypes.CHICKEN.create(stage.helper.getLevel(), EntitySpawnReason.COMMAND);
        var bellows = stage.at(BELLOWS_X, 0, BELLOWS_Z);
        chicken.setNoAi(false);
        chicken.snapTo(bellows.getX() + 0.5, bellows.getY() + 3, bellows.getZ() + 0.5, 0, 0);
        stage.helper.getLevel().addFreshEntity(chicken);
        for (int i = 0; i < 100 && !chicken.onGround(); i++) chicken.tick();
        stage.helper.assertTrue(chicken.onGround(), "it's still flying");
        stage.equal(tatara.heat().airTicks(), 100, "air");
        stage.helper.assertTrue(stage.helper.getLevel().getBlockState(bellows).getValue(Bellows.PRESSED), "the bellows didn't move");
        for (int i = 0; i < 8; i++) Bellows.press(stage.helper.getLevel(), stage.at(-BELLOWS_X, 0, BELLOWS_Z));
        stage.equal(tatara.heat().airTicks(), 600, "air after many steps");
    }

    private static void redstonePressesTheBellows(MachineStage stage) {
        var tatara = tatara(stage);
        var level = stage.helper.getLevel();
        var beside = stage.at(BELLOWS_X + 1, 0, BELLOWS_Z);
        for (int pulses = 1; pulses <= 3; pulses++) {
            level.setBlockAndUpdate(beside, Blocks.REDSTONE_BLOCK.defaultBlockState());
            stage.equal(tatara.heat().airTicks(), 100 * pulses, "air after " + pulses + " pulses");
            level.setBlockAndUpdate(beside, Blocks.AIR.defaultBlockState());
            stage.equal(tatara.heat().airTicks(), 100 * pulses, "air after the signal ends");
        }
    }

    private static void twoPlayersAndAHopper(MachineStage stage) {
        var tatara = tatara(stage);
        put(tatara, RESULT, Items.IRON_INGOT, 64);
        put(tatara, 0, Items.RAW_IRON, 64);
        put(tatara, FUEL, Items.COAL, 64);
        var first = open(stage, tatara);
        var second = open(stage, tatara);
        first.clicked(RESULT, 1, ContainerInput.PICKUP, stage.player);
        second.clicked(RESULT, 0, ContainerInput.PICKUP, stage.player);
        extract(side(stage, Direction.DOWN), Items.IRON_INGOT, 64);
        stage.equal(first.getCarried().getCount() + second.getCarried().getCount(), 64, "ingots in both hands");
        stage.equal(results(tatara, Items.IRON_INGOT), 0, "ingots left");
        // One takes the raw iron away while it's smelting.
        tick(tatara, 50);
        var taken = new ArrayList<>(List.of(first.getCarried(), second.getCarried()));
        first.setCarried(ItemStack.EMPTY);
        first.clicked(0, 0, ContainerInput.PICKUP, stage.player);
        insert(side(stage, Direction.NORTH), Items.RAW_IRON, 3);
        tick(tatara, 300);
        taken.add(first.getCarried());
        stage.equal(taken.getLast().getCount(), 64, "raw iron in the hand");
        stage.equal(results(tatara, Items.IRON_INGOT), 3, "ingots from the hopper");
    }

    private static void shiftClickFindsTheRightSlots(MachineStage stage) {
        var tatara = tatara(stage);
        for (var item : List.of(Items.RAW_GOLD, Items.CHARCOAL, Items.OAK_LOG, Items.DIAMOND)) {
            stage.player.getInventory().add(new ItemStack(item, 5));
        }
        var menu = open(stage, tatara);
        for (int slot = tatara.slots().size(); slot < menu.slots.size(); slot++) menu.clicked(slot, 0, ContainerInput.QUICK_MOVE, stage.player);
        stage.equal(inputs(tatara, Items.RAW_GOLD), 5, "raw gold");
        stage.equal(inputs(tatara, Items.OAK_LOG), 5, "logs");
        stage.equal(count(tatara, Items.CHARCOAL, FUEL, RESULT), 5, "charcoal");
        stage.equal(stage.player.getInventory().countItem(Items.DIAMOND), 5, "diamonds");
        put(tatara, RESULT, Items.GOLD_INGOT, 5);
        for (int slot = 0; slot < tatara.slots().size(); slot++) menu.clicked(slot, 0, ContainerInput.QUICK_MOVE, stage.player);
        for (var item : List.of(Items.RAW_GOLD, Items.CHARCOAL, Items.OAK_LOG, Items.DIAMOND, Items.GOLD_INGOT)) {
            stage.equal(stage.player.getInventory().countItem(item), 5, item + " in the inventory");
        }
    }

    private static void lavaGivesTheBucketBack(MachineStage stage) {
        var tatara = tatara(stage);
        put(tatara, 0, Items.RAW_IRON, 8);
        put(tatara, FUEL, Items.LAVA_BUCKET, 1);
        tick(tatara, 100);
        stage.equal(results(tatara, Items.IRON_INGOT), 8, "ingots");
        stage.equal(results(tatara, Items.BUCKET), 1, "buckets");
        stage.equal(count(tatara, Items.LAVA_BUCKET, FUEL, RESULT), 0, "lava buckets");
    }

    private static void anotherItemStartsAgain(MachineStage stage) {
        var tatara = tatara(stage);
        put(tatara, 0, Items.RAW_IRON, 1);
        put(tatara, FUEL, Items.COAL, 1);
        tick(tatara, 90);
        put(tatara, 0, Items.RAW_GOLD, 1);
        tick(tatara, 80);
        stage.equal(results(tatara, Items.GOLD_INGOT), 0, "gold that was too fast");
        tick(tatara, 20);
        stage.equal(results(tatara, Items.GOLD_INGOT), 1, "gold");
    }

    private static void serverCanSwitchItOff(MachineStage stage) {
        var tatara = tatara(stage);
        put(tatara, 0, Items.RAW_IRON, 8);
        put(tatara, FUEL, Items.COAL, 1);
        ServerConfig.switchForMachine(BookMachines.TATARA).set(false);
        try {
            tick(tatara, 200);
            stage.equal(results(tatara, Items.IRON_INGOT), 0, "ingots");
            stage.equal(tatara.status(), MachineStatus.SWITCHED_OFF, "status");
        } finally {
            ServerConfig.switchForMachine(BookMachines.TATARA).set(true);
        }
        tick(tatara, 100);
        stage.equal(results(tatara, Items.IRON_INGOT), 8, "ingots after it was switched on");
    }
}

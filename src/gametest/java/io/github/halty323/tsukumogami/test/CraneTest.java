package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.BenchTest.spiritGear;
import static io.github.halty323.tsukumogami.test.EmaTest.EVERYTHING;
import static io.github.halty323.tsukumogami.test.EmaTest.chest;
import static io.github.halty323.tsukumogami.test.EmaTest.count;
import static io.github.halty323.tsukumogami.test.EmaTest.hang;
import static io.github.halty323.tsukumogami.test.EmaTest.say;
import static io.github.halty323.tsukumogami.test.EmaTest.these;
import static io.github.halty323.tsukumogami.test.EmaTest.work;
import static io.github.halty323.tsukumogami.test.PlaceTest.place;
import static io.github.halty323.tsukumogami.test.PlaceTest.stand;
import static io.github.halty323.tsukumogami.test.PlaceTest.workplace;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Carrying;
import io.github.halty323.tsukumogami.core.machine.Condition;
import io.github.halty323.tsukumogami.core.machine.Problem;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.Ema;
import io.github.halty323.tsukumogami.game.machine.EmaBlockEntity;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Cranes carry things, and never lose or double any of them, whatever happens in between. */
final class CraneTest {
    private static final List<Item> KINDS = List.of(Items.DIRT, Items.COBBLESTONE, Items.IRON_INGOT, Items.OAK_LOG, Items.WHEAT, Items.ENDER_PEARL,
            Items.DIAMOND, Items.REDSTONE, Items.BONE, Items.TORCH, Items.ARROW, Items.STONE);

    private CraneTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("crane.sorts_a_whole_room", MachineStage.with(CraneTest::sortsAWholeRoom));
        tests.put("crane.taken_item_makes_the_crane_shrug", MachineStage.with(CraneTest::takenItemMakesTheCraneShrug));
        tests.put("crane.open_chest_is_left_alone", MachineStage.with(CraneTest::openChestIsLeftAlone));
        tests.put("crane.unloaded_half_keeps_its_homes", CraneTest::unloadedHalfKeepsItsHomes);
        tests.put("crane.protected_chests_are_left_alone", MachineStage.with(CraneTest::protectedChestsAreLeftAlone));
        tests.put("crane.restart_in_the_middle_loses_nothing", MachineStage.with(CraneTest::restartInTheMiddleLosesNothing));
        tests.put("crane.broken_chest_in_the_middle_loses_nothing", MachineStage.with(CraneTest::brokenChestInTheMiddleLosesNothing));
        tests.put("crane.sided_containers_are_respected", MachineStage.with(CraneTest::sidedContainersAreRespected));
        tests.put("crane.swept_up_items_are_not_doubled", MachineStage.with(CraneTest::sweptUpItemsAreNotDoubled));
        tests.put("crane.just_thrown_items_stay", MachineStage.with(CraneTest::justThrownItemsStay));
        tests.put("crane.two_players_share_a_room", MachineStage.with(CraneTest::twoPlayersShareARoom));
        tests.put("crane.nothing_is_ever_lost", MachineStage.with(CraneTest::nothingIsEverLost));
        tests.put("crane.mood_decides_how_many_fly", MachineStage.with(CraneTest::moodDecidesHowManyFly));
        tests.put("crane.many_places_are_fast", MachineStage.with(CraneTest::manyPlacesAreFast));
    }

    /** A broom that sorts everything into 6 chests, full of things that are all mixed up. */
    private static YorishiroBlockEntity messyRoom(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.BROOM);
        for (int i = 0; i < 6; i++) {
            var chest = chest(stage, i % 3 * 3 - 3, i / 3, 4);
            for (int slot = 0; slot < 20; slot++) chest.setItem(slot, new ItemStack(KINDS.get((i * 5 + slot * 7) % 6), 1 + (slot * 13 + i) % 40));
        }
        hang(stage, 0, 0, 0, Direction.UP, say(Carrying.SORT, EVERYTHING));
        return stand;
    }

    private static List<Container> chests(MachineStage stage) {
        var chests = new ArrayList<Container>();
        for (int i = 0; i < 6; i++) {
            if (stage.helper.getLevel().getBlockEntity(stage.at(i % 3 * 3 - 3, i / 3, 4)) instanceof Container chest) chests.add(chest);
        }
        return chests;
    }

    private static void sortsAWholeRoom(MachineStage stage) {
        var stand = messyRoom(stage);
        var before = everything(stage);
        work(stage, stand, 6_000);
        stage.equal(everything(stage), before, "things");
        for (var chest : chests(stage)) {
            stage.equal(KINDS.stream().filter(kind -> count(chest, kind) > 0).count(), 1L, "kinds in one chest");
            int items = KINDS.stream().mapToInt(kind -> count(chest, kind)).sum();
            int slots = 0;
            for (int slot = 0; slot < chest.getContainerSize(); slot++) slots += chest.getItem(slot).isEmpty() ? 0 : 1;
            stage.helper.assertTrue(slots <= items / 16 + 1, "not stacked: " + items + " items in " + slots + " slots");
        }
        stage.helper.assertFalse(place(stand).cranes().isWorking(), "still something to do");
    }

    private static void takenItemMakesTheCraneShrug(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        var from = chest(stage, 3, 0, 0);
        var to = chest(stage, -3, 0, 0);
        from.setItem(4, new ItemStack(Items.DIAMOND, 5));
        hang(stage, -3, 0, 0, Direction.UP, say(Carrying.BRING, these(Items.DIAMOND)));
        work(stage, stand, 10);
        stage.helper.assertTrue(place(stand).cranes().isWorking(), "no crane flies");
        stage.equal(count(from, Items.DIAMOND), 5, "diamonds before it lands");
        from.setItem(4, ItemStack.EMPTY);
        work(stage, stand, 60);
        stage.equal(count(from, Items.DIAMOND) + count(to, Items.DIAMOND), 0, "diamonds after somebody took them");
        // Something else lies there now. Only what it came for may be taken.
        from.setItem(4, new ItemStack(Items.DIAMOND, 5));
        work(stage, stand, 12);
        from.setItem(4, new ItemStack(Items.STICK, 5));
        work(stage, stand, 60);
        stage.equal(count(from, Items.STICK), 5, "sticks");
        stage.equal(count(to, Items.DIAMOND) + count(to, Items.STICK), 0, "things that came out of nowhere");
    }

    private static void openChestIsLeftAlone(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        var from = chest(stage, 3, 0, 0);
        var to = chest(stage, -3, 0, 0);
        from.setItem(4, new ItemStack(Items.DIAMOND, 5));
        hang(stage, -3, 0, 0, Direction.UP, say(Carrying.BRING, these(Items.DIAMOND)));
        stage.player.openMenu((ChestBlockEntity) from);
        work(stage, stand, 200);
        stage.equal(count(from, Items.DIAMOND), 5, "diamonds while it's open");
        stage.player.closeContainer();
        work(stage, stand, 20);
        stage.equal(count(from, Items.DIAMOND), 5, "diamonds right after closing it");
        work(stage, stand, 200);
        stage.equal(count(to, Items.DIAMOND), 5, "diamonds later");
        // Also when somebody opens it while a crane is on its way.
        from.setItem(4, new ItemStack(Items.DIAMOND, 7));
        for (int i = 0; i < 200 && !place(stand).cranes().isWorking(); i++) work(stage, stand, 1);
        stage.player.openMenu((ChestBlockEntity) from);
        work(stage, stand, 100);
        stage.equal(count(from, Items.DIAMOND), 7, "diamonds after opening it in time");
        stage.player.closeContainer();
    }

    /** A chest on the land of somebody else. Other mods protect it against clicks, and cranes ask the same way. */
    private static void protectedChestsAreLeftAlone(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        var theirs = chest(stage, 3, 0, 0);
        var ours = chest(stage, -3, 0, 0);
        theirs.setItem(4, new ItemStack(Items.DIAMOND, 5));
        hang(stage, -3, 0, 0, Direction.UP, say(Carrying.BRING, these(Items.DIAMOND)));
        var hung = hang(stage, 3, 0, 0, Direction.UP, say(Carrying.TAKE, these(Items.DIAMOND)));
        var asked = new HashSet<UUID>();
        Consumer<PlayerInteractEvent.RightClickBlock> landlord = event -> {
            if (!event.getPos().equals(stage.at(3, 0, 0))) return;
            asked.add(event.getEntity().getUUID());
            event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerInteractEvent.RightClickBlock.class, landlord);
        try {
            work(stage, stand, 200);
            stage.equal(count(theirs, Items.DIAMOND), 5, "diamonds of somebody else");
            stage.equal(asked, Set.of(stage.player.getUUID()), "in whose name they ask");
            stage.equal(hung.problem(), Optional.of(Problem.OFF_LIMITS), "what the plaque says");
        } finally {
            NeoForge.EVENT_BUS.unregister(landlord);
        }
        work(stage, stand, 1_200);
        stage.equal(count(ours, Items.DIAMOND), 5, "diamonds when it's allowed again");
    }

    /** Far away from all other tests, where nothing else keeps the world loaded. */
    private static void unloadedHalfKeepsItsHomes(GameTestHelper helper) {
        var level = helper.getLevel();
        var middle = new BlockPos(200_008, 100, 200_008);
        var far = middle.offset(40, 0, 0);
        for (var pos : List.of(middle, far)) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) level.getChunk((pos.getX() >> 4) + x, (pos.getZ() >> 4) + z);
            }
        }
        while (level.getChunkSource().pollTask()) {}
        level.setChunkForced(middle.getX() >> 4, middle.getZ() >> 4, true);
        for (var pos : List.of(middle, middle.south(3), far)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
        level.setBlock(middle, MachineItems.YORISHIRO.get().defaultBlockState(), 2 | 16);
        level.setBlock(middle.south(3), Blocks.CHEST.defaultBlockState(), 2 | 16);
        level.setBlock(far, Blocks.CHEST.defaultBlockState(), 2 | 16);
        var ema = MachineItems.EMA.get().defaultBlockState();
        level.setBlock(middle.above(), ema.setValue(Ema.FACING, Direction.UP), 2 | 16);
        ((EmaBlockEntity) level.getBlockEntity(middle.above())).write(say(Carrying.SORT, EVERYTHING));
        var stand = (YorishiroBlockEntity) level.getBlockEntity(middle);
        stand.setItem(spiritGear(BodyType.PICKAXE, SpiritKind.BROOM, 1));
        stand.hangRope(BoundingBox.fromCorners(middle.offset(-2, -1, -4), middle.offset(44, 4, 4)));
        var near = (Container) level.getBlockEntity(middle.south(3));
        near.setItem(0, new ItemStack(Items.DIRT, 5));
        near.setItem(1, new ItemStack(Items.STONE, 64));
        ((Container) level.getBlockEntity(far)).setItem(9, new ItemStack(Items.DIRT, 50));
        // They look around every 20 ticks. They just did, so the chest is gone before they do it again.
        tick(stand, 401);
        helper.assertValueEqual(count((Container) level.getBlockEntity(far), Items.DIRT), 55, "dirt far away");
        Runnable homesAreSaved = () -> helper.assertTrue(String.valueOf(stand.saveWithFullMetadata(level.registryAccess()).get("homes"))
                .contains(String.valueOf(far.getX())), "the chest far away has no home anymore");
        homesAreSaved.run();
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, "still loaded");
        }).thenExecute(() -> {
            // Nobody has looked around since then. The cranes think at once when the clock runs backwards.
            var data = (ServerLevelData) level.getLevelData();
            long now = data.getGameTime();
            data.setGameTime(now - 1_000);
            tick(stand, 1);
            data.setGameTime(now);
            helper.assertTrue(level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, "it loads the world again at once");
            homesAreSaved.run();
            // As if the player had come home from a long journey: the world is loaded again, but only half of the room.
            var saved = stand.saveWithFullMetadata(level.registryAccess());
            var again = (YorishiroBlockEntity) BlockEntity.loadStatic(middle, stand.getBlockState(), saved, level.registryAccess());
            level.removeBlockEntity(middle);
            level.setBlockEntity(again);
            near.setItem(5, new ItemStack(Items.DIRT, 7));
            tick(again, 400);
            helper.assertValueEqual(count(near, Items.DIRT), 7, "dirt that waits");
            helper.assertTrue(level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, "it loads the world");
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) level.getChunk((far.getX() >> 4) + x, (far.getZ() >> 4) + z);
            }
            tick(again, 400);
            helper.assertValueEqual(count((Container) level.getBlockEntity(far), Items.DIRT), 62, "dirt at home");
            helper.assertValueEqual(count(near, Items.STONE), 64, "stone at home");
            level.setChunkForced(middle.getX() >> 4, middle.getZ() >> 4, false);
        }).thenSucceed();
    }

    /** The cranes look at the clock of the world. */
    private static void tick(YorishiroBlockEntity stand, int ticks) {
        var data = (ServerLevelData) stand.getLevel().getLevelData();
        long now = data.getGameTime();
        for (int i = 1; i <= ticks; i++) {
            data.setGameTime(now + i);
            MachineStage.tick(stand, 1);
        }
        data.setGameTime(now);
    }

    private static void restartInTheMiddleLosesNothing(MachineStage stage) {
        var stand = messyRoom(stage);
        var before = everything(stage);
        for (int i = 0; i < 60; i++) {
            work(stage, stand, 37);
            stand = stage.reload(YorishiroBlockEntity.class, stand);
            stage.equal(everything(stage), before, "things after restart " + i);
        }
        work(stage, stand, 4_000);
        stage.equal(everything(stage), before, "things");
        for (var chest : chests(stage)) stage.equal(KINDS.stream().filter(kind -> count(chest, kind) > 0).count(), 1L, "kinds in one chest");
    }

    private static void brokenChestInTheMiddleLosesNothing(MachineStage stage) {
        var stand = messyRoom(stage);
        var before = everything(stage);
        for (int i = 0; i < 4; i++) {
            work(stage, stand, 45);
            stage.helper.getLevel().destroyBlock(stage.at(i % 3 * 3 - 3, i / 3, 4), false);
            work(stage, stand, 45);
            stage.equal(everything(stage), before, "things after chest " + i);
        }
    }

    private static void sidedContainersAreRespected(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        var chest = chest(stage, 3, 0, 0);
        chest.setItem(0, new ItemStack(Items.DIRT, 30));
        chest.setItem(1, new ItemStack(Items.IRON_ORE, 30));
        stage.set(-3, 1, 0, Blocks.FURNACE);
        var furnace = (FurnaceBlockEntity) stage.helper.getLevel().getBlockEntity(stage.at(-3, 1, 0));
        furnace.setItem(1, new ItemStack(Items.COAL, 4));
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 3));
        // Nothing but fuel fits in from the side, and nothing but ingots and empty buckets comes out below.
        hang(stage, -3, 1, 0, Direction.WEST, say(Carrying.BRING, EVERYTHING));
        hang(stage, -3, 1, 0, Direction.DOWN, say(Carrying.TAKE, EVERYTHING));
        work(stage, stand, 600);
        stage.equal(count(chest, Items.IRON_INGOT), 3, "ingots in the chest");
        stage.equal(count(chest, Items.DIRT), 30, "dirt in the chest");
        stage.equal(count(chest, Items.IRON_ORE), 30, "ore in the chest");
        stage.equal(furnace.getItem(1).getCount(), 4, "coal");
        // A shulker box never takes another one.
        stage.set(0, 0, 3, Blocks.SHULKER_BOX);
        chest.setItem(5, new ItemStack(Items.SHULKER_BOX));
        chest.setItem(6, new ItemStack(Items.DIAMOND, 2));
        hang(stage, 0, 0, 3, Direction.UP, say(Carrying.BRING, these(Items.SHULKER_BOX, Items.DIAMOND)));
        work(stage, stand, 300);
        stage.equal(count(chest, Items.SHULKER_BOX), 1, "boxes in the chest");
        stage.equal(count(chest, Items.DIAMOND), 0, "diamonds in the chest");
    }

    private static ItemEntity drop(MachineStage stage, double x, double y, double z, ItemStack stack) {
        var middle = Vec3.atCenterOf(stage.center).add(x, y, z);
        var entity = new ItemEntity(stage.helper.getLevel(), middle.x, middle.y, middle.z, stack);
        entity.setNoPickUpDelay();
        stage.helper.getLevel().addFreshEntity(entity);
        return entity;
    }

    private static void sweptUpItemsAreNotDoubled(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.BROOM);
        var chest = chest(stage, 3, 0, 0);
        for (int slot = 0; slot < 25; slot++) chest.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        chest.setItem(25, new ItemStack(Items.DIRT, 60));
        hang(stage, 0, 0, 0, Direction.UP, say(Carrying.SWEEP, EVERYTHING));
        drop(stage, 1, 0, 2, new ItemStack(Items.DIRT, 64));
        drop(stage, -1, 0, 2, new ItemStack(Items.DIRT, 30));
        var outside = drop(stage, 0, 0, 5.4, new ItemStack(Items.DIRT, 9));
        var before = everything(stage);
        work(stage, stand, 600);
        stage.equal(everything(stage), before, "things");
        stage.equal(count(chest, Items.DIRT), 128, "dirt in the chest");
        stage.helper.assertTrue(outside.isAlive() && outside.getItem().getCount() == 9, "it sweeps outside");
        // Another crane or a player can be faster.
        chest.clearContent();
        var last = drop(stage, 1, 0, 1, new ItemStack(Items.EMERALD, 3));
        for (int i = 0; i < 400 && last.isAlive() && !place(stand).cranes().isWorking(); i++) work(stage, stand, 1);
        last.discard();
        work(stage, stand, 100);
        stage.equal(count(chest, Items.EMERALD), 0, "emeralds that somebody else has");
    }

    private static void justThrownItemsStay(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.BROOM);
        var chest = chest(stage, 3, 0, 0);
        hang(stage, 0, 0, 0, Direction.UP, say(Carrying.SWEEP, EVERYTHING));
        work(stage, stand, 40);
        var thrown = drop(stage, 1, 0, 2, new ItemStack(Items.DIAMOND));
        var onDisplay = drop(stage, -1, 0, 2, new ItemStack(Items.EMERALD));
        onDisplay.setNeverPickUp();
        work(stage, stand, 95);
        stage.helper.assertTrue(thrown.isAlive(), "swept up after less than 5 seconds");
        work(stage, stand, 200);
        stage.equal(count(chest, Items.DIAMOND), 1, "diamonds");
        stage.helper.assertTrue(onDisplay.isAlive(), "took something that is only for looking at");
    }

    private static void twoPlayersShareARoom(MachineStage stage) {
        var stand = messyRoom(stage);
        var before = everything(stage);
        var random = new Random(5);
        // Two hands that take and put things all the time, without opening a chest, as a fast player with a slow connection does.
        var hands = new ItemStack[] {ItemStack.EMPTY, ItemStack.EMPTY};
        for (int i = 0; i < 2_000; i++) {
            work(stage, stand, 1 + random.nextInt(4));
            int hand = random.nextInt(2);
            var chest = chests(stage).get(random.nextInt(6));
            int slot = random.nextInt(27);
            var there = chest.getItem(slot);
            chest.setItem(slot, hands[hand]);
            hands[hand] = there;
        }
        for (int hand = 0; hand < 2; hand++) {
            if (!hands[hand].isEmpty()) drop(stage, 0, 0, 2, hands[hand]);
        }
        stage.equal(everything(stage), before, "things");
        work(stage, stand, 4_000);
        stage.equal(everything(stage), before, "things in the end");
    }

    // Everything at once

    private static void nothingIsEverLost(MachineStage stage) {
        var level = stage.helper.getLevel();
        var random = new Random(42);
        var stand = stand(stage, 0, 0, 0);
        stand.setItem(happy(SpiritKind.BROOM));
        stand.hangRope(BoundingBox.fromCorners(stage.at(-6, -1, -6), stage.at(6, 12, 6)));
        var chests = new ArrayList<BlockPos>();
        for (int i = 0; i < 40; i++) chests.add(largeChest(stage, i % 4 * 3 - 5, i / 20 * 2, i / 4 % 5 * 2 - 4));
        var kinds = manyKinds(level);
        for (int i = 0; i < 2_000; i++) {
            var stack = kinds.get(random.nextInt(kinds.size())).copy();
            stack.setCount(1 + random.nextInt(stack.getMaxStackSize()));
            slots(level, chests.get(i % 40)).set(i / 40, stack);
        }
        hang(stage, 0, 0, 0, Direction.UP, say(Carrying.SORT, EVERYTHING));
        hang(stage, 0, 0, 0, Direction.NORTH, say(Carrying.SWEEP, EVERYTHING));
        hang(stage, -5, 0, -4, Direction.UP, say(Carrying.BRING, these(Items.DIAMOND, Items.TORCH), new Condition.Fewer(200)));
        stage.set(5, 12, 5, Blocks.FURNACE);
        hang(stage, 5, 12, 5, Direction.UP, say(Carrying.BRING, these(Items.IRON_ORE)));
        hang(stage, 5, 12, 5, Direction.DOWN, say(Carrying.TAKE, EVERYTHING));
        var before = everything(stage);
        var hands = new ArrayList<ItemStack>();
        for (int i = 0; i < 6_000; i++) {
            work(stage, stand, 1);
            if (i < 5_000 && i % 3 == 0) disturb(stage, random, chests, hands);
            if (i % 500 == 499) {
                var now = everything(stage);
                int ticks = i;
                for (var stack : hands) now.merge(ItemResource.of(stack), stack.getCount(), Integer::sum);
                before.forEach((item, count) -> stage.equal(now.getOrDefault(item, 0), count, "number of " + item));
                now.forEach((item, count) -> stage.equal(count, before.getOrDefault(item, 0), "number of " + item + " " + item.getComponentsPatch() + " after " + ticks));
            }
        }
    }

    /** A player, a hopper, or somebody with an axe. */
    private static void disturb(MachineStage stage, Random random, List<BlockPos> chests, List<ItemStack> hands) {
        var level = stage.helper.getLevel();
        var from = slots(level, chests.get(random.nextInt(chests.size())));
        var to = slots(level, chests.get(random.nextInt(chests.size())));
        switch (random.nextInt(12)) {
            case 0, 1, 2 -> {
                // A player takes a stack, or puts one back.
                int slot = random.nextInt(from.size());
                var there = from.get(slot);
                if (hands.size() < 30 && !there.isEmpty()) {
                    from.set(slot, ItemStack.EMPTY);
                    hands.add(there);
                } else if (there.isEmpty() && !hands.isEmpty()) {
                    from.set(slot, hands.removeLast());
                }
            }
            case 3 -> {
                if (!hands.isEmpty()) drop(stage, random.nextInt(9) - 4, 3, random.nextInt(9) - 4, hands.removeFirst());
            }
            case 4 -> {
                // With an axe, and then they put the same chest back.
                var pos = chests.get(random.nextInt(chests.size()));
                var state = level.getBlockState(pos);
                level.destroyBlock(pos, false);
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(stage.center).inflate(20))) item.setNoPickUpDelay();
                level.setBlock(pos, state, 2 | 16);
            }
            default -> ResourceHandlerUtil.moveStacking(from.handler, to.handler, resource -> true, 1 + random.nextInt(8), null);
        }
    }

    private record Slots(ResourceHandler<ItemResource> handler) {
        int size() {
            return handler.size();
        }

        ItemStack get(int slot) {
            return handler.getResource(slot).isEmpty() ? ItemStack.EMPTY : handler.getResource(slot).toStack(handler.getAmountAsInt(slot));
        }

        void set(int slot, ItemStack stack) {
            try (var transaction = Transaction.openRoot()) {
                var there = handler.getResource(slot);
                if (!there.isEmpty()) handler.extract(slot, there, handler.getAmountAsInt(slot), transaction);
                if (!stack.isEmpty() && handler.insert(slot, ItemResource.of(stack), stack.getCount(), transaction) != stack.getCount()) {
                    throw new IllegalStateException("no room for " + stack);
                }
                transaction.commit();
            }
        }
    }

    private static Slots slots(ServerLevel level, BlockPos chest) {
        return new Slots(level.getCapability(Capabilities.Item.BLOCK, chest, null));
    }

    private static BlockPos largeChest(MachineStage stage, int x, int y, int z) {
        var level = stage.helper.getLevel();
        var state = Blocks.CHEST.defaultBlockState();
        var left = state.setValue(ChestBlock.TYPE, ChestType.LEFT);
        var pos = stage.at(x, y, z);
        level.setBlock(pos, left, 2 | 16);
        level.setBlock(ChestBlock.getConnectedBlockPos(pos, left), state.setValue(ChestBlock.TYPE, ChestType.RIGHT), 2 | 16);
        stage.equal(slots(level, pos).size(), 54, "slots of a large chest at " + x + " " + y + " " + z);
        return pos;
    }

    private static ItemStack happy(SpiritKind kind) {
        var gear = spiritGear(BodyType.PICKAXE, kind, 1);
        SpiritItems.update(gear, spirit -> spirit.withMood(1_000));
        return gear;
    }

    /** Things that look alike but aren't the same. */
    private static List<ItemStack> manyKinds(ServerLevel level) {
        var kinds = new ArrayList<ItemStack>();
        BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).limit(1_500).filter(item -> BuiltInRegistries.ITEM.getId(item) % 11 == 0)
                .forEach(item -> kinds.add(new ItemStack(item)));
        for (var item : KINDS) kinds.add(new ItemStack(item));
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (int i = 0; i < 12; i++) {
            var sword = new ItemStack(Items.IRON_SWORD);
            sword.setDamageValue(i * 9);
            if (i % 3 == 0) sword.enchant(enchantments.getOrThrow(Enchantments.SHARPNESS), 1 + i / 3);
            kinds.add(sword);
            var named = new ItemStack(Items.DIRT);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Dirt number " + i));
            kinds.add(named);
            var box = new ItemStack(Items.SHULKER_BOX);
            box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, i + 1))));
            kinds.add(box);
            kinds.add(spiritGear(BodyType.AXE, SpiritKind.values()[i % SpiritKind.values().length], 1));
        }
        return kinds;
    }

    /** All that is in this place: in every container, in every machine and on the ground. */
    private static Map<ItemResource, Integer> everything(MachineStage stage) {
        var level = stage.helper.getLevel();
        var all = new HashMap<ItemResource, Integer>();
        for (var pos : BlockPos.betweenClosed(stage.at(-Stage.SIZE, -4, -Stage.SIZE), stage.at(Stage.SIZE, 20, Stage.SIZE))) {
            if (!(level.getBlockEntity(pos) instanceof Container container)) continue;
            for (int slot = 0; slot < container.getContainerSize(); slot++) add(all, container.getItem(slot));
        }
        for (var entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(stage.center).inflate(20))) {
            if (entity.isAlive()) add(all, entity.getItem());
        }
        return all;
    }

    private static void add(Map<ItemResource, Integer> all, ItemStack stack) {
        // Plaques fall down when somebody breaks what they hang on.
        if (!stack.isEmpty() && !stack.is(MachineItems.EMA_ITEM.get())) all.merge(ItemResource.of(stack), stack.getCount(), Integer::sum);
    }

    private static void moodDecidesHowManyFly(MachineStage stage) {
        var stand = messyRoom(stage);
        stage.equal(place(stand).cranes().count(), 4, "cranes");
        stand.setItem(happy(SpiritKind.BROOM));
        stage.equal(place(stand).cranes().count(), 8, "cranes of a happy broom");
        stand.setItem(ItemStack.EMPTY);
        stage.equal(place(stand).cranes().count(), 0, "cranes without a spirit");
        var before = everything(stage);
        work(stage, stand, 200);
        stage.equal(everything(stage), before, "things");
    }

    // Speed

    private static void manyPlacesAreFast(MachineStage stage) {
        var stands = new ArrayList<YorishiroBlockEntity>();
        for (int i = 0; i < 10; i++) {
            int x = i % 2 * 8 - 7;
            int z = i / 2 % 2 * 8 - 7;
            int y = i / 4 * 7;
            var stand = stand(stage, x, y, z);
            stand.setItem(happy(SpiritKind.BROOM));
            stand.hangRope(BoundingBox.fromCorners(stage.at(x, y, z), stage.at(x + 6, y + 5, z + 6)));
            for (int j = 0; j < 128; j++) stage.set(x + j % 6 + 1, y + 1 + j / 36, z + j / 6 % 6 + 1, Blocks.BARREL);
            hang(stage, x, y, z, Direction.UP, say(Carrying.SORT, EVERYTHING));
            stands.add(stand);
        }
        for (var stand : stands) {
            stage.equal(place(stand).containers().size(), 128, "chests");
            fill(stage, stand, (chest, slot) -> fullStack(10 + chest));
        }
        time(stage, stands, 400);
        for (var stand : stands) stage.helper.assertFalse(place(stand).cranes().isWorking(), "it isn't tidy");
        double tidy = time(stage, stands, 400);
        for (var stand : stands) fill(stage, stand, (chest, slot) -> new ItemStack(BuiltInRegistries.ITEM.byId(10 + (chest * 7 + slot * 31) % 90)));
        time(stage, stands, 200);
        System.out.printf("10 places of 128 chests: %.2f ms per tick when all is tidy, %.2f ms while they sort%n", tidy, time(stage, stands, 400));
    }

    private static void fill(MachineStage stage, YorishiroBlockEntity stand, BiFunction<Integer, Integer, ItemStack> things) {
        int chest = 0;
        for (var storage : place(stand).containers()) {
            var barrel = (Container) stage.helper.getLevel().getBlockEntity(storage.pos());
            for (int slot = 0; slot < 18; slot++) barrel.setItem(slot, things.apply(chest, slot));
            chest++;
        }
    }

    private static ItemStack fullStack(int item) {
        var stack = new ItemStack(BuiltInRegistries.ITEM.byId(item));
        return stack.copyWithCount(stack.getMaxStackSize());
    }

    private static double time(MachineStage stage, List<YorishiroBlockEntity> stands, int ticks) {
        long start = System.nanoTime();
        for (int i = 0; i < ticks; i++) {
            stage.setGameTime(stage.helper.getLevel().getGameTime() + 1);
            for (var stand : stands) MachineStage.tick(stand, 1);
        }
        return (System.nanoTime() - start) / 1e6 / ticks;
    }
}

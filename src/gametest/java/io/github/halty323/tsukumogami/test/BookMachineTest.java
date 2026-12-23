package io.github.halty323.tsukumogami.test;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Heat;
import io.github.halty323.tsukumogami.game.machine.BookMachinesFile;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.MortarBlockEntity;
import io.github.halty323.tsukumogami.game.machine.TataraBlockEntity;
import io.github.halty323.tsukumogami.game.notes.MachineList;
import io.github.halty323.tsukumogami.game.upgrade.Machines;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** What all machines from the living book have in common: building them, and what happens when they break. */
final class BookMachineTest {
    private BookMachineTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        for (var facing : Direction.Plane.HORIZONTAL) {
            tests.put("book_machine.holding_use_builds_the_tatara_" + facing.getSerializedName(),
                    MachineStage.with(stage -> holdingUseBuildsTheTatara(stage, facing)));
        }
        tests.put("book_machine.every_block_in_the_file_exists", BookMachineTest::everyBlockInTheFileExists);
        tests.put("book_machine.broken_wall_stops_but_keeps_items", MachineStage.with(BookMachineTest::brokenWallStopsButKeepsItems));
        tests.put("book_machine.broken_core_drops_everything", MachineStage.with(BookMachineTest::brokenCoreDropsEverything));
        tests.put("book_machine.an_unfinished_machine_opens_only_with_items", MachineStage.with(BookMachineTest::anUnfinishedMachine));
        tests.put("book_machine.pages_show_every_block", MachineStage.with(BookMachineTest::pagesShowEveryBlock));
        tests.put("book_machine.fewer_saved_slots_are_no_problem", MachineStage.with(BookMachineTest::fewerSavedSlotsAreNoProblem));
        tests.put("book_machine.pounder_parts_come_back", MachineStage.with(BookMachineTest::pounderPartsComeBack));
    }

    private static void everyBlockInTheFileExists(GameTestHelper helper) {
        BookMachinesFile.machines().machines().forEach((id, machine) -> {
            helper.assertTrue(Machines.parse(machine.core()).isPresent(), machine.core() + " is no block");
            for (var name : machine.plan().blocks().values()) {
                var state = Machines.parse(name);
                helper.assertTrue(state.isPresent(), name + " is no block");
                helper.assertTrue(state.get().getBlock().asItem() != Items.AIR, name + " can't be carried");
            }
        });
        helper.succeed();
    }

    private static void pagesShowEveryBlock(MachineStage stage) {
        BookMachinesFile.machines().machines().forEach((id, machine) -> {
            var listed = new HashMap<Block, Integer>();
            MachineList.of(stage.player, id).forEach(entry -> listed.merge(entry.block(), entry.count(), Integer::sum));
            var wanted = new HashMap<Block, Integer>();
            wanted.put(Machines.parse(machine.core()).orElseThrow().getBlock(), 1);
            machine.plan().blocks().values().forEach(block -> wanted.merge(Machines.parse(block).orElseThrow().getBlock(), 1, Integer::sum));
            stage.equal(listed, wanted, "blocks for " + id);
            stage.helper.assertFalse(MachineList.of(stage.player, id).stream().anyMatch(MachineList.Entry::done), "a green frame without blocks");
        });
        var pounder = stage.core(MortarBlockEntity.class, MachineItems.MORTAR.get(), Direction.NORTH);
        stage.player.getInventory().add(new ItemStack(MachineItems.POUNDER_BEAM.get(), 3));
        stage.equal(MachineList.of(stage.player, pounder.id()).stream().filter(MachineList.Entry::done).map(MachineList.Entry::block).toList(),
                List.of(MachineItems.MORTAR.get(), MachineItems.POUNDER_BEAM.get()), "what the player has");
    }

    /** Commands, map makers and older versions may save only some of the slots. */
    private static void fewerSavedSlotsAreNoProblem(MachineStage stage) {
        var tatara = stage.complete(TataraBlockEntity.class, MachineItems.TATARA.get());
        var commands = stage.helper.getLevel().getServer().getCommands();
        commands.performPrefixedCommand(stage.helper.getLevel().getServer().createCommandSourceStack(stage.helper.getLevel()), "data merge block %d %d %d %s"
                .formatted(stage.center.getX(), stage.center.getY(), stage.center.getZ(), "{slots:{stacks:[{id:\"minecraft:raw_iron\",count:3}]}}"));
        MachineStage.tick(tatara, 5);
        stage.equal(MachineStage.inputs(tatara, Items.RAW_IRON), 3, "raw iron");
        stage.equal(tatara.slots().size(), 21, "slots");
        var hopper = stage.helper.getLevel().getCapability(Capabilities.Item.BLOCK, tatara.getBlockPos(), Direction.UP);
        try (var transaction = Transaction.openRoot()) {
            stage.equal(hopper.insert(ItemResource.of(Items.RAW_GOLD), 5, transaction), 5, "raw gold");
            transaction.commit();
        }
    }

    private static void holdingUseBuildsTheTatara(MachineStage stage, Direction facing) {
        var tatara = stage.core(TataraBlockEntity.class, MachineItems.TATARA.get(), facing);
        for (var block : tatara.missing().entrySet()) stage.player.getInventory().add(new ItemStack(block.getKey(), block.getValue()));
        stage.player.getInventory().add(new ItemStack(Items.MUD_BRICKS));
        stage.player.getInventory().setSelectedSlot(8);
        // From above, where no block has to go.
        stage.lookFrom(new Vec3(0, 4, 0));
        int blocks = tatara.machine().size();
        stage.equal(blocks, 40, "blocks around the core");
        for (int i = 0; i < blocks; i++) {
            stage.helper.assertFalse(tatara.isComplete(), "complete after " + i);
            ShrineTest.use(stage.player, stage.center, ItemStack.EMPTY);
            stage.setGameTime(stage.helper.getLevel().getGameTime() + 4);
        }
        stage.helper.assertTrue(tatara.isComplete() && tatara.wasComplete(), "not complete");
        var advancement = stage.helper.getLevel().getServer().getAdvancements().get(Tsukumogami.id("tatara"));
        stage.helper.assertTrue(stage.player.getAdvancements().getOrStartProgress(advancement).isDone(), "no advancement");
        tatara.machine().forEach((pos, wanted) -> stage.equal(stage.helper.getLevel().getBlockState(pos),
                Block.updateFromNeighbourShapes(wanted, stage.helper.getLevel(), pos), "block at " + pos.subtract(stage.center)));
        stage.equal(stage.player.getInventory().countItem(Items.MUD_BRICKS), 1, "bricks left");
        // Whoever still holds the key doesn't want to see the menu yet.
        stage.helper.assertFalse(stage.opensMenu(), "the menu opened by itself");
        stage.setGameTime(stage.helper.getLevel().getGameTime() + 20);
        stage.helper.assertTrue(stage.opensMenu(), "the menu is closed");
    }

    private static void brokenWallStopsButKeepsItems(MachineStage stage) {
        var tatara = stage.complete(TataraBlockEntity.class, MachineItems.TATARA.get());
        MachineStage.put(tatara, 0, Items.RAW_IRON, 64);
        MachineStage.put(tatara, 9, Items.COAL, 64);
        MachineStage.tick(tatara, 150);
        stage.equal(MachineStage.results(tatara, Items.IRON_INGOT), 8, "ingots");
        tatara.setHeat(new Heat(1_000, 0));

        stage.set(1, 1, 1 + 1, Blocks.AIR);
        tatara.lookAgain();
        MachineStage.tick(tatara, 200);
        stage.equal(MachineStage.results(tatara, Items.IRON_INGOT), 8, "ingots later");
        stage.equal(MachineStage.inputs(tatara, Items.RAW_IRON), 56, "raw iron");
        stage.equal(MachineStage.count(tatara, Items.COAL, 9, 12), 62, "coal");
        stage.equal(tatara.heat().warmth(), 900F, "warmth");
        stage.equal(stage.dropped(Items.RAW_IRON) + stage.dropped(Items.IRON_INGOT) + stage.dropped(Items.COAL), 0, "dropped items");

        stage.set(1, 1, 1 + 1, Blocks.MUD_BRICKS);
        tatara.lookAgain();
        // What was half done is still half done.
        MachineStage.tick(tatara, 60);
        stage.equal(MachineStage.results(tatara, Items.IRON_INGOT), 16, "ingots after the repair");
    }

    private static void brokenCoreDropsEverything(MachineStage stage) {
        var tatara = stage.complete(TataraBlockEntity.class, MachineItems.TATARA.get());
        MachineStage.put(tatara, 3, Items.RAW_IRON, 40);
        MachineStage.put(tatara, 10, Items.CHARCOAL, 5);
        MachineStage.put(tatara, 20, Items.IRON_INGOT, 64);
        stage.helper.getLevel().destroyBlock(stage.center, true);
        stage.equal(stage.dropped(Items.RAW_IRON), 40, "raw iron");
        stage.equal(stage.dropped(Items.CHARCOAL), 5, "charcoal");
        stage.equal(stage.dropped(Items.IRON_INGOT), 64, "ingots");
        stage.equal(stage.dropped(MachineItems.TATARA.asItem()), 1, "cores");
    }

    private static void anUnfinishedMachine(MachineStage stage) {
        var tatara = stage.core(TataraBlockEntity.class, MachineItems.TATARA.get(), Direction.NORTH);
        stage.helper.assertFalse(stage.opensMenu(), "there is nothing in it");
        MachineStage.put(tatara, 0, Items.RAW_IRON, 1);
        stage.setGameTime(stage.helper.getLevel().getGameTime() + 20);
        stage.helper.assertTrue(stage.opensMenu(), "nobody can take the iron out");
    }

    /** The beam disappears while the mortar draws it, so it has to come back. */
    private static void pounderPartsComeBack(MachineStage stage) {
        var mortar = stage.complete(MortarBlockEntity.class, MachineItems.MORTAR.get());
        stage.equal(stage.hiddenParts(mortar), 4L, "moving parts");
        stage.set(0, 1, 2, Blocks.AIR);
        mortar.lookAgain();
        stage.equal(stage.hiddenParts(mortar), 0L, "moving parts of a broken pounder");
        stage.helper.getLevel().setBlock(stage.at(0, 1, 2), mortar.machine().get(stage.at(0, 1, 2)), 2 | 16);
        mortar.lookAgain();
        stage.equal(stage.hiddenParts(mortar), 4L, "moving parts after the repair");
        stage.helper.getLevel().destroyBlock(stage.center, true);
        stage.equal(stage.hiddenParts(mortar), 0L, "moving parts without a mortar");
    }
}

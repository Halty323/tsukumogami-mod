package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.BenchTest.spiritGear;
import static io.github.halty323.tsukumogami.test.EmaTest.EVERYTHING;
import static io.github.halty323.tsukumogami.test.EmaTest.chest;
import static io.github.halty323.tsukumogami.test.EmaTest.hang;
import static io.github.halty323.tsukumogami.test.EmaTest.say;
import static io.github.halty323.tsukumogami.test.EmaTest.work;
import static io.github.halty323.tsukumogami.test.PlaceTest.place;
import static io.github.halty323.tsukumogami.test.PlaceTest.workplace;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Temperament;
import io.github.halty323.tsukumogami.core.machine.Carrying;
import io.github.halty323.tsukumogami.game.Mischief;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.MachinePranks;
import io.github.halty323.tsukumogami.game.machine.MachinePranks.Trick;
import io.github.halty323.tsukumogami.game.machine.Place;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What a spirit on a stand does and says when it isn't busy. */
final class MachinePrankTest {
    private MachinePrankTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("trick.pranks_never_move_items", MachineStage.with(MachinePrankTest::pranksNeverMoveItems));
        tests.put("trick.machine_pranks_count_towards_the_limit", MachineStage.with(MachinePrankTest::machinePranksCountTowardsTheLimit));
        tests.put("trick.only_near_and_out_of_danger", MachineStage.with(MachinePrankTest::onlyNearAndOutOfDanger));
        tests.put("trick.can_be_switched_off", MachineStage.with(MachinePrankTest::canBeSwitchedOff));
        tests.put("trick.talks_about_its_work", MachineStage.with(MachinePrankTest::talksAboutItsWork));
    }

    /** Four chests around the player, one of them rather embarrassing. */
    private static YorishiroBlockEntity room(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.BROOM);
        chest(stage, 2, 0, 2).setItem(3, new ItemStack(Items.ROTTEN_FLESH, 40));
        chest(stage, -2, 0, 2).setItem(5, new ItemStack(Items.ROTTEN_FLESH, 24));
        chest(stage, 2, 0, -2).setItem(0, new ItemStack(Items.DIAMOND, 7));
        chest(stage, -2, 0, -2);
        place(stand);
        stage.player.snapTo(stage.center.getX() + 0.5, stage.center.getY(), stage.center.getZ() + 0.5, 45, 20);
        return stand;
    }

    private static List<ItemStack> things(MachineStage stage) {
        var things = new ArrayList<ItemStack>();
        for (int x = -2; x <= 2; x += 4) {
            for (int z = -2; z <= 2; z += 4) {
                var chest = (Container) stage.helper.getLevel().getBlockEntity(stage.at(x, 0, z));
                for (int slot = 0; slot < chest.getContainerSize(); slot++) things.add(chest.getItem(slot).copy());
            }
        }
        for (var stack : stage.player.getInventory()) things.add(stack.copy());
        return things;
    }

    private static void pranksNeverMoveItems(MachineStage stage) {
        var stand = room(stage);
        var before = things(stage);
        for (var trick : Trick.values()) {
            stage.helper.assertTrue(MachinePranks.run(stage.player, stand, trick, new Random(1)), trick + " didn't happen");
            work(stage, stand, 1_300);
            var after = things(stage);
            for (int i = 0; i < before.size(); i++) {
                stage.helper.assertTrue(ItemStack.matches(before.get(i), after.get(i)), trick + " changed " + before.get(i) + " to " + after.get(i));
            }
            stage.equal(stage.dropped(Items.ROTTEN_FLESH) + stage.dropped(Items.WHEAT_SEEDS), 0, "things on the ground after " + trick);
        }
        stage.helper.assertTrue(heard(stage).stream().anyMatch(line -> line.contains("64") && line.contains("Rotten Flesh")), "nobody read it out: " + heard(stage));
    }

    /** One that sits here and one that is carried have one timer together, and a prank of either one starts it again. */
    private static void machinePranksCountTowardsTheLimit(MachineStage stage) {
        room(stage);
        stage.player.getInventory().clearContent();
        for (int spirits = 0; spirits <= 1; spirits++) {
            if (spirits == 1) stage.player.getInventory().setItem(0, SpiritItemTest.lantern());
            stage.player.setData(ModAttachments.MISCHIEF, new MischiefState(2, 5_000, 5_000, 5_000));
            Mischief.tick(stage.player);
            stage.equal(stage.player.getData(ModAttachments.MISCHIEF).prankIn(), 1L, "timer with " + spirits + " spirits in the pockets");
            long next = 0;
            // Sometimes it has an idea that isn't possible here, and tries again a minute later.
            for (int i = 0; i < 20 && next < 30 * 1_200; i++) {
                stage.player.setData(ModAttachments.MISCHIEF, new MischiefState(1, 5_000, 5_000, 5_000));
                Mischief.tick(stage.player);
                next = stage.player.getData(ModAttachments.MISCHIEF).prankIn();
            }
            stage.helper.assertTrue(next >= 30 * 1_200, "the next prank comes in " + next + " ticks, with " + spirits + " spirits in the pockets");
        }
    }

    private static void onlyNearAndOutOfDanger(MachineStage stage) {
        var stand = room(stage);
        stage.player.getInventory().clearContent();
        stage.equal(Place.seatsOf(stage.player).size(), 1, "spirits at work nearby");
        var husk = stage.spawn(EntityTypes.HUSK, 3, 0);
        stage.helper.assertFalse(Mischief.run(stage.player, MischiefKind.PRANK, new Random(1)), "a prank beside a monster");
        husk.discard();
        stage.player.snapTo(stage.center.getX() + 40, stage.center.getY(), stage.center.getZ());
        stage.helper.assertFalse(Mischief.run(stage.player, MischiefKind.PRANK, new Random(1)), "a prank from far away");
        stage.player.snapTo(stage.center.getX() + 0.5, stage.center.getY(), stage.center.getZ() + 0.5);
        for (var kind : List.of(MischiefKind.PRANK, MischiefKind.CHATTER, MischiefKind.CRYPTIC)) {
            stage.helper.assertTrue(Mischief.run(stage.player, kind, new Random(1)), "no " + kind + " from the stand");
        }
        stage.helper.assertFalse(Mischief.run(stage.player, MischiefKind.CONVERSATION, new Random(1)), "it talks with itself");
        stage.helper.assertTrue(stand.item().has(ModComponents.EXPRESSION.get()), "no face for a cryptic line");
    }

    private static void canBeSwitchedOff(MachineStage stage) {
        var stand = room(stage);
        stage.player.getInventory().clearContent();
        try {
            ServerConfig.placePrankSwitch().set(false);
            stage.helper.assertFalse(Mischief.run(stage.player, MischiefKind.PRANK, new Random(1)), "a prank although it's switched off");
            ServerConfig.mostCranesSetting().set(1);
            stage.equal(place(stand).cranes().count(), 1, "cranes");
            ServerConfig.placeSwitch().set(false);
            hang(stage, 0, 0, 0, Direction.UP, say(Carrying.SORT, EVERYTHING));
            work(stage, stand, 200);
            stage.helper.assertFalse(place(stand).cranes().isWorking(), "it works although places are switched off");
        } finally {
            ServerConfig.placePrankSwitch().set(true);
            ServerConfig.mostCranesSetting().set(8);
            ServerConfig.placeSwitch().set(true);
        }
    }

    private static void talksAboutItsWork(MachineStage stage) {
        var stand = room(stage);
        SpiritItems.update(stand.item(), spirit -> spirit.withPersonality(Temperament.PATIENT, Quirk.COUNTS_EVERYTHING));
        var kinds = List.of(Items.DIRT, Items.COBBLESTONE, Items.IRON_INGOT, Items.OAK_LOG);
        for (int i = 0; i < 4; i++) {
            var chest = (Container) stage.helper.getLevel().getBlockEntity(stage.at(i % 2 == 0 ? -2 : 2, 0, i / 2 == 0 ? -2 : 2));
            for (int slot = 0; slot < 24; slot++) chest.setItem(slot, new ItemStack(kinds.get((slot + i) % 4), 30 + slot));
        }
        hang(stage, 0, 0, 0, Direction.UP, say(Carrying.SORT, EVERYTHING));
        work(stage, stand, 4_000);
        var lines = heard(stage);
        stage.helper.assertTrue(lines.stream().anyMatch(line -> line.contains("1,000")), "nobody counted: " + lines);
        stage.helper.assertTrue(lines.size() >= 2, "no word about the room: " + lines);

        // Another one takes its seat.
        var name = SpiritItems.spiritOf(stand.item()).orElseThrow().name();
        stage.player.setShiftKeyDown(true);
        ShrineTest.use(stage.player, stage.center, ItemStack.EMPTY);
        stage.player.setShiftKeyDown(false);
        stage.helper.assertTrue(stand.item().isEmpty(), "it's still there");
        var broom = stage.player.getMainHandItem();
        ShrineTest.use(stage.player, stage.center, spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 2));
        stage.helper.assertTrue(stage.player.getData(ModAttachments.SPEECH).isEmpty(), "it complains, but isn't here");
        stage.player.setShiftKeyDown(true);
        ShrineTest.use(stage.player, stage.center, ItemStack.EMPTY);
        stage.player.setShiftKeyDown(false);
        stage.player.getInventory().setItem(8, stage.player.getMainHandItem());
        ShrineTest.use(stage.player, stage.center, broom);
        var said = stage.player.getData(ModAttachments.SPEECH);
        stage.equal(said.size(), 1, "complaints");
        stage.helper.assertTrue(said.getFirst().text().contains(name), said.getFirst().text());
    }

    /** What the player has read in the chat. */
    private static List<String> heard(MachineStage stage) {
        var lines = new ArrayList<String>();
        for (var message : ((EmbeddedChannel) stage.player.connection.getConnection().channel()).outboundMessages()) {
            if (message instanceof ClientboundSystemChatPacket chat && !chat.overlay()) lines.add(chat.content().getString());
        }
        return lines;
    }
}

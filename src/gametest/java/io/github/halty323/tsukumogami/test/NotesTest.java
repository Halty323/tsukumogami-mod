package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;
import static io.github.halty323.tsukumogami.test.RitualGameTest.growth;
import static io.github.halty323.tsukumogami.test.RitualGameTest.ready;
import static io.github.halty323.tsukumogami.test.RitualGameTest.used;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Growth;
import io.github.halty323.tsukumogami.core.Memory;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.Notes;
import io.github.halty323.tsukumogami.core.Page;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.core.Place;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.growth.GrowthItems;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.growth.WaterfallRitual;
import io.github.halty323.tsukumogami.game.notes.Checklist;
import io.github.halty323.tsukumogami.game.notes.Fortunes;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Drawing a fortune, and what the notebook knows afterwards. */
final class NotesTest {
    private NotesTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("paper_draws_a_fortune", withPlayer(NotesTest::paperDrawsAFortune));
        tests.put("paper_is_not_used_when_not_ready", withPlayer(NotesTest::paperIsNotUsedWhenNotReady));
        tests.put("second_fortune_shows_the_same_ritual", withPlayer(NotesTest::secondFortuneShowsTheSameRitual));
        tests.put("lost_dimension_makes_it_remember_another_place", withPlayer(NotesTest::lostDimension));
        tests.put("pages_survive_death", withPlayer(NotesTest::pagesSurviveDeath));
        tests.put("other_players_get_no_page", withPlayer(NotesTest::otherPlayersGetNoPage));
        tests.put("first_light_brings_a_notebook", withPlayer(NotesTest::firstLightBringsANotebook));
        tests.put("finished_ritual_leaves_the_notebook", withPlayer(NotesTest::finishedRitualLeavesTheNotebook));
        tests.put("moving_out_removes_the_ritual_from_the_notebook", withPlayer(NotesTest::movingOutRemovesTheRitual));
        tests.put("ready_gear_speaks_up_once", withPlayer(NotesTest::readyGearSpeaksUpOnce));
        tests.put("every_ritual_has_fortunes", NotesTest::everyRitualHasFortunes);
        tests.put("checklist_ticks_itself_for_thanks", withPlayer(NotesTest::checklistForThanks));
        tests.put("checklist_ticks_itself_for_the_waterfall", withPlayer(NotesTest::checklistForTheWaterfall));
        tests.put("checklist_ticks_itself_for_tales", withPlayer(NotesTest::checklistForTales));
        tests.put("checklist_ticks_itself_while_growing", withPlayer(NotesTest::checklistWhileGrowing));
    }

    /** @return how many of two sheets of paper are left */
    private static int draw(ServerPlayer player, SmallShrineBlockEntity shrine) {
        var paper = new ItemStack(Items.PAPER, 2);
        ShrineTest.use(player, shrine.getBlockPos(), paper);
        return paper.getCount();
    }

    private static SmallShrineBlockEntity shrine(GameTestHelper helper, ItemStack gear) {
        var shrine = ShrineTest.shrine(helper, helper.absolutePos(new BlockPos(1, 2, 1)));
        shrine.setItem(gear);
        return shrine;
    }

    private static Notes notes(ServerPlayer player) {
        return player.getData(ModAttachments.NOTES);
    }

    private static void paperDrawsAFortune(GameTestHelper helper, ServerPlayer player) {
        var shrine = shrine(helper, used(BodyType.PICKAXE, Rarity.COMMON));
        helper.assertValueEqual(draw(player, shrine), 1, "paper left");
        var ritual = growth(shrine.item()).ritual();
        helper.assertTrue(ritual.isPresent() && ritual.get() instanceof Ritual.Thanks, "no ritual chosen: " + ritual);
        var spirit = SpiritItems.spiritOf(shrine.item()).orElseThrow();
        helper.assertValueEqual(notes(player).pages(),
                List.of(new Page(spirit.id(), spirit.name(), BodyType.PICKAXE, ritual, false)), "pages");
    }

    private static void paperIsNotUsedWhenNotReady(GameTestHelper helper, ServerPlayer player) {
        var fresh = BenchTest.spiritGear(BodyType.AXE, SpiritKind.LANTERN, 1);
        var sad = used(BodyType.AXE, Rarity.RARE);
        SpiritItems.update(sad, spirit -> spirit.withMood(-80));
        var asleep = used(BodyType.AXE, Rarity.COMMON);
        asleep.set(ModComponents.ASLEEP.get(), Unit.INSTANCE);
        var legendary = BenchTest.spiritGear(BodyType.AXE, SpiritKind.LANTERN, 1);
        legendary.set(ModComponents.GROWTH.get(), new Growth(Rarity.LEGENDARY, 0));
        var relic = SpiritItemTest.lantern();
        for (var gear : List.of(fresh, sad, asleep, legendary, relic, ItemStack.EMPTY)) {
            var shrine = shrine(helper, gear.copy());
            helper.assertValueEqual(draw(player, shrine), 2, "paper left after drawing for " + gear);
            helper.assertTrue(ItemStack.matches(shrine.item(), gear), "the shrine changed: " + shrine.item());
        }
        helper.assertTrue(notes(player).pages().isEmpty(), "there is a page");
    }

    private static void secondFortuneShowsTheSameRitual(GameTestHelper helper, ServerPlayer player) {
        var shrine = shrine(helper, used(BodyType.BOOTS, Rarity.RARE));
        draw(player, shrine);
        var first = growth(shrine.item()).ritual();
        // A new memory must not change what it has already asked for.
        var item = shrine.item().copy();
        SpiritItems.update(item, spirit -> spirit.remember(new Memory(MemoryType.PLAYER_DEATH, "Desert", 5,
                Optional.of(new Place("minecraft:overworld", 9, 9, 9)))));
        shrine.setItem(item);
        helper.assertValueEqual(draw(player, shrine), 2, "paper left the second time");
        helper.assertValueEqual(growth(shrine.item()).ritual(), first, "ritual");
        helper.assertValueEqual(notes(player).pages().size(), 1, "pages");
    }

    /** Such as after a mod with its own dimension was removed. */
    private static void lostDimension(GameTestHelper helper, ServerPlayer player) {
        var lost = new Ritual.Remembered(new Place("gone:somewhere", 1, 2, 3), Optional.empty());
        var shrine = shrine(helper, ready(BodyType.BOOTS, Rarity.RARE, lost));
        helper.assertValueEqual(draw(player, shrine), 1, "paper left");
        var place = ((Ritual.Remembered) growth(shrine.item()).ritual().orElseThrow()).place();
        helper.assertValueEqual(place, Memories.placeOf(helper.getLevel(), shrine.getBlockPos()), "place");
        helper.assertValueEqual(notes(player).pages().getFirst().ritual(), growth(shrine.item()).ritual(), "ritual in the notebook");
    }

    private static void pagesSurviveDeath(GameTestHelper helper, ServerPlayer player) {
        draw(player, shrine(helper, used(BodyType.SWORD, Rarity.UNCOMMON)));
        var before = notes(player);
        var players = helper.getLevel().getServer().getPlayerList();
        var reborn = players.respawn(player, false, Entity.RemovalReason.KILLED);
        try {
            helper.assertValueEqual(notes(reborn), before, "notes after death");
            helper.assertValueEqual(before.pages().size(), 1, "pages");
        } finally {
            players.remove(reborn);
        }
    }

    private static void otherPlayersGetNoPage(GameTestHelper helper, ServerPlayer player) {
        @SuppressWarnings("removal")
        var other = helper.makeMockServerPlayerInLevel();
        try {
            var shrine = shrine(helper, used(BodyType.SWORD, Rarity.COMMON));
            draw(player, shrine);
            helper.assertTrue(notes(other).pages().isEmpty(), "somebody else got the page");
            // They can draw the same fortune themselves.
            other.setGameMode(GameType.SURVIVAL);
            helper.assertValueEqual(draw(other, shrine), 1, "their paper left");
            helper.assertValueEqual(notes(other), notes(player), "their notes");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(other);
        }
    }

    private static int notebooks(ServerPlayer player) {
        return player.getInventory().countItem(GrowthItems.NOTEBOOK.get());
    }

    private static void firstLightBringsANotebook(GameTestHelper helper, ServerPlayer player) {
        draw(player, shrine(helper, used(BodyType.SWORD, Rarity.COMMON)));
        helper.assertValueEqual(notebooks(player), 1, "notebooks after the first fortune");
        player.getInventory().clearContent();
        draw(player, shrine(helper, used(BodyType.AXE, Rarity.COMMON)));
        helper.assertValueEqual(notes(player).pages().size(), 2, "pages");
        helper.assertValueEqual(notebooks(player), 0, "notebooks after the second fortune");
    }

    private static void finishedRitualLeavesTheNotebook(GameTestHelper helper, ServerPlayer player) {
        var gear = used(BodyType.PICKAXE, Rarity.COMMON);
        gear.set(ModComponents.GROWTH.get(), growth(gear).withRitual(
                new Ritual.Thanks(List.of(PartSlot.MAIN, PartSlot.SECOND, PartSlot.BINDING))));
        var shrine = shrine(helper, gear);
        draw(player, shrine);
        var tofu = shrine.getBlockPos().east();
        helper.getLevel().setBlockAndUpdate(tofu, GrowthItems.TOFU.get().defaultBlockState());
        for (var part : List.of(Items.IRON_INGOT, Items.OAK_PLANKS, Items.STRING)) ShrineTest.use(player, tofu, new ItemStack(part));
        helper.assertValueEqual(growth(shrine.item()).rarity(), Rarity.UNCOMMON, "rarity");
        helper.assertValueEqual(notes(player).pages().getFirst().ritual(), Optional.empty(), "ritual in the notebook");
    }

    private static void movingOutRemovesTheRitual(GameTestHelper helper, ServerPlayer player) {
        var gear = used(BodyType.PICKAXE, Rarity.COMMON);
        var shrine = shrine(helper, gear);
        draw(player, shrine);
        helper.assertTrue(notes(player).pages().getFirst().ritual().isPresent(), "no ritual to remove");
        TransferShrineTest.transfer(helper, player, shrine.item().copy(), BenchTest.gear(BodyType.AXE, "iron", "wood", "string"));
        helper.assertValueEqual(notes(player).pages().getFirst().ritual(), Optional.empty(), "ritual in the notebook");
    }

    private static void readyGearSpeaksUpOnce(GameTestHelper helper, ServerPlayer player) {
        var gear = used(BodyType.PICKAXE, Rarity.COMMON);
        player.getInventory().setItem(3, gear);
        for (int i = 0; i < 3; i++) GrowthTracker.tick(player);
        helper.assertValueEqual(player.getData(ModAttachments.ACTIVITY).announced(), 1, "announcements");
        // The next step is news again.
        gear.set(ModComponents.GROWTH.get(), growth(used(BodyType.PICKAXE, Rarity.UNCOMMON)));
        for (int i = 0; i < 3; i++) GrowthTracker.tick(player);
        helper.assertValueEqual(player.getData(ModAttachments.ACTIVITY).announced(), 2, "announcements after the next step");
    }

    private static void everyRitualHasFortunes(GameTestHelper helper) {
        var here = new Place("minecraft:overworld", 0, 0, 0);
        for (var ritual : List.of(new Ritual.Thanks(List.of(PartSlot.values())), new Ritual.Waterfall(Ritual.TimeOfDay.NIGHT, 4),
                new Ritual.Remembered(here, Optional.empty()), new Ritual.Tales(7))) {
            helper.assertTrue(Fortunes.about(ritual).size() >= 3, "too few fortunes for " + ritual);
        }
        helper.succeed();
    }

    /** Which of the steps in the notebook are ticked. */
    private static List<Boolean> ticks(ServerPlayer player) {
        return Checklist.of(player, notes(player).pages().getFirst()).stream().map(Checklist.Step::done).toList();
    }

    private static void learn(ServerPlayer player, ItemStack gear, Ritual ritual) {
        gear.set(ModComponents.GROWTH.get(), growth(gear).withRitual(ritual));
        player.setData(ModAttachments.NOTES, Notes.EMPTY.learnRitual(SpiritItems.spiritOf(gear).orElseThrow(),
                BodyType.PICKAXE, ritual));
    }

    private static void checklistForThanks(GameTestHelper helper, ServerPlayer player) {
        var gear = used(BodyType.PICKAXE, Rarity.COMMON);
        learn(player, gear, new Ritual.Thanks(List.of(PartSlot.MAIN, PartSlot.SECOND, PartSlot.BINDING)));
        player.getInventory().setItem(3, gear);
        helper.assertValueEqual(ticks(player), List.of(false, false, false, false, false), "while carrying it");
        var shrine = shrine(helper, gear.copy());
        player.getInventory().clearContent();
        player.setPos(Vec3.atCenterOf(shrine.getBlockPos().east(2)));
        helper.assertValueEqual(ticks(player), List.of(true, false, false, false, false), "on the shrine");
        var tofu = shrine.getBlockPos().east();
        helper.getLevel().setBlockAndUpdate(tofu, GrowthItems.TOFU.get().defaultBlockState());
        helper.assertValueEqual(ticks(player), List.of(true, true, false, false, false), "with tofu");
        ShrineTest.use(player, tofu, new ItemStack(Items.IRON_INGOT));
        helper.assertValueEqual(ticks(player), List.of(true, true, true, false, false), "after the first part");
    }

    private static void checklistForTheWaterfall(GameTestHelper helper, ServerPlayer player) {
        var gear = used(BodyType.BOOTS, Rarity.UNCOMMON);
        // Never the right time: around noon nothing counts.
        learn(player, gear, new Ritual.Waterfall(Ritual.TimeOfDay.NIGHT, 4));
        player.getInventory().setItem(20, gear);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))));
        helper.assertValueEqual(ticks(player).subList(0, 2), List.of(false, false), "in a backpack");
        player.setItemSlot(EquipmentSlot.FEET, gear);
        for (int y = 2; y < 6; y++) {
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(1, y, 1)), RitualGameTest.Scene.falling(), 2 | 16);
        }
        helper.assertTrue(WaterfallRitual.isUnder(player, new Ritual.Waterfall(Ritual.TimeOfDay.NIGHT, 4)), "not under it");
        helper.assertValueEqual(ticks(player).subList(0, 2), List.of(true, true), "worn under water");
        for (int y = 2; y < 6; y++) helper.getLevel().removeBlock(helper.absolutePos(new BlockPos(1, y, 1)), false);
    }

    private static void checklistForTales(GameTestHelper helper, ServerPlayer player) {
        var gear = used(BodyType.HELMET, Rarity.EPIC);
        learn(player, gear, new Ritual.Tales(7));
        var shrine = shrine(helper, gear);
        player.setPos(Vec3.atCenterOf(shrine.getBlockPos().east(2)));
        var steps = Checklist.of(player, notes(player).pages().getFirst());
        helper.assertTrue(steps.get(0).done(), "not on the shrine");
        helper.assertFalse(steps.get(1).done(), "candles without candles");
    }

    private static void checklistWhileGrowing(GameTestHelper helper, ServerPlayer player) {
        var gear = used(BodyType.PICKAXE, Rarity.UNCOMMON);
        var spirit = SpiritItems.spiritOf(gear).orElseThrow();
        player.setData(ModAttachments.NOTES, Notes.EMPTY.learnMachine(spirit, BodyType.PICKAXE));
        player.getInventory().setItem(3, gear);
        helper.assertValueEqual(ticks(player), List.of(true, true, false, false), "used enough and calm");
        gear.set(ModComponents.GROWTH.get(), new Growth(Rarity.UNCOMMON, 5));
        helper.assertValueEqual(ticks(player), List.of(false, true, false, false), "not used enough");
        player.getInventory().clearContent();
        helper.assertValueEqual(ticks(player), List.of(false), "far away");
    }
}

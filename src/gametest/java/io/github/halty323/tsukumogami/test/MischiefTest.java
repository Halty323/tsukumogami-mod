package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.game.Mischief;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.prank.CreeperHiss;
import io.github.halty323.tsukumogami.game.prank.RenameItself;
import io.github.halty323.tsukumogami.game.prank.SwapWithFood;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

final class MischiefTest {
    private MischiefTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("timer_survives_reload", withPlayer(MischiefTest::timerSurvivesReload));
        tests.put("timer_runs_only_with_a_spirit", withPlayer(MischiefTest::timerRunsOnlyWithASpirit));
        tests.put("no_mischief_while_in_danger", withPlayer(MischiefTest::noMischiefWhileInDanger));
        tests.put("blocked_mischief_is_retried_soon", withPlayer(MischiefTest::blockedMischiefIsRetriedSoon));
        tests.put("every_kind_of_mischief_works", withPlayer(MischiefTest::everyKindWorks));
        tests.put("only_cryptic_lines_and_hisses_are_creepy", withPlayer(MischiefTest::onlyCrypticLinesAndHissesAreCreepy));
        tests.put("only_the_speaker_turns_creepy", withPlayer(MischiefTest::onlyTheSpeakerTurnsCreepy));
        tests.put("carrying_a_minute_improves_mood", withPlayer(MischiefTest::carryingAMinuteImprovesMood));
        tests.put("time_offline_is_not_neglect", withPlayer(MischiefTest::timeOfflineIsNotNeglect));
        tests.put("game_ticks_reach_the_spirits", withPlayer(MischiefTest::gameTicksReachTheSpirits));
    }

    private static void timerSurvivesReload(GameTestHelper helper, ServerPlayer player) {
        var state = new MischiefState(11, 22, 33, 44);
        player.setData(ModAttachments.MISCHIEF, state);
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.registryAccess());
        player.saveWithoutId(output);

        player.setData(ModAttachments.MISCHIEF, new MischiefState(1, 1, 1, 1));
        player.load(TagValueInput.create(ProblemReporter.DISCARDING, player.registryAccess(), output.buildResult()));
        helper.assertValueEqual(player.getData(ModAttachments.MISCHIEF), state, "timer");
    }

    private static void timerRunsOnlyWithASpirit(GameTestHelper helper, ServerPlayer player) {
        var state = new MischiefState(100, 100, 100, 100);
        player.setData(ModAttachments.MISCHIEF, state);
        Mischief.tick(player);
        helper.assertValueEqual(player.getData(ModAttachments.MISCHIEF), state, "timer without spirits");

        player.getInventory().setItem(0, SpiritItemTest.lantern());
        Mischief.tick(player);
        helper.assertValueEqual(player.getData(ModAttachments.MISCHIEF), new MischiefState(99, 99, 100, 99), "timer with one");
    }

    private static void noMischiefWhileInDanger(GameTestHelper helper, ServerPlayer player) {
        player.getInventory().setItem(0, SpiritItemTest.lantern());
        player.setHealth(5);
        for (var kind : MischiefKind.values()) {
            helper.assertFalse(Mischief.run(player, kind, new Random(1)), kind + " ran at low health");
        }
        player.setHealth(20);
        player.setData(ModAttachments.LAST_HURT, player.level().getGameTime() - 199);
        helper.assertFalse(Mischief.run(player, MischiefKind.PRANK, new Random(1)), "ran right after a hit");
        player.setData(ModAttachments.LAST_HURT, player.level().getGameTime() - 200);
        helper.assertTrue(Mischief.run(player, MischiefKind.PRANK, new Random(1)), "should run ten seconds after a hit");
    }

    private static void blockedMischiefIsRetriedSoon(GameTestHelper helper, ServerPlayer player) {
        player.getInventory().setItem(0, SpiritItemTest.lantern());
        player.setHealth(5);
        player.setData(ModAttachments.MISCHIEF, new MischiefState(1, 5_000, 5_000, 5_000));
        Mischief.tick(player);
        helper.assertValueEqual(player.getData(ModAttachments.MISCHIEF).prankIn(), 1_200L, "prank timer");
    }

    private static void everyKindWorks(GameTestHelper helper, ServerPlayer player) {
        player.getInventory().setItem(0, SpiritItemTest.lantern());
        helper.assertFalse(Mischief.run(player, MischiefKind.CONVERSATION, new Random(1)), "talked alone");
        player.getInventory().setItem(1, SpiritItemTest.lantern());
        for (var kind : MischiefKind.values()) {
            helper.assertTrue(Mischief.run(player, kind, new Random(1)), kind + " did not run");
        }
    }

    private static void onlyCrypticLinesAndHissesAreCreepy(GameTestHelper helper, ServerPlayer player) {
        var stack = SpiritItemTest.lantern();
        player.getInventory().setItem(0, stack);
        player.getInventory().setItem(1, new ItemStack(Items.BREAD));
        Mischief.run(player, MischiefKind.CHATTER, new Random(1));
        new SwapWithFood().run(player, stack, new Random(1));
        new RenameItself().run(player, stack, new Random(1));
        helper.assertFalse(stack.has(ModComponents.CREEPY_SINCE.get()), "funny things turned it creepy");

        Mischief.run(player, MischiefKind.CRYPTIC, new Random(1));
        long now = player.level().getGameTime();
        helper.assertValueEqual(stack.get(ModComponents.CREEPY_SINCE.get()), now, "creepy since, after a cryptic line");

        stack.remove(ModComponents.CREEPY_SINCE.get());
        new CreeperHiss().run(player, stack, new Random(1));
        helper.assertValueEqual(stack.get(ModComponents.CREEPY_SINCE.get()), now, "creepy since, after a hiss");
    }

    private static void onlyTheSpeakerTurnsCreepy(GameTestHelper helper, ServerPlayer player) {
        for (int slot = 0; slot < 5; slot++) player.getInventory().setItem(slot, SpiritItemTest.lantern());
        Mischief.run(player, MischiefKind.CRYPTIC, new Random(1));
        long creepy = SpiritItems.carriedBy(player).stream().filter(s -> s.has(ModComponents.CREEPY_SINCE.get())).count();
        helper.assertValueEqual(creepy, 1L, "creepy spirits");
    }

    private static void carryingAMinuteImprovesMood(GameTestHelper helper, ServerPlayer player) {
        var stack = SpiritItemTest.lantern();
        long now = player.level().getGameTime();
        SpiritItems.setSpirit(stack, SpiritItems.spiritOf(stack).orElseThrow().withLastCarried(now - 1_200));
        player.getInventory().setItem(0, stack);
        Mischief.tick(player);
        Mischief.tick(player);
        var spirit = SpiritItems.spiritOf(player.getInventory().getItem(0)).orElseThrow();
        helper.assertValueEqual(spirit.mood(), 1, "mood");
        helper.assertValueEqual(spirit.lastCarried(), now, "last carried");
    }

    /** On a server the clock keeps running while the player is away. */
    private static void timeOfflineIsNotNeglect(GameTestHelper helper, ServerPlayer player) {
        var stack = SpiritItemTest.lantern();
        long now = player.level().getGameTime();
        SpiritItems.setSpirit(stack, SpiritItems.spiritOf(stack).orElseThrow().withLastCarried(now - 500_000));
        player.getInventory().setItem(0, stack);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
        Mischief.tick(player);
        helper.assertValueEqual(SpiritItems.spiritOf(stack).orElseThrow().mood(), 0, "mood");
    }

    private static void gameTicksReachTheSpirits(GameTestHelper helper, ServerPlayer player) {
        player.getInventory().setItem(0, new ItemStack(ModItems.OLD_BROOM.get()));
        player.doTick();
        helper.assertValueEqual(SpiritItems.carriedBy(player).size(), 1, "awake spirits");
    }
}

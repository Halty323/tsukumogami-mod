package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.BenchTest.spiritGear;
import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.Mischief;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.prank.RefuseSwing;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

final class ArgumentTest {
    private ArgumentTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("a_full_suit_argues_in_a_group", withPlayer(ArgumentTest::fullSuitArguesInAGroup));
        tests.put("taking_armor_off_mid_argument_is_safe", withPlayer(ArgumentTest::takingArmorOffIsSafe));
        tests.put("full_suit_has_no_extra_pranks", withPlayer(ArgumentTest::fullSuitHasNoExtraPranks));
        tests.put("only_a_furious_tool_in_the_hand_refuses", withPlayer(ArgumentTest::onlyAFuriousToolRefuses));
        tests.put("refusing_stops_hits_and_mining_for_three_seconds", withPlayer(ArgumentTest::refusingStopsHitsAndMining));
        tests.put("refusing_ends_when_hurt", withPlayer(ArgumentTest::refusingEndsWhenHurt));
    }

    private static void fullSuitArguesInAGroup(GameTestHelper helper, ServerPlayer player) {
        PowerTest.wearSuit(player, SpiritKind.LANTERN);
        for (int i = 0; i < 20; i++) {
            player.getData(ModAttachments.SPEECH).clear();
            helper.assertTrue(Mischief.run(player, MischiefKind.CONVERSATION, new Random(i)), "no argument");
            var speakers = new HashSet<>(player.getData(ModAttachments.SPEECH).stream().map(Speech.Pending::speaker).toList());
            helper.assertTrue(speakers.size() >= 3, "only " + speakers.size() + " spoke");
        }
    }

    private static void takingArmorOffIsSafe(GameTestHelper helper, ServerPlayer player) {
        PowerTest.wearSuit(player, SpiritKind.BROOM);
        Mischief.run(player, MischiefKind.CONVERSATION, new Random(1));
        int lines = player.getData(ModAttachments.SPEECH).size();
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        Mischief.tick(player);
        int left = player.getData(ModAttachments.SPEECH).size();
        helper.assertTrue(left == lines - 1, "lines before " + lines + ", after the first one " + left);
    }

    /** One tick moves the shared timer on by one, no matter how many spirits there are. */
    private static void fullSuitHasNoExtraPranks(GameTestHelper helper, ServerPlayer player) {
        PowerTest.wearSuit(player, SpiritKind.BROOM);
        player.getInventory().setItem(0, spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 9));
        player.setData(ModAttachments.MISCHIEF, new MischiefState(1_000, 1_000, 1_000, 1_000));
        for (int i = 0; i < 100; i++) Mischief.tick(player);
        helper.assertValueEqual(player.getData(ModAttachments.MISCHIEF), new MischiefState(900, 900, 900, 900), "timers");
    }

    private static ItemStack pickaxe(ServerPlayer player, int mood) {
        var stack = spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 1);
        SpiritItems.setSpirit(stack, SpiritItems.spiritOf(stack).orElseThrow().withMood(mood));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    private static void onlyAFuriousToolRefuses(GameTestHelper helper, ServerPlayer player) {
        var prank = new RefuseSwing();
        helper.assertTrue(prank.canRun(player, pickaxe(player, -80)), "furious pickaxe");
        helper.assertFalse(prank.canRun(player, pickaxe(player, -60)), "upset pickaxe");
        var inTheBag = pickaxe(player, -80);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.getInventory().setItem(20, inTheBag);
        helper.assertFalse(prank.canRun(player, inTheBag), "not in the hand");
    }

    private static float miningSpeed(ServerPlayer player) {
        return player.getDestroySpeed(Blocks.STONE.defaultBlockState(), player.blockPosition());
    }

    private static void refusingStopsHitsAndMining(GameTestHelper helper, ServerPlayer player) {
        var stack = pickaxe(player, -80);
        float usual = miningSpeed(player);
        new RefuseSwing().run(player, stack, new Random(1));
        helper.assertTrue(miningSpeed(player) <= 0, "still mines");
        var zombie = helper.spawn(EntityTypes.ZOMBIE, BlockPos.ZERO.above());
        float health = zombie.getHealth();
        player.attack(zombie);
        helper.assertValueEqual(zombie.getHealth(), health, "health of the zombie");
        zombie.discard();
        helper.assertFalse(stack.has(ModComponents.EXPRESSION.get()), "a funny prank changed the face");

        long until = stack.get(ModComponents.REFUSES_UNTIL.get());
        helper.assertValueEqual(until, player.level().getGameTime() + 60, "end");
        RefuseSwing.endIfOver(stack, until - 1);
        helper.assertTrue(miningSpeed(player) <= 0, "ended early");
        RefuseSwing.endIfOver(stack, until);
        helper.assertValueEqual(miningSpeed(player), usual, "speed afterwards");
    }

    private static void refusingEndsWhenHurt(GameTestHelper helper, ServerPlayer player) {
        var stack = pickaxe(player, -80);
        new RefuseSwing().run(player, stack, new Random(1));
        // Players can't be hurt while they are still loading.
        player.connection.markClientLoaded();
        player.hurtServer(player.level(), player.damageSources().generic(), 1);
        helper.assertTrue(miningSpeed(player) > 0, "still refuses");
    }
}

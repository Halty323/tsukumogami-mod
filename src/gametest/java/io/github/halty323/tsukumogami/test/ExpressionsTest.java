package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.core.Expression.Type.SCARED;
import static io.github.halty323.tsukumogami.core.Expression.Type.UNCANNY;
import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.game.Mischief;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.prank.CreeperHiss;
import io.github.halty323.tsukumogami.game.prank.RenameItself;
import io.github.halty323.tsukumogami.game.prank.SwapWithFood;
import io.github.halty323.tsukumogami.game.terror.Terror;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class ExpressionsTest {
    private ExpressionsTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("funny_things_change_no_face", withPlayer(ExpressionsTest::funnyThingsChangeNoFace));
        tests.put("a_cryptic_line_scares_the_others", withPlayer(ExpressionsTest::aCrypticLineScaresTheOthers));
        tests.put("a_hiss_scares_the_others", withPlayer(ExpressionsTest::aHissScaresTheOthers));
        tests.put("in_a_stare_all_turn_at_once_and_fall_silent", withPlayer(ExpressionsTest::allStareAtOnce));
        tests.put("no_stare_in_danger_or_with_one_spirit", withPlayer(ExpressionsTest::noStareInDangerOrAlone));
        tests.put("items_saved_while_creepy_in_0_3_0_still_load", ExpressionsTest::creepyItemsFrom030Load);
    }

    private static List<ItemStack> carryFive(ServerPlayer player) {
        for (int slot = 0; slot < 5; slot++) player.getInventory().setItem(slot, SpiritItemTest.lantern());
        return SpiritItems.carriedBy(player);
    }

    private static List<Expression> expressions(List<ItemStack> stacks) {
        return stacks.stream().map(stack -> stack.get(ModComponents.EXPRESSION.get())).filter(Objects::nonNull).toList();
    }

    private static long count(List<ItemStack> stacks, Expression.Type type) {
        return expressions(stacks).stream().filter(expression -> expression.type() == type).count();
    }

    private static void funnyThingsChangeNoFace(GameTestHelper helper, ServerPlayer player) {
        var carried = carryFive(player);
        player.getInventory().setItem(6, new ItemStack(Items.BREAD));
        Mischief.run(player, MischiefKind.CHATTER, new Random(1));
        new SwapWithFood().run(player, carried.getFirst(), new Random(1));
        new RenameItself().run(player, carried.getFirst(), new Random(1));
        helper.assertTrue(expressions(carried).isEmpty(), "a face changed");
    }

    private static void aCrypticLineScaresTheOthers(GameTestHelper helper, ServerPlayer player) {
        var carried = carryFive(player);
        Mischief.run(player, MischiefKind.CRYPTIC, new Random(1));
        helper.assertValueEqual(count(carried, UNCANNY), 1L, "uncanny spirits");
        helper.assertValueEqual(count(carried, SCARED), 4L, "scared spirits");
    }

    private static void aHissScaresTheOthers(GameTestHelper helper, ServerPlayer player) {
        var carried = carryFive(player);
        new CreeperHiss().run(player, carried.get(2), new Random(1));
        helper.assertValueEqual(carried.get(2).get(ModComponents.EXPRESSION.get()).type(), UNCANNY, "face of the hissing one");
        helper.assertValueEqual(count(carried, SCARED), 4L, "scared spirits");
    }

    private static void allStareAtOnce(GameTestHelper helper, ServerPlayer player) {
        var carried = carryFive(player);
        Speech.sayLater(player, SpiritItems.spiritOf(carried.getFirst()).orElseThrow(), "PLACEHOLDER", 60);
        helper.assertTrue(Terror.stare(player, new Random(1)), "no stare");
        helper.assertValueEqual(count(carried, UNCANNY), 5L, "uncanny spirits");
        helper.assertValueEqual(expressions(carried).stream().distinct().count(), 1L, "different starts");
        helper.assertTrue(player.getData(ModAttachments.SPEECH).isEmpty(), "somebody is still going to talk");
    }

    private static void noStareInDangerOrAlone(GameTestHelper helper, ServerPlayer player) {
        player.getInventory().setItem(0, SpiritItemTest.lantern());
        helper.assertFalse(Terror.stare(player, new Random(1)), "one spirit stared alone");
        player.getInventory().setItem(1, SpiritItemTest.lantern());
        player.setHealth(5);
        helper.assertFalse(Terror.stare(player, new Random(1)), "stared at low health");
    }

    /** Minecraft throws an item away when it doesn't know one of its components. */
    private static void creepyItemsFrom030Load(GameTestHelper helper) {
        var ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
        var lantern = SpiritItemTest.lantern();
        var saved = (CompoundTag) ItemStack.CODEC.encodeStart(ops, lantern).getOrThrow();
        saved.getCompoundOrEmpty("components").putLong("tsukumogami:creepy_since", 5);
        var loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        helper.assertValueEqual(SpiritItems.spiritOf(loaded), SpiritItems.spiritOf(lantern), "spirit");
        helper.succeed();
    }
}

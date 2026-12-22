package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.prank.Prank;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import io.github.halty323.tsukumogami.game.prank.RenameItself;
import io.github.halty323.tsukumogami.game.prank.SwapWithFood;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class PrankTest {
    private PrankTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("swap_keeps_every_item", withPlayer(PrankTest::swapKeepsEveryItem));
        tests.put("swap_skipped_without_food", withPlayer(PrankTest::swapSkippedWithoutFood));
        tests.put("rename_restores_the_anvil_name", withPlayer(PrankTest::renameRestoresTheAnvilName));
        tests.put("rename_restores_no_name", withPlayer(PrankTest::renameRestoresNoName));
        tests.put("rename_keeps_a_newer_anvil_name", withPlayer(PrankTest::renameKeepsANewerAnvilName));
        tests.put("one_prank_changes_one_copy", withPlayer(PrankTest::onePrankChangesOneCopy));
    }

    private static void swapKeepsEveryItem(GameTestHelper helper, ServerPlayer player) {
        var inventory = player.getInventory();
        var lantern = SpiritItemTest.lantern();
        var bread = new ItemStack(Items.BREAD, 12);
        inventory.setItem(2, lantern);
        inventory.setItem(5, bread);
        inventory.setItem(6, new ItemStack(Items.DIRT, 3));

        Prank swap = new SwapWithFood();
        helper.assertTrue(swap.canRun(player, lantern), "cannot run");
        swap.run(player, lantern, new Random(1));

        helper.assertTrue(inventory.getItem(5) == lantern, "lantern did not move");
        helper.assertTrue(inventory.getItem(2).is(Items.BREAD) && inventory.getItem(2).getCount() == 12, "bread changed");
        helper.assertTrue(inventory.getItem(6).is(Items.DIRT) && inventory.getItem(6).getCount() == 3, "dirt changed");
    }

    private static void swapSkippedWithoutFood(GameTestHelper helper, ServerPlayer player) {
        var lantern = SpiritItemTest.lantern();
        player.getInventory().setItem(0, lantern);
        player.getInventory().setItem(20, new ItemStack(Items.BREAD));
        helper.assertFalse(new SwapWithFood().canRun(player, lantern), "bread outside the hotbar should not count");
        helper.assertTrue(Pranks.runOne(player, lantern, new Random(1)), "no other prank ran");
        helper.assertTrue(player.getInventory().getItem(0) == lantern, "lantern moved");
    }

    private static ItemStack renamed(ServerPlayer player, Component originalName) {
        var lantern = SpiritItemTest.lantern();
        lantern.set(DataComponents.CUSTOM_NAME, originalName);
        new RenameItself().run(player, lantern, new Random(1));
        return lantern;
    }

    private static void renameRestoresTheAnvilName(GameTestHelper helper, ServerPlayer player) {
        var name = Component.literal("Best lantern");
        var lantern = renamed(player, name);
        long now = player.level().getGameTime();
        helper.assertFalse(name.equals(lantern.getCustomName()), "name did not change");

        RenameItself.restoreIfOver(lantern, now + 11_999);
        helper.assertFalse(name.equals(lantern.getCustomName()), "restored too early");
        RenameItself.restoreIfOver(lantern, now + 12_000);
        helper.assertValueEqual(lantern.getCustomName(), name, "name");
    }

    private static void renameRestoresNoName(GameTestHelper helper, ServerPlayer player) {
        var lantern = renamed(player, null);
        RenameItself.restoreIfOver(lantern, player.level().getGameTime() + 12_000);
        helper.assertTrue(lantern.getCustomName() == null, "still has a prank name");
    }

    private static void renameKeepsANewerAnvilName(GameTestHelper helper, ServerPlayer player) {
        var lantern = renamed(player, Component.literal("Old"));
        var newer = Component.literal("Newer");
        lantern.set(DataComponents.CUSTOM_NAME, newer);
        RenameItself.restoreIfOver(lantern, player.level().getGameTime() + 12_000);
        helper.assertValueEqual(lantern.getCustomName(), newer, "name");
    }

    private static void onePrankChangesOneCopy(GameTestHelper helper, ServerPlayer player) {
        var first = SpiritItemTest.lantern();
        var second = first.copy();
        player.getInventory().setItem(0, first);
        player.getInventory().setItem(1, second);
        new RenameItself().run(player, second, new Random(1));
        helper.assertTrue(first.getCustomName() == null, "both copies were renamed");
        helper.assertValueEqual(SpiritItems.carriedBy(player).size(), 2, "carried spirits");
    }
}

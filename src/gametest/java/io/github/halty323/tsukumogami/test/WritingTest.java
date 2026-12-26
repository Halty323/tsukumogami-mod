package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.Writing;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import io.github.halty323.tsukumogami.game.ruin.RuinBlocks;
import io.github.halty323.tsukumogami.game.ruin.WritingLoader;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/** Torn pages from the ruins, and how they get into the living book. */
final class WritingTest {
    private WritingTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("new_writings_come_first", withPlayer(WritingTest::newWritingsComeFirst));
        tests.put("writings_survive_death", withPlayer(WritingTest::writingsSurviveDeath));
        tests.put("double_writing_is_kept_as_an_item", withPlayer(WritingTest::doubleWritingIsKeptAsAnItem));
        tests.put("writing_waits_for_the_book", withPlayer(WritingTest::writingWaitsForTheBook));
    }

    private static List<String> all() {
        return WritingLoader.writings().all().stream().map(Writing::id).toList();
    }

    private static void read(ServerPlayer player) {
        var pages = player.getMainHandItem();
        player.gameMode.useItem(player, player.level(), pages, InteractionHand.MAIN_HAND);
    }

    private static void hold(ServerPlayer player, int pages) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RuinBlocks.FOUND_WRITING.get(), pages));
    }

    private static void newWritingsComeFirst(GameTestHelper helper, ServerPlayer player) {
        LivingBook.arrive(player);
        helper.assertValueEqual(all().size(), 9, "stand-ins");
        // Somebody has already read the second one to them.
        player.setData(ModAttachments.WRITINGS, List.of(all().get(1)));
        hold(player, 3);
        read(player);
        read(player);
        helper.assertValueEqual(player.getData(ModAttachments.WRITINGS), List.of(all().get(1), all().get(0), all().get(2)), "writings");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "pages left");
    }

    private static void writingsSurviveDeath(GameTestHelper helper, ServerPlayer player) {
        LivingBook.arrive(player);
        hold(player, 1);
        read(player);
        var before = player.getData(ModAttachments.WRITINGS);
        helper.assertValueEqual(before.size(), 1, "writings");
        var players = helper.getLevel().getServer().getPlayerList();
        var reborn = players.respawn(player, false, Entity.RemovalReason.KILLED);
        try {
            helper.assertValueEqual(reborn.getData(ModAttachments.WRITINGS), before, "writings after death");
        } finally {
            players.remove(reborn);
        }
    }

    private static void doubleWritingIsKeptAsAnItem(GameTestHelper helper, ServerPlayer player) {
        LivingBook.arrive(player);
        player.setData(ModAttachments.WRITINGS, all());
        hold(player, 1);
        read(player);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "pages left");
        helper.assertValueEqual(player.getData(ModAttachments.WRITINGS), all(), "writings");
    }

    private static void writingWaitsForTheBook(GameTestHelper helper, ServerPlayer player) {
        hold(player, 1);
        read(player);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "pages left without a book");
        helper.assertValueEqual(player.getData(ModAttachments.WRITINGS), List.of(), "writings without a book");
    }
}

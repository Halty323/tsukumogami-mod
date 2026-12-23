package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.Album;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.Notes;
import io.github.halty323.tsukumogami.core.OwnBook;
import io.github.halty323.tsukumogami.core.SpiritFactory;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.LineLoader;
import io.github.halty323.tsukumogami.game.Mischief;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.SpiritNamesFile;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import io.github.halty323.tsukumogami.game.book.Reading;
import io.github.halty323.tsukumogami.game.book.Thoughts;
import io.github.halty323.tsukumogami.game.growth.GrowthItems;
import io.github.halty323.tsukumogami.game.prank.Moustache;
import io.github.halty323.tsukumogami.game.prank.SnapShut;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** How the living book finds its owner, and what happens to old copies. */
final class LivingBookTest {
    private static final long DAY = 24_000;

    private LivingBookTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("book_is_there_after_the_first_night", withPlayer(LivingBookTest::bookIsThereAfterTheFirstNight));
        tests.put("book_waits_for_real_sleep", withPlayer(LivingBookTest::bookWaitsForRealSleep));
        tests.put("players_who_never_sleep_get_it_too", withPlayer(LivingBookTest::playersWhoNeverSleepGetItToo));
        tests.put("notebook_from_060_wakes_up_in_place", withPlayer(LivingBookTest::notebookFrom060WakesUpInPlace));
        tests.put("pages_from_060_are_still_there", withPlayer(LivingBookTest::pagesFrom060AreStillThere));
        tests.put("lost_book_comes_back_and_complains", withPlayer(LivingBookTest::lostBookComesBackAndComplains));
        tests.put("old_copy_is_only_a_notebook", withPlayer(LivingBookTest::oldCopyIsOnlyANotebook));
        tests.put("strangers_book_keeps_quiet", withPlayer(LivingBookTest::strangersBookKeepsQuiet));
        tests.put("small_shrine_refuses_it", withPlayer(LivingBookTest::smallShrineRefusesIt));
        tests.put("book_counts_towards_the_prank_limit", withPlayer(LivingBookTest::bookCountsTowardsThePrankLimit));
        tests.put("book_never_shuts_on_a_running_ritual", withPlayer(LivingBookTest::bookNeverShutsOnARunningRitual));
        tests.put("book_survives_death", withPlayer(LivingBookTest::bookSurvivesDeath));
        tests.put("book_remembers_what_happened_to_it", withPlayer(LivingBookTest::bookRemembersWhatHappenedToIt));
        tests.put("book_has_words_at_every_stage", withPlayer(LivingBookTest::bookHasWordsAtEveryStage));
        tests.put("friends_are_warned_once", withPlayer(LivingBookTest::friendsAreWarnedOnce));
        tests.put("moustache_is_gone_the_next_morning", withPlayer(LivingBookTest::moustacheIsGoneTheNextMorning));
        tests.put("teasing_stops_at_companion", LivingBookTest::teasingStopsAtCompanion);
        tests.put("nobody_says_its_name_too_early", LivingBookTest::nobodySaysItsNameTooEarly);
    }

    static void sleep(ServerPlayer player) {
        player.stopSleepInBed(false, false);
    }

    static ItemStack book(GameTestHelper helper, ServerPlayer player) {
        if (LivingBook.carriedBy(player).isEmpty()) LivingBook.arrive(player);
        return LivingBook.carriedBy(player).orElseThrow(() -> helper.assertionException("no book"));
    }

    private static int notebooks(ServerPlayer player) {
        return player.getInventory().countItem(GrowthItems.NOTEBOOK.get());
    }

    private static void bookIsThereAfterTheFirstNight(GameTestHelper helper, ServerPlayer player) {
        sleep(player);
        var book = LivingBook.carriedBy(player).orElseThrow(() -> helper.assertionException("no book"));
        var spirit = SpiritItems.spiritOf(book).orElseThrow();
        helper.assertValueEqual(spirit.kind(), SpiritKind.BOOK, "kind");
        helper.assertValueEqual(book.getHoverName().getString(), OwnBook.NAME, "name");
        helper.assertValueEqual(SpiritItems.awakeCarriedBy(player), List.of(book), "spirits that can talk");
        sleep(player);
        helper.assertValueEqual(notebooks(player), 1, "books after the second night");
    }

    private static void bookWaitsForRealSleep(GameTestHelper helper, ServerPlayer player) {
        player.stopSleepInBed(false, true); // Got up again.
        player.stopSleepInBed(true, true); // Was hit.
        helper.assertValueEqual(notebooks(player), 0, "books without a whole night");
    }

    private static void playersWhoNeverSleepGetItToo(GameTestHelper helper, ServerPlayer player) {
        for (long time = 0; time < 3 * DAY; time += 1_000) LivingBook.watchTheSky(player, time);
        helper.assertValueEqual(notebooks(player), 0, "books before the third sunrise");
        LivingBook.watchTheSky(player, 3 * DAY);
        helper.assertTrue(LivingBook.carriedBy(player).isPresent(), "no book at the third sunrise");
    }

    private static void notebookFrom060WakesUpInPlace(GameTestHelper helper, ServerPlayer player) {
        var old = new ItemStack(GrowthItems.NOTEBOOK.get());
        player.getInventory().setItem(20, old);
        sleep(player);
        helper.assertValueEqual(notebooks(player), 1, "books");
        helper.assertTrue(LivingBook.isCurrent(player.getInventory().getItem(20), player), "it didn't wake up");
    }

    private static void pagesFrom060AreStillThere(GameTestHelper helper, ServerPlayer player) {
        var pages = Notes.EMPTY.learnMachine(SpiritItems.spiritOf(BenchTest.spiritGear(BodyType.AXE, SpiritKind.BROOM, 1)).orElseThrow(), BodyType.AXE);
        player.setData(ModAttachments.NOTES, pages);
        player.getInventory().setItem(0, new ItemStack(GrowthItems.NOTEBOOK.get()));
        sleep(player);
        helper.assertValueEqual(player.getData(ModAttachments.NOTES), pages, "pages");
    }

    private static void lostBookComesBackAndComplains(GameTestHelper helper, ServerPlayer player) {
        var first = SpiritItems.spiritOf(book(helper, player)).orElseThrow();
        player.getInventory().clearContent();
        LivingBook.watchTheSky(player, 5 * DAY);
        LivingBook.watchTheSky(player, 5 * DAY + 100);
        helper.assertValueEqual(notebooks(player), 0, "books on the same day");
        LivingBook.watchTheSky(player, 6 * DAY);
        var second = LivingBook.carriedBy(player).orElseThrow(() -> helper.assertionException("it didn't come back"));
        helper.assertValueEqual(SpiritItems.spiritOf(second).orElseThrow().id(), first.id(), "spirit");
        helper.assertValueEqual(player.getData(ModAttachments.BOOK).copy(), 2, "copy");
    }

    private static void oldCopyIsOnlyANotebook(GameTestHelper helper, ServerPlayer player) {
        var chest = book(helper, player).copy();
        player.getInventory().clearContent();
        sleep(player);
        player.getInventory().setItem(30, chest);
        LivingBook.lookThroughThings(player);
        helper.assertValueEqual(notebooks(player), 2, "books and notebooks");
        helper.assertTrue(ItemStack.isSameItemSameComponents(player.getInventory().getItem(30), new ItemStack(GrowthItems.NOTEBOOK.get())),
                "there's more than paper in the old copy");
        helper.assertTrue(LivingBook.carriedBy(player).isPresent(), "the new one is gone");
        // Somebody has copied it in creative mode.
        player.getInventory().setItem(31, LivingBook.carriedBy(player).orElseThrow().copy());
        LivingBook.lookThroughThings(player);
        helper.assertValueEqual(SpiritItems.carriedBy(player).size(), 1, "living books");
    }

    private static void strangersBookKeepsQuiet(GameTestHelper helper, ServerPlayer player) {
        @SuppressWarnings("removal")
        var other = helper.makeMockServerPlayerInLevel();
        try {
            var book = book(helper, player);
            player.getInventory().removeItem(book);
            other.getInventory().setItem(5, book);
            LivingBook.lookThroughThings(other);
            helper.assertTrue(SpiritItems.spiritOf(book).isPresent(), "it woke up from being borrowed");
            helper.assertTrue(SpiritItems.carriedBy(other).isEmpty(), "it talks to somebody else");
            helper.assertTrue(LivingBook.carriedBy(other).isEmpty(), "somebody else owns it");
            // Its owner has a new one by now.
            sleep(player);
            LivingBook.lookThroughThings(other);
            helper.assertTrue(SpiritItems.spiritOf(book).isEmpty(), "the old copy is still alive");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(other);
        }
    }

    private static void smallShrineRefusesIt(GameTestHelper helper, ServerPlayer player) {
        var shrine = ShrineTest.shrine(helper, helper.absolutePos(new BlockPos(1, 2, 1)));
        var book = book(helper, player);
        ShrineTest.use(player, shrine.getBlockPos(), book);
        ShrineTest.use(player, shrine.getBlockPos(), new ItemStack(GrowthItems.NOTEBOOK.get()));
        helper.assertTrue(shrine.item().isEmpty(), "on the shrine: " + shrine.item());
        helper.assertValueEqual(book.getCount(), 1, "books in the hand");
    }

    private static void bookCountsTowardsThePrankLimit(GameTestHelper helper, ServerPlayer player) {
        player.setGameMode(GameType.SURVIVAL);
        book(helper, player);
        player.setData(ModAttachments.READING, new Reading(true, false));
        var before = player.getData(ModAttachments.MISCHIEF);
        player.setData(ModAttachments.MISCHIEF, new MischiefState(1, before.crypticIn(), before.conversationIn(), before.chatterIn()));
        Mischief.tick(player);
        helper.assertTrue(player.getData(ModAttachments.MISCHIEF).prankIn() > 1_200, "the next prank comes at once");
    }

    private static void bookNeverShutsOnARunningRitual(GameTestHelper helper, ServerPlayer player) {
        var book = book(helper, player);
        var prank = new SnapShut();
        helper.assertFalse(prank.canRun(player, book), "shuts while it's closed");
        player.setData(ModAttachments.READING, new Reading(true, true));
        helper.assertFalse(prank.canRun(player, book), "shuts during a ritual");
        player.setData(ModAttachments.READING, new Reading(true, false));
        helper.assertTrue(prank.canRun(player, book), "never shuts");
        prank.run(player, book, new Random(1));
        helper.assertFalse(player.getData(ModAttachments.READING).open(), "still open");
        player.setData(ModAttachments.READING, new Reading(true, false));
        LivingBook.showScene(player, book, Friendship.COMPANION);
        helper.assertFalse(prank.canRun(player, book), "shuts in the hands of a companion");
    }

    private static void bookSurvivesDeath(GameTestHelper helper, ServerPlayer player) {
        book(helper, player);
        var before = player.getData(ModAttachments.BOOK);
        var players = helper.getLevel().getServer().getPlayerList();
        var reborn = players.respawn(player, false, Entity.RemovalReason.KILLED);
        try {
            helper.assertValueEqual(reborn.getExistingData(ModAttachments.BOOK), Optional.of(before), "book after death");
        } finally {
            players.remove(reborn);
        }
    }

    private static void bookRemembersWhatHappenedToIt(GameTestHelper helper, ServerPlayer player) {
        var book = book(helper, player);
        SpiritItems.update(book, spirit -> spirit.withMood(-70));
        LivingBook.lookThroughThings(player);
        player.getInventory().clearContent();
        sleep(player);
        helper.assertValueEqual(SpiritItems.spiritOf(book(helper, player)).orElseThrow().mood(), -70, "mood of the new copy");
    }

    private static void bookHasWordsAtEveryStage(GameTestHelper helper, ServerPlayer player) {
        var spirit = SpiritItems.spiritOf(book(helper, player)).orElseThrow();
        for (var stage : Friendship.values()) {
            for (var use : LineUse.of(SpiritKind.BOOK)) {
                if (use == LineUse.BOOK_WARNS && !stage.isAtLeast(Friendship.FRIEND)) continue;
                if (use == LineUse.BOOK_DRAWS && !stage.isAtLeast(Friendship.COMPANION)) continue;
                helper.assertTrue(LineLoader.book(SpiritKind.BOOK, stage).pick(use, spirit, new Random(1)).isPresent(),
                        "nothing to say to a " + stage + " for " + use);
            }
        }
    }

    private static void friendsAreWarnedOnce(GameTestHelper helper, ServerPlayer player) {
        var book = book(helper, player);
        var broom = SpiritFactory.create(SpiritKind.BROOM, SpiritNamesFile.names(), 0, new Random(2));
        var timers = player.getData(ModAttachments.MISCHIEF);
        LivingBook.showScene(player, book, Friendship.COMPANION);
        helper.assertTrue(Thoughts.warn(player, broom, timers, new Random(1)).isEmpty(), "warns a companion");
        LivingBook.showScene(player, book, Friendship.FRIEND);
        helper.assertTrue(Thoughts.warn(player, SpiritItems.spiritOf(book).orElseThrow(), timers, new Random(1)).isEmpty(), "warns about itself");
        helper.assertTrue(Thoughts.warn(player, broom, timers, new Random(1)).isPresent(), "doesn't warn a friend");
        helper.assertTrue(Thoughts.warn(player, broom, timers, new Random(1)).isEmpty(), "warns twice in an hour");
        helper.assertValueEqual(Thoughts.takeSuspect(player), Optional.of(broom.id()), "who does it");
        helper.assertValueEqual(Thoughts.takeSuspect(player), Optional.empty(), "who does the next one");
    }

    private static void moustacheIsGoneTheNextMorning(GameTestHelper helper, ServerPlayer player) {
        var book = book(helper, player);
        var prank = new Moustache();
        var broom = SpiritFactory.create(SpiritKind.BROOM, SpiritNamesFile.names(), 0, new Random(2));
        player.setData(ModAttachments.ALBUM, Album.EMPTY.with(broom, BodyType.BROOM));
        helper.assertFalse(prank.canRun(player, book), "a stranger gets a moustache");
        LivingBook.showScene(player, book, Friendship.COMPANION);
        helper.assertTrue(prank.canRun(player, book), "a companion gets none");
        prank.run(player, book, new Random(1));
        helper.assertValueEqual(player.getData(ModAttachments.ALBUM).moustache(), Optional.of(broom.id()), "who has it");
        LivingBook.watchTheSky(player, 5 * DAY);
        LivingBook.watchTheSky(player, 6 * DAY);
        helper.assertValueEqual(player.getData(ModAttachments.ALBUM).moustache(), Optional.empty(), "who has it the next morning");
    }

    private static void teasingStopsAtCompanion(GameTestHelper helper) {
        for (var stage : Friendship.values()) {
            boolean teasing = LineLoader.book(SpiritKind.BROOM, stage).conversations().stream()
                    .anyMatch(conversation -> conversation.lines().stream().anyMatch(line -> line.text().contains("REALLY called")));
            helper.assertValueEqual(teasing, !stage.isAtLeast(Friendship.COMPANION), "teasing at " + stage);
        }
        helper.succeed();
    }

    private static void nobodySaysItsNameTooEarly(GameTestHelper helper) {
        for (var stage : List.of(Friendship.STRANGER, Friendship.TOLERATED)) {
            for (var kind : SpiritKind.values()) {
                var book = LineLoader.book(kind, stage);
                for (var line : book.lines()) helper.assertFalse(line.text().contains(OwnBook.REAL_NAME), kind + " says: " + line.text());
                for (var conversation : book.conversations()) {
                    for (var line : conversation.lines()) helper.assertFalse(line.text().contains(OwnBook.REAL_NAME), "somebody says: " + line.text());
                }
            }
        }
        helper.succeed();
    }
}

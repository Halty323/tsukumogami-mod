package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.Album;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.BookIndex;
import io.github.halty323.tsukumogami.core.BookPage;
import io.github.halty323.tsukumogami.core.Chapter;
import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.Growth;
import io.github.halty323.tsukumogami.core.OwnBook;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.core.Writings;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.book.AlbumKeeper;
import io.github.halty323.tsukumogami.game.book.BookContents;
import io.github.halty323.tsukumogami.game.book.BookLoader;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import io.github.halty323.tsukumogami.game.book.Steps;
import io.github.halty323.tsukumogami.game.net.ChapterRead;
import io.github.halty323.tsukumogami.game.net.ReadsBook;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** What players have done, what their living book makes of it, and who is in the family album. */
final class StepsTest {
    private StepsTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("carried_things_are_steps", withPlayer(StepsTest::carriedThingsAreSteps));
        tests.put("arriving_book_is_the_first_step", withPlayer(StepsTest::arrivingBookIsTheFirstStep));
        tests.put("scenes_come_one_at_a_time", withPlayer(StepsTest::scenesComeOneAtATime));
        tests.put("chapters_reach_the_player_with_their_recipes", StepsTest::chaptersReachThePlayerWithTheirRecipes);
        tests.put("missing_recipe_only_costs_its_page", StepsTest::missingRecipeOnlyCostsItsPage);
        tests.put("album_shows_whoever_was_carried", withPlayer(StepsTest::albumShowsWhoeverWasCarried));
        tests.put("every_chapter_can_be_opened", withPlayer(StepsTest::everyChapterCanBeOpened));
        tests.put("read_chapters_are_remembered", withPlayer(StepsTest::readChaptersAreRemembered));
    }

    private static Set<String> done(ServerPlayer player) {
        // What the player's things say is looked at once in a second.
        for (int i = 0; i < Stage.SECOND; i++) player.doTick();
        return player.getData(ModAttachments.BOOK_PROGRESS).done();
    }

    private static void carriedThingsAreSteps(GameTestHelper helper, ServerPlayer player) {
        helper.assertValueEqual(done(player), Set.of(), "steps of a new player");
        player.getInventory().setItem(0, SpiritItemTest.lantern());
        helper.assertValueEqual(done(player), Set.of(Step.SPIRIT.id()), "steps with a lantern");
        var gear = BenchTest.spiritGear(BodyType.AXE, SpiritKind.LANTERN, 1);
        gear.set(ModComponents.GROWTH.get(), new Growth(Rarity.LEGENDARY, 0));
        player.getInventory().setItem(1, gear);
        helper.assertValueEqual(done(player), Set.of(Step.SPIRIT.id(), Step.GEAR.id(), Step.MOVED.id(), Step.UNCOMMON.id(), Step.LEGENDARY.id()),
                "steps with a legendary axe");
        player.getInventory().clearContent();
        helper.assertValueEqual(done(player).size(), 5, "steps after losing everything");
    }

    private static void arrivingBookIsTheFirstStep(GameTestHelper helper, ServerPlayer player) {
        LivingBook.arrive(player);
        helper.assertValueEqual(player.getData(ModAttachments.BOOK_PROGRESS).done(), Set.of(Step.BOOK.id()), "steps");
    }

    private static void open(ServerPlayer player) {
        LivingBook.isRead(player, new ReadsBook(false, false));
        LivingBook.isRead(player, new ReadsBook(true, false));
    }

    private static void scenesComeOneAtATime(GameTestHelper helper, ServerPlayer player) {
        var book = LivingBookTest.book(helper, player);
        helper.assertValueEqual(player.getData(ModAttachments.BOOK).shown(), Optional.empty(), "stage before it was opened");
        for (var step : Step.values()) Steps.did(player, step);
        helper.assertValueEqual(LivingBook.earnedStage(player), Friendship.COMPANION, "earned by progress alone");
        for (var stage : List.of(Friendship.STRANGER, Friendship.TOLERATED, Friendship.COMPANION, Friendship.COMPANION)) {
            open(player);
            helper.assertValueEqual(LivingBook.stage(player), stage, "stage");
            helper.assertValueEqual(book.getHoverName().getString(), stage == Friendship.COMPANION ? OwnBook.REAL_NAME : OwnBook.NAME, "name");
        }
        player.setData(ModAttachments.WRITINGS, List.of("a", "b"));
        open(player);
        helper.assertValueEqual(LivingBook.stage(player), Friendship.FRIEND, "stage with two writings");
    }

    private static void chaptersReachThePlayerWithTheirRecipes(GameTestHelper helper) {
        var chapters = BookLoader.index().chapters();
        helper.assertTrue(chapters.size() >= 9, "only " + chapters.size() + " chapters");
        var contents = BookContents.of(chapters, helper.getLevel().getServer().getRecipeManager(), Writings.NONE);
        helper.assertValueEqual(contents.chapters(), chapters, "chapters");
        for (var chapter : chapters) {
            for (var page : chapter.pages()) {
                if (page instanceof BookPage.Recipes recipes) {
                    for (var id : recipes.recipes()) helper.assertTrue(contents.recipes().containsKey(id), "no recipe " + id);
                }
            }
        }
        helper.succeed();
    }

    private static void everyChapterCanBeOpened(GameTestHelper helper, ServerPlayer player) {
        var advancements = helper.getLevel().getServer().getAdvancements();
        for (var chapter : BookLoader.index().chapters()) {
            if (chapter.unlockedBy().isEmpty()) continue;
            var advancement = advancements.get(Identifier.parse(chapter.unlockedBy().get()));
            for (var criterion : advancement.value().criteria().keySet()) player.getAdvancements().award(advancement, criterion);
        }
        var index = new BookIndex(BookLoader.index().chapters());
        var closed = index.visible(player.getData(ModAttachments.BOOK_PROGRESS).done()).stream().filter(shown -> !shown.open()).map(shown -> shown.chapter().id()).toList();
        helper.assertValueEqual(closed, List.of(), "chapters that stay closed");
    }

    private static void missingRecipeOnlyCostsItsPage(GameTestHelper helper) {
        var gone = new BookPage.Recipes(List.of("tsukumogami:gone"), "", List.of());
        var half = new BookPage.Recipes(List.of("tsukumogami:gone", "tsukumogami:tofu"), "", List.of());
        var chapter = new Chapter("test", 1, "Test", "minecraft:book", Optional.empty(), "", List.of(gone, half));
        var contents = BookContents.of(List.of(chapter), helper.getLevel().getServer().getRecipeManager(), Writings.NONE);
        helper.assertValueEqual(contents.chapters().getFirst().pages(), List.<BookPage>of(half), "pages");
        helper.succeed();
    }

    private static void albumShowsWhoeverWasCarried(GameTestHelper helper, ServerPlayer player) {
        LivingBook.arrive(player);
        var gear = BenchTest.spiritGear(BodyType.AXE, SpiritKind.BROOM, 1);
        var spirit = SpiritItems.spiritOf(gear).orElseThrow();
        player.getInventory().setItem(5, gear);
        AlbumKeeper.update(player);
        player.getInventory().setItem(5, ItemStack.EMPTY);
        AlbumKeeper.update(player);
        var album = player.getData(ModAttachments.ALBUM);
        helper.assertValueEqual(album.portraits(), List.of(new Album.Portrait(spirit, BodyType.AXE)), "portraits");
        // Another minute with it.
        SpiritItems.update(gear, one -> one.withMood(90).withLastCarried(one.lastCarried() + 1_200));
        player.getInventory().setItem(5, gear);
        AlbumKeeper.update(player);
        helper.assertValueEqual(player.getData(ModAttachments.ALBUM).portraits().getFirst().spirit().mood(), 90, "mood in the album");
    }

    private static void readChaptersAreRemembered(GameTestHelper helper, ServerPlayer player) {
        Steps.isRead(player, new ChapterRead("tsukumogami:first_steps"));
        Steps.isRead(player, new ChapterRead("there is no such chapter"));
        helper.assertValueEqual(player.getData(ModAttachments.BOOK_PROGRESS).read(), Set.of("tsukumogami:first_steps"), "read chapters");
    }
}

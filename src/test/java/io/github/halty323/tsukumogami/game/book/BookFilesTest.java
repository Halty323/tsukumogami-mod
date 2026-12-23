package io.github.halty323.tsukumogami.game.book;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.halty323.tsukumogami.core.BookPage;
import io.github.halty323.tsukumogami.core.BookPage.Subject;
import io.github.halty323.tsukumogami.core.Chapter;
import io.github.halty323.tsukumogami.core.Duet;
import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.OwnBook;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.machine.BookMachinesFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** The chapters in this mod's own data pack. */
class BookFilesTest {
    private static final Path DATA = resources();
    private static final Map<String, JsonObject> FILES = files();

    private static Path resources() {
        try {
            return Path.of(BookFilesTest.class.getResource("/data/tsukumogami/book/first_steps.json").toURI()).getParent().getParent();
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static Map<String, JsonObject> files() {
        var found = new TreeMap<String, JsonObject>();
        try (var files = Files.list(DATA.resolve("book"))) {
            for (var file : files.toList()) found.put(file.getFileName().toString(), JsonParser.parseString(Files.readString(file)).getAsJsonObject());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        return found;
    }

    private static Chapter read(String name, JsonElement json) {
        return BookLoader.ChapterFile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(error -> new AssertionError(name + ": " + error)).read(name);
    }

    private static List<Chapter> chapters() {
        return FILES.entrySet().stream().map(file -> read(file.getKey(), file.getValue())).toList();
    }

    private static List<BookPage> pages() {
        return chapters().stream().flatMap(chapter -> chapter.pages().stream()).toList();
    }

    @Test void everyPageCanBeRead() {
        FILES.forEach((name, json) -> assertEquals(json.getAsJsonArray("pages").size(), read(name, json).pages().size(), "pages in " + name));
    }

    /** What players have to know. The names are the ones they see. */
    @Test void everyFeatureHasAPage() throws Exception {
        var lang = JsonParser.parseString(Files.readString(DATA.getParent().getParent().resolve("assets/tsukumogami/lang/en_us.json"))).getAsJsonObject();
        var explained = new StringBuilder();
        var recipes = new ArrayList<String>();
        var machines = new ArrayList<String>();
        for (var page : pages()) {
            switch (page) {
                case BookPage.Text text -> explained.append(text.title().orElse("")).append('\n').append(text.text()).append('\n');
                case BookPage.Recipes about -> {
                    explained.append(about.text()).append('\n');
                    recipes.addAll(about.recipes());
                }
                case BookPage.Machine machine -> {
                    explained.append(machine.text()).append('\n');
                    machines.add(machine.machine());
                }
                case BookPage.Live live -> {}
            }
        }
        var text = explained.toString().toLowerCase(Locale.ROOT);
        var wanted = new ArrayList<>(List.of("bench", "small shrine", "transfer shrine", "potato", "wish", "thanks", "waterfall",
                "the place it remembers", "the hundred tales", "upgrading core", "acquainted", "friends", "inseparable", "rivals", "duet", "{key.tsukumogami.call}", "{key.tsukumogami.notebook}"));
        wanted.addAll(List.of("tatara", "pounder", "bellows", "charcoal", "trough", "silk touch", "hopper"));
        wanted.addAll(List.of("yorishiro", "shimenawa", "ema", "crane", "sweep up"));
        wanted.addAll(List.of("paper people", "behind the glass", "cursed", "reflection", "their hands", "rivals, but they count"));
        for (var work : SpiritWork.values()) wanted.add(lang.get("tsukumogami.plaque.action." + work.id()).getAsString());
        for (var upgrade : Upgrade.values()) wanted.add(lang.get("item.tsukumogami." + Codecs.lowerCase(upgrade)).getAsString());
        for (var kind : SpiritKind.relics()) wanted.add(Codecs.lowerCase(kind) + ": ");
        for (var word : wanted) assertTrue(text.contains(word.toLowerCase(Locale.ROOT)), "the book doesn't explain " + word);
        for (var upgrade : Upgrade.values()) assertTrue(recipes.contains("tsukumogami:" + Codecs.lowerCase(upgrade)), "no recipe for " + upgrade);
        assertEquals(List.copyOf(BookMachinesFile.machines().machines().keySet()), machines, "machines with a page");
        for (var recipe : recipes) assertTrue(Files.exists(DATA.resolve("recipe/" + recipe.split(":")[1] + ".json")), "there is no recipe " + recipe);
        for (var duet : Duet.values()) {
            assertTrue(lang.has("tsukumogami.duet." + duet.id()) && lang.has("tsukumogami.duet." + duet.id() + ".does"), "no words for " + duet);
        }
        for (var subject : Subject.values()) {
            assertTrue(pages().stream().anyMatch(page -> page instanceof BookPage.Live live && live.subject() == subject), "no page about " + subject);
        }
    }

    /** Only remarks may ask how the book feels. */
    @Test void explanationsDependOnNeitherMoodNorFriendship() {
        FILES.forEach((name, json) -> {
            for (var page : json.getAsJsonArray("pages")) {
                var keys = page.getAsJsonObject().keySet();
                assertFalse(keys.contains("mood") || keys.contains("friendship"), "a page in " + name + " isn't for everybody");
            }
        });
    }

    @Test void everyAdvancementInTheBookExists() {
        for (var chapter : chapters()) {
            chapter.unlockedBy().ifPresent(id -> {
                assertTrue(Files.exists(DATA.resolve("advancement/" + id.split(":")[1] + ".json")), chapter.id() + " waits for " + id);
                assertFalse(chapter.hint().isBlank(), chapter.id() + " doesn't say how to open it");
            });
        }
        for (var step : Step.values()) assertTrue(Files.exists(DATA.resolve("advancement/" + step.id().split(":")[1] + ".json")), "no advancement for " + step);
    }

    @Test void missingPageIsSkippedAndLogged() {
        var json = JsonParser.parseString("""
                {"order": 1, "title": "Test", "icon": "minecraft:book", "pages": [
                  {"type": "text", "text": "good"}, {"type": "text"}, {"type": "nonsense"}, {"type": "live", "about": "nothing"}, {"type": "text", "text": "also good"}]}""");
        assertEquals(List.of("good", "also good"), read("test", json).pages().stream().map(page -> ((BookPage.Text) page).text()).toList());
    }

    /** There's room for six short lines beside its eye. */
    @Test void remarksFitOnThePage() {
        for (var page : pages()) {
            for (var remark : page.remarks()) assertTrue(remark.text().length() <= 80, remark.text());
        }
    }

    @Test void remarksKeepItsSecret() {
        for (var page : pages()) {
            for (var stage : List.of(Friendship.STRANGER, Friendship.TOLERATED)) {
                for (var mood : MoodLevel.values()) {
                    for (int number = 0; number < 5; number++) {
                        assertFalse(page.remark(mood, stage, number).orElse("").contains(OwnBook.REAL_NAME), "it says its name to a " + stage);
                    }
                }
            }
        }
    }
}

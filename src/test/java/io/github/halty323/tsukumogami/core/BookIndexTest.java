package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.halty323.tsukumogami.core.BookPage.Remark;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BookIndexTest {
    private static final BookPage PAGE = new BookPage.Text(Optional.empty(), "Text.", Optional.empty(), Optional.empty(), List.of());

    private static Chapter chapter(String id, int order, Optional<String> unlockedBy) {
        return new Chapter(id, order, "Title of " + id, "minecraft:book", unlockedBy, "Hint.", List.of(PAGE));
    }

    private static final BookIndex INDEX = new BookIndex(List.of(chapter("later", 2, Optional.of("tsukumogami:gear")),
            chapter("first", 1, Optional.empty())));

    @Test void lockedChapterShowsOnlyTitleAndHint() {
        var shown = INDEX.visible(Set.of());
        assertEquals(List.of("first", "later"), shown.stream().map(one -> one.chapter().id()).toList());
        assertEquals(List.of(PAGE), shown.get(0).pages());
        assertEquals(List.of(), shown.get(1).pages());
        assertEquals("Hint.", shown.get(1).chapter().hint());
        assertEquals(List.of(PAGE), INDEX.visible(Set.of("tsukumogami:gear")).get(1).pages());
    }

    @Test void oneStepOpensItsChapters() {
        assertEquals(List.of("later"), INDEX.openedBy("tsukumogami:gear").stream().map(Chapter::id).toList());
        assertEquals(List.of(), INDEX.openedBy("tsukumogami:book"));
    }

    @Test void theBestRemarkWins() {
        var page = new BookPage.Text(Optional.empty(), "Text.", Optional.empty(), Optional.empty(), List.of(
                new Remark("always", List.of(), List.of()),
                new Remark("angry", List.of(MoodLevel.FURIOUS), List.of()),
                new Remark("friend", List.of(), List.of(Friendship.FRIEND)),
                new Remark("another friend", List.of(), List.of(Friendship.FRIEND))));
        assertEquals(Optional.of("always"), page.remark(MoodLevel.CALM, Friendship.STRANGER, 7));
        assertEquals(Optional.of("angry"), page.remark(MoodLevel.FURIOUS, Friendship.STRANGER, 7));
        assertEquals(Optional.of("friend"), page.remark(MoodLevel.CALM, Friendship.FRIEND, 0));
        assertEquals(Optional.of("another friend"), page.remark(MoodLevel.CALM, Friendship.FRIEND, 1));
        assertEquals(Optional.empty(), PAGE.remark(MoodLevel.CALM, Friendship.STRANGER, 0));
    }

    @Test void onlyTheTwelveStepsCount() {
        assertEquals(13, Step.values().length);
        assertEquals(2, Step.count(Set.of("tsukumogami:book", "tsukumogami:legendary", "tsukumogami:recipes/tofu", "minecraft:story/root")));
    }

    private static Spirit spirit(int number, long lastCarried) {
        return new Spirit(new UUID(0, number), SpiritKind.BROOM, "Test", Temperament.PATIENT, Quirk.HATES_RAIN, 0, lastCarried, List.of(), Look.EMPTY, 0, 0);
    }

    @Test void albumKeepsTheOrderAndTheNewestLook() {
        var album = Album.EMPTY.with(spirit(1, 5), BodyType.BROOM).with(spirit(2, 6), BodyType.BROOM).with(spirit(1, 7).withMood(50), BodyType.AXE);
        assertEquals(List.of(new UUID(0, 1), new UUID(0, 2)), album.portraits().stream().map(one -> one.spirit().id()).toList());
        assertEquals(50, album.portraits().getFirst().spirit().mood());
        assertEquals(BodyType.AXE, album.portraits().getFirst().body());
    }

    @Test void albumForgetsWhoWasGoneForLongest() {
        var album = Album.EMPTY;
        for (int i = 0; i < Album.MOST; i++) album = album.with(spirit(i, i == 40 ? 1 : 100 + i), BodyType.BROOM);
        album = album.with(spirit(1_000, 0), BodyType.BROOM);
        assertEquals(Album.MOST, album.portraits().size());
        assertTrue(album.of(new UUID(0, 40)).isEmpty());
        assertTrue(album.of(new UUID(0, 1_000)).isPresent());
    }

    @Test void portraitsKeepOnlyTheNewestMemories() {
        var spirit = spirit(1, 1);
        for (int i = 0; i < 9; i++) spirit = spirit.remember(new Memory(MemoryType.LONG_TRIP, "trip " + i, i));
        var memories = Album.EMPTY.with(spirit, BodyType.BROOM).portraits().getFirst().spirit().memories();
        assertEquals(List.of("trip 6", "trip 7", "trip 8"), memories.stream().map(Memory::detail).toList());
    }
}

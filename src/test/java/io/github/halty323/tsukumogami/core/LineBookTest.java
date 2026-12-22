package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.LineUse.*;
import static io.github.halty323.tsukumogami.core.Spirits.spirit;
import static java.util.Optional.empty;
import static java.util.Optional.of;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class LineBookTest {
    private final Random rng = new Random(1);

    private static LineBook book(Line... lines) {
        return new LineBook(List.of(lines), List.of());
    }

    private static Line plain(LineUse use, String text) {
        return new Line(use, text, empty(), empty(), empty());
    }

    private static final Line DEATH_LINE = new Line(CRYPTIC, "I still hear you falling at {place}.",
            empty(), empty(), of(MemoryType.PLAYER_DEATH));

    @Test void fillsPlaceFromNewestMatchingMemory() {
        var s = spirit()
                .remember(new Memory(MemoryType.PLAYER_DEATH, "the swamp", 4))
                .remember(new Memory(MemoryType.PLAYER_DEATH, "the ravine", 5))
                .remember(new Memory(MemoryType.LONG_TRIP, "the coast", 6));
        assertEquals(of("I still hear you falling at the ravine."), book(DEATH_LINE).pick(CRYPTIC, s, rng));
    }

    @Test void neverPicksALineItCannotFill() {
        assertEquals(empty(), book(DEATH_LINE).pick(CRYPTIC, spirit(), rng));
    }

    @Test void neverShowsPlaceFromALineThatForgotToNameItsMemory() {
        assertEquals(empty(), book(plain(CRYPTIC, "Remember {place}?")).pick(CRYPTIC, spirit(), rng));
    }

    @Test void neverPicksAnotherTemperamentsLine() {
        var line = new Line(CHATTER, "Admire me.", of(Temperament.VAIN), empty(), empty());
        assertEquals(empty(), book(line).pick(CHATTER, spirit(), rng));
    }

    @Test void neverPicksAnotherQuirksLine() {
        var line = new Line(CHATTER, "Chickens!", empty(), of(Quirk.LOVES_CHICKENS), empty());
        assertEquals(empty(), book(line).pick(CHATTER, spirit(), rng));
    }

    @Test void picksOnlyTheRequestedUse() {
        var book = book(plain(WAKE, "wake"), plain(PRANK, "prank"));
        for (int i = 0; i < 50; i++) assertEquals(of("prank"), book.pick(PRANK, spirit(), rng));
    }

    @Test void conversationMatchesWhoeverSpeaksFirst() {
        var talk = new Conversation(SpiritKind.LANTERN, SpiritKind.BROOM, List.of("a", "b"));
        var book = new LineBook(List.of(), List.of(talk));
        var lantern = spirit(SpiritKind.LANTERN);
        var broom = spirit(SpiritKind.BROOM);
        assertEquals(of(talk), book.conversation(lantern, broom, rng));
        assertEquals(Optional.<Conversation>empty(), book.conversation(broom, lantern, rng));
    }
}

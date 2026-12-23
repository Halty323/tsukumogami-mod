package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.LineUse.*;
import static io.github.halty323.tsukumogami.core.Spirits.spirit;
import static java.util.Optional.empty;
import static java.util.Optional.of;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LineBookTest {
    private final Random rng = new Random(1);

    private static LineBook book(Line... lines) {
        return new LineBook(List.of(lines), List.of());
    }

    private static Line plain(LineUse use, String text) {
        return new Line(use, text, empty(), empty(), empty(), empty(), List.of());
    }

    private static final Line DEATH_LINE = new Line(CRYPTIC, "I still hear you falling at {place}.",
            empty(), empty(), of(MemoryType.PLAYER_DEATH), empty(), List.of());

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
        var line = new Line(CHATTER, "Admire me.", of(Temperament.VAIN), empty(), empty(), empty(), List.of());
        assertEquals(empty(), book(line).pick(CHATTER, spirit(), rng));
    }

    @Test void neverPicksAnotherQuirksLine() {
        var line = new Line(CHATTER, "Chickens!", empty(), of(Quirk.LOVES_CHICKENS), empty(), empty(), List.of());
        assertEquals(empty(), book(line).pick(CHATTER, spirit(), rng));
    }

    @Test void picksOnlyTheRequestedUse() {
        var book = book(plain(WAKE, "wake"), plain(PRANK, "prank"));
        for (int i = 0; i < 50; i++) assertEquals(of("prank"), book.pick(PRANK, spirit(), rng));
    }

    @Test void fillsTheDaysOfNeglect() {
        var line = new Line(GRUDGE, "{days} days!", empty(), empty(), of(MemoryType.NEGLECTED), empty(), List.of());
        var s = spirit().remember(new Memory(MemoryType.NEGLECTED, "4", 9));
        assertEquals(of("4 days!"), book(line).pick(GRUDGE, s, rng));
    }

    @Test void complainsAboutTheNewestGrudge() {
        var worn = new Line(GRUDGE, "worn", empty(), empty(), of(MemoryType.WORN_OUT), empty(), List.of());
        var left = new Line(GRUDGE, "left", empty(), empty(), of(MemoryType.NEGLECTED), empty(), List.of());
        var book = book(plain(GRUDGE, "nothing special"), worn, left);
        var s = spirit().remember(new Memory(MemoryType.NEGLECTED, "4", 1));
        assertEquals(of("nothing special"), book.grudge(spirit(), rng));
        assertEquals(of("left"), book.grudge(s, rng));
        assertEquals(of("worn"), book.grudge(s.remember(new Memory(MemoryType.WORN_OUT, "the swamp", 2))
                .remember(new Memory(MemoryType.LONG_TRIP, "the coast", 3)), rng));
    }

    private static Actor actor(BodyType body, boolean worn) {
        return new Actor(spirit(), body, worn);
    }

    private static Conversation between(BodyType... bodies) {
        var roles = Arrays.stream(bodies).map(body -> new Role(empty(), of(body))).toList();
        return new Conversation(roles, List.of(new Said(0, "a"), new Said(1, "b")), List.of());
    }

    @Test void onlyConversationsThatCanBeCastArePicked() {
        var helmetAndBoots = between(BodyType.HELMET, BodyType.BOOTS);
        var book = new LineBook(List.of(), List.of(helmetAndBoots, between(BodyType.SWORD, BodyType.PICKAXE)));
        var actors = List.of(actor(BodyType.BOOTS, true), actor(BodyType.HELMET, true));
        for (int i = 0; i < 20; i++) {
            var cast = book.conversation(actors, Bonds.NONE, rng).orElseThrow();
            assertEquals(helmetAndBoots, cast.conversation());
            assertEquals(List.of(BodyType.HELMET, BodyType.BOOTS), cast.actors().stream().map(Actor::body).toList());
        }
        assertEquals(empty(), book.conversation(actors.subList(0, 1), Bonds.NONE, rng));
    }

    private static final LineBook SUIT_BOOK = new LineBook(List.of(), List.of(
            between(BodyType.HELMET, BodyType.BOOTS),
            between(BodyType.HELMET, BodyType.CHESTPLATE, BodyType.BOOTS),
            between(BodyType.HELMET, BodyType.CHESTPLATE, BodyType.LEGGINGS, BodyType.BOOTS)));

    @Test void fullSuitPrefersAGroupArgument() {
        var suit = List.of(actor(BodyType.HELMET, true), actor(BodyType.CHESTPLATE, true), actor(BodyType.LEGGINGS, true),
                actor(BodyType.BOOTS, true));
        for (int i = 0; i < 100; i++) assertTrue(SUIT_BOOK.conversation(suit, Bonds.NONE, rng).orElseThrow().actors().size() >= 3);
    }

    @Test void aSuitInTheInventoryIsNotPreferred() {
        var suit = List.of(actor(BodyType.HELMET, false), actor(BodyType.CHESTPLATE, false), actor(BodyType.LEGGINGS, false),
                actor(BodyType.BOOTS, false));
        var sizes = new HashSet<Integer>();
        for (int i = 0; i < 100; i++) sizes.add(SUIT_BOOK.conversation(suit, Bonds.NONE, rng).orElseThrow().actors().size());
        assertEquals(Set.of(2, 3, 4), sizes);
    }

    @Test void aConversationNeedsARoleForEveryLine() {
        assertThrows(IllegalArgumentException.class, () -> new Conversation(List.of(Role.ANYONE), List.of(new Said(1, "?")), List.of()));
    }

    @Test void wishesAreSaidInTheRightWords() {
        var any = new Line(LineUse.WISH, "guess", empty(), empty(), empty(), empty(), List.of());
        var hot = new Line(LineUse.WISH, "burn", empty(), empty(), empty(), of(Wishes.Warmth.HOT), List.of());
        var spirit = Spirits.spirit(SpiritKind.LANTERN);
        for (int i = 0; i < 20; i++) {
            assertEquals(of("burn"), book(any, hot).wish(spirit, Wishes.Warmth.HOT, new Random(i)));
            assertEquals(of("guess"), book(any, hot).wish(spirit, Wishes.Warmth.COLD, new Random(i)));
        }
    }

    @Test void someWordsAreOnlyForStrangers() {
        var rude = new Line(CHATTER, "You there.", empty(), empty(), empty(), empty(), List.of(Friendship.STRANGER, Friendship.TOLERATED));
        var teasing = new Conversation(List.of(Role.ANYONE), List.of(new Said(0, "Ask its name!")), List.of(Friendship.STRANGER));
        var book = new LineBook(List.of(rude, plain(CHATTER, "Rain.")), List.of(teasing));
        assertEquals(List.of("You there.", "Rain."), book.at(Friendship.TOLERATED).all(CHATTER, spirit()));
        assertEquals(List.of("Rain."), book.at(Friendship.COMPANION).all(CHATTER, spirit()));
        assertEquals(1, book.at(Friendship.STRANGER).conversations().size());
        assertEquals(0, book.at(Friendship.TOLERATED).conversations().size());
    }
}

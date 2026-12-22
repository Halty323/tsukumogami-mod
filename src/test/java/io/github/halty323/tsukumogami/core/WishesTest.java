package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WishesTest {
    private static UUID id(Random rng) {
        return new UUID(rng.nextLong(), rng.nextLong());
    }

    @Test void sameSpiritSameWishes() {
        var rng = new Random(1);
        for (int i = 0; i < 100; i++) {
            var id = id(rng);
            assertEquals(Wishes.of(id), Wishes.of(id));
        }
    }

    /** Players write down what their spirits want, so an update must not change it. */
    @Test void wishesStayTheSameInEveryVersion() {
        assertEquals(EXPECTED, Wishes.of(new UUID(1, 2)));
    }

    private static final Wishes EXPECTED = new Wishes(Wishes.Warmth.COLD, Wishes.Company.BOOKS, Wishes.Metal.COPPER, Wishes.Metal.GOLD);

    @Test void neverLovesWhatItHates() {
        var rng = new Random(2);
        for (int i = 0; i < 10_000; i++) {
            var wishes = Wishes.of(id(rng));
            assertNotEquals(wishes.loves(), wishes.hates());
        }
    }

    @Test void allCombinationsHappen() {
        var rng = new Random(3);
        var seen = new HashSet<Wishes>();
        for (int i = 0; i < 2_000; i++) seen.add(Wishes.of(id(rng)));
        assertEquals(2 * 3 * 3 * 2, seen.size());
    }

    @Test void firstThreeOfferingsTeachAWishEach() {
        var spirit = Spirits.spirit(SpiritKind.LANTERN);
        for (int known = 1; known <= 3; known++) {
            spirit = Wishes.afterOffering(spirit, 0).orElseThrow();
            assertEquals(known, spirit.wishesKnown());
            assertEquals(0, spirit.mood());
        }
    }

    @Test void laterOfferingsCheerUpOncePerDay() {
        var spirit = Spirits.spirit(SpiritKind.LANTERN).withWishesKnown(3);
        long now = 100_000;
        var fed = Wishes.afterOffering(spirit, now).orElseThrow();
        assertEquals(5, fed.mood());
        assertTrue(Wishes.afterOffering(fed, now + 23_999).isEmpty());
        assertEquals(10, Wishes.afterOffering(fed, now + 24_000).orElseThrow().mood());
    }

    @Test void clockOfAnotherWorldDoesNotBlockOfferings() {
        var spirit = Spirits.spirit(SpiritKind.LANTERN).withWishesKnown(3);
        var fed = Wishes.afterOffering(spirit, 900_000).orElseThrow();
        assertTrue(Wishes.afterOffering(fed, 100).isPresent());
    }

    @Test void feelsStronglyAboutTwoMetals() {
        var spirit = Spirits.spirit(SpiritKind.LANTERN);
        var wishes = Wishes.of(spirit.id());
        assertEquals(10, Mood.afterNewMetal(spirit, Codes.name(wishes.loves())).mood());
        assertEquals(-15, Mood.afterNewMetal(spirit, Codes.name(wishes.hates())).mood());
        assertEquals(0, Mood.afterNewMetal(spirit, "diamond").mood());
    }

    private static final class Codes {
        static String name(Enum<?> value) {
            return value.name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}

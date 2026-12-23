package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.BondStage.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BondTest {
    private final Random rng = new Random(1);

    private static Spirit spirit(int number, Temperament temperament) {
        return new Spirit(new UUID(number, number * 7919L), SpiritKind.LANTERN, "Test " + number, temperament, Quirk.HATES_RAIN, 0, 0, List.of(),
                Look.EMPTY, 0, 0);
    }

    private Spirit anybody() {
        return new Spirit(new UUID(rng.nextLong(), rng.nextLong()), SpiritKind.BROOM, "Test", Temperament.values()[rng.nextInt(4)], Quirk.HATES_RAIN,
                0, 0, List.of(), Look.EMPTY, 0, 0);
    }

    /** Two spirits that are made for rivalry, or not. */
    private List<Spirit> two(boolean rivals) {
        while (true) {
            var two = List.of(anybody(), anybody());
            if (Rivalry.between(two.get(0), two.get(1)) == rivals) return two;
        }
    }

    @Test void stagesStartAt30And90And300() {
        assertEquals(List.of(STRANGERS, ACQUAINTED, ACQUAINTED, FRIENDS, FRIENDS, INSEPARABLE),
                List.of(29, 30, 89, 90, 299, 300).stream().map(minutes -> BondStage.of(minutes, false)).toList());
        assertEquals(List.of(STRANGERS, RIVALS, RIVALS), List.of(29, 30, 300).stream().map(minutes -> BondStage.of(minutes, true)).toList());
    }

    @Test void pairHasNoOrder() {
        var two = two(false);
        var bonds = Bonds.NONE.after(two.get(0), two.get(1), 20).after(two.get(1), two.get(0), 15);
        assertEquals(1, bonds.all().size());
        assertEquals(35, bonds.minutes(two.get(0).id(), two.get(1).id()));
        assertEquals(35, bonds.minutes(two.get(1).id(), two.get(0).id()));
        assertEquals(ACQUAINTED, bonds.stage(two.get(1).id(), two.get(0).id()));
    }

    @Test void weakestBondIsForgottenFirst() {
        var bonds = Bonds.NONE;
        for (int i = 0; i < Bonds.MOST; i++) bonds = bonds.after(spirit(i, Temperament.PATIENT), spirit(i + 1, Temperament.PATIENT), i == 5 ? 1 : 10);
        bonds = bonds.after(spirit(900, Temperament.PATIENT), spirit(901, Temperament.PATIENT), 1);
        assertEquals(Bonds.MOST, bonds.all().size());
        assertEquals(0, bonds.minutes(spirit(5, Temperament.PATIENT).id(), spirit(6, Temperament.PATIENT).id()));
        assertEquals(1, bonds.minutes(spirit(900, Temperament.PATIENT).id(), spirit(901, Temperament.PATIENT).id()));
    }

    @Test void rivalryIsTheSameInBothOrders() {
        for (int i = 0; i < 1_000; i++) {
            var one = anybody();
            var other = anybody();
            assertEquals(Rivalry.between(one, other), Rivalry.between(other, one));
        }
    }

    @Test void aboutOneInSixPairsAreRivals() {
        int rivals = 0;
        for (int i = 0; i < 10_000; i++) if (Rivalry.between(anybody(), anybody())) rivals++;
        assertTrue(rivals >= 1_600 && rivals <= 2_000, rivals + " of 10,000");
    }

    @Test void rivalsNeverBecomeFriends() {
        var two = two(true);
        var bonds = Bonds.NONE;
        for (int i = 0; i < 1_000; i++) {
            bonds = bonds.after(two.get(0), two.get(1), 1);
            assertFalse(bonds.stage(two.get(0).id(), two.get(1).id()).isFriendly());
        }
        assertTrue(bonds.anyRivals());
    }

    // What they say

    private static Actor actor(Spirit spirit) {
        return new Actor(spirit, BodyType.SWORD, false);
    }

    private static Conversation talk(String text, Optional<BondStage> bond, boolean begins, Optional<Duet> duet) {
        return new Conversation(List.of(Role.ANYONE, Role.ANYONE), List.of(new Said(0, text)), List.of(), bond, begins, duet);
    }

    private static final LineBook BOOK = new LineBook(List.of(), List.of(
            talk("hello", Optional.empty(), false, Optional.empty()), talk("insult", Optional.of(RIVALS), false, Optional.empty()),
            talk("secret", Optional.of(FRIENDS), false, Optional.empty()), talk("friends now", Optional.of(FRIENDS), true, Optional.empty()),
            talk("storm!", Optional.empty(), false, Optional.of(Duet.FIRESTORM))));

    private HashSet<String> heard(List<Spirit> two, Bonds bonds) {
        var heard = new HashSet<String>();
        var actors = two.stream().map(BondTest::actor).toList();
        for (int i = 0; i < 100; i++) heard.add(BOOK.conversation(actors, bonds, rng).orElseThrow().conversation().lines().getFirst().text());
        return heard;
    }

    @Test void whatTheyTalkAboutDependsOnTheirBond() {
        var two = two(false);
        assertEquals(new HashSet<>(List.of("hello")), heard(two, Bonds.NONE));
        assertEquals(new HashSet<>(List.of("hello", "secret")), heard(two, Bonds.NONE.after(two.get(0), two.get(1), 300)));
        var rivals = two(true);
        assertEquals(new HashSet<>(List.of("insult")), heard(rivals, Bonds.NONE.after(rivals.get(0), rivals.get(1), 30)));
    }

    @Test void bigMomentsHaveTheirOwnWords() {
        var two = two(false);
        var actors = two.stream().map(BondTest::actor).toList();
        var bonds = Bonds.NONE.after(two.get(0), two.get(1), 90);
        assertEquals("friends now", BOOK.beginning(FRIENDS, actors, bonds, rng).orElseThrow().conversation().lines().getFirst().text());
        assertEquals("storm!", BOOK.duet(Duet.FIRESTORM, actors, bonds, rng).orElseThrow().conversation().lines().getFirst().text());
        assertEquals(Optional.empty(), BOOK.duet(Duet.CHOIR, actors, bonds, rng));
    }

    @Test void friendsTalkTwiceAsOften() {
        var friends = two(false);
        var third = anybody();
        while (Rivalry.between(third, friends.get(0)) || Rivalry.between(third, friends.get(1))) third = anybody();
        var bonds = Bonds.NONE.after(friends.get(0), friends.get(1), 90);
        var book = new LineBook(List.of(), List.of(
                new Conversation(List.of(new Role(Optional.of(SpiritKind.BROOM), Optional.of(BodyType.SWORD)),
                        new Role(Optional.of(SpiritKind.BROOM), Optional.of(BodyType.SWORD))), List.of(new Said(0, "friends")), List.of()),
                new Conversation(List.of(new Role(Optional.empty(), Optional.of(BodyType.HELMET)), Role.ANYONE), List.of(new Said(0, "others")), List.of())));
        var actors = List.of(actor(friends.get(0)), actor(friends.get(1)), new Actor(third, BodyType.HELMET, true));
        int often = 0;
        for (int i = 0; i < 3_000; i++) {
            if (book.conversation(actors, bonds, rng).orElseThrow().conversation().lines().getFirst().text().equals("friends")) often++;
        }
        assertTrue(often > 1_850 && often < 2_150, often + " of 3,000");
    }
}

package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.halty323.tsukumogami.core.Wishes.Company;
import io.github.halty323.tsukumogami.core.Wishes.Metal;
import io.github.halty323.tsukumogami.core.Wishes.Warmth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TransferTest {
    private static final Wishes WISHES = new Wishes(Warmth.HOT, Company.BOOKS, Metal.COPPER, Metal.IRON);
    private static final Surroundings ALL = around(Set.of(Warmth.HOT), Set.of(Company.BOOKS), Set.of(Metal.COPPER));
    private static final Surroundings TWO = around(Set.of(Warmth.HOT), Set.of(Company.BOOKS), Set.of());
    private static final Surroundings ONE = around(Set.of(), Set.of(Company.BOOKS), Set.of());
    private static final Surroundings NONE = around(Set.of(Warmth.COLD), Set.of(Company.WATER), Set.of(Metal.GOLD));

    private static Surroundings around(Set<Warmth> warmth, Set<Company> company, Set<Metal> metals) {
        return new Surroundings(warmth, company, metals);
    }

    /** Remembers "1" to the given number, in this order. */
    private static Spirit spirit(int memories) {
        var spirit = Spirits.spirit().withFace(new Look(Map.of(LookLayer.EYES, new Look.Part("two", 1))));
        for (int i = 1; i <= memories; i++) spirit = spirit.remember(new Memory(MemoryType.LONG_TRIP, "" + i, i));
        return spirit;
    }

    private static List<String> memories(Transfer transfer) {
        return transfer.spirit().memories().stream().map(Memory::detail).toList();
    }

    private static void check(Transfer transfer, int score, int mood, List<String> memories, boolean potato) {
        assertEquals(score, transfer.score());
        assertEquals(mood, transfer.spirit().mood());
        assertEquals(memories, memories(transfer));
        assertEquals(potato, transfer.potato());
    }

    private static final List<String> NINE = List.of("1", "2", "3", "4", "5", "6", "7", "8", "9");

    @Test void threeWishesKeepEverything() {
        check(Transfer.resolve(spirit(9), WISHES, ALL), 3, -10, NINE, false);
    }

    @Test void twoWishesKeepTheNewestTwoThirds() {
        check(Transfer.resolve(spirit(9), WISHES, TWO), 2, -25, List.of("4", "5", "6", "7", "8", "9"), false);
    }

    @Test void oneWishKeepsTheNewestHalf() {
        check(Transfer.resolve(spirit(8), WISHES, ONE), 1, -50, List.of("5", "6", "7", "8"), false);
        assertEquals(List.of("1"), memories(Transfer.resolve(spirit(1), WISHES, ONE)));
    }

    @Test void hatedMetalCostsAPoint() {
        var hated = around(Set.of(Warmth.HOT), Set.of(Company.BOOKS), Set.of(Metal.COPPER, Metal.IRON));
        check(Transfer.resolve(spirit(9), WISHES, hated), 2, -25, List.of("4", "5", "6", "7", "8", "9"), false);
    }

    @Test void nothingRightMeansPotato() {
        check(Transfer.resolve(spirit(9), WISHES, NONE), 0, -60, NINE, true);
    }

    @Test void hatedMetalAloneIsNotWorseThanAPotato() {
        check(Transfer.resolve(spirit(9), WISHES, around(Set.of(), Set.of(), Set.of(Metal.IRON))), -1, -60, NINE, true);
    }

    @Test void moreThanTheSpiritAskedForDoesNoHarm() {
        var everything = around(Set.of(Warmth.values()), Set.of(Company.values()), Set.of(Metal.COPPER, Metal.GOLD));
        assertEquals(3, Transfer.resolve(spirit(0), WISHES, everything).score());
    }

    @Test void faceNameAndQuirkNeverChange() {
        var before = spirit(4);
        for (var surroundings : List.of(ALL, TWO, ONE, NONE)) {
            var after = Transfer.resolve(before, WISHES, surroundings).spirit();
            assertEquals(before.id(), after.id());
            assertEquals(before.kind(), after.kind());
            assertEquals(before.name(), after.name());
            assertEquals(before.temperament(), after.temperament());
            assertEquals(before.quirk(), after.quirk());
            assertEquals(before.face(), after.face());
        }
    }
}

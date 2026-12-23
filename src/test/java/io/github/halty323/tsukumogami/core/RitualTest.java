package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Stream;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RitualTest {
    private static final String OVERWORLD = "minecraft:overworld";
    private static final Place HERE = new Place(OVERWORLD, 1, 2, 3);
    private static final Predicate<String> ALL_EXIST = dimension -> true;

    private static Spirit spirit(UUID id, Memory... memories) {
        var test = Spirits.spirit();
        return new Spirit(id, test.kind(), test.name(), test.temperament(), test.quirk(), 0, 0, List.of(memories), Look.EMPTY, 0, 0);
    }

    private static UUID id(Random rng) {
        return new UUID(rng.nextLong(), rng.nextLong());
    }

    private static Memory memory(MemoryType type, String dimension, int x) {
        return new Memory(type, "Plains", 0, Optional.of(new Place(dimension, x, 64, 0)));
    }

    private static Ritual.Remembered remembered(Spirit spirit, Predicate<String> dimensionExists) {
        return (Ritual.Remembered) Ritual.of(spirit, Rarity.RARE, HERE, dimensionExists);
    }

    @Test void eachStepHasItsRitual() {
        var spirit = Spirits.spirit();
        assertInstanceOf(Ritual.Thanks.class, Ritual.of(spirit, Rarity.COMMON, HERE, ALL_EXIST));
        assertInstanceOf(Ritual.Waterfall.class, Ritual.of(spirit, Rarity.UNCOMMON, HERE, ALL_EXIST));
        assertInstanceOf(Ritual.Remembered.class, Ritual.of(spirit, Rarity.RARE, HERE, ALL_EXIST));
        assertInstanceOf(Ritual.Tales.class, Ritual.of(spirit, Rarity.EPIC, HERE, ALL_EXIST));
    }

    @Test void sameSpiritSameDetails() {
        var rng = new Random(1);
        for (int i = 0; i < 100; i++) {
            var spirit = spirit(id(rng), memory(MemoryType.LONG_TRIP, OVERWORLD, 1), memory(MemoryType.PLAYER_DEATH, OVERWORLD, 2));
            for (var from : List.of(Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC)) {
                assertEquals(Ritual.of(spirit, from, HERE, ALL_EXIST), Ritual.of(spirit, from, HERE, ALL_EXIST));
            }
        }
    }

    @Test void everyDetailHappens() {
        var rng = new Random(2);
        var orders = new HashSet<List<PartSlot>>();
        var waterfalls = new HashSet<Ritual>();
        var candles = new HashSet<Integer>();
        var places = new HashSet<Integer>();
        for (int i = 0; i < 10_000; i++) {
            var spirit = spirit(id(rng), memory(MemoryType.LONG_TRIP, OVERWORLD, 1), memory(MemoryType.PLAYER_DEATH, OVERWORLD, 2),
                    memory(MemoryType.FIRST_DIAMOND, OVERWORLD, 3));
            orders.add(((Ritual.Thanks) Ritual.of(spirit, Rarity.COMMON, HERE, ALL_EXIST)).order());
            waterfalls.add(Ritual.of(spirit, Rarity.UNCOMMON, HERE, ALL_EXIST));
            candles.add(((Ritual.Tales) Ritual.of(spirit, Rarity.EPIC, HERE, ALL_EXIST)).candles());
            places.add(remembered(spirit, ALL_EXIST).place().x());
        }
        assertEquals(6, orders.size());
        assertTrue(orders.stream().allMatch(order -> Set.copyOf(order).equals(Set.of(PartSlot.values()))));
        assertEquals(3 * 3, waterfalls.size());
        assertEquals(Set.of(4, 6, 8), Set.copyOf(waterfalls.stream().map(ritual -> ((Ritual.Waterfall) ritual).height()).toList()));
        assertEquals(Set.copyOf(IntStream.rangeClosed(7, 13).boxed().toList()), candles);
        assertEquals(Set.of(1, 2, 3), places);
    }

    /** Players write the details down, so an update must not change them. */
    @Test void detailsStayTheSameInEveryVersion() {
        var spirit = spirit(new UUID(1, 2));
        assertEquals(EXPECTED, List.of(Ritual.of(spirit, Rarity.COMMON, HERE, ALL_EXIST),
                Ritual.of(spirit, Rarity.UNCOMMON, HERE, ALL_EXIST), Ritual.of(spirit, Rarity.EPIC, HERE, ALL_EXIST)));
    }

    private static final List<Ritual> EXPECTED = List.of(
            new Ritual.Thanks(List.of(PartSlot.MAIN, PartSlot.BINDING, PartSlot.SECOND)),
            new Ritual.Waterfall(Ritual.TimeOfDay.NIGHT, 8), new Ritual.Tales(9));

    @Test void memoriesWithoutAPlaceAreSkipped() {
        var rng = new Random(3);
        for (int i = 0; i < 100; i++) {
            var spirit = spirit(id(rng), new Memory(MemoryType.PLAYER_DEATH, "Desert", 0), memory(MemoryType.LONG_TRIP, OVERWORLD, 7),
                    new Memory(MemoryType.NEGLECTED, "5", 0));
            assertEquals(7, remembered(spirit, ALL_EXIST).place().x());
        }
    }

    @Test void missingDimensionIsSkipped() {
        var rng = new Random(4);
        for (int i = 0; i < 100; i++) {
            var spirit = spirit(id(rng), memory(MemoryType.PLAYER_DEATH, "gone:moon", 1), memory(MemoryType.LONG_TRIP, OVERWORLD, 7));
            assertEquals(7, remembered(spirit, OVERWORLD::equals).place().x());
        }
    }

    /** Otherwise most spirits would only want to go back to the shrine at home. */
    @Test void otherMemoriesComeBeforeEarlierRituals() {
        var rng = new Random(5);
        for (int i = 0; i < 100; i++) {
            var spirit = spirit(id(rng), memory(MemoryType.GREW, OVERWORLD, 1), memory(MemoryType.PLAYER_DEATH, OVERWORLD, 7),
                    memory(MemoryType.GREW, OVERWORLD, 2));
            assertEquals(7, remembered(spirit, ALL_EXIST).place().x());
        }
        assertEquals(1, remembered(spirit(new UUID(1, 2), memory(MemoryType.GREW, OVERWORLD, 1)), ALL_EXIST).place().x());
    }

    @Test void fallsBackToHere() {
        var nothing = remembered(spirit(new UUID(1, 2)), ALL_EXIST);
        assertEquals(new Ritual.Remembered(HERE, Optional.empty()), nothing);
        var onlyGone = spirit(new UUID(1, 2), memory(MemoryType.PLAYER_DEATH, "gone:moon", 1));
        assertEquals(new Ritual.Remembered(HERE, Optional.empty()), remembered(onlyGone, OVERWORLD::equals));
    }

    @Test void distanceIgnoresHeight() {
        var place = new Place(OVERWORLD, 100, -64, 100);
        assertTrue(place.isWithin(16, new Place(OVERWORLD, 116, 300, 100)));
        assertFalse(place.isWithin(16, new Place(OVERWORLD, 117, -64, 100)));
        assertFalse(place.isWithin(16, new Place("minecraft:the_nether", 100, -64, 100)));
    }

    @Test void timesOfDay() {
        assertEquals(List.of(Ritual.TimeOfDay.MORNING), timesAt(0));
        assertEquals(List.of(), timesAt(6_000));
        assertEquals(List.of(Ritual.TimeOfDay.EVENING), timesAt(12_000));
        assertEquals(List.of(Ritual.TimeOfDay.NIGHT), timesAt(18_000));
        assertEquals(List.of(Ritual.TimeOfDay.MORNING), timesAt(23_500));
        assertEquals(List.of(Ritual.TimeOfDay.EVENING), timesAt(5 * 24_000 + 12_000));
    }

    /** The first stars are out, but the sky is still red. Whatever the player calls that is right. */
    @Test void duskIsEveningAndNight() {
        assertEquals(List.of(Ritual.TimeOfDay.EVENING, Ritual.TimeOfDay.NIGHT), timesAt(13_000));
        assertEquals(List.of(Ritual.TimeOfDay.NIGHT), timesAt(14_000));
    }

    private static List<Ritual.TimeOfDay> timesAt(long dayTime) {
        return Stream.of(Ritual.TimeOfDay.values()).filter(time -> time.includes(dayTime)).toList();
    }

    @Test void growthKeepsTheChosenRitualUntilTheNextStep() {
        var ritual = new Ritual.Tales(9);
        var growth = new Growth(Rarity.EPIC, 0).withRitual(ritual).afterUse(5);
        assertEquals(Optional.of(ritual), growth.ritual());
        assertEquals(new Growth(Rarity.LEGENDARY, 0), growth.afterRitual());
        assertEquals(new Growth(Rarity.EPIC, 5), growth.withoutRitual());
    }
}

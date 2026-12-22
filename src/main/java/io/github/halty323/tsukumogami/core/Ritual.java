package io.github.halty323.tsukumogami.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Predicate;

/** What a spirit asks for before its gear takes the next step. The step decides the kind, and the spirit the details. */
public sealed interface Ritual {
    enum TimeOfDay {
        MORNING, EVENING, NIGHT;

        /** Morning is until 11 o'clock, evening from 4 to 8, and night until 5. Empty around noon. */
        public static Optional<TimeOfDay> at(long dayTime) {
            long time = Math.floorMod(dayTime, Mood.TICKS_PER_DAY);
            if (time < 5_000) return Optional.of(MORNING);
            if (time < 10_000) return Optional.empty();
            if (time < 14_000) return Optional.of(EVENING);
            return time < 23_000 ? Optional.of(NIGHT) : Optional.of(MORNING);
        }
    }

    /** Lay the materials the item is made of to rest in tofu, in this order. */
    record Thanks(List<PartSlot> order) implements Ritual {
        public Thanks {
            order = List.copyOf(order);
        }
    }

    /** @param height how many blocks the water has to fall */
    record Waterfall(TimeOfDay time, int height) implements Ritual {}

    /** @param memory what happened there. Empty when it's just where the fortune was drawn. */
    record Remembered(Place place, Optional<Memory> memory) implements Ritual {}

    record Tales(int candles) implements Ritual {}

    int LOWEST_WATERFALL = 4;
    int FEWEST_CANDLES = 7;
    int MOST_CANDLES = 13;

    /**
     * Always the same for the same spirit with the same memories, in every version of the mod.
     *
     * @param here where to go when the spirit remembers no place
     */
    static Ritual of(Spirit spirit, Rarity from, Place here, Predicate<String> dimensionExists) {
        var rng = new Random(spirit.id().getMostSignificantBits() * 31 + spirit.id().getLeastSignificantBits() + from.ordinal() + 1);
        return switch (from) {
            case COMMON -> {
                var order = new ArrayList<>(List.of(PartSlot.values()));
                Collections.shuffle(order, rng);
                yield new Thanks(order);
            }
            case UNCOMMON -> new Waterfall(TimeOfDay.values()[rng.nextInt(3)], LOWEST_WATERFALL + 2 * rng.nextInt(3));
            case RARE -> remembered(spirit, here, dimensionExists, rng);
            case EPIC -> new Tales(FEWEST_CANDLES + rng.nextInt(MOST_CANDLES - FEWEST_CANDLES + 1));
            case LEGENDARY -> throw new IllegalArgumentException("Nothing comes after legendary");
        };
    }

    private static Remembered remembered(Spirit spirit, Place here, Predicate<String> dimensionExists, Random rng) {
        var possible = spirit.memories().stream()
                .filter(memory -> memory.place().filter(place -> dimensionExists.test(place.dimension())).isPresent()).toList();
        // An earlier ritual was probably held at home. Anything else makes a better journey.
        var journeys = possible.stream().filter(memory -> memory.type() != MemoryType.GREW).toList();
        if (!journeys.isEmpty()) possible = journeys;
        if (possible.isEmpty()) return new Remembered(here, Optional.empty());
        var chosen = possible.get(rng.nextInt(possible.size()));
        return new Remembered(chosen.place().orElseThrow(), Optional.of(chosen));
    }
}

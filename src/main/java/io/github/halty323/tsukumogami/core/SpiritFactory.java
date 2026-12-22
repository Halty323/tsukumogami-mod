package io.github.halty323.tsukumogami.core;

import java.util.List;
import java.util.UUID;
import java.util.random.RandomGenerator;

public final class SpiritFactory {
    private SpiritFactory() {}

    /** The new spirit has no face yet. */
    public static Spirit create(SpiritKind kind, long gameTime, RandomGenerator rng) {
        var id = new UUID(rng.nextLong(), rng.nextLong());
        // Names are lore, so real ones come from Nikita.
        var name = "PLACEHOLDER " + (1 + rng.nextInt(999));
        return new Spirit(id, kind, name, pick(Temperament.values(), rng), pick(Quirk.values(), rng),
                0, gameTime, List.of(), Look.EMPTY, 0, Spirit.NEVER);
    }

    private static <T> T pick(T[] values, RandomGenerator rng) {
        return values[rng.nextInt(values.length)];
    }
}

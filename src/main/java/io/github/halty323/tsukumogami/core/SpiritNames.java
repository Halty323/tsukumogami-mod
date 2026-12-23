package io.github.halty323.tsukumogami.core;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.random.RandomGenerator;

/** The names that a new spirit can get, for each kind. */
public record SpiritNames(Map<SpiritKind, List<String>> names) {
    /** Up to version 0.6.0, spirits were called "PLACEHOLDER 119". */
    private static final String WITHOUT_A_NAME = "PLACEHOLDER";

    public SpiritNames {
        names = Map.copyOf(names);
        names.forEach((kind, choices) -> {
            if (choices.isEmpty()) throw new IllegalArgumentException("No names for " + kind);
        });
    }

    public String random(SpiritKind kind, RandomGenerator rng) {
        var choices = names.get(kind);
        return choices.get(rng.nextInt(choices.size()));
    }

    public static boolean hasNoName(Spirit spirit) {
        return isMissing(spirit.name());
    }

    public static boolean isMissing(String name) {
        return name.startsWith(WITHOUT_A_NAME);
    }

    /** Always the same for the same spirit, so that a copy of its item gets the same name. */
    public String nameFor(SpiritKind kind, UUID spirit) {
        var choices = names.get(kind);
        return choices.get(Math.floorMod(spirit.hashCode(), choices.size()));
    }
}

package io.github.halty323.tsukumogami.core;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** Which two spirits wait in a ruin. They're never the same. */
public final class RelicPair {
    /** Lanterns and brooms are the ones that players usually meet first. */
    private static final int COMMON = 3;
    private static final int OTHER = 1;

    private RelicPair() {}

    public static List<SpiritKind> pick(RandomGenerator rng) {
        var left = new ArrayList<>(SpiritKind.relics());
        var first = pickOne(left, rng);
        left.remove(first);
        return List.of(first, pickOne(left, rng));
    }

    private static SpiritKind pickOne(List<SpiritKind> kinds, RandomGenerator rng) {
        int at = rng.nextInt(kinds.stream().mapToInt(RelicPair::weight).sum());
        for (var kind : kinds) {
            at -= weight(kind);
            if (at < 0) return kind;
        }
        throw new AssertionError("The weights don't add up");
    }

    private static int weight(SpiritKind kind) {
        return kind == SpiritKind.LANTERN || kind == SpiritKind.BROOM ? COMMON : OTHER;
    }
}

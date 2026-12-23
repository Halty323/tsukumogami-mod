package io.github.halty323.tsukumogami.core;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** All that can be found, in order. */
public record Writings(List<Writing> all) {
    public static final Writings NONE = new Writings(List.of());

    public Writings {
        all = all.stream().sorted(Comparator.comparingInt(Writing::order).thenComparing(Writing::id)).toList();
    }

    /** What a torn page turns out to be: the first one that this player doesn't have yet. */
    public Optional<Writing> next(Collection<String> known) {
        return all.stream().filter(writing -> !known.contains(writing.id())).findFirst();
    }

    /** Leaves out what a data pack has removed. */
    public List<Writing> known(Collection<String> known) {
        return all.stream().filter(writing -> known.contains(writing.id())).toList();
    }
}

package io.github.halty323.tsukumogami.core.machine;

import java.util.List;

/**
 * One part of the sentence on a plaque. Every part is chosen from a list in {@link Parts}, so a new one needs a class and a line
 * there, and nothing else.
 *
 * @param <P> what kind of part it is
 */
public interface Part<P extends Part<P>> {
    String id();

    /** What the player can fill in. */
    default List<Field> fields() {
        return List.of();
    }

    /** @param fields as many as {@link #fields()}, and of the same kinds */
    @SuppressWarnings("unchecked")
    default P with(List<Field> fields) {
        return (P) this;
    }
}

package io.github.halty323.tsukumogami.core.machine;

import java.util.List;

/**
 * Everything that a spirit looks after.
 *
 * @param plaques the first one counts most
 */
public record Room(List<Plaque> plaques, List<ChestView> chests, List<Lying> lying) {
    /** Something on the ground. */
    public record Lying(int id, ItemKey item, int count) {}
}

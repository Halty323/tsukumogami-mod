package io.github.halty323.tsukumogami.core;

import java.util.UUID;

/**
 * Two spirits that a player uses together. It belongs to the player, so it stays when one of the two is given away.
 *
 * @param first   the smaller id, because a pair has no order
 * @param minutes how long, with something extra for what they have been through
 * @param rivals  whether they are made for rivalry. That never changes
 */
public record Bond(UUID first, UUID second, int minutes, boolean rivals) {
    /** Forgets nothing, but doesn't count forever either. */
    private static final int MOST_MINUTES = 100_000;

    public Bond {
        if (first.compareTo(second) > 0) {
            var smaller = second;
            second = first;
            first = smaller;
        }
        minutes = Math.min(minutes, MOST_MINUTES);
    }

    public boolean isBetween(UUID one, UUID other) {
        return first.equals(one) && second.equals(other) || first.equals(other) && second.equals(one);
    }

    public BondStage stage() {
        return BondStage.of(minutes, rivals);
    }

    Bond after(int more) {
        return new Bond(first, second, minutes + more, rivals);
    }
}

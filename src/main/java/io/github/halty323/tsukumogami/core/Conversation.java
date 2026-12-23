package io.github.halty323.tsukumogami.core;

import java.util.List;
import java.util.Optional;

/**
 * Some roles, and what they say one after another.
 *
 * @param friendship at which stages between the player and their book it takes place, or empty for all of them
 * @param bond       what the first two have to be to each other, or empty for anybody who isn't a rival
 * @param begins     whether it's only for the moment when they become that
 * @param duet       only for the beginning of this duet
 */
public record Conversation(List<Role> roles, List<Said> lines, List<Friendship> friendship, Optional<BondStage> bond, boolean begins,
                           Optional<Duet> duet) {
    /** A conversation and who plays each of its roles. */
    public record Cast(Conversation conversation, List<Actor> actors) {}

    public Conversation(List<Role> roles, List<Said> lines, List<Friendship> friendship) {
        this(roles, lines, friendship, Optional.empty(), false, Optional.empty());
    }

    public Conversation {
        roles = List.copyOf(roles);
        lines = List.copyOf(lines);
        friendship = List.copyOf(friendship);
        for (var line : lines) {
            if (line.role() < 0 || line.role() >= roles.size()) {
                throw new IllegalArgumentException("There is no role " + line.role() + " for: " + line.text());
            }
        }
    }

    /** Whether it can come up at any time. */
    boolean isSmallTalk() {
        return !begins && duet.isEmpty();
    }

    /** Rivals only insult each other, unless they argue with a whole group. */
    boolean fits(BondStage stage) {
        return switch (bond.orElse(null)) {
            case null -> stage != BondStage.RIVALS || roles.size() > 2;
            case RIVALS -> stage == BondStage.RIVALS;
            case FRIENDS -> stage.isFriendly();
            case INSEPARABLE -> stage == BondStage.INSEPARABLE;
            case STRANGERS, ACQUAINTED -> stage != BondStage.RIVALS && stage.compareTo(bond.get()) >= 0;
        };
    }
}

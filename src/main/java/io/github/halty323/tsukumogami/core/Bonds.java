package io.github.halty323.tsukumogami.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Which of a player's spirits know each other, and how well. */
public record Bonds(List<Bond> all) {
    public static final int MOST = 200;
    public static final Bonds NONE = new Bonds(List.of());

    public Bonds {
        all = List.copyOf(all);
    }

    public Optional<Bond> between(UUID one, UUID other) {
        return all.stream().filter(bond -> bond.isBetween(one, other)).findFirst();
    }

    public BondStage stage(UUID one, UUID other) {
        return between(one, other).map(Bond::stage).orElse(BondStage.STRANGERS);
    }

    public int minutes(UUID one, UUID other) {
        return between(one, other).map(Bond::minutes).orElse(0);
    }

    /** Quicker than to ask for each of them. */
    public boolean anyRivals() {
        return all.stream().anyMatch(bond -> bond.stage() == BondStage.RIVALS);
    }

    /** The two have spent some time together. */
    public Bonds after(Spirit one, Spirit other, int minutes) {
        return with(between(one.id(), other.id()).orElseGet(() -> new Bond(one.id(), other.id(), 0, Rivalry.between(one, other))).after(minutes));
    }

    /** Instead of what was between these two. When there are too many, the weakest bond is forgotten. */
    public Bonds with(Bond bond) {
        var bonds = new ArrayList<>(all);
        bonds.removeIf(old -> old.isBetween(bond.first(), bond.second()));
        bonds.add(bond);
        if (bonds.size() > MOST) {
            bonds.stream().filter(one -> one != bond).min(Comparator.comparingInt(Bond::minutes)).ifPresent(bonds::remove);
        }
        return new Bonds(bonds);
    }
}

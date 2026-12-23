package io.github.halty323.tsukumogami.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** The upgrades in a piece of gear, in the order they were installed. */
public record Installed(List<Upgrade> sockets) {
    public static final Installed NOTHING = new Installed(List.of());

    public Installed {
        sockets = List.copyOf(sockets);
    }

    /** @return 0 when it isn't installed */
    public int level(Upgrade upgrade) {
        return Math.min(Collections.frequency(sockets, upgrade), upgrade.maxLevel());
    }

    /** @return empty when it doesn't fit, can't get stronger, or no socket is free */
    public Optional<Installed> add(Upgrade upgrade, BodyType body, Rarity rarity) {
        if (!upgrade.fits(body) || level(upgrade) == upgrade.maxLevel() || sockets.size() >= rarity.sockets()) return Optional.empty();
        var more = new ArrayList<>(sockets);
        more.add(upgrade);
        return Optional.of(new Installed(more));
    }

    public Installed remove(int socket) {
        var fewer = new ArrayList<>(sockets);
        fewer.remove(socket);
        return new Installed(fewer);
    }
}

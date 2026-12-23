package io.github.halty323.tsukumogami.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Every spirit that the player has carried, in the order in which they met. It stays here after it's given away.
 *
 * @param moustache whose portrait somebody has improved
 */
public record Album(List<Portrait> portraits, Optional<UUID> moustache) {
    public static final int MOST = 100;
    public static final int MEMORIES = 3;
    public static final Album EMPTY = new Album(List.of(), Optional.empty());

    /**
     * What the spirit was like when the player last carried it.
     *
     * @param spirit with only its newest memories
     */
    public record Portrait(Spirit spirit, BodyType body) {
        public Portrait {
            spirit = spirit.withNewestMemories(MEMORIES);
        }
    }

    public Album {
        portraits = List.copyOf(portraits);
    }

    public Optional<Portrait> of(UUID spirit) {
        return portraits.stream().filter(portrait -> portrait.spirit().id().equals(spirit)).findFirst();
    }

    /** When the album is full, the one that hasn't been carried for longest is forgotten. */
    public Album with(Spirit spirit, BodyType body) {
        var newest = new Portrait(spirit, body);
        var all = new ArrayList<>(portraits);
        var old = of(spirit.id());
        if (old.isPresent()) {
            all.set(all.indexOf(old.get()), newest);
        } else {
            all.add(newest);
        }
        if (all.size() > MOST) {
            all.stream().filter(portrait -> portrait != newest)
                    .min(Comparator.comparingLong(portrait -> portrait.spirit().lastCarried())).ifPresent(all::remove);
        }
        return new Album(all, moustache);
    }

    public Album withMoustache(Optional<UUID> spirit) {
        return new Album(portraits, spirit);
    }
}

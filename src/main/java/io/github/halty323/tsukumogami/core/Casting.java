package io.github.halty323.tsukumogami.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.random.RandomGenerator;

/** Finds a spirit for every role in a conversation. */
public final class Casting {
    private Casting() {}

    /** Each spirit plays one role at most. When several casts are possible, chance decides. */
    public static Optional<List<Actor>> cast(List<Role> roles, List<Actor> actors, RandomGenerator rng) {
        var free = new ArrayList<>(actors);
        Collections.shuffle(free, Random.from(rng));
        var cast = new ArrayList<Actor>();
        return fill(roles, free, cast) ? Optional.of(List.copyOf(cast)) : Optional.empty();
    }

    /** Tries everyone for the next role, and takes a choice back when the later roles can't be filled then. */
    private static boolean fill(List<Role> roles, List<Actor> free, List<Actor> cast) {
        if (cast.size() == roles.size()) return true;
        var role = roles.get(cast.size());
        for (int i = 0; i < free.size(); i++) {
            var actor = free.get(i);
            if (!role.fits(actor)) continue;
            free.remove(i);
            cast.add(actor);
            if (fill(roles, free, cast)) return true;
            cast.removeLast();
            free.add(i, actor);
        }
        return false;
    }
}

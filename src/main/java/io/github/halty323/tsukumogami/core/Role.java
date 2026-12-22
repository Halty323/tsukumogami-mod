package io.github.halty323.tsukumogami.core;

import java.util.Optional;

/** Who can say some of the lines in a conversation. Every condition that is present must match. */
public record Role(Optional<SpiritKind> kind, Optional<BodyType> body) {
    public static final Role ANYONE = new Role(Optional.empty(), Optional.empty());

    boolean fits(Actor actor) {
        return kind.filter(wanted -> wanted != actor.spirit().kind()).isEmpty()
                && body.filter(wanted -> wanted != actor.body()).isEmpty();
    }
}

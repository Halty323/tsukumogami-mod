package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.SpiritKind;
import java.util.Optional;

/** What a plaque asks for. */
public interface Action extends Part<Action> {
    boolean fits(Hanging where);

    /** The only kind of spirit that can do it. Empty if every spirit can. */
    default Optional<SpiritKind> needs() {
        return Optional.empty();
    }
}

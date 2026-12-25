package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.SpiritKind;
import java.util.List;
import java.util.Optional;

/** What a plaque asks for. */
public interface Action extends Part<Action> {
    /** What a condition with a number counts. */
    enum Counted {
        /** What is where the plaque hangs, or what lives or stands inside the rope. */
        HERE,
        /** What is in all chests inside the rope. */
        IN_THE_CHESTS
    }

    boolean fits(Hanging where);

    /** The only kind of spirit that can do it. Empty if every spirit can. */
    default Optional<SpiritKind> needs() {
        return Optional.empty();
    }

    /** What it can be about, in the order of the dropdown. All of it works. */
    default List<Target> targets() {
        return Target.ITEMS;
    }

    default Counted counted() {
        return Counted.HERE;
    }

    /** Whether it takes something out of chests or puts something in, so that others can forbid it. */
    default boolean usesChests() {
        return true;
    }
}

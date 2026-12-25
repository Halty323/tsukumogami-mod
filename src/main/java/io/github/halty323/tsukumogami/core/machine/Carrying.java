package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.SpiritKind;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** What the cranes do. {@link Planner} decides how. */
public enum Carrying implements Action {
    /** Each kind of item gets a chest of its own. */
    SORT(SpiritKind.BROOM, Hanging.STAND, Hanging.CHEST),
    /** What lies on the ground goes into the chests. */
    SWEEP(SpiritKind.BROOM, Hanging.STAND),
    BRING(null, Hanging.CHEST, Hanging.MACHINE),
    TAKE(null, Hanging.CHEST, Hanging.MACHINE),
    LEAVE(null, Hanging.STAND, Hanging.CHEST);

    private final Optional<SpiritKind> needs;
    private final Set<Hanging> places;

    Carrying(SpiritKind needs, Hanging first, Hanging... more) {
        this.needs = Optional.ofNullable(needs);
        places = EnumSet.of(first, more);
    }

    @Override
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean fits(Hanging where) {
        return places.contains(where);
    }

    @Override
    public Optional<SpiritKind> needs() {
        return needs;
    }
}

package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.SpiritKind.*;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** What two befriended spirits of different kinds do together, about twice as strong as one call. */
public enum Duet {
    FIRESTORM(LANTERN, BROOM),
    FOX_WEDDING(LANTERN, UMBRELLA),
    HALL_OF_FLAMES(LANTERN, MIRROR),
    SUMMER_FESTIVAL(LANTERN, LUTE),
    WILL_O_THE_WISP(LANTERN, SANDALS),
    TYPHOON(BROOM, UMBRELLA),
    FLYING_SQUAD(BROOM, MIRROR),
    BIG_CLEANING(BROOM, LUTE),
    EXPRESS_DELIVERY(BROOM, SANDALS),
    HOUSE_OF_MIRRORS(UMBRELLA, MIRROR),
    THUNDER_DRUMS(UMBRELLA, LUTE),
    FALLING_STAR(UMBRELLA, SANDALS),
    CHOIR(MIRROR, LUTE),
    EVERYWHERE_AT_ONCE(MIRROR, SANDALS),
    MARCHING_BAND(LUTE, SANDALS);

    /** For all duets together. */
    public static final int COOLDOWN_TICKS = 4_800;
    /** Spirits that are inseparable go one level higher than any spirit alone. */
    private static final float[] STRENGTH = {0.7F, 0.85F, 1, 1.2F, 1.4F, 1.6F};

    private final List<SpiritKind> kinds;

    Duet(SpiritKind one, SpiritKind other) {
        kinds = List.of(one, other);
    }

    /** @return empty for two of the same kind */
    public static Optional<Duet> of(SpiritKind one, SpiritKind other) {
        return one == other ? Optional.empty() : Arrays.stream(values()).filter(duet -> duet.kinds.contains(one) && duet.kinds.contains(other)).findFirst();
    }

    /** Both of them, always in the same order. */
    public List<SpiritKind> kinds() {
        return kinds;
    }

    /**
     * How much of the usual damage and time a duet of this level has. All numbers of the duets are for level 3.
     *
     * @param level of the weaker one of the two, and one more when they are inseparable
     */
    public static float strength(int level) {
        return TalentNumbers.at(level, STRENGTH);
    }

    /** For files and texts. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}

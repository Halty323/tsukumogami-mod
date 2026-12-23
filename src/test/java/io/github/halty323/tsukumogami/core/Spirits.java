package io.github.halty323.tsukumogami.core;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Test data. */
final class Spirits {
    static final SpiritNames NAMES = new SpiritNames(Map.of(SpiritKind.LANTERN, List.of("Glow", "Flicker"), SpiritKind.BROOM, List.of("Dusty")));

    private Spirits() {}

    static Spirit spirit() {
        return spirit(SpiritKind.LANTERN);
    }

    static Spirit spirit(SpiritKind kind) {
        return new Spirit(new UUID(1, 2), kind, "Test", Temperament.PATIENT, Quirk.HATES_RAIN, 0, 0, List.of(), Look.EMPTY, 0, 0);
    }
}

package io.github.halty323.tsukumogami.core;

import java.util.Arrays;
import java.util.List;

public enum SpiritKind {
    LANTERN, BROOM, UMBRELLA, MIRROR, LUTE, SANDALS,
    /** The living guide book. It never leaves its pages, so it has no gear power and can't be called. */
    BOOK;

    private static final List<SpiritKind> RELICS = Arrays.stream(values()).filter(kind -> kind != BOOK).toList();

    /** Those that wake up in old objects and can move into gear. */
    public static List<SpiritKind> relics() {
        return RELICS;
    }
}

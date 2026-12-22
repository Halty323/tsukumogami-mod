package io.github.halty323.tsukumogami.core;

import java.util.Map;

/** The chosen style and colour of some layers. */
public record Look(Map<LookLayer, Part> parts) {
    public static final Look EMPTY = new Look(Map.of());

    /** @param color 0xRRGGBB */
    public record Part(String style, int color) {}

    public Look {
        parts = Map.copyOf(parts);
    }
}

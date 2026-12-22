package io.github.halty323.tsukumogami.core;

import java.util.Optional;

/** A line a spirit can say. Every condition that is present must match the spirit. */
public record Line(LineUse use, String text, Optional<Temperament> temperament, Optional<Quirk> quirk,
                   Optional<MemoryType> needs) {}

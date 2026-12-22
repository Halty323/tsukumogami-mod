package io.github.halty323.tsukumogami.core;

import java.util.List;

/** Speakers alternate, and {@code first} says the first line. */
public record Conversation(SpiritKind first, SpiritKind second, List<String> lines) {
    public Conversation {
        lines = List.copyOf(lines);
    }
}

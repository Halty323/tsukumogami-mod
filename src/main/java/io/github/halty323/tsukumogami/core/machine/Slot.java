package io.github.halty323.tsukumogami.core.machine;

import org.jspecify.annotations.Nullable;

/**
 * @param item  what is in it. Null if it's empty.
 * @param limit how many things fit in, whatever they are
 */
public record Slot(@Nullable ItemKey item, int count, int limit) {}

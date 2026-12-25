package io.github.halty323.tsukumogami.core.machine;

/**
 * One kind of item.
 *
 * @param group   what it's similar to, such as "ores"
 * @param variant different for things with the same id that don't stack with each other, such as two pickaxes
 * @param most    how many fit into a slot
 */
public record ItemKey(String id, String group, int variant, int most) {}

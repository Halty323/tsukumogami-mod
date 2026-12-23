package io.github.halty323.tsukumogami.game.book;

/**
 * What a player is doing with their living book right now.
 *
 * @param open      whether they're reading it
 * @param important whether that page is about a ritual that is going on
 */
public record Reading(boolean open, boolean important) {
    public static final Reading NOTHING = new Reading(false, false);
}

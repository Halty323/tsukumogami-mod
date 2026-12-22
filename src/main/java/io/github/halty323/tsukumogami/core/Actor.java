package io.github.halty323.tsukumogami.core;

/**
 * A spirit that could take part in a conversation.
 *
 * @param worn whether it's in a piece of armor that the player wears right now
 */
public record Actor(Spirit spirit, BodyType body, boolean worn) {}

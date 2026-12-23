package io.github.halty323.tsukumogami.core;

import java.util.Optional;
import java.util.UUID;

/**
 * What a player's notebook knows about the gear of one spirit.
 *
 * @param ritual       the one it asks for next, once a fortune has been drawn
 * @param machineKnown whether the player has dreamt of the machine that upgrades it
 */
public record Page(UUID spirit, String spiritName, BodyType body, Optional<Ritual> ritual, boolean machineKnown) {}

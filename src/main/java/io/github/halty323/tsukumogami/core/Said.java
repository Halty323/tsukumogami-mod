package io.github.halty323.tsukumogami.core;

/**
 * One line in a conversation.
 *
 * @param role who says it, counted from 0
 */
public record Said(int role, String text) {}

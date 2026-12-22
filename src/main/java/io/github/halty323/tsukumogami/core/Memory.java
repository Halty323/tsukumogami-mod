package io.github.halty323.tsukumogami.core;

/** Something that really happened while the spirit was there. {@code detail} fills the {@code {place}} gap in a line. */
public record Memory(MemoryType type, String detail, long gameTime) {}

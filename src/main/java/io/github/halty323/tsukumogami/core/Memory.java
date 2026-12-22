package io.github.halty323.tsukumogami.core;

/** Something that really happened while the spirit was there. {@code detail} fills the {@code {place}} or {@code {days}} gap in a line. */
public record Memory(MemoryType type, String detail, long gameTime) {}

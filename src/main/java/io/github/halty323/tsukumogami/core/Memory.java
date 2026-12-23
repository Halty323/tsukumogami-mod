package io.github.halty323.tsukumogami.core;

import java.util.Optional;

/**
 * Something that really happened while the spirit was there.
 *
 * @param detail fills the {@code {place}} or {@code {days}} gap in a line
 * @param place  missing in memories from before version 0.6.0, and when it didn't happen in one place
 */
public record Memory(MemoryType type, String detail, long gameTime, Optional<Place> place) {
    public Memory(MemoryType type, String detail, long gameTime) {
        this(type, detail, gameTime, Optional.empty());
    }
}

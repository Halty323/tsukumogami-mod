package io.github.halty323.tsukumogami.core;

import java.util.HashSet;
import java.util.Set;

/**
 * How far a player is with the living book.
 *
 * @param done the ids of their advancements from this mod
 * @param read the ids of the chapters they have looked at
 */
public record BookProgress(Set<String> done, Set<String> read) {
    public static final BookProgress NONE = new BookProgress(Set.of(), Set.of());

    public BookProgress {
        done = Set.copyOf(done);
        read = Set.copyOf(read);
    }

    public BookProgress withDone(Set<String> advancements) {
        return new BookProgress(advancements, read);
    }

    public BookProgress withRead(String chapter) {
        var all = new HashSet<>(read);
        return all.add(chapter) ? new BookProgress(done, all) : this;
    }
}

package io.github.halty323.tsukumogami.core;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** All chapters of the living book, in order. */
public record BookIndex(List<Chapter> chapters) {
    public static final BookIndex EMPTY = new BookIndex(List.of());

    /**
     * A chapter as one player sees it.
     *
     * @param open whether they can read it. Otherwise they see only its title, in letters that nobody can read, and a hint.
     */
    public record Shown(Chapter chapter, boolean open) {
        public List<BookPage> pages() {
            return open ? chapter.pages() : List.of();
        }
    }

    public BookIndex {
        chapters = chapters.stream().sorted(Comparator.comparingInt(Chapter::order).thenComparing(Chapter::id)).toList();
    }

    /** @param done the ids of the player's advancements */
    public List<Shown> visible(Set<String> done) {
        return chapters.stream().map(chapter -> new Shown(chapter, isOpen(chapter, done))).toList();
    }

    /** The chapters that this advancement opens. */
    public List<Chapter> openedBy(String advancement) {
        return chapters.stream().filter(chapter -> chapter.unlockedBy().filter(advancement::equals).isPresent()).toList();
    }

    private static boolean isOpen(Chapter chapter, Set<String> done) {
        return chapter.unlockedBy().filter(needed -> !done.contains(needed)).isEmpty();
    }
}

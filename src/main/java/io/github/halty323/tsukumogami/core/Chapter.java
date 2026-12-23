package io.github.halty323.tsukumogami.core;

import java.util.List;
import java.util.Optional;

/**
 * One chapter of the living book.
 *
 * @param order      where it is in the book
 * @param title      empty for the chapter without a name
 * @param icon       the item on its bookmark
 * @param unlockedBy the id of an advancement, or nothing when it's always open
 * @param hint       how to open it, in plain words
 */
public record Chapter(String id, int order, String title, String icon, Optional<String> unlockedBy, String hint, List<BookPage> pages) {
    public Chapter {
        pages = List.copyOf(pages);
    }
}

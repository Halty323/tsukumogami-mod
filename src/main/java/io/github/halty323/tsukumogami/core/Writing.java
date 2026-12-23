package io.github.halty323.tsukumogami.core;

import java.util.Optional;

/**
 * Something that the people of an abandoned farm have left on paper.
 *
 * @param order   players find those with a low number first
 * @param text    one paragraph per line
 * @param picture the name of a picture that belongs to it
 */
public record Writing(String id, int order, Kind kind, String title, String text, Optional<String> picture) {
    public enum Kind {
        LETTER,
        DIARY,
        DRAWING
    }
}

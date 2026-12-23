package io.github.halty323.tsukumogami.game;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Generated lines, names and texts are fine until the release, but nothing may look unfinished. */
class StandInTest {
    private static final List<String> TEXT_FILES = List.of(".json", ".toml", ".snbt", ".mcmeta");

    @Test void noPlaceholderIsLeft() throws Exception {
        var found = new ArrayList<String>();
        var resources = Path.of(StandInTest.class.getResource("/tsukumogami/spirit_names.json").toURI()).getParent().getParent();
        try (var files = Files.walk(resources)) {
            for (var file : files.filter(path -> TEXT_FILES.stream().anyMatch(path.toString()::endsWith)).toList()) {
                var lines = Files.readAllLines(file);
                for (int i = 0; i < lines.size(); i++) {
                    if (lines.get(i).contains("PLACEHOLDER")) found.add(file + ":" + (i + 1));
                }
            }
        }
        assertEquals(List.of(), found);
    }
}

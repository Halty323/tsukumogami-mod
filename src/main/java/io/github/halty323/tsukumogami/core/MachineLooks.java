package io.github.halty323.tsukumogami.core;

import io.github.halty323.tsukumogami.core.MachinePlan.Offset;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * What machines can look like.
 *
 * @param themes the blocks to choose from for each part, by the name of the theme
 */
public record MachineLooks(Map<String, Map<MachinePart, List<String>>> themes, Map<String, Shape> shapes) {
    /** Leaves the place empty. */
    public static final String NOTHING = "minecraft:air";
    public static final String FALLBACK = "minecraft:oak_planks";

    /** Where the parts are, from the ground up and from the back to the front. */
    public record Shape(Map<Offset, MachinePart> parts) {
        private static final int SIZE = 5;
        private static final int MIDDLE = SIZE / 2;
        private static final char CORE = 'C';
        private static final char EMPTY = '.';

        /**
         * @param layers drawings of each layer as seen from above, starting with the one on the ground. The first row is
         *               the back of the machine.
         * @throws IllegalArgumentException if something is wrong with them
         */
        public static Shape parse(List<List<String>> layers) {
            var parts = new LinkedHashMap<Offset, MachinePart>();
            for (int y = 0; y < layers.size(); y++) {
                check(layers.get(y).size() == SIZE, "Each layer needs 5 rows: " + layers.get(y));
                for (int row = 0; row < SIZE; row++) readRow(layers.get(y).get(row), y, MIDDLE - row, parts);
            }
            return new Shape(Collections.unmodifiableMap(parts));
        }

        private static void readRow(String row, int y, int z, Map<Offset, MachinePart> parts) {
            check(row.length() == SIZE, "Each row needs 5 letters: " + row);
            check(new StringBuilder(row).reverse().toString().equals(row), "Left and right are different: " + row);
            boolean needsCore = y == 0 && z == 0;
            check((row.charAt(MIDDLE) == CORE) == needsCore && row.chars().filter(letter -> letter == CORE).count() == (needsCore ? 1 : 0),
                    "The core (C) belongs in the middle of the lowest layer: " + row);
            for (int column = 0; column < SIZE; column++) {
                char letter = row.charAt(column);
                if (letter != EMPTY && letter != CORE) parts.put(new Offset(column - MIDDLE, y, z), part(letter));
            }
        }

        private static MachinePart part(char letter) {
            return Arrays.stream(MachinePart.values()).filter(part -> part.letter() == letter).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("No part has the letter " + letter));
        }

        private static void check(boolean fine, String mistake) {
            if (!fine) throw new IllegalArgumentException(mistake);
        }
    }

    /** Leaves out blocks that don't exist, so whoever wanted them takes another one. */
    public MachineLooks withOnly(Predicate<String> isKnown) {
        return new MachineLooks(themes.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, theme -> {
            var known = new EnumMap<MachinePart, List<String>>(MachinePart.class);
            theme.getValue().forEach((part, blocks) -> {
                var left = blocks.stream().filter(isKnown).toList();
                known.put(part, left.isEmpty() ? List.of(FALLBACK) : left);
            });
            return known;
        })), shapes);
    }
}

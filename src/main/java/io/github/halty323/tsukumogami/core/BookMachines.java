package io.github.halty323.tsukumogami.core;

import io.github.halty323.tsukumogami.core.MachinePlan.Offset;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The machines that the living book explains. They have no spirit, and always look the same.
 *
 * @param machines by their ids
 */
public record BookMachines(Map<String, Machine> machines) {
    public static final String TATARA = "tatara";
    public static final String POUNDER = "pounder";

    /** @param core the block in the middle, which holds everything */
    public record Machine(String core, MachinePlan plan) {
        private static final char CORE = 'C';
        private static final char EMPTY = '.';

        /**
         * @param blocks what the letters mean. The names are for the right half, the left half is its mirror image.
         * @param layers drawings of each layer as seen from above, starting with the one on the ground. The first row is the back of
         *               the machine, and {@code C} is its core.
         * @throws IllegalArgumentException if something is wrong with them
         */
        public static Machine parse(String core, Map<String, String> blocks, List<List<String>> layers) {
            int width = layers.getFirst().getFirst().length();
            check(width % 2 == 1, "The middle has to be a row of blocks: " + layers.getFirst());
            int coreRow = coreRow(layers.getFirst(), width / 2);
            var plan = new LinkedHashMap<Offset, String>();
            for (int y = 0; y < layers.size(); y++) {
                var rows = layers.get(y);
                for (int row = 0; row < rows.size(); row++) {
                    var letters = rows.get(row);
                    check(letters.length() == width, "Not as wide as the first row: " + letters);
                    check(new StringBuilder(letters).reverse().toString().equals(letters), "Left and right are different: " + letters);
                    for (int column = 0; column < width; column++) {
                        char letter = letters.charAt(column);
                        if (letter == EMPTY) continue;
                        if (letter == CORE) {
                            check(y == 0 && row == coreRow, "There is a second core: " + letters);
                            continue;
                        }
                        var block = blocks.get(String.valueOf(letter));
                        check(block != null, "Nobody knows what this letter means: " + letter);
                        plan.put(new Offset(column - width / 2, y, coreRow - row), block);
                    }
                }
            }
            return new Machine(core, new MachinePlan(plan));
        }

        private static int coreRow(List<String> ground, int middle) {
            for (int row = 0; row < ground.size(); row++) {
                if (ground.get(row).length() > middle && ground.get(row).charAt(middle) == CORE) return row;
            }
            throw new IllegalArgumentException("The core (C) belongs in the middle of a row on the ground: " + ground);
        }

        private static void check(boolean fine, String mistake) {
            if (!fine) throw new IllegalArgumentException(mistake);
        }
    }

    public BookMachines {
        machines = Collections.unmodifiableMap(new LinkedHashMap<>(machines));
    }

    /** What belongs around the core. */
    public MachinePlan layout(String id) {
        return machine(id).plan();
    }

    public Machine machine(String id) {
        var machine = machines.get(id);
        if (machine == null) throw new IllegalArgumentException("There is no machine " + id);
        return machine;
    }
}

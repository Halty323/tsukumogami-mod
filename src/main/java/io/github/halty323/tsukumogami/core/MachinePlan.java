package io.github.halty323.tsukumogami.core;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The machine that upgrades the gear of one spirit.
 *
 * @param blocks what goes where around the core, from the ground up. The names are for the right half. The left half is
 *               its mirror image.
 */
public record MachinePlan(Map<Offset, String> blocks) {
    /** Blocks to the right of the core, above it, and behind it, for somebody who stands in front of the machine. */
    public record Offset(int x, int y, int z) {}

    public MachinePlan {
        blocks = Collections.unmodifiableMap(new LinkedHashMap<>(blocks));
    }

    /** Always the same for the same spirit. */
    public static MachinePlan of(UUID spirit, MachineLooks looks) {
        var theme = looks.themes().get(pick(spirit, "theme", looks.themes().keySet()));
        var shape = looks.shapes().get(pick(spirit, "shape", looks.shapes().keySet()));
        var blocks = new LinkedHashMap<Offset, String>();
        shape.parts().forEach((at, part) -> {
            var block = pick(spirit, part.name(), theme.get(part));
            if (!block.equals(MachineLooks.NOTHING)) blocks.put(at, block);
        });
        return new MachinePlan(blocks);
    }

    /**
     * The spirit gives every choice its own random number, and takes the highest. So a new choice only changes the
     * machines that prefer it, and all others stay as their owners have built them.
     */
    private static String pick(UUID spirit, String what, Collection<String> choices) {
        return choices.stream().max(Comparator.comparing(choice ->
                UUID.nameUUIDFromBytes((spirit + what + choice).getBytes(StandardCharsets.UTF_8)))).orElseThrow();
    }
}

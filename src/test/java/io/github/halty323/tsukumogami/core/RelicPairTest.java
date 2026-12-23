package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RelicPairTest {
    @Test void allSixKindsAppear() {
        var counts = new EnumMap<SpiritKind, Integer>(SpiritKind.class);
        for (int seed = 0; seed < 2_000; seed++) {
            var pair = RelicPair.pick(new Random(seed));
            assertEquals(2, pair.size());
            assertNotEquals(pair.getFirst(), pair.getLast());
            pair.forEach(kind -> counts.merge(kind, 1, Integer::sum));
        }
        assertEquals(SpiritKind.relics().size(), counts.size());
        assertEquals(6, counts.size());
        assertTrue(counts.get(SpiritKind.LANTERN) > 1.5 * counts.get(SpiritKind.MIRROR), counts.toString());
        assertTrue(counts.get(SpiritKind.SANDALS) > 200, counts.toString());
    }
}

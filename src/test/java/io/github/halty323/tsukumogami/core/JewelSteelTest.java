package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.EnumMap;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JewelSteelTest {
    @Test void oneDustIn64IsLucky() {
        assertEquals(1_000, JewelSteel.lumps(64_000, new Random(1)), 100);
        assertEquals(0, JewelSteel.lumps(0, new Random(1)));
    }

    @Test void someSpiritsLoveItAndAsManyHateIt() {
        var rng = new Random(2);
        var counts = new EnumMap<JewelSteel.Feeling, Integer>(JewelSteel.Feeling.class);
        for (int i = 0; i < 10_000; i++) counts.merge(JewelSteel.feelingOf(new UUID(rng.nextLong(), rng.nextLong())), 1, Integer::sum);
        assertEquals(2_000, counts.get(JewelSteel.Feeling.LOVES), 200);
        assertEquals(2_000, counts.get(JewelSteel.Feeling.HATES), 200);
    }

    @Test void feelingsChangeTheMoodLikeOtherMetals() {
        var rng = new Random(3);
        for (int i = 0; i < 100; i++) {
            var spirit = new Spirit(new UUID(rng.nextLong(), rng.nextLong()), SpiritKind.LANTERN, "Test", Temperament.PATIENT, Quirk.HATES_RAIN,
                    0, 0, List.of(), Look.EMPTY, 0, 0);
            int expected = switch (JewelSteel.feelingOf(spirit.id())) {
                case LOVES -> 10;
                case HATES -> -15;
                case NONE -> 0;
            };
            assertEquals(expected, Mood.afterNewMetal(spirit, JewelSteel.ID).mood());
            assertEquals(expected < 0, Mood.hates(spirit, JewelSteel.ID));
        }
    }
}

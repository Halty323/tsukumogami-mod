package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.Spirits.spirit;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class SpiritChooserTest {
    @Test void moodySpiritsActMoreOften() {
        var rng = new Random(5);
        var spirits = List.of(spirit().withMood(100), spirit().withMood(-100));
        int moody = 0;
        for (int i = 0; i < 10_000; i++) moody += SpiritChooser.choose(spirits, rng);
        assertTrue(moody > 9_000 && moody < 10_000, "was " + moody);
    }
}

package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PowerLevelTest {
    @Test void aHappierSpiritIsStronger() {
        int[] expected = {1, 1, 2, 3, 3};
        for (var mood : MoodLevel.values()) assertEquals(expected[mood.ordinal()], PowerLevel.of(mood), mood.toString());
    }
}

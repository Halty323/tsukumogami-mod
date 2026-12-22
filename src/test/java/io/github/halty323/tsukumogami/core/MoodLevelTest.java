package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.MoodLevel.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MoodLevelTest {
    @Test void levelsChangeAtTwentyAndSixty() {
        int[] moods = {-100, -61, -60, -21, -20, 20, 21, 60, 61, 100};
        MoodLevel[] expected = {FURIOUS, FURIOUS, UPSET, UPSET, CALM, CALM, HAPPY, HAPPY, DEVOTED, DEVOTED};
        for (int i = 0; i < moods.length; i++) assertEquals(expected[i], MoodLevel.of(moods[i]), "mood " + moods[i]);
    }
}

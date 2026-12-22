package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LookAnimationTest {
    private static final int BLINK = 5;

    private static int eyes(MoodLevel mood, long time, long seed) {
        return LookAnimation.frame(LookLayer.EYES, mood, time, seed);
    }

    @Test void eyesShowTheMoodAndSometimesBlink() {
        for (var mood : MoodLevel.values()) {
            int blinking = 0;
            for (int t = 0; t < 12_000; t++) {
                int frame = eyes(mood, t, 42);
                assertTrue(frame == mood.ordinal() || frame == BLINK);
                if (frame == BLINK) blinking++;
            }
            assertTrue(blinking > 200 && blinking < 1_200, "blinks for " + blinking + " of 12000 ticks");
        }
    }

    @Test void spiritsDoNotBlinkTogether() {
        int together = 0;
        for (int t = 0; t < 12_000; t++) {
            if (eyes(MoodLevel.CALM, t, 1) == BLINK && eyes(MoodLevel.CALM, t, 2) == BLINK) together++;
        }
        assertTrue(together < 100, "blinked together for " + together + " ticks");
    }

    @Test void everyFrameExistsAndIsUsed() {
        for (var layer : LookLayer.values()) {
            var used = new boolean[layer.frames()];
            for (int t = 0; t < 2_000; t++) {
                for (var mood : MoodLevel.values()) used[LookAnimation.frame(layer, mood, t, -7)] = true;
            }
            for (int i = 0; i < used.length; i++) assertTrue(used[i], layer + " never shows frame " + i);
        }
    }
}

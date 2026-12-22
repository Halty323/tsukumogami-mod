package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.LookAnimation.NOT_CREEPY;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LookAnimationTest {
    private static final int BLINK = 5;

    private static int eyes(MoodLevel mood, long time, long seed) {
        return LookAnimation.frame(LookLayer.EYES, mood, time, seed, NOT_CREEPY);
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
                for (var mood : MoodLevel.values()) {
                    used[LookAnimation.frame(layer, mood, t, -7, NOT_CREEPY)] = true;
                    used[LookAnimation.frame(layer, mood, t, -7, t)] = true;
                }
            }
            for (int i = 0; i < used.length; i++) assertTrue(used[i], layer + " never shows frame " + i);
        }
    }

    @Test void theFaceTurnsUncannyBetweenTwoBlinks() {
        int uncanny = LookLayer.EYES.uncannyFrame();
        int[] ticks = {0, 2, 3, 60, 116, 117, 119};
        int[] expected = {BLINK, BLINK, uncanny, uncanny, uncanny, BLINK, BLINK};
        for (int i = 0; i < ticks.length; i++) {
            assertEquals(expected[i], LookAnimation.frame(LookLayer.EYES, MoodLevel.HAPPY, 1_050, 0, ticks[i]), "tick " + ticks[i]);
        }
        assertEquals(MoodLevel.HAPPY.ordinal(), LookAnimation.frame(LookLayer.EYES, MoodLevel.HAPPY, 1_050, 0, 120), "tick 120");
    }

    @Test void nothingMovesWhileUncanny() {
        for (var layer : LookLayer.values()) {
            for (int t = 3; t < 117; t++) {
                assertTrue(LookAnimation.isUncanny(t));
                assertEquals(layer.uncannyFrame(), LookAnimation.frame(layer, MoodLevel.CALM, 5_000 + t, 9, t), layer + " moved");
            }
        }
    }
}

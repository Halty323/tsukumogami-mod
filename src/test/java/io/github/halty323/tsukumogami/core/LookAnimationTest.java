package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LookAnimationTest {
    private static final int BLINK = 5;
    private static final Expression UNCANNY = new Expression(Expression.Type.UNCANNY, 0, 120);
    private static final Expression SCARED = new Expression(Expression.Type.SCARED, 0, 120);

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
                for (var mood : MoodLevel.values()) {
                    used[LookAnimation.frame(layer, mood, t, -7)] = true;
                    used[LookAnimation.frame(layer, UNCANNY, t % 120)] = true;
                    used[LookAnimation.frame(layer, SCARED, t % 120)] = true;
                }
            }
            for (int i = 0; i < used.length; i++) assertTrue(used[i], layer + " never shows frame " + i);
        }
    }

    @Test void anExpressionStartsAndEndsWithABlink() {
        var later = new Expression(Expression.Type.UNCANNY, 1_000, 120);
        int uncanny = LookLayer.EYES.uncannyFrame();
        int[] times = {1_000, 1_002, 1_003, 1_060, 1_116, 1_117, 1_119};
        int[] expected = {BLINK, BLINK, uncanny, uncanny, uncanny, BLINK, BLINK};
        for (int i = 0; i < times.length; i++) {
            assertEquals(expected[i], LookAnimation.frame(LookLayer.EYES, later, times[i]), "time " + times[i]);
            assertEquals(expected[i] == uncanny, later.isUncannyAt(times[i]), "time " + times[i]);
        }
    }

    @Test void anExpressionLastsOnlyForItsTime() {
        var later = new Expression(Expression.Type.SCARED, 1_000, 120);
        assertFalse(later.lastsAt(999));
        assertTrue(later.lastsAt(1_000));
        assertTrue(later.lastsAt(1_119));
        assertFalse(later.lastsAt(1_120));
        assertFalse(later.isUncannyAt(1_060));
    }

    @Test void uncannySpiritsStandStillAndScaredOnesTremble() {
        for (var layer : LookLayer.values()) {
            var uncanny = new HashSet<Integer>();
            var scared = new HashSet<Integer>();
            for (int t = 3; t < 117; t++) {
                uncanny.add(LookAnimation.frame(layer, UNCANNY, t));
                scared.add(LookAnimation.frame(layer, SCARED, t));
            }
            assertEquals(Set.of(layer.uncannyFrame()), uncanny, layer + " moved");
            assertEquals(layer.bySpirit() ? 2 : 1, scared.size(), layer + " frames while scared");
        }
    }
}

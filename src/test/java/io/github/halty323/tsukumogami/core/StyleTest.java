package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.halty323.tsukumogami.core.Style.StyleState;
import java.util.Random;
import org.junit.jupiter.api.Test;

class StyleTest {
    private static final float CLOSE_ENOUGH = 0.0001F;
    private static final StyleState NOTHING_HAPPENED = new StyleState(1, 0, 0, 0.9F);

    @Test void noStyleGoesBelowOne() {
        var rng = new Random(1);
        for (int i = 0; i < 10_000; i++) {
            var state = new StyleState(rng.nextFloat() * 1.2F - 0.1F, rng.nextInt(100) - 1, rng.nextLong(-100, 1_000), rng.nextFloat());
            for (var temperament : Temperament.values()) {
                float once = Style.factor(temperament, state);
                float steady = Style.steadyFactor(temperament, state);
                assertTrue(once >= 1 && once <= 4, temperament + " " + state + ": " + once);
                assertTrue(steady >= 1 && steady <= 2, temperament + " " + state + ": " + steady);
            }
        }
    }

    @Test void grumpyAtTwoHearts() {
        assertEquals(2, Style.factor(Temperament.GRUMPY, new StyleState(4 / 20F, 0, 0, 0)), CLOSE_ENOUGH);
        assertEquals(1.5F, Style.factor(Temperament.GRUMPY, new StyleState(12 / 20F, 0, 0, 0)), CLOSE_ENOUGH);
        assertEquals(1, Style.factor(Temperament.GRUMPY, NOTHING_HAPPENED), CLOSE_ENOUGH);
    }

    @Test void vainGrowsWithItsStreak() {
        assertEquals(1, Style.factor(Temperament.VAIN, NOTHING_HAPPENED), CLOSE_ENOUGH);
        assertEquals(1.7F, Style.factor(Temperament.VAIN, new StyleState(1, 7, 0, 0)), CLOSE_ENOUGH);
        assertEquals(2, Style.factor(Temperament.VAIN, new StyleState(1, 70, 0, 0)), CLOSE_ENOUGH);
    }

    @Test void patientWaitsForTenSeconds() {
        assertEquals(1, Style.factor(Temperament.PATIENT, new StyleState(1, 0, 199, 0)));
        assertEquals(4, Style.factor(Temperament.PATIENT, new StyleState(1, 0, 200, 0)));
    }

    @Test void playfulIsSillyOnceInEight() {
        var rng = new Random(2);
        int silly = 0;
        for (int i = 0; i < 80_000; i++) {
            if (Style.factor(Temperament.PLAYFUL, new StyleState(1, 0, 0, rng.nextFloat())) == 4) silly++;
        }
        assertEquals(10_000, silly, 400);
    }

    @Test void nobodyWaitsForArmorThatWorksAllTheTime() {
        assertEquals(1.3F, Style.steadyFactor(Temperament.PATIENT, NOTHING_HAPPENED));
        assertEquals(1.3F, Style.steadyFactor(Temperament.PLAYFUL, NOTHING_HAPPENED));
        assertEquals(1, Style.steadyFactor(Temperament.VAIN, NOTHING_HAPPENED));
    }
}

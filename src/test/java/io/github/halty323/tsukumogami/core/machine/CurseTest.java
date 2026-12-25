package io.github.halty323.tsukumogami.core.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** What is wrong with a copy, and how its echo talks. */
class CurseTest {
    @Test
    void cheapThingsAreJustThings() {
        assertEquals(Curse.ORDINARY, Curse.of(255, true, 0));
        assertEquals(Curse.ORDINARY, Curse.of(1, false, 0));
    }

    @Test
    void oneInFourRunsAway() {
        assertEquals(Curse.RUNS_AWAY, Curse.of(256, false, 0.24));
        assertEquals(Curse.ORDINARY, Curse.of(1_023, true, 0.25));
    }

    @Test
    void dearThingsAreCursed() {
        assertEquals(Curse.CURSED, Curse.of(1_024, true, 0.9));
        assertEquals(Curse.BEHIND_THE_GLASS, Curse.of(1_024, false, 0.9));
    }

    @Test
    void echoTurnsWordsAround() {
        assertEquals("You left your keys here. Yes! ...yes.", echo("I right my keys there. No!"));
        assertEquals("Never look down, you say. ...say.", echo("Always look up, I say."));
    }

    @Test
    void echoMixesUpWordsWhenThereIsNothingToTurn() {
        for (int seed = 0; seed < 50; seed++) {
            var said = Echo.of("Somebody should dust these shelves.", new Random(seed));
            assertEquals("Somebody should dust these shelves. ...shelves.".length(), said.length(), said);
            assertEquals(true, said.endsWith("shelves. ...shelves."), said);
            assertEquals(true, Character.isUpperCase(said.charAt(0)), said);
        }
    }

    @Test
    void echoOfNothingIsNothing() {
        assertEquals("...", echo("..."));
        assertEquals("Hm. ...hm.", echo("Hm."));
    }

    private static String echo(String said) {
        return Echo.of(said, new Random(1));
    }
}

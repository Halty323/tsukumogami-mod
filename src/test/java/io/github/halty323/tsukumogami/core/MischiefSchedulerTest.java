package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.MischiefKind.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MischiefSchedulerTest {
    private static final int HOUR = 72_000;
    private final Random rng = new Random(3);

    private static int countDue(MischiefKind kind, int ticks, int spirits) {
        var rng = new Random(11);
        var state = MischiefScheduler.fresh(Timings.DEFAULT, rng);
        int count = 0;
        for (int i = 0; i < ticks; i++) {
            var tick = MischiefScheduler.tick(state, spirits, Timings.DEFAULT, rng);
            state = tick.next();
            if (tick.due().equals(Optional.of(kind))) count++;
        }
        return count;
    }

    @Test void oneOrTwoPranksPerHourOverAHundredHours() {
        int pranks = countDue(PRANK, 100 * HOUR, 1);
        assertTrue(pranks >= 100 && pranks <= 200, "was " + pranks);
    }

    @Test void tenSpiritsDoNotMeanMorePranks() {
        assertEquals(countDue(PRANK, 100 * HOUR, 1), countDue(PRANK, 100 * HOUR, 10), 10);
    }

    @Test void crypticLinesAreRarerThanPranks() {
        assertTrue(countDue(CRYPTIC, 100 * HOUR, 1) < countDue(PRANK, 100 * HOUR, 1));
    }

    @Test void timersPauseWithoutSpirits() {
        var start = MischiefScheduler.fresh(Timings.DEFAULT, rng);
        var s = start;
        for (int i = 0; i < 500_000; i++) s = MischiefScheduler.tick(s, 0, Timings.DEFAULT, rng).next();
        assertEquals(start, s);
    }

    @Test void aLoneSpiritNeverStartsAConversation() {
        assertEquals(0, countDue(CONVERSATION, 100 * HOUR, 1));
        assertTrue(countDue(CONVERSATION, 100 * HOUR, 2) > 0);
    }

    @Test void onlyOneThingHappensAtOnceAndTheRestWait() {
        var tick = MischiefScheduler.tick(new MischiefState(1, 1, 1, 1), 2, Timings.DEFAULT, rng);
        assertEquals(Optional.of(PRANK), tick.due());
        assertTrue(tick.next().prankIn() >= 36_000 && tick.next().prankIn() <= 72_000);
        assertEquals(1_200, tick.next().crypticIn());
        assertEquals(1_200, tick.next().conversationIn());
        assertEquals(1_200, tick.next().chatterIn());
    }

    @Test void retrySoonChangesOnlyThatTimer() {
        assertEquals(new MischiefState(1_200, 6, 7, 8),
                MischiefScheduler.retrySoon(new MischiefState(5, 6, 7, 8), PRANK));
    }

    @Test void customPrankTimingIsUsed() {
        var timings = Timings.DEFAULT.withPrank(new Timing(10, 10));
        assertEquals(10, MischiefScheduler.fresh(timings, rng).prankIn());
    }

    @Test void pureChanceStrikesAsOftenAsItsAverage() {
        var rng = new Random(5);
        int strikes = 0;
        for (int i = 0; i < 1_000_000; i++) if (MischiefScheduler.strikes(1_000, rng)) strikes++;
        assertTrue(strikes > 850 && strikes < 1_150, strikes + " strikes");
    }
}

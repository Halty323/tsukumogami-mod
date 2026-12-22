package io.github.halty323.tsukumogami.core;

import java.util.Optional;
import java.util.random.RandomGenerator;

/** Decides when something happens. Timers only run while the player carries a spirit. */
public final class MischiefScheduler {
    /** One minute. */
    static final long RETRY_TICKS = 1_200;

    private MischiefScheduler() {}

    public record Tick(MischiefState next, Optional<MischiefKind> due) {}

    public static MischiefState fresh(Timings timings, RandomGenerator rng) {
        return new MischiefState(timings.prank().next(rng), timings.cryptic().next(rng),
                timings.conversation().next(rng), timings.chatter().next(rng));
    }

    /** Moves the timers on by one tick. At most one kind is due, and others that are ready wait a minute. */
    public static Tick tick(MischiefState state, int spiritsCarried, Timings timings, RandomGenerator rng) {
        Optional<MischiefKind> due = Optional.empty();
        for (var kind : MischiefKind.values()) {
            if (spiritsCarried < spiritsNeeded(kind)) continue;
            long left = state.get(kind) - 1;
            if (left > 0) {
                state = state.with(kind, left);
            } else if (due.isEmpty()) {
                due = Optional.of(kind);
                state = state.with(kind, timings.of(kind).next(rng));
            } else {
                state = retrySoon(state, kind);
            }
        }
        return new Tick(state, due);
    }

    public static MischiefState retrySoon(MischiefState state, MischiefKind kind) {
        return state.with(kind, RETRY_TICKS);
    }

    /** Pure chance, asked once per tick. Unlike a timer, it can strike twice in a row or not for days. */
    public static boolean strikes(long averageTicks, RandomGenerator rng) {
        return rng.nextLong(averageTicks) == 0;
    }

    private static int spiritsNeeded(MischiefKind kind) {
        return kind == MischiefKind.CONVERSATION ? 2 : 1;
    }
}

package io.github.halty323.tsukumogami.core;

/** All rules that change a spirit's mood. */
public final class Mood {
    /** Carrying a spirit makes it happier only up to this mood. */
    static final int CARRYING_LIMIT = 60;
    static final int NEGLECT_COST = 20;
    /** Three game days. */
    static final long NEGLECT_AFTER_TICKS = 72_000;

    private Mood() {}

    public static Spirit afterCarriedMinute(Spirit spirit) {
        return spirit.mood() >= CARRYING_LIMIT ? spirit : spirit.withMood(spirit.mood() + 1);
    }

    /** Call whenever the spirit is with a player again. Safe to call often. */
    public static Spirit afterReunion(Spirit spirit, long now) {
        boolean neglected = now - spirit.lastCarried() > NEGLECT_AFTER_TICKS;
        return (neglected ? spirit.withMood(spirit.mood() - NEGLECT_COST) : spirit).withLastCarried(now);
    }
}

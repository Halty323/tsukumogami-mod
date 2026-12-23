package io.github.halty323.tsukumogami.game.upgrade;

/** What the upgrades of one player are doing. Not saved. */
public final class Clockwork {
    static final int PAUSE_TICKS = 40;

    /** While an upgrade breaks blocks or a spark jumps, so they don't start each other again. */
    boolean running;
    boolean sparkUsed;
    int spin;
    int idleTicks = PAUSE_TICKS;
    /** Game time. */
    long nextTea;
}

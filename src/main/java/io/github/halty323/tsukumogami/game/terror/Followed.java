package io.github.halty323.tsukumogami.game.terror;

import io.github.halty323.tsukumogami.core.Trail;
import org.jspecify.annotations.Nullable;

/** Where a player has just walked, and who walks behind them. Not saved. */
public final class Followed {
    private static final long NEVER = Long.MIN_VALUE;

    private final Trail trail = new Trail();
    @Nullable FollowerScene scene;
    /** Until then, the spirits still remember what they won't talk about. */
    long keepsQuietUntil = NEVER;

    Trail trail() {
        return trail;
    }
}

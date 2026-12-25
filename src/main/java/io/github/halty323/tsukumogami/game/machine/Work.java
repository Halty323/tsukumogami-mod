package io.github.halty323.tsukumogami.game.machine;

/** Something that spirits do in their place besides carrying things around. */
interface Work {
    /** Once per tick, on the server. */
    void tick(long now);

    /** The rope is gone, or the last spirit. */
    default void stop() {}
}

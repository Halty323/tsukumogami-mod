package io.github.halty323.tsukumogami.core;

public enum MemoryType {
    PLAYER_DEATH, LONG_TRIP, FIRST_DIAMOND,
    /** A ritual raised the rarity of its body. */
    GREW,
    /** Waited in a ruin until the player came. */
    ABANDONED,
    // The spirit holds these against the player.
    /** The body of the spirit was used until nothing was left of it. */
    WORN_OUT,
    /** Left alone for days. The detail is the number of days. */
    NEGLECTED,
    /** Its body got a part of the metal it hates. */
    PART_SWAPPED,
    /** It had to move to another body. */
    MOVED;

    public boolean isGrudge() {
        return this == WORN_OUT || this == NEGLECTED || this == PART_SWAPPED || this == MOVED;
    }
}

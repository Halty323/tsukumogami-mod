package io.github.halty323.tsukumogami.core;

public enum LineUse {
    CHATTER, CRYPTIC, PRANK, WAKE,
    /** After a part of its body was swapped. */
    PART,
    /** After sleeping because its body was worn out. */
    WOKEN,
    /** Why it refuses to work. */
    GRUDGE,
    /** After an offering that made it tell a wish. */
    WISH
}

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
    WISH,
    /** After it moved to another body. */
    MOVED,
    /** After it landed in a potato. */
    POTATO,
    /** When its body can grow, if the player holds a ritual. */
    READY,
    /** After a ritual. */
    GREW,
    /** Back at a place where something happened. It's only told about that one memory. */
    REMEMBER,
    /** By candlelight, one for each candle. */
    TALE,
    /** After it has shown its owner a machine in a dream. */
    DREAM,
    /** After an upgrade was built into its body. */
    UPGRADED,
    /** The same, when there are already many of them. */
    TOO_MANY_GEARS,
    /** While its tea server brings a cup of tea. */
    TEA,
    /** After the player ate something, by a spirit that {@link Quirk#EATS_EVERYTHING}. */
    MEAL,
    /** When the player calls it and it comes. */
    CALL,
    /** After a playful spirit's rare big moment. */
    SILLY
}

package io.github.halty323.tsukumogami.core;

import java.util.EnumSet;
import java.util.Set;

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
    SILLY,
    /** The first words after somebody has taken it out of a ruin. */
    FOUND,
    /** Ahead of a rival. {@code {score}} is something like "12 to 9", and {@code {name}} is the rival. */
    SCORE,
    /** Next to a tatara that was built. */
    TATARA,
    /** Next to a pounder that was built. */
    POUNDER,
    /** On a stand, after its cranes have cleaned up a messy room. */
    ROOM_DONE,
    /** On a stand, when nothing fits into the chests anymore. {@code {item}} takes up the most room. */
    ROOM_FULL,
    /** On a stand, when somebody has thrown everything into a tidy chest. */
    ROOM_MESSY,
    /** After another spirit took its seat on a stand. {@code {name}} is the other one. */
    REPLACED,
    /** On a stand, by a spirit that {@link Quirk#COUNTS_EVERYTHING}. Its cranes have carried {@code {count}} things. */
    COUNTED,
    /** On a stand, as a prank. There are {@code {count}} of {@code {item}} in the player's chests, and it's embarrassing. */
    READS_ALOUD,
    /** On a stand, after a prank with its cranes or with the chests. */
    TRICK,
    /** On a stand, now and then, while it works. */
    AT_WORK,
    /** On a stand, about a friend that works in the same place and is called {@code {name}}. */
    WITH_FRIEND,
    /** On a stand, ahead of a rival in the same place. {@code {score}} is something like "120 to 90", and {@code {name}} is the rival. */
    WITH_RIVAL,
    /** What the rival says to that. {@code {name}} is the one ahead. */
    REMATCH,
    /** While the player fights their own reflection. It can't tell which one is which. */
    TWO_OF_YOU,
    /** After the player has beaten their reflection. */
    DUEL_WON,
    /** After the reflection has won and climbed back into its mirror. */
    DUEL_LOST,
    /** Only for lanterns, near an old well. */
    WENT_OUT,

    /** While somebody walks behind the player. It has to be clear that they must not turn around. */
    DONT_TURN,
    /** A little later: that they can step aside, stand still, and let it go past. */
    LET_IT_PASS,
    /** After it has gone past. */
    IT_PASSED,
    /** When the player has turned around, and asks afterwards what that was. */
    NOTHING_HAPPENED,

    /** At a dry well by day, by a spirit that trusts the player. It must not say what the well is. */
    WELL_BY_DAY,
    /** At a dry well at dusk, by a spirit that doesn't trust the player enough. */
    WELL_NOT_WITH_YOU,
    /** At a dry well at dusk, by one that does. */
    WELL_NOW,
    /** On the way down, when they should have landed long ago. */
    TOO_DEEP,
    /** In Kakuriyo, now and then. It never explains anything. */
    IN_KAKURIYO,
    /** In Kakuriyo, after the player has tried to break something. */
    PLEASE_DONT_BREAK,
    /** After the way back. */
    BACK_HOME,

    // Only for the living book.

    /** On the first morning, when it lies in the player's things. */
    BOOK_ARRIVES,
    /** After it was lost or left somewhere. */
    BOOK_RETURNS,
    /** When it knows about the prank of somebody else. {@code {name}} is who plans it. */
    BOOK_WARNS,
    /** When it's opened for the first time, and when they have become better friends. */
    BOOK_SCENE,
    /** After it has painted a moustache on a portrait in the album. */
    BOOK_DRAWS,
    /** On the evening after somebody has walked behind the player. It doesn't explain anything. */
    BOOK_KNOWS,
    /** In Kakuriyo, once per visit. It has been afraid of that page for a long time, and doesn't say why. */
    BOOK_IN_KAKURIYO,
    /** On the evening after the way back. */
    BOOK_AFTER_KAKURIYO,
    /** After something was taken from a house where the fire still burned. */
    BOOK_WARM_HOUSE;

    private static final Set<LineUse> OF_ALL = EnumSet.of(CHATTER, CRYPTIC, PRANK, WAKE);
    private static final Set<LineUse> OF_THE_BOOK = EnumSet.range(BOOK_ARRIVES, BOOK_WARM_HOUSE);

    /** What can happen to a spirit of this kind, and so needs words. */
    public static Set<LineUse> of(SpiritKind kind) {
        var uses = EnumSet.copyOf(OF_ALL);
        if (kind == SpiritKind.BOOK) {
            uses.addAll(OF_THE_BOOK);
            return uses;
        }
        uses.addAll(EnumSet.complementOf(EnumSet.copyOf(OF_THE_BOOK)));
        if (kind != SpiritKind.LANTERN) uses.remove(WENT_OUT);
        return uses;
    }
}

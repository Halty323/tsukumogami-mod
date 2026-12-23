package io.github.halty323.tsukumogami.core;

import java.util.Optional;

/** How far a piece of gear has grown. Each step takes more use than the one before, and a ritual. */
public enum Rarity {
    COMMON(15, MoodLevel.CALM),
    UNCOMMON(30, MoodLevel.CALM),
    RARE(60, MoodLevel.HAPPY),
    EPIC(90, MoodLevel.HAPPY),
    LEGENDARY(0, MoodLevel.CALM);

    private static final int TICKS_PER_MINUTE = 1_200;

    private final int minutes;
    private final MoodLevel moodNeeded;

    Rarity(int minutes, MoodLevel moodNeeded) {
        this.minutes = minutes;
        this.moodNeeded = moodNeeded;
    }

    /** How many upgrades fit into the item. */
    public int sockets() {
        return ordinal() + 1;
    }

    public Optional<Rarity> next() {
        return this == LEGENDARY ? Optional.empty() : Optional.of(values()[ordinal() + 1]);
    }

    /** How long the item has to be used before the next step. */
    public int usedTicksNeeded() {
        return minutes * TICKS_PER_MINUTE;
    }

    /** How the spirit has to feel at least before the next step. */
    public MoodLevel moodNeeded() {
        return moodNeeded;
    }
}

package io.github.halty323.tsukumogami.core;

import java.util.Optional;

/**
 * The rarity of a piece of gear and its way to the next one. It belongs to the item, so it stays when the spirit moves out.
 *
 * @param usedTicks how long it was used since the last step, and never more than the next step needs
 * @param ritual    what the spirit asks for, once a fortune has told it
 */
public record Growth(Rarity rarity, int usedTicks, Optional<Ritual> ritual) {
    /** What every piece of gear starts with, and also gear from versions without rarities. */
    public static final Growth NEW = new Growth(Rarity.COMMON, 0);

    public Growth(Rarity rarity, int usedTicks) {
        this(rarity, usedTicks, Optional.empty());
    }

    public Growth {
        usedTicks = Math.clamp(usedTicks, 0, rarity.usedTicksNeeded());
    }

    public Growth afterUse(int ticks) {
        return new Growth(rarity, (int) Math.min((long) usedTicks + ticks, Integer.MAX_VALUE), ritual);
    }

    public Growth withRitual(Ritual chosen) {
        return new Growth(rarity, usedTicks, Optional.of(chosen));
    }

    /** For when the spirit moves out. The next one asks for something else. */
    public Growth withoutRitual() {
        return new Growth(rarity, usedTicks);
    }

    /** The next rarity, with everything to do again. */
    public Growth afterRitual() {
        return new Growth(rarity.next().orElseThrow(), 0);
    }

    public boolean isUsedEnough() {
        return rarity.next().isPresent() && usedTicks >= rarity.usedTicksNeeded();
    }

    /** Whether the next ritual can be held. */
    public boolean isReady(MoodLevel mood) {
        return isUsedEnough() && mood.compareTo(rarity.moodNeeded()) >= 0;
    }
}

package io.github.halty323.tsukumogami.core;

import java.util.Locale;
import java.util.Set;

/** The visible path through the mod, in the order most players take it. Each one is an advancement with the same name. */
public enum Step {
    /** The living book has arrived. */
    BOOK,
    /** Been to an abandoned farm. */
    FARM,
    /** Carried an old object with a spirit. */
    SPIRIT,
    GEAR,
    /** Heard the first wish of a spirit. */
    WISH,
    /** Has gear with a spirit in it. */
    MOVED,
    CALL,
    /** Has two spirits that know each other. */
    COMPANY,
    /** Knows a ritual. */
    FORTUNE,
    UNCOMMON,
    /** Knows a machine. */
    DREAM,
    UPGRADE,
    LEGENDARY;

    public String id() {
        return "tsukumogami:" + name().toLowerCase(Locale.ROOT);
    }

    /** @param advancements by their ids */
    public static int count(Set<String> advancements) {
        int count = 0;
        for (var step : values()) if (advancements.contains(step.id())) count++;
        return count;
    }
}

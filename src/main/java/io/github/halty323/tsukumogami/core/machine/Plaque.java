package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.machine.Condition.Moment;
import java.util.Set;

/**
 * A plaque that hangs somewhere in the place.
 *
 * @param chest  what it hangs on, or {@link #ON_THE_STAND}
 * @param around the chest and those that touch it. Only sorting asks for them.
 */
public record Plaque(int id, Sentence sentence, int chest, Set<Integer> around, Moment moment) {
    public static final int ON_THE_STAND = -1;

    public boolean isOnTheStand() {
        return chest == ON_THE_STAND;
    }
}

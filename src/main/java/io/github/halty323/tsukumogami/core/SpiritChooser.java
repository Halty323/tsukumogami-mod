package io.github.halty323.tsukumogami.core;

import java.util.List;
import java.util.random.RandomGenerator;

/** Picks which spirit acts. The worse its mood, the likelier it is. */
public final class SpiritChooser {
    private SpiritChooser() {}

    /** @return the index in the list, because two copied items can hold equal spirits */
    public static int choose(List<Spirit> spirits, RandomGenerator rng) {
        int roll = rng.nextInt(spirits.stream().mapToInt(SpiritChooser::weight).sum());
        int index = 0;
        while (roll >= weight(spirits.get(index))) roll -= weight(spirits.get(index++));
        return index;
    }

    private static int weight(Spirit spirit) {
        return 110 - spirit.mood();
    }
}

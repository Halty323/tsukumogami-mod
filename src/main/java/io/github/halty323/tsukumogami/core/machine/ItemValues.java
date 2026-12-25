package io.github.halty323.tsukumogami.core.machine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.ToDoubleFunction;

/**
 * What every item is worth to a mirror. Some values come from a file, all others from recipes: a thing is worth what the cheapest way to
 * make it costs. So no recipe ever makes something out of things that were worth less.
 */
public final class ItemValues {
    /** Smaller differences are nothing but rounding. */
    private static final double SAME = 1e-9;
    /** More than the longest chain of recipes. Only a strange pack ever needs all of them. */
    private static final int MOST_ROUNDS = 200;

    /**
     * One way to make something.
     *
     * @param needs   for each thing that's needed, everything that would do
     * @param returns what is left afterwards, such as empty buckets
     */
    public record Making(List<List<String>> needs, String result, double count, List<String> returns) {}

    private final Map<String, Double> values;

    private ItemValues(Map<String, Double> values) {
        this.values = values;
    }

    /** Nothing in the file, or removed since. */
    public OptionalDouble of(String item) {
        var value = values.get(item);
        return value == null ? OptionalDouble.empty() : OptionalDouble.of(value);
    }

    /**
     * @param file     the values that somebody has written down
     * @param items    everything that needs a value
     * @param byRarity for things that nobody has written down, and that no recipe knows
     */
    public static ItemValues compute(Map<String, Double> file, List<String> items, List<Making> makings, ToDoubleFunction<String> byRarity) {
        var values = new HashMap<>(file);
        var open = new ArrayList<>(makings);
        settle(values, open);
        // What can only be turned into something is worth just as much, such as ore.
        while (raiseSources(values, open)) settle(values, open);
        // What nobody can make goes by its rarity, and so do things that can only be made out of each other.
        var made = new HashMap<String, Boolean>();
        for (var making : open) made.put(making.result(), true);
        for (boolean isMade : new boolean[] {false, true}) {
            for (var item : items) {
                if (!values.containsKey(item) && made.containsKey(item) == isMade) {
                    values.put(item, byRarity.applyAsDouble(item));
                    if (isMade) settle(values, open);
                }
            }
            settle(values, open);
        }
        return new ItemValues(Map.copyOf(values));
    }

    /** Makes everything as cheap as its cheapest recipe, until nothing changes any more. */
    private static void settle(Map<String, Double> values, List<Making> makings) {
        for (int round = 0; round < MOST_ROUNDS; round++) {
            boolean changed = false;
            for (var making : makings) {
                double cost = cost(values, making) / making.count();
                if (cost < values.getOrDefault(making.result(), Double.MAX_VALUE) - SAME) {
                    values.put(making.result(), cost);
                    changed = true;
                }
            }
            if (!changed) return;
        }
    }

    /** What is needed, minus what is left afterwards. */
    private static double cost(Map<String, Double> values, Making making) {
        double cost = 0;
        for (var need : making.needs()) {
            double cheapest = need.stream().mapToDouble(item -> values.getOrDefault(item, Double.POSITIVE_INFINITY)).min().orElse(Double.POSITIVE_INFINITY);
            if (Double.isInfinite(cheapest)) return Double.POSITIVE_INFINITY;
            cost += cheapest;
        }
        for (var left : making.returns()) cost -= values.getOrDefault(left, 0.0);
        return Math.max(0, cost);
    }

    /** @return whether something has got a value */
    private static boolean raiseSources(Map<String, Double> values, List<Making> makings) {
        var raised = new HashMap<String, Double>();
        for (var making : makings) {
            var result = values.get(making.result());
            if (result == null) continue;
            var first = making.needs().getFirst();
            // Only when it needs one kind of thing. Otherwise nobody can say which of them is worth it.
            if (making.needs().stream().anyMatch(need -> !need.equals(first))) continue;
            double each = result * making.count() / making.needs().size();
            for (var item : first) {
                if (!values.containsKey(item)) raised.merge(item, each, Math::max);
            }
        }
        values.putAll(raised);
        return !raised.isEmpty();
    }
}

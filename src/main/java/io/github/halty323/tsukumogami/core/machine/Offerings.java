package io.github.halty323.tsukumogami.core.machine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * What a mirror has got so far.
 *
 * @param items     how much each kind of thing was worth in all
 * @param creatures how many of each kind have died here
 */
public record Offerings(Map<String, Double> items, Map<String, Integer> creatures) {
    public static final Offerings NONE = new Offerings(Map.of(), Map.of());
    /** So many of each kind are remembered, and nobody has to hurry. */
    public static final int MOST_CREATURES = 16;
    private static final double NOTHING = 1e-6;

    /**
     * What is still missing for a copy.
     *
     * @param dimensions how many more of the creatures have to come from another dimension
     */
    public record Missing(double items, int kinds, int dimensions) {
        public boolean isNothing() {
            return items <= NOTHING && kinds == 0 && dimensions == 0;
        }
    }

    public Offerings withItem(String item, double value) {
        var more = new TreeMap<>(items);
        more.merge(item, value, Double::sum);
        return new Offerings(more, creatures);
    }

    public Offerings withCreature(String kind) {
        var more = new TreeMap<>(creatures);
        more.merge(kind, 1, (one, other) -> Math.min(MOST_CREATURES, one + other));
        return new Offerings(items, more);
    }

    /** What counts towards this price. One kind pays at most half. */
    public double paid(MirrorPrice price) {
        return Math.min(price.items(), items.values().stream().mapToDouble(value -> Math.min(value, price.mostOfOneKind())).sum());
    }

    /** How much of this kind would still help. */
    public double wanted(MirrorPrice price, String item) {
        double missing = price.items() - paid(price);
        return missing <= NOTHING ? 0 : Math.min(missing, Math.max(0, price.mostOfOneKind() - items.getOrDefault(item, 0.0)));
    }

    /** @param home which dimension a creature comes from */
    public Missing missing(MirrorPrice price, Function<String, String> home) {
        var homes = new HashSet<String>();
        creatures.keySet().forEach(kind -> homes.add(home.apply(kind)));
        return new Missing(price.items() - paid(price), Math.max(0, price.kinds() - creatures.size()),
                price.dimensions() < 2 || price.kinds() == 0 ? 0 : Math.max(0, price.dimensions() - homes.size()));
    }

    /** The most common creatures go first, but as many dimensions as the price asks for. */
    public List<String> chosen(MirrorPrice price, Function<String, String> home) {
        var common = creatures.keySet().stream().sorted(Comparator.comparingInt((String kind) -> -creatures.get(kind)).thenComparing(kind -> kind)).toList();
        var chosen = new ArrayList<>(common.subList(0, Math.min(price.kinds(), common.size())));
        Set<String> homes = new HashSet<>();
        chosen.forEach(kind -> homes.add(home.apply(kind)));
        for (var kind : common) {
            if (homes.size() >= price.dimensions() || chosen.isEmpty()) break;
            if (homes.add(home.apply(kind))) chosen.set(chosen.size() - 1, kind);
        }
        return chosen;
    }

    /** Only when nothing is missing. */
    public Offerings pay(MirrorPrice price, Function<String, String> home) {
        var fewerCreatures = new TreeMap<>(creatures);
        for (var kind : chosen(price, home)) fewerCreatures.computeIfPresent(kind, (one, count) -> count <= 1 ? null : count - 1);
        var fewerItems = new TreeMap<>(items);
        double open = price.items();
        var largest = items.keySet().stream().sorted(Comparator.comparingDouble((String item) -> -items.get(item)).thenComparing(item -> item)).toList();
        for (var item : largest) {
            double paid = Math.min(open, Math.min(items.get(item), price.mostOfOneKind()));
            open -= paid;
            double left = items.get(item) - paid;
            if (left <= NOTHING) fewerItems.remove(item);
            else fewerItems.put(item, left);
        }
        return new Offerings(fewerItems, fewerCreatures);
    }
}

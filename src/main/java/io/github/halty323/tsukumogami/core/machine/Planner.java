package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.machine.Rules.Rule;
import io.github.halty323.tsukumogami.core.machine.Stock.Chest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Decides what the cranes do next. It's the same every time for the same room.
 *
 * <p>First comes what plaques want to have somewhere, then what they want to have taken away, then what lies on the ground, and
 * then sorting. It always comes to rest.
 */
public final class Planner {
    /** @param tooMuchOf what takes up the most room, if something finds no place anymore */
    public record Plan(List<Move> moves, Optional<String> tooMuchOf) {}

    private final Stock stock;
    private final Rules rules;
    private final Homes homes;
    private @Nullable Sorting sorting;
    private boolean isTooFull;
    private boolean isJustSorting;
    private boolean hasGoneOn;

    private Planner(Stock stock, List<Plaque> plaques, Homes homes) {
        this.stock = stock;
        this.homes = homes;
        rules = new Rules(plaques, stock);
    }

    /**
     * @param homes  gets new entries when something needs a home
     * @param flying what other cranes are doing right now
     * @param cranes how many have nothing to do
     */
    public static Plan plan(Room room, Homes homes, Collection<Move> flying, int cranes) {
        var stock = new Stock(room, flying);
        var moves = new ArrayList<Move>();
        var planner = new Planner(stock, room.plaques(), homes);
        while (moves.size() < cranes) {
            var move = planner.next();
            if (move == null && planner.hasGoneOn) {
                planner = new Planner(stock, room.plaques(), homes);
                move = planner.next();
            }
            if (move == null) {
                boolean isStuck = planner.isTooFull && moves.isEmpty() && flying.isEmpty();
                return new Plan(moves, isStuck ? mostOf(stock) : Optional.empty());
            }
            moves.add(move);
            stock.land(move);
            if (moves.size() < cranes && !planner.goOn(move)) planner = new Planner(stock, room.plaques(), homes);
        }
        return new Plan(moves, Optional.empty());
    }

    private static Optional<String> mostOf(Stock stock) {
        var slots = new HashMap<String, Integer>();
        for (var chest : stock.chests) {
            if (chest.view.isMachine()) continue;
            for (var item : chest.items) {
                if (item != null) slots.merge(item.id(), 1, Integer::sum);
            }
        }
        return slots.entrySet().stream().max(Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey);
    }

    private @Nullable Move next() {
        isJustSorting = false;
        for (var rule : rules.brings) {
            var move = bring(rule);
            if (move != null) return move;
        }
        if (!rules.sorts.isEmpty() && sorting == null) sorting = new Sorting(stock, rules, homes, arriving());
        var move = takeAway();
        if (move == null) move = sweep();
        isJustSorting = move == null;
        return move == null && sorting != null ? sorting.next() : move;
    }

    /** Things that were only carried from one shelf to another change nothing else. @return whether this planner can go on */
    private boolean goOn(Move last) {
        if (!isJustSorting || !rules.countNothing()) return false;
        hasGoneOn = true;
        return switch (last) {
            case Move.Carry carry -> sorting.lookAgain(stock.byId.get(carry.from()), stock.byId.get(carry.to()));
            case Move.Swap swap -> sorting.lookAgain(stock.byId.get(swap.a()), stock.byId.get(swap.b()));
            case Move.PickUp pickUp -> false;
        };
    }

    // Bringing

    private @Nullable Move bring(Rule rule) {
        var to = stock.byId.get(rule.plaque.chest());
        if (!rule.isTrue || to.view.blocked()) return null;
        int wanted = rule.fewerThan == Integer.MAX_VALUE ? Integer.MAX_VALUE : rule.fewerThan - rule.count;
        Move best = null;
        int most = 0;
        boolean isTaken = false;
        for (var from : stock.chests) {
            if (from == to) continue;
            int[] taken = null;
            int[] free = null;
            for (int slot = 0; slot < from.size(); slot++) {
                var item = from.items[slot];
                if (item == null || !rule.matches(item)) continue;
                if (free == null) {
                    taken = rules.takenAway(from);
                    free = rules.free(from, rule.rank);
                }
                int amount = amount(rule, to, item, Math.min(free[slot], wanted));
                boolean isBetter = taken[slot] > 0 && !isTaken || amount > most && taken[slot] > 0 == isTaken;
                if (amount <= 0 || !isBetter) continue;
                best = new Move.Carry(from.id(), slot, to.id(), Move.ANYWHERE, amount);
                most = amount;
                isTaken = taken[slot] > 0;
            }
        }
        if (best != null) return best;
        for (var thing : stock.lying.values()) {
            if (!rule.matches(thing.item())) continue;
            int amount = amount(rule, to, thing.item(), Math.min(sweepable(thing), wanted));
            if (amount > 0) return new Move.PickUp(thing.id(), to.id(), amount);
        }
        return null;
    }

    private int amount(Rule rule, Chest to, ItemKey item, int wanted) {
        if (wanted <= 0 || rules.isLeftAlone(to, item)) return 0;
        return Math.min(Math.min(wanted, rules.mayStay(to, item)), to.room(item));
    }

    // Taking away

    private @Nullable Move takeAway() {
        for (var chest : stock.chests) {
            var taken = rules.takenAway(chest);
            for (int slot = 0; slot < taken.length; slot++) {
                if (taken[slot] <= 0) continue;
                var item = chest.items[slot];
                var to = placeFor(item, chest, taken[slot]);
                if (to != null) return new Move.Carry(chest.id(), slot, to.id(), Move.ANYWHERE, room(to, item, taken[slot]));
                isTooFull = true;
            }
        }
        return null;
    }

    private @Nullable Move sweep() {
        for (var thing : stock.lying.values()) {
            int amount = sweepable(thing);
            if (amount <= 0) continue;
            var to = placeFor(thing.item(), null, amount);
            if (to != null) return new Move.PickUp(thing.id(), to.id(), room(to, thing.item(), amount));
            isTooFull = true;
        }
        return null;
    }

    private int sweepable(Room.Lying thing) {
        if (rules.isLeftAloneEverywhere(thing.item())) return 0;
        int most = 0;
        for (var rule : rules.sweeps) {
            if (!rule.isTrue || !rule.matches(thing.item())) continue;
            most = Math.max(most, rule.fewerThan == Integer.MAX_VALUE ? thing.count() : Math.min(thing.count(), rule.fewerThan - rule.count));
        }
        return most;
    }

    /** What comes into the chests from outside. */
    private Map<ItemKey, Integer> arriving() {
        var arriving = new LinkedHashMap<ItemKey, Integer>();
        for (var chest : stock.chests) {
            var taken = rules.takenAway(chest);
            for (int slot = 0; slot < taken.length; slot++) {
                // What is in a sorted chest has been counted there.
                if (taken[slot] > 0 && rules.sorterOf(chest, chest.items[slot]) == null) arriving.merge(chest.items[slot], taken[slot], Integer::sum);
            }
        }
        for (var thing : stock.lying.values()) {
            int amount = sweepable(thing);
            if (amount > 0) arriving.merge(thing.item(), amount, Integer::sum);
        }
        return arriving;
    }

    private boolean isSorted(ItemKey item) {
        return sorting != null && rules.sorterOf(item) != null;
    }

    private int room(Chest to, ItemKey item, int amount) {
        return isSorted(item) ? sorting.room(item, to, amount) : Math.min(amount, to.room(item));
    }

    /** Its home, or else the chest with the most similar things. */
    private @Nullable Chest placeFor(ItemKey item, @Nullable Chest from, int amount) {
        if (isSorted(item)) return sorting.homeFor(item, amount);
        Chest best = null;
        int most = 0;
        for (var chest : stock.chests) {
            if (chest == from || chest.view.blocked() || !rules.isHomeFor(chest, item) || chest.room(item) <= 0) continue;
            int alike = 0;
            for (var other : chest.items) {
                if (other == null) continue;
                alike += other.id().equals(item.id()) ? 1_000 : other.group().equals(item.group()) ? 1 : 0;
            }
            if (best == null || alike > most) {
                best = chest;
                most = alike;
            }
        }
        return best;
    }
}

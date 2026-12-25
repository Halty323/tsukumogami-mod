package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.machine.Stock.Chest;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** What the plaques say about each chest. */
final class Rules {
    /** One plaque. */
    static final class Rule {
        final Plaque plaque;
        /** How many of its things are where it hangs. Only known if the plaque asks for that. */
        final int count;
        /** Smaller for plaques that count more. */
        final int rank;
        final int fewerThan;
        /** -1 if it doesn't ask for that. */
        final int moreThan;
        final boolean isRightMoment;
        final boolean isTrue;

        private Rule(Plaque plaque, int count, int rank) {
            this.plaque = plaque;
            this.count = count;
            this.rank = rank;
            fewerThan = plaque.sentence().fewerThan();
            moreThan = plaque.sentence().moreThan();
            isRightMoment = plaque.sentence().holds(plaque.moment());
            isTrue = isRightMoment && count > moreThan && count < fewerThan;
        }

        boolean matches(ItemKey item) {
            return plaque.sentence().target().matches(item);
        }
    }

    private static final int NO_LIMIT = Integer.MAX_VALUE;

    private final Stock stock;
    /** In the order of the plaques. */
    final List<Rule> brings;
    final List<Rule> sweeps;
    final List<Rule> sorts;
    private final List<List<Rule>> bringsTo = new ArrayList<>();
    private final List<List<Rule>> takesFrom = new ArrayList<>();
    private final List<List<Rule>> leavesAlone = new ArrayList<>();
    private final List<Rule> leavesEverywhere;
    private boolean countsNothing = true;

    Rules(List<Plaque> plaques, Stock stock) {
        this.stock = stock;
        brings = rules(plaques, Carrying.BRING);
        sweeps = rules(plaques, Carrying.SWEEP);
        sorts = rules(plaques, Carrying.SORT);
        var takes = rules(plaques, Carrying.TAKE);
        var leaves = rules(plaques, Carrying.LEAVE);
        leavesEverywhere = leaves.stream().filter(rule -> rule.plaque.isOnTheStand()).toList();
        for (var chest : stock.chests) {
            bringsTo.add(at(brings, chest));
            takesFrom.add(at(takes, chest));
            leavesAlone.add(at(leaves, chest));
        }
    }

    private static List<Rule> at(List<Rule> rules, Chest chest) {
        if (rules.isEmpty()) return List.of();
        return rules.stream().filter(rule -> rule.plaque.chest() == chest.id()).toList();
    }

    private List<Rule> rules(List<Plaque> plaques, Carrying action) {
        var rules = new ArrayList<Rule>();
        for (var plaque : plaques) {
            if (plaque.sentence().action() != action || plaque.sentence().problem().isPresent()) continue;
            if (plaque.isOnTheStand()) {
                if (!plaque.sentence().fits(Hanging.STAND)) continue;
            } else {
                var chest = stock.byId.get(plaque.chest());
                if (chest == null || !plaque.sentence().fits(chest.view.isMachine() ? Hanging.MACHINE : Hanging.CHEST)) continue;
            }
            rules.add(new Rule(plaque, count(plaque), rules.size()));
        }
        return rules;
    }

    /** Whether no plaque counts anything, so that it doesn't matter how many things are where. */
    boolean countNothing() {
        return countsNothing;
    }

    private int count(Plaque plaque) {
        // Counting everything takes a while.
        var sentence = plaque.sentence();
        if (sentence.fewerThan() == NO_LIMIT && sentence.moreThan() < 0) return 0;
        countsNothing = false;
        int count = 0;
        for (var chest : stock.chests) {
            if (isAbout(plaque, chest)) count += chest.count(sentence.target());
        }
        return count;
    }

    private static boolean isAbout(Plaque plaque, Chest chest) {
        if (plaque.isOnTheStand()) return !chest.view.isMachine();
        return plaque.chest() == chest.id() || plaque.sentence().action() == Carrying.SORT && plaque.around().contains(chest.id());
    }

    boolean isLeftAlone(Chest chest, ItemKey item) {
        return isLeftAloneEverywhere(item) || isAnyAbout(leavesAlone.get(chest.index), item);
    }

    boolean isLeftAloneEverywhere(ItemKey item) {
        return isAnyAbout(leavesEverywhere, item);
    }

    private static boolean isAnyAbout(List<Rule> rules, ItemKey item) {
        for (var rule : rules) {
            if (rule.isTrue && rule.matches(item)) return true;
        }
        return false;
    }

    /** Whether things that nobody has asked for may live here. It doesn't depend on the moment, so that homes stay. */
    boolean isHomeFor(Chest chest, ItemKey item) {
        if (chest.view.isMachine() || !bringsTo.get(chest.index).isEmpty()) return false;
        for (var rule : takesFrom.get(chest.index)) {
            if (rule.matches(item)) return false;
        }
        for (var rule : leavesAlone.get(chest.index)) {
            if (rule.matches(item)) return false;
        }
        return true;
    }

    /** How many more of it another plaque lets stay here. Taking away beats bringing. */
    int mayStay(Chest chest, ItemKey item) {
        int most = NO_LIMIT;
        for (var rule : takesFrom.get(chest.index)) {
            if (rule.isRightMoment && rule.matches(item)) {
                most = Math.min(most, rule.moreThan < 0 ? 0 : Math.max(0, rule.moreThan - rule.count));
            }
        }
        return most;
    }

    /** The plaque whose sorting this thing follows. */
    @Nullable Rule sorterOf(Chest chest, ItemKey item) {
        if (chest.view.isMachine()) return null;
        for (var rule : sorts) {
            if (rule.isTrue && isAbout(rule.plaque, chest) && rule.matches(item)) return rule;
        }
        return null;
    }

    /** The plaque that finds a home for something from outside of the chests. */
    @Nullable Rule sorterOf(ItemKey item) {
        for (var rule : sorts) {
            if (rule.isTrue && rule.matches(item)) return rule;
        }
        return null;
    }

    /** How many things in each slot a plaque wants to have taken away. */
    int[] takenAway(Chest chest) {
        var taken = new int[chest.size()];
        if (chest.view.blocked()) return taken;
        for (var rule : takesFrom.get(chest.index)) {
            if (!rule.isTrue) continue;
            int left = rule.moreThan < 0 ? NO_LIMIT : rule.count - rule.moreThan;
            for (int slot = chest.size() - 1; slot >= 0 && left > 0; slot--) {
                var item = chest.items[slot];
                if (item == null || !rule.matches(item)) continue;
                int here = Math.min(chest.counts[slot], left);
                left -= here;
                if (mayTouch(chest, slot)) taken[slot] = Math.max(taken[slot], here);
            }
        }
        return taken;
    }

    /**
     * How many things in each slot may go somewhere else.
     *
     * @param rank only plaques before this one keep what they have asked for
     */
    int[] free(Chest chest, int rank) {
        var free = takenAway(chest);
        if (chest.view.isMachine() || chest.view.blocked()) return free;
        var brought = bringsTo.get(chest.index);
        var keepers = brought.isEmpty() ? brought : brought.stream()
                .filter(rule -> rule.rank < rank && rule.isRightMoment && rule.count > rule.moreThan).toList();
        var extra = keepers.stream().mapToInt(rule -> rule.fewerThan == NO_LIMIT ? 0 : Math.max(0, rule.count - rule.fewerThan)).toArray();
        for (int slot = chest.size() - 1; slot >= 0; slot--) {
            var item = chest.items[slot];
            if (item == null) continue;
            int here = chest.counts[slot];
            for (int i = 0; i < extra.length; i++) {
                if (keepers.get(i).matches(item)) here = Math.min(here, extra[i]);
            }
            for (int i = 0; i < extra.length; i++) {
                if (keepers.get(i).matches(item)) extra[i] -= here;
            }
            if (mayTouch(chest, slot)) free[slot] = Math.max(free[slot], here);
        }
        return free;
    }

    private boolean mayTouch(Chest chest, int slot) {
        return !chest.busy[slot] && chest.view.door().gives(slot) && !isLeftAlone(chest, chest.items[slot]);
    }
}

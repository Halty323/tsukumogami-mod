package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.machine.Rules.Rule;
import io.github.halty323.tsukumogami.core.machine.Stock.Chest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Brings every kind of item into its own chest. */
final class Sorting {
    /**
     * @param variant of the item that was here when this was noted
     * @param free    how many of them may be moved
     * @param counted how many of them need room
     */
    private record Stack(Tenant tenant, Chest chest, int slot, int variant, int free, int counted) {
        /** There's only one in each slot. */
        @Override
        public boolean equals(Object other) {
            return other instanceof Stack stack && stack.chest == chest && stack.slot == slot;
        }

        @Override
        public int hashCode() {
            return chest.index * 31 * 31 + slot;
        }

        ItemKey item() {
            return chest.items[slot];
        }

        int count() {
            return chest.counts[slot];
        }

        boolean isFree() {
            return free == count();
        }

        boolean isFull() {
            return count() >= Math.min(item().most(), chest.view.slots().get(slot).limit());
        }
    }

    /** One kind of item, and one plaque that wants it to be sorted. */
    final class Tenant {
        final String id;
        final String group;
        final List<Chest> homes = new ArrayList<>();
        /** How many slots it needs in each home. */
        final Map<Chest, Integer> quota = new HashMap<>();
        /** How many slots it needs in all. */
        int need;
        int homeless;
        private final Rule sorter;
        private final List<Stack> stacks = new ArrayList<>();
        private final Map<Integer, Integer> variants = new HashMap<>();
        private final Map<Chest, Integer> counts = new HashMap<>();
        private final Map<Chest, Integer> slots = new HashMap<>();
        private int most;
        private @Nullable List<Chest> allowed;

        private Tenant(ItemKey item, Rule sorter) {
            id = item.id();
            group = item.group();
            most = item.most();
            this.sorter = sorter;
        }

        boolean mayLiveIn(Chest chest) {
            var item = new ItemKey(id, group, 0, most);
            return rules.isHomeFor(chest, item) && rules.sorterOf(chest, item) == sorter;
        }

        /** Where it may live. It takes a while to find out, and most know their home already. */
        List<Chest> allowed() {
            if (allowed == null) allowed = stock.chests.stream().filter(this::mayLiveIn).toList();
            return allowed;
        }

        int countIn(Chest chest) {
            return counts.getOrDefault(chest, 0);
        }

        int mostInOneChest() {
            return counts.values().stream().mapToInt(count -> count).max().orElse(0);
        }

        private void add(ItemKey item, int count) {
            variants.merge(item.variant(), count, Integer::sum);
            most = Math.min(most, item.most());
        }

        private int slotsNeeded() {
            int slots = 0;
            for (int count : variants.values()) slots += Math.ceilDiv(count, most);
            return slots;
        }
    }

    private record Key(String item, int sorter) {}

    private final Stock stock;
    private final Rules rules;
    private final Map<Key, Tenant> byKey = new HashMap<>();
    private final List<Tenant> tenants;
    /** The sorted stacks in each chest. */
    private final List<List<Stack>> stacks = new ArrayList<>();
    /** How many slots there are for things that are sorted. */
    private final int[] sizes;
    /** How many of these are needed. */
    private final int[] taken;

    /** @param arriving things from outside, which need a home, too */
    Sorting(Stock stock, Rules rules, Homes homes, Map<ItemKey, Integer> arriving) {
        this.stock = stock;
        this.rules = rules;
        sizes = new int[stock.chests.size()];
        taken = new int[stock.chests.size()];
        for (var chest : stock.chests) {
            stacks.add(new ArrayList<>());
            look(chest);
        }
        arriving.forEach((item, count) -> {
            var sorter = rules.sorterOf(item);
            if (sorter != null) byKey.computeIfAbsent(new Key(item.id(), sorter.rank), key -> new Tenant(item, sorter)).add(item, count);
        });
        tenants = byKey.values().stream().sorted(Comparator.comparingInt((Tenant tenant) -> tenant.sorter.rank).thenComparing(tenant -> tenant.id)).toList();
        for (var tenant : tenants) tenant.need = tenant.slotsNeeded();
        homes.settle(tenants, stock.chests, sizes);
        for (var tenant : tenants) tenant.quota.forEach((home, slots) -> taken[home.index] += slots);
    }

    /** Notes everything in this chest that is sorted. */
    private void look(Chest chest) {
        var here = stacks.get(chest.index);
        sizes[chest.index] = chest.size();
        var free = rules.free(chest, Integer.MAX_VALUE);
        for (int slot = 0; slot < chest.size(); slot++) {
            var item = chest.items[slot];
            if (item == null) continue;
            var sorter = rules.sorterOf(chest, item);
            boolean isSorted = sorter != null && !rules.isLeftAloneEverywhere(item) && (free[slot] > 0 || chest.busy[slot] || chest.view.blocked());
            if (!isSorted) {
                sizes[chest.index]--;
                continue;
            }
            var tenant = byKey.computeIfAbsent(new Key(item.id(), sorter.rank), key -> new Tenant(item, sorter));
            var stack = new Stack(tenant, chest, slot, item.variant(), free[slot],
                    chest.busy[slot] || chest.view.blocked() ? chest.counts[slot] : free[slot]);
            tenant.add(item, stack.counted());
            tenant.counts.merge(chest, stack.counted(), Integer::sum);
            tenant.slots.merge(chest, 1, Integer::sum);
            tenant.stacks.add(stack);
            here.add(stack);
        }
    }

    /**
     * Looks only at the two chests that a crane has just been to. That's a lot faster than looking at all of them.
     *
     * @return whether that was enough
     */
    boolean lookAgain(Chest a, Chest b) {
        int known = byKey.size();
        int sizeA = sizes[a.index];
        int sizeB = sizes[b.index];
        var both = a == b ? List.of(a) : List.of(a, b);
        var changed = new LinkedHashSet<Tenant>();
        for (var chest : both) {
            for (var stack : stacks.get(chest.index)) {
                var tenant = stack.tenant();
                changed.add(tenant);
                tenant.variants.merge(stack.variant(), -stack.counted(), Integer::sum);
                tenant.counts.remove(chest);
                tenant.slots.remove(chest);
            }
            stacks.get(chest.index).clear();
        }
        for (var tenant : changed) tenant.stacks.removeIf(stack -> stack.chest() == a || stack.chest() == b);
        both.forEach(this::look);
        for (var chest : both) stacks.get(chest.index).forEach(stack -> changed.add(stack.tenant()));
        for (var tenant : changed) {
            tenant.stacks.sort(Comparator.comparingInt((Stack stack) -> stack.chest().index).thenComparingInt(Stack::slot));
            if (tenant.slotsNeeded() != tenant.need) return false;
        }
        return known == byKey.size() && sizeA == sizes[a.index] && sizeB == sizes[b.index];
    }

    /** Where something from outside goes. Empty if there's no room for it right now. */
    @Nullable Chest homeFor(ItemKey item, int amount) {
        var sorter = rules.sorterOf(item);
        var tenant = sorter == null ? null : byKey.get(new Key(item.id(), sorter.rank));
        if (tenant == null) return null;
        return tenant.homes.stream().filter(home -> room(tenant, home, item, amount) > 0).findFirst().orElse(null);
    }

    int room(ItemKey item, Chest home, int amount) {
        var sorter = rules.sorterOf(item);
        return room(byKey.get(new Key(item.id(), sorter.rank)), home, item, amount);
    }

    private int room(Tenant tenant, Chest home, ItemKey item, int amount) {
        if (home.view.blocked()) return 0;
        boolean mayTakeASlot = stacksIn(tenant, home) < allowance(tenant, home) && home.hasEmptySlot();
        return Math.min(amount, mayTakeASlot ? home.room(item) : home.roomOnTop(item));
    }

    private int stacksIn(Tenant tenant, Chest chest) {
        return tenant.slots.getOrDefault(chest, 0);
    }

    /** How many slots it may use here without taking anything away from others. */
    private int allowance(Tenant tenant, Chest home) {
        if (home.view.isFarAway()) return Integer.MAX_VALUE;
        var own = tenant.quota.get(home);
        return own == null ? 0 : sizes[home.index] - (taken[home.index] - own);
    }

    /** Stacks that are in the wrong chest, or too many in the right one. */
    private Set<Stack> misplaced(boolean strictly) {
        var misplaced = new LinkedHashSet<Stack>();
        for (var tenant : tenants) {
            Chest chest = null;
            int left = 0;
            // They are in the order of the chests.
            for (var stack : tenant.stacks) {
                if (stack.chest() != chest) {
                    chest = stack.chest();
                    left = !tenant.homes.contains(chest) ? 0 : strictly ? tenant.quota.getOrDefault(chest, 0) : allowance(tenant, chest);
                }
                if (left-- <= 0) misplaced.add(stack);
            }
        }
        return misplaced;
    }

    @Nullable Move next() {
        var move = next(misplaced(false));
        // Somebody may be in the way of others without being wrong.
        return move != null ? move : next(misplaced(true));
    }

    private @Nullable Move next(Set<Stack> misplaced) {
        for (var stack : misplaced) {
            if (stack.free() == 0) continue;
            for (var home : stack.tenant().homes) {
                int amount = home == stack.chest() ? 0 : room(stack.tenant(), home, stack.item(), stack.free());
                if (amount > 0) return new Move.Carry(stack.chest().id(), stack.slot(), home.id(), Move.ANYWHERE, amount);
            }
        }
        for (var stack : misplaced) {
            var move = swap(stack, misplaced);
            if (move != null) return move;
        }
        Tenant last = null;
        for (var stack : misplaced) {
            if (stack.tenant() == last) continue;
            last = stack.tenant();
            var move = merge(last, misplaced);
            if (move != null) return move;
        }
        return null;
    }

    /** Trades places with something else that is wrong there. */
    private @Nullable Move swap(Stack stack, Set<Stack> misplaced) {
        if (!stack.isFree()) return null;
        var tenant = stack.tenant();
        for (var home : tenant.homes) {
            if (home == stack.chest() || home.view.blocked() || stacksIn(tenant, home) >= allowance(tenant, home)) continue;
            Stack best = null;
            for (var other : stacks.get(home.index)) {
                if (other.tenant() == tenant || !other.isFree() || !misplaced.contains(other) || rules.isLeftAlone(stack.chest(), other.item())) continue;
                if (best == null || other.tenant().homes.contains(stack.chest())) best = other;
            }
            if (best != null) return new Move.Swap(stack.chest().id(), stack.slot(), home.id(), best.slot());
        }
        return null;
    }

    /** Puts two halves together, so that there's one more slot. */
    private static @Nullable Move merge(Tenant tenant, Set<Stack> misplaced) {
        Stack to = null;
        Stack from = null;
        for (var one : tenant.stacks) {
            if (one.isFull() || one.chest().view.blocked()) continue;
            for (var other : tenant.stacks) {
                if (other == one || other.isFull() || other.free() == 0 || !Stock.isSame(one.item(), other.item())) continue;
                // Things go from wrong places to right ones, and from small piles to large ones.
                if (misplaced.contains(one) && !misplaced.contains(other)) continue;
                if (to == null || one.count() > to.count()) {
                    to = one;
                    from = other;
                }
            }
        }
        if (to == null) return null;
        int room = to.chest().roomIn(to.slot(), to.item());
        return new Move.Carry(from.chest().id(), from.slot(), to.chest().id(), to.slot(), Math.min(from.free(), room));
    }
}

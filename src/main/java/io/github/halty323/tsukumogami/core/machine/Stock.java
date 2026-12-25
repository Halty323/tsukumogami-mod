package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.machine.Room.Lying;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** The planner's own copy of a room, in which all cranes have already landed. */
final class Stock {
    static final class Chest {
        final ChestView view;
        final int index;
        final ItemKey[] items;
        final int[] counts;
        /** Slots that a crane is on its way to or from. Nothing else is taken out of them. */
        final boolean[] busy;
        /** Slots that will be empty soon, but aren't yet. */
        final boolean[] leaving;

        private Chest(ChestView view, int index) {
            this.view = view;
            this.index = index;
            int size = view.slots().size();
            items = new ItemKey[size];
            counts = new int[size];
            busy = new boolean[size];
            leaving = new boolean[size];
            for (int i = 0; i < size; i++) {
                var slot = view.slots().get(i);
                if (slot.item() == null || slot.count() <= 0) continue;
                items[i] = slot.item();
                counts[i] = slot.count();
            }
        }

        int id() {
            return view.id();
        }

        int size() {
            return items.length;
        }

        int count(Target target) {
            int count = 0;
            for (int i = 0; i < items.length; i++) {
                if (items[i] != null && target.matches(items[i])) count += counts[i];
            }
            return count;
        }

        boolean hasEmptySlot() {
            for (int i = 0; i < items.length; i++) {
                if (isEmpty(i)) return true;
            }
            return false;
        }

        private boolean isEmpty(int slot) {
            return items[slot] == null && !leaving[slot];
        }

        /** How many more of it fit into this slot. */
        int roomIn(int slot, ItemKey item) {
            if (!view.door().takes(slot, item)) return 0;
            int most = Math.min(item.most(), view.slots().get(slot).limit());
            if (isEmpty(slot)) return most;
            return isSame(items[slot], item) ? Math.max(0, most - counts[slot]) : 0;
        }

        int room(ItemKey item) {
            int room = 0;
            for (int i = 0; i < items.length; i++) room += roomIn(i, item);
            return room;
        }

        /** How many fit into slots that already have some of it. */
        int roomOnTop(ItemKey item) {
            int room = 0;
            for (int i = 0; i < items.length; i++) {
                if (items[i] != null) room += roomIn(i, item);
            }
            return room;
        }

        private void put(ItemKey item, int amount) {
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < items.length && amount > 0; i++) {
                    if ((items[i] == null) == (pass == 0)) continue;
                    amount -= putInto(i, item, amount);
                }
            }
        }

        private int putInto(int slot, ItemKey item, int amount) {
            int fits = Math.min(amount, roomIn(slot, item));
            if (fits <= 0) return 0;
            items[slot] = item;
            counts[slot] += fits;
            busy[slot] = true;
            return fits;
        }
    }

    final List<Chest> chests = new ArrayList<>();
    final Map<Integer, Chest> byId = new LinkedHashMap<>();
    final Map<Integer, Lying> lying = new LinkedHashMap<>();

    Stock(Room room, Collection<Move> flying) {
        for (var view : room.chests()) {
            var chest = new Chest(view, chests.size());
            chests.add(chest);
            byId.put(view.id(), chest);
        }
        for (var thing : room.lying()) lying.put(thing.id(), thing);
        flying.forEach(this::land);
    }

    static boolean isSame(@Nullable ItemKey a, ItemKey b) {
        return a == b || a != null && a.variant() == b.variant() && a.id().equals(b.id());
    }

    /** Something may have changed since the crane started. Then nothing happens. */
    void land(Move move) {
        switch (move) {
            case Move.Carry carry -> {
                var from = byId.get(carry.from());
                var to = byId.get(carry.to());
                if (from == null || to == null || carry.fromSlot() >= from.size() || from.items[carry.fromSlot()] == null) return;
                var item = from.items[carry.fromSlot()];
                int amount = Math.min(carry.amount(), from.counts[carry.fromSlot()]);
                take(from, carry.fromSlot(), amount);
                if (carry.toSlot() == Move.ANYWHERE) to.put(item, amount);
                else if (carry.toSlot() < to.size()) to.putInto(carry.toSlot(), item, amount);
            }
            case Move.Swap swap -> {
                var a = byId.get(swap.a());
                var b = byId.get(swap.b());
                if (a == null || b == null || swap.slotA() >= a.size() || swap.slotB() >= b.size()) return;
                var item = a.items[swap.slotA()];
                int count = a.counts[swap.slotA()];
                a.items[swap.slotA()] = b.items[swap.slotB()];
                a.counts[swap.slotA()] = b.counts[swap.slotB()];
                b.items[swap.slotB()] = item;
                b.counts[swap.slotB()] = count;
                a.busy[swap.slotA()] = true;
                b.busy[swap.slotB()] = true;
            }
            case Move.PickUp pickUp -> {
                var thing = lying.get(pickUp.lying());
                var to = byId.get(pickUp.to());
                if (thing == null || to == null) return;
                // The rest waits until the crane has been here.
                lying.remove(thing.id());
                to.put(thing.item(), Math.min(pickUp.amount(), thing.count()));
            }
        }
    }

    private static void take(Chest chest, int slot, int amount) {
        chest.counts[slot] -= amount;
        chest.busy[slot] = true;
        if (chest.counts[slot] > 0) return;
        chest.items[slot] = null;
        chest.leaving[slot] = true;
    }
}

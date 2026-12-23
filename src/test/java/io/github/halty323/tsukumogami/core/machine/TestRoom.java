package io.github.halty323.tsukumogami.core.machine;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.halty323.tsukumogami.core.machine.Condition.Moment;
import io.github.halty323.tsukumogami.core.machine.Room.Lying;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;

/** A room full of chests, in which cranes really carry things. */
final class TestRoom {
    static final int LIMIT = 64;

    static final class Box {
        final int id;
        final boolean isMachine;
        final ItemKey[] items;
        final int[] counts;
        final ChestView.Door door;
        boolean blocked;
        boolean isFarAway;

        private Box(int id, boolean isMachine, int size, ChestView.Door door) {
            this.id = id;
            this.isMachine = isMachine;
            this.door = door;
            items = new ItemKey[size];
            counts = new int[size];
        }

        int count(String id) {
            int count = 0;
            for (int i = 0; i < items.length; i++) {
                if (items[i] != null && items[i].id().equals(id)) count += counts[i];
            }
            return count;
        }

        Set<String> kinds() {
            var kinds = new TreeSet<String>();
            for (var item : items) {
                if (item != null) kinds.add(item.id());
            }
            return kinds;
        }

        Set<String> groups() {
            var groups = new TreeSet<String>();
            for (var item : items) {
                if (item != null) groups.add(item.group());
            }
            return groups;
        }

        private ChestView view() {
            var slots = new ArrayList<Slot>();
            for (int i = 0; i < items.length && !isFarAway; i++) slots.add(new Slot(items[i], counts[i], LIMIT));
            return new ChestView(id, isMachine, slots, blocked || isFarAway, door);
        }

        /** @return how many there was no room for */
        private int put(ItemKey item, int toSlot, int amount) {
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < items.length && amount > 0; i++) {
                    if (toSlot != Move.ANYWHERE && toSlot != i || (items[i] == null) == (pass == 0) || !door.takes(i, item)) continue;
                    if (items[i] != null && !Stock.isSame(items[i], item)) continue;
                    int fits = Math.min(amount, Math.min(LIMIT, item.most()) - counts[i]);
                    items[i] = item;
                    counts[i] += fits;
                    amount -= fits;
                }
            }
            return amount;
        }

        private void take(int slot, int amount) {
            counts[slot] -= amount;
            if (counts[slot] == 0) items[slot] = null;
        }
    }

    final Map<Integer, Box> boxes = new LinkedHashMap<>();
    final List<Plaque> plaques = new ArrayList<>();
    final Map<Integer, Lying> lying = new LinkedHashMap<>();
    Homes homes = new Homes();
    Moment moment = new Moment(true, false, false);
    int cranes = 1;
    private Optional<String> tooMuchOf = Optional.empty();
    int moves;

    /** The first letter is the group, so "ore_iron" is an "ore". */
    static ItemKey item(String id) {
        return new ItemKey(id, id.substring(0, Math.max(1, id.indexOf('_'))), 0, 64);
    }

    static ItemKey tool(String id, int variant) {
        return new ItemKey(id, id.substring(0, Math.max(1, id.indexOf('_'))), variant, 1);
    }

    Box chest(int size) {
        return add(false, size, ChestView.Door.OPEN);
    }

    Box machine(int size, ChestView.Door door) {
        return add(true, size, door);
    }

    private Box add(boolean isMachine, int size, ChestView.Door door) {
        var box = new Box(boxes.size() + 1, isMachine, size, door);
        boxes.put(box.id, box);
        return box;
    }

    TestRoom put(Box box, int slot, ItemKey item, int count) {
        box.items[slot] = item;
        box.counts[slot] = count;
        return this;
    }

    TestRoom put(Box box, ItemKey item, int count) {
        assertTrue(box.put(item, Move.ANYWHERE, count) == 0, "the chest of the test is full");
        return this;
    }

    void lie(ItemKey item, int count) {
        lying.put(lying.size() + 1, new Lying(lying.size() + 1, item, count));
    }

    TestRoom hang(@Nullable Box box, Action action, Target target, Condition... conditions) {
        int chest = box == null ? Plaque.ON_THE_STAND : box.id;
        var when = conditions.length == 0 ? List.<Condition>of(new Condition.Always()) : List.of(conditions);
        plaques.add(new Plaque(plaques.size() + 1, new Sentence(action, target, when), chest, box == null ? Set.of() : Set.of(box.id), moment));
        return this;
    }

    TestRoom hang(@Nullable Box box, Action action) {
        return hang(box, action, new Target.Everything());
    }

    Room view() {
        var now = plaques.stream().map(plaque -> new Plaque(plaque.id(), plaque.sentence(), plaque.chest(), plaque.around(), moment)).toList();
        return new Room(now, boxes.values().stream().map(Box::view).toList(), List.copyOf(lying.values()));
    }

    /** Lets the cranes fly until there is nothing left to do. */
    TestRoom run() {
        int stacks = boxes.values().stream().mapToInt(box -> (int) Arrays.stream(box.items).filter(item -> item != null).count()).sum() + lying.size();
        run(Math.max(8, 4 * stacks));
        return this;
    }

    void run(int most) {
        moves = 0;
        var flying = new ArrayDeque<Move>();
        while (true) {
            if (flying.size() < cranes) {
                var plan = Planner.plan(view(), homes, flying, cranes - flying.size());
                flying.addAll(plan.moves());
                tooMuchOf = plan.tooMuchOf();
            }
            if (flying.isEmpty()) return;
            land(flying.poll());
            moves++;
            if (moves > most) throw new AssertionError("It doesn't come to rest after " + most + " moves. The next ones are "
                    + Planner.plan(view(), homes, flying, 4).moves());
        }
    }

    private void land(Move move) {
        switch (move) {
            case Move.Carry carry -> {
                var from = boxes.get(carry.from());
                var item = from.items[carry.fromSlot()];
                assertTrue(item != null && from.counts[carry.fromSlot()] >= carry.amount() && carry.amount() > 0, () -> "nothing to carry: " + carry);
                assertTrue(!from.blocked && !boxes.get(carry.to()).blocked, () -> "it touches a blocked chest: " + carry);
                assertTrue(from.door.gives(carry.fromSlot()), () -> "it doesn't come out: " + carry);
                from.take(carry.fromSlot(), carry.amount());
                int left = boxes.get(carry.to()).put(item, carry.toSlot(), carry.amount());
                assertTrue(left == 0, () -> "there's no room for " + carry);
            }
            case Move.Swap swap -> {
                var a = boxes.get(swap.a());
                var b = boxes.get(swap.b());
                assertTrue(!a.blocked && !b.blocked && !a.isMachine && !b.isMachine, () -> "it touches a blocked chest: " + swap);
                var item = a.items[swap.slotA()];
                int count = a.counts[swap.slotA()];
                assertTrue(item != null && b.items[swap.slotB()] != null, () -> "nothing to swap: " + swap);
                put(a, swap.slotA(), b.items[swap.slotB()], b.counts[swap.slotB()]);
                put(b, swap.slotB(), item, count);
            }
            case Move.PickUp pickUp -> {
                var thing = lying.remove(pickUp.lying());
                assertTrue(thing != null && pickUp.amount() > 0 && pickUp.amount() <= thing.count(), () -> "nothing to pick up: " + pickUp);
                if (pickUp.amount() < thing.count()) {
                    lying.put(thing.id(), new Lying(thing.id(), thing.item(), thing.count() - pickUp.amount()));
                }
                int left = boxes.get(pickUp.to()).put(thing.item(), Move.ANYWHERE, pickUp.amount());
                assertTrue(left == 0, () -> "there's no room for " + pickUp);
            }
        }
    }

    Optional<String> tooMuchOf() {
        return tooMuchOf;
    }

    /** What there is, wherever it is. */
    Map<ItemKey, Integer> all() {
        var all = new HashMap<ItemKey, Integer>();
        for (var box : boxes.values()) {
            for (int i = 0; i < box.items.length; i++) {
                if (box.items[i] != null) all.merge(box.items[i], box.counts[i], Integer::sum);
            }
        }
        for (var thing : lying.values()) all.merge(thing.item(), thing.count(), Integer::sum);
        return all;
    }

    /** The chests of each kind. */
    Map<String, Set<Integer>> places() {
        var places = new TreeMap<String, Set<Integer>>();
        for (var box : boxes.values()) {
            for (var kind : box.kinds()) places.computeIfAbsent(kind, id -> new TreeSet<>()).add(box.id);
        }
        return places;
    }

    @Override
    public String toString() {
        var text = new StringBuilder();
        for (var plaque : plaques) text.append(plaque.chest()).append(": ").append(plaque.sentence()).append('\n');
        for (var box : boxes.values()) {
            text.append(box.id).append(box.isMachine ? " (machine):" : ":");
            for (int i = 0; i < box.items.length; i++) {
                text.append(' ').append(box.items[i] == null ? "-" : box.items[i].id() + (box.items[i].variant() == 0 ? "" : "/" + box.items[i].variant())
                        + "*" + box.counts[i]);
            }
            text.append('\n');
        }
        return text.append("lying: ").append(lying.values()).append("\nhomes: ").append(homes.all()).toString();
    }
}

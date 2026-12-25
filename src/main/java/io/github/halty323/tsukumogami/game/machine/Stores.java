package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.machine.Carrying;
import io.github.halty323.tsukumogami.core.machine.ItemKey;
import io.github.halty323.tsukumogami.core.machine.Plaque;
import io.github.halty323.tsukumogami.core.machine.Target;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The chests of a place, for everybody who works there and isn't a crane. What a plaque leaves alone stays alone, and so does an open chest. */
final class Stores {
    /** Where something was found. */
    record Found(Storage storage, int slot, ItemResource item, int count) {}

    private final ServerLevel level;
    private final Place place;
    private long lookedAt = Long.MIN_VALUE;
    private List<Plaque> sentences = List.of();

    Stores(ServerLevel level, Place place) {
        this.level = level;
        this.place = place;
    }

    // What the plaques say

    private List<Plaque> sentences() {
        if (lookedAt != level.getGameTime()) {
            lookedAt = level.getGameTime();
            sentences = place.sentences().stream().filter(plaque -> plaque.sentence().problem().isEmpty()
                    && plaque.sentence().holds(plaque.moment())).toList();
        }
        return sentences;
    }

    private boolean isLeftAlone(Storage storage, ItemKey item) {
        return sentences().stream().anyMatch(plaque -> plaque.sentence().action() == Carrying.LEAVE
                && (plaque.isOnTheStand() || plaque.chest() == storage.id()) && plaque.sentence().target().matches(item));
    }

    /** Whether nobody has asked to have only something else there. */
    private boolean mayLive(Storage storage, ItemKey item) {
        boolean isAskedFor = false;
        boolean asksForOthers = false;
        for (var plaque : sentences()) {
            if (plaque.chest() != storage.id()) continue;
            boolean matches = plaque.sentence().target().matches(item);
            if (plaque.sentence().action() == Carrying.TAKE && matches) return false;
            if (plaque.sentence().action() != Carrying.BRING) continue;
            if (matches && plaque.sentence().fewerThan() == Integer.MAX_VALUE) isAskedFor = true;
            else asksForOthers = true;
        }
        return isAskedFor || !asksForOthers;
    }

    private boolean isReady(Storage storage) {
        return place.isStillThere(storage) && !place.cranes().isBusy(storage);
    }

    private List<Storage> chests() {
        return place.containers().stream().filter(storage -> !storage.isMachine() && isReady(storage)).toList();
    }

    // Counting and taking

    /** How many of it are in all chests, no matter who may touch them. */
    int count(Predicate<Item> wanted) {
        int count = 0;
        for (var storage : place.containers()) {
            if (!storage.isMachine()) count += count(storage, wanted);
        }
        return count;
    }

    int count(Storage storage, Predicate<Item> wanted) {
        if (place.isFar(storage)) return 0;
        int count = 0;
        var slots = storage.slots(level);
        for (int slot = 0; slot < slots.size(); slot++) {
            var item = slots.getResource(slot);
            if (!item.isEmpty() && wanted.test(item.getItem())) count += slots.getAmountAsInt(slot);
        }
        return count;
    }

    static Predicate<Item> about(Target target) {
        return item -> target.matches(Rows.key(item));
    }

    /** The first one that somebody may take out of any chest. */
    Optional<Found> find(Predicate<ItemResource> wanted) {
        for (var storage : chests()) {
            var found = find(storage, wanted);
            if (found.isPresent()) return found;
        }
        return Optional.empty();
    }

    Optional<Found> find(Storage storage, Predicate<ItemResource> wanted) {
        if (!isReady(storage)) return Optional.empty();
        var slots = storage.slots(level);
        for (int slot = 0; slot < slots.size(); slot++) {
            var item = slots.getResource(slot);
            if (item.isEmpty() || !wanted.test(item) || isLeftAlone(storage, Rows.key(item.getItem()))) continue;
            return Optional.of(new Found(storage, slot, item, slots.getAmountAsInt(slot)));
        }
        return Optional.empty();
    }

    /** Everything that somebody may take out of this chest. */
    List<Found> all(Storage storage) {
        var all = new ArrayList<Found>();
        if (!isReady(storage)) return all;
        var slots = storage.slots(level);
        for (int slot = 0; slot < slots.size(); slot++) {
            var item = slots.getResource(slot);
            if (!item.isEmpty() && !isLeftAlone(storage, Rows.key(item.getItem()))) all.add(new Found(storage, slot, item, slots.getAmountAsInt(slot)));
        }
        return all;
    }

    /** Only to look at, also what nobody may touch. In one chest, or in all of them. */
    List<ItemStack> see(Optional<Storage> only, Predicate<ItemResource> wanted) {
        var seen = new ArrayList<ItemStack>();
        for (var storage : only.map(List::of).orElse(place.containers())) {
            if (place.isFar(storage) || only.isEmpty() && storage.isMachine()) continue;
            var slots = storage.slots(level);
            for (int slot = 0; slot < slots.size(); slot++) {
                var item = slots.getResource(slot);
                if (!item.isEmpty() && wanted.test(item)) seen.add(item.toStack());
            }
        }
        return seen;
    }

    /** @return what really came out */
    ItemStack take(Found found, int amount) {
        var slots = found.storage().slots(level);
        if (found.slot() >= slots.size() || !slots.getResource(found.slot()).equals(found.item())) return ItemStack.EMPTY;
        try (var transaction = Transaction.openRoot()) {
            int taken = slots.extract(found.slot(), found.item(), amount, transaction);
            transaction.commit();
            return taken == 0 ? ItemStack.EMPTY : found.item().toStack(taken);
        }
    }

    // Putting in

    /** Back to where it came from, so that nothing wanders from chest to chest. @return what found no room there */
    ItemStack putBack(Found found, ItemStack stack) {
        var slots = found.storage().slots(level);
        if (stack.isEmpty() || found.slot() >= slots.size()) return stack;
        try (var transaction = Transaction.openRoot()) {
            int put = slots.insert(found.slot(), ItemResource.of(stack), stack.getCount(), transaction);
            transaction.commit();
            return stack.copyWithCount(stack.getCount() - put);
        }
    }

    /** Into its home, or to others of its kind, or wherever there is room. @return what found no room */
    ItemStack put(ItemStack stack) {
        if (stack.isEmpty()) return stack;
        var item = ItemResource.of(stack);
        int left = stack.getCount();
        for (var storage : fitting(item)) {
            left -= insert(storage.slots(level), item, left);
            if (left == 0) break;
        }
        return stack.copyWithCount(left);
    }

    /** Whether all of it would find room. */
    boolean hasRoomFor(Storage storage, ItemStack stack) {
        try (var transaction = Transaction.openRoot()) {
            return ResourceHandlerUtil.insertStacking(storage.slots(level), ItemResource.of(stack), stack.getCount(), transaction) == stack.getCount();
        }
    }

    boolean hasRoomFor(ItemStack stack) {
        var item = ItemResource.of(stack);
        int left = stack.getCount();
        try (var transaction = Transaction.openRoot()) {
            for (var storage : fitting(item)) {
                left -= ResourceHandlerUtil.insertStacking(storage.slots(level), item, left, transaction);
                if (left == 0) return true;
            }
        }
        return left == 0;
    }

    /** @return what found no room there */
    ItemStack put(Storage storage, ItemStack stack) {
        if (stack.isEmpty() || !isReady(storage) || isLeftAlone(storage, Rows.key(stack.getItem()))) return stack;
        return stack.copyWithCount(stack.getCount() - insert(storage.slots(level), ItemResource.of(stack), stack.getCount()));
    }

    private static int insert(ResourceHandler<ItemResource> slots, ItemResource item, int amount) {
        try (var transaction = Transaction.openRoot()) {
            int put = ResourceHandlerUtil.insertStacking(slots, item, amount, transaction);
            transaction.commit();
            return put;
        }
    }

    private List<Storage> fitting(ItemResource item) {
        var key = Rows.key(item.getItem());
        var homes = place.homes().all().getOrDefault(key.id(), List.of());
        var home = new ArrayList<Storage>();
        var alike = new ArrayList<Storage>();
        var others = new ArrayList<Storage>();
        for (var storage : chests()) {
            if (isLeftAlone(storage, key) || !mayLive(storage, key)) continue;
            if (homes.contains(storage.id())) home.add(storage);
            else (count(storage, one -> one == item.getItem()) > 0 ? alike : others).add(storage);
        }
        home.addAll(alike);
        home.addAll(others);
        return home;
    }
}

package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.machine.Carrying;
import io.github.halty323.tsukumogami.core.machine.ChestView;
import io.github.halty323.tsukumogami.core.machine.ItemKey;
import io.github.halty323.tsukumogami.core.machine.Plaque;
import io.github.halty323.tsukumogami.core.machine.Room;
import io.github.halty323.tsukumogami.core.machine.Slot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Shows the planner what is in all chests of a place, in its own words. */
final class Shelves {
    /** What was thrown away on purpose or by accident can still be picked up again for this long. */
    private static final int TICKS_ON_THE_GROUND = 100;

    private record Seen(ItemResource item, Slot slot) {}

    private final ServerLevel level;
    private final Place place;
    /** Things of the same kind that don't stack with each other get different numbers. */
    private final Map<ItemResource, ItemKey> keys = new HashMap<>();
    private final Map<ItemKey, ItemResource> items = new HashMap<>();
    private final Map<Item, Integer> variants = new HashMap<>();
    /** What was in each slot when the planner asked last time. Most of it is still there, and comparing is faster than looking up. */
    private final Map<Integer, List<Seen>> seen = new HashMap<>();
    /** Since when something lies around, by the number of the entity. */
    private Map<Integer, Long> lyingSince = new HashMap<>();

    Shelves(ServerLevel level, Place place) {
        this.level = level;
        this.place = place;
    }

    /** Call this now and then, so that it doesn't remember things that aren't here anymore. */
    void forget() {
        keys.clear();
        items.clear();
        variants.clear();
        seen.clear();
    }

    Room room(List<Plaque> plaques, Predicate<Storage> isBlocked) {
        var chests = new ArrayList<ChestView>();
        for (var storage : place.containers()) {
            if (place.isFar(storage)) {
                chests.add(new ChestView(storage.id(), storage.isMachine(), List.of(), true, ChestView.Door.OPEN));
                continue;
            }
            var handler = storage.slots(level);
            if (handler.size() == 0 || !place.isStillThere(storage)) continue;
            chests.add(new ChestView(storage.id(), storage.isMachine(), slots(storage.id(), handler), isBlocked.test(storage), door(storage, handler)));
        }
        boolean isSwept = plaques.stream().anyMatch(plaque -> plaque.sentence().action() == Carrying.SWEEP);
        return new Room(plaques, chests, isSwept ? lying() : List.of());
    }

    private List<Slot> slots(int storage, ResourceHandler<ItemResource> handler) {
        var before = seen.getOrDefault(storage, List.of());
        var now = new ArrayList<Seen>(handler.size());
        for (int i = 0; i < handler.size(); i++) {
            var item = handler.getResource(i);
            int count = item.isEmpty() ? 0 : handler.getAmountAsInt(i);
            int limit = (int) Math.min(Integer.MAX_VALUE, handler.getCapacityAsLong(i, item));
            var known = i < before.size() ? before.get(i) : null;
            boolean isSame = known != null && known.slot().count() == count && known.slot().limit() == limit && known.item().equals(item);
            now.add(isSame ? known : new Seen(item, new Slot(item.isEmpty() ? null : key(item), count, limit)));
        }
        seen.put(storage, now);
        return now.stream().map(Seen::slot).toList();
    }

    private ItemKey key(ItemResource item) {
        return keys.computeIfAbsent(item, one -> {
            int variant = variants.merge(one.getItem(), 1, Integer::sum);
            var key = new ItemKey(BuiltInRegistries.ITEM.getKey(one.getItem()).toString(), ItemGroups.of(one.getItem()), variant, one.getMaxStackSize());
            items.put(key, one);
            return key;
        });
    }

    // Doors

    private ChestView.Door door(Storage storage, ResourceHandler<ItemResource> handler) {
        var entity = level.getBlockEntity(storage.pos());
        // Chests and barrels take everything, and there are many of them.
        if (!storage.isMachine() && (entity instanceof ChestBlockEntity || entity instanceof BarrelBlockEntity)) return ChestView.Door.OPEN;
        var sided = entity instanceof WorldlyContainer container ? container : null;
        return new ChestView.Door() {
            @Override
            public boolean takes(int slot, ItemKey item) {
                var resource = items.get(item);
                if (!handler.isValid(slot, resource)) return false;
                if (sided == null) return true;
                int real = storage.side() == null ? slot : sided.getSlotsForFace(storage.side())[slot];
                return sided.canPlaceItemThroughFace(real, resource.toStack(), storage.side());
            }

            @Override
            public boolean gives(int slot) {
                var resource = handler.getResource(slot);
                if (resource.isEmpty()) return false;
                try (var transaction = Transaction.openRoot()) {
                    return handler.extract(slot, resource, 1, transaction) > 0;
                }
            }
        };
    }

    // The ground

    /** Call once per second. */
    void lookAtTheGround() {
        var since = new HashMap<Integer, Long>();
        long now = level.getGameTime();
        for (var entity : level.getEntitiesOfClass(ItemEntity.class, AABB.of(place.box()))) {
            since.put(entity.getId(), Math.min(now, lyingSince.getOrDefault(entity.getId(), now)));
        }
        lyingSince = since;
    }

    private List<Room.Lying> lying() {
        long now = level.getGameTime();
        var lying = new ArrayList<Room.Lying>();
        lyingSince.forEach((id, since) -> {
            if (now - since >= TICKS_ON_THE_GROUND && level.getEntity(id) instanceof ItemEntity entity && mayPickUp(entity)) {
                lying.add(new Room.Lying(id, key(ItemResource.of(entity.getItem())), entity.getItem().getCount()));
            }
        });
        lying.sort(Comparator.comparingInt(Room.Lying::id));
        return lying;
    }

    /** Some things only look like lying around, such as those on display. */
    boolean mayPickUp(ItemEntity entity) {
        return entity.isAlive() && !entity.getItem().isEmpty() && !entity.hasPickUpDelay() && place.box().isInside(entity.blockPosition());
    }
}

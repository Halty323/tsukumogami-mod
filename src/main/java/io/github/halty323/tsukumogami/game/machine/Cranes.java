package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.machine.Move;
import io.github.halty323.tsukumogami.core.machine.Plaque;
import io.github.halty323.tsukumogami.core.machine.Planner;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.net.CraneFlight;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * The paper cranes of one place. They are only pictures: until a crane lands, everything stays where it is, and then it moves in one step. So
 * nothing is ever in the air, and nothing can get lost there.
 */
public final class Cranes {
    private static final int[] BY_MOOD = {3, 3, 4, 6, 8};
    /** Friends help each other, and rivals want to show each other. */
    private static final int WITH_FRIENDS_OR_RIVALS = 2;
    private static final int TICKS_BEFORE_TAKING_OFF = 10;
    private static final double TICKS_PER_BLOCK = 20 / 12.0;
    /** Thinking takes time, so it's done for several cranes at once. */
    private static final int TICKS_BETWEEN_THOUGHTS = 10;
    /** When there is nothing to do, it looks after 1 second, then after 2, and so on up to 5. */
    private static final int TICKS_BETWEEN_CHECKS = 20;
    private static final int MOST_CHECKS = 5;
    private static final int TICKS_AFTER_CLOSING = 40;
    private static final double OPEN_DISTANCE = 12;
    static final double SEEN_DISTANCE = 64;

    /**
     * @param item  what it carries
     * @param other what it brings back, when it swaps two things
     */
    private record Flight(int crane, Move move, ItemResource item, ItemResource other, Vec3 to, long landsAt) {}

    private final ServerLevel level;
    private final Place place;
    private final Shelves shelves;
    private final List<Flight> flights = new ArrayList<>();
    /** When somebody was last seen with an open chest. */
    private final Map<Integer, Long> openAt = new HashMap<>();
    private long noticedAt = Long.MIN_VALUE;
    private long thinksAt;
    private int checks;
    private Optional<String> tooMuchOf = Optional.empty();
    private final RoomTalk talk;

    Cranes(ServerLevel level, Place place) {
        this.level = level;
        this.place = place;
        shelves = new Shelves(level, place);
        talk = new RoomTalk(place);
    }

    /** What takes up the most room, when nothing fits anymore. */
    Optional<String> tooMuchOf() {
        return tooMuchOf;
    }

    public boolean isWorking() {
        return !flights.isEmpty();
    }

    public int count() {
        var workers = place.workers();
        int happiest = workers.stream().mapToInt(one -> BY_MOOD[MoodLevel.of(SpiritItems.spiritOf(one.item()).orElseThrow().mood()).ordinal()])
                .max().orElse(0);
        return happiest == 0 ? 0 : Math.min(happiest, ServerConfig.mostCranes()) + (place.hasFriendsOrRivals() ? WITH_FRIENDS_OR_RIVALS : 0);
    }

    void thinkSoon() {
        checks = 0;
        thinksAt = Math.min(thinksAt, level.getGameTime() + 1);
    }

    void tick(long now) {
        if (now % 20 == 0) shelves.lookAtTheGround();
        for (var flight : List.copyOf(flights)) {
            if (now < flight.landsAt()) continue;
            flights.remove(flight);
            int items = land(flight);
            if (items == 0) shrug(flight);
            else talk.carried(flight.move(), items);
        }
        // The clock can run backwards.
        if (now >= thinksAt || thinksAt - now > MOST_CHECKS * TICKS_BETWEEN_CHECKS) think(now);
    }

    private void think(long now) {
        int cranes = count();
        if (cranes <= flights.size() || place.isBeingWritten(Plaque.ON_THE_STAND) || !ServerConfig.isPlaceEnabled() || place.pranks().needsTheCranes()) {
            thinksAt = now + TICKS_BETWEEN_THOUGHTS;
            return;
        }
        if (flights.isEmpty()) shelves.forget();
        noticeOpenChests(now);
        var sentences = place.sentences();
        if (sentences.isEmpty()) {
            thinksAt = now + TICKS_BETWEEN_CHECKS;
            return;
        }
        var room = shelves.room(sentences, storage -> isBlocked(storage, now));
        var plan = Planner.plan(room, place.homes(), flights.stream().map(Flight::move).toList(), cranes - flights.size());
        place.rememberHomes();
        tooMuchOf = plan.tooMuchOf();
        for (var move : plan.moves()) takeOff(move, now);
        if (flights.isEmpty()) {
            tooMuchOf.ifPresentOrElse(talk::isFull, talk::rests);
            checks = Math.min(checks + 1, MOST_CHECKS);
            thinksAt = now + (long) checks * TICKS_BETWEEN_CHECKS;
        } else {
            checks = 0;
            thinksAt = now + TICKS_BETWEEN_THOUGHTS;
        }
    }

    // Open chests

    private boolean isBlocked(Storage storage, long now) {
        var lastOpen = openAt.get(storage.id());
        return lastOpen != null && now >= lastOpen && now - lastOpen < TICKS_AFTER_CLOSING || place.isBeingWritten(storage.id());
    }

    /** Whether somebody looks into it right now, or writes on its plaque. */
    boolean isBusy(Storage storage) {
        long now = level.getGameTime();
        noticeOpenChests(now);
        return isBlocked(storage, now);
    }

    private void noticeOpenChests(long now) {
        if (now == noticedAt) return;
        noticedAt = now;
        for (var player : level.players()) {
            if (player.containerMenu == player.inventoryMenu) continue;
            for (var storage : place.containers()) {
                if (isOpenedBy(player, storage)) openAt.put(storage.id(), now);
            }
        }
        for (var storage : place.containers()) {
            if (!place.isFar(storage) && level.getBlockState(storage.pos()).getValueOrElse(BlockStateProperties.OPEN, false)) openAt.put(storage.id(), now);
        }
    }

    private boolean isOpenedBy(ServerPlayer player, Storage storage) {
        if (!storage.pos().closerToCenterThan(player.position(), OPEN_DISTANCE) || place.isFar(storage)) return false;
        for (var half : storage.halves()) {
            var entity = level.getBlockEntity(half);
            if (player.containerMenu instanceof BookMachineMenu<?> machine && machine.machine() == entity) return true;
            if (entity != null && player.containerMenu.slots.stream().anyMatch(slot -> isOf(slot.container, entity))) return true;
        }
        return false;
    }

    private static boolean isOf(Container container, BlockEntity entity) {
        return container == entity || container instanceof CompoundContainer both && entity instanceof Container half && both.contains(half);
    }

    // Flying

    private void takeOff(Move move, long now) {
        ItemResource item;
        var other = ItemResource.EMPTY;
        Vec3 from;
        Vec3 to;
        switch (move) {
            case Move.Carry carry -> {
                item = in(carry.from(), carry.fromSlot());
                from = landing(carry.from());
                to = landing(carry.to());
            }
            case Move.Swap swap -> {
                item = in(swap.a(), swap.slotA());
                other = in(swap.b(), swap.slotB());
                from = landing(swap.a());
                to = landing(swap.b());
            }
            case Move.PickUp pickUp -> {
                var lying = level.getEntity(pickUp.lying());
                item = lying instanceof ItemEntity entity ? ItemResource.of(entity.getItem()) : ItemResource.EMPTY;
                from = lying == null ? landing(pickUp.to()) : lying.position();
                to = landing(pickUp.to());
            }
        }
        int crane = IntStream.iterate(0, i -> i + 1).filter(i -> flights.stream().noneMatch(flight -> flight.crane() == i)).findFirst().orElseThrow();
        int ticks = TICKS_BEFORE_TAKING_OFF + (int) Math.round(from.distanceTo(to) * TICKS_PER_BLOCK);
        flights.add(new Flight(crane, move, item, other, to, now + ticks));
        show(new CraneFlight(place.stand().getBlockPos(), crane, from, to, picture(item), picture(other), ticks));
    }

    private static ItemStack picture(ItemResource item) {
        return item.isEmpty() ? ItemStack.EMPTY : item.toStack();
    }

    private ItemResource in(int storage, int slot) {
        var slots = place.container(storage).orElseThrow().slots(level);
        return slot < slots.size() ? slots.getResource(slot) : ItemResource.EMPTY;
    }

    private Vec3 landing(int storage) {
        return place.container(storage).orElseThrow().landing();
    }

    /** Somebody was faster, or the chest is gone. */
    private void shrug(Flight flight) {
        show(CraneFlight.shrug(place.stand().getBlockPos(), flight.crane(), flight.to()));
        thinkSoon();
    }

    private void show(CraneFlight flight) {
        for (var player : level.players()) {
            if (place.stand().getBlockPos().closerToCenterThan(player.position(), SEEN_DISTANCE)) ModPayloads.send(player, flight);
        }
    }

    // Landing

    /** Everything is checked once more, because a lot can happen while a crane flies. @return how many things have moved */
    private int land(Flight flight) {
        long now = level.getGameTime();
        noticeOpenChests(now);
        if (flight.item().isEmpty()) return 0;
        return switch (flight.move()) {
            case Move.Carry carry -> {
                var from = ready(carry.from(), now);
                var to = ready(carry.to(), now);
                yield from == null || to == null ? 0 : carry(from, carry.fromSlot(), to, carry.toSlot(), flight.item(), carry.amount());
            }
            case Move.Swap swap -> {
                var a = ready(swap.a(), now);
                var b = ready(swap.b(), now);
                yield a == null || b == null ? 0 : swap(a, swap.slotA(), flight.item(), b, swap.slotB(), flight.other());
            }
            case Move.PickUp pickUp -> {
                var to = ready(pickUp.to(), now);
                yield to != null && level.getEntity(pickUp.lying()) instanceof ItemEntity lying ? pickUp(lying, to, flight.item(), pickUp.amount()) : 0;
            }
        };
    }

    private @Nullable ResourceHandler<ItemResource> ready(int storage, long now) {
        return place.container(storage).filter(one -> place.isStillThere(one) && !isBlocked(one, now)).map(one -> one.slots(level)).orElse(null);
    }

    /**
     * Takes out and puts in at once, and only if both are the same amount. When there is less room than expected, it carries less.
     *
     * @return how many
     */
    static int carry(ResourceHandler<ItemResource> from, int fromSlot, ResourceHandler<ItemResource> to, int toSlot, ItemResource item, int amount) {
        if (fromSlot >= from.size() || toSlot >= to.size() || !from.getResource(fromSlot).equals(item)) return 0;
        int wanted = amount;
        while (wanted > 0) {
            try (var transaction = Transaction.openRoot()) {
                int taken = from.extract(fromSlot, item, wanted, transaction);
                int put = taken == 0 ? 0 : put(to, toSlot, item, taken, transaction);
                if (put == 0) return 0;
                if (put == taken) {
                    transaction.commit();
                    return put;
                }
                wanted = put;
            }
        }
        return 0;
    }

    private static int put(ResourceHandler<ItemResource> to, int slot, ItemResource item, int amount, Transaction transaction) {
        return slot == Move.ANYWHERE ? ResourceHandlerUtil.insertStacking(to, item, amount, transaction) : to.insert(slot, item, amount, transaction);
    }

    static int swap(ResourceHandler<ItemResource> a, int slotA, ItemResource itemA, ResourceHandler<ItemResource> b, int slotB, ItemResource itemB) {
        if (slotA >= a.size() || slotB >= b.size() || !a.getResource(slotA).equals(itemA) || !b.getResource(slotB).equals(itemB)) return 0;
        int amountA = a.getAmountAsInt(slotA);
        int amountB = b.getAmountAsInt(slotB);
        try (var transaction = Transaction.openRoot()) {
            boolean fits = a.extract(slotA, itemA, amountA, transaction) == amountA && b.extract(slotB, itemB, amountB, transaction) == amountB
                    && a.insert(slotA, itemB, amountB, transaction) == amountB && b.insert(slotB, itemA, amountA, transaction) == amountA;
            if (fits) transaction.commit();
            return fits ? amountA + amountB : 0;
        }
    }

    private int pickUp(ItemEntity lying, ResourceHandler<ItemResource> to, ItemResource item, int amount) {
        if (!shelves.mayPickUp(lying) || !item.matches(lying.getItem())) return 0;
        int put;
        try (var transaction = Transaction.openRoot()) {
            put = ResourceHandlerUtil.insertStacking(to, item, Math.min(amount, lying.getItem().getCount()), transaction);
            if (put == 0) return 0;
            transaction.commit();
        }
        int left = lying.getItem().getCount() - put;
        if (left == 0) lying.discard();
        else lying.setItem(lying.getItem().copyWithCount(left));
        return put;
    }
}

package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.machine.Move;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.random.RandomGenerator;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

/** What a spirit says about the work of its cranes. Only its owner hears it, only nearby, and seldom. */
final class RoomTalk {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    /** That many flights make a room that was really messy, and that many from one chest make a chest that was. */
    private static final int MESSY_ROOM = 16;
    private static final int MESSY_CHEST = 6;
    private static final int TICKS_BETWEEN = 12_000;
    private static final int FIRST_ROUND_NUMBER = 1_000;
    private static final int ROUND_NUMBER = 10_000;

    private final Place place;
    private final Map<LineUse, Long> saidAt = new EnumMap<>(LineUse.class);
    /** How many flights there were since everything was in its place, and how many of them from each chest. */
    private int flights;
    private final Map<Integer, Integer> from = new HashMap<>();
    private boolean wasTidy;

    RoomTalk(Place place) {
        this.place = place;
    }

    /** A crane has put something down. */
    void carried(Move move, int items) {
        flights++;
        count(items);
        place.talk().carried(items);
        int chest = switch (move) {
            case Move.Carry carry -> carry.from();
            case Move.Swap swap -> swap.a();
            case Move.PickUp ground -> Place.NOTHING;
        };
        if (wasTidy && isWellKept(chest) && from.merge(chest, 1, Integer::sum) == MESSY_CHEST) say(LineUse.ROOM_MESSY, text -> text);
    }

    /** Whether things live there, and nobody has asked for anything else with a plaque. */
    private boolean isWellKept(int chest) {
        return place.plaques().stream().noneMatch(hung -> hung.storage() == chest) && homes().contains(chest);
    }

    private Set<Integer> homes() {
        var all = new HashSet<Integer>();
        place.homes().all().values().forEach(all::addAll);
        return all;
    }

    /** There is nothing to do anymore. */
    void rests() {
        if (flights >= MESSY_ROOM) {
            say(LineUse.ROOM_DONE, text -> text);
            if (place.stand().getLevel() instanceof ServerLevel level) Praise.everybodyAround(level, place.stand().getBlockPos(), "tidy");
        }
        flights = 0;
        from.clear();
        wasTidy = true;
    }

    void isFull(String tooMuchOf) {
        var name = BuiltInRegistries.ITEM.getValue(Identifier.parse(tooMuchOf)).getDefaultInstance().getItemName().getString();
        say(LineUse.ROOM_FULL, text -> text.replace("{item}", name));
    }

    /** Some of them count along. */
    private void count(int items) {
        long before = place.stand().carried();
        long after = before + items;
        place.stand().setCarried(after);
        boolean isRound = before < FIRST_ROUND_NUMBER && after >= FIRST_ROUND_NUMBER || before / ROUND_NUMBER < after / ROUND_NUMBER;
        if (!isRound) return;
        long number = after < ROUND_NUMBER ? FIRST_ROUND_NUMBER : after / ROUND_NUMBER * ROUND_NUMBER;
        for (var worker : place.workers()) {
            var spirit = SpiritItems.spiritOf(worker.item()).orElseThrow();
            if (spirit.quirk() != Quirk.COUNTS_EVERYTHING) continue;
            worker.ownerNearby().ifPresent(owner -> Speech.sayLine(owner, spirit, LineUse.COUNTED, RNG,
                    text -> text.replace("{count}", String.format(Locale.ROOT, "%,d", number))));
        }
    }

    /** The first one whose owner is here says it. */
    private void say(LineUse use, UnaryOperator<String> words) {
        long now = place.stand().getLevel().getGameTime();
        var last = saidAt.get(use);
        if (last != null && now >= last && now - last < TICKS_BETWEEN) return;
        for (var worker : place.workers()) {
            var owner = worker.ownerNearby();
            if (owner.isEmpty() || !Speech.sayLine(owner.get(), SpiritItems.spiritOf(worker.item()).orElseThrow(), use, RNG, words)) continue;
            saidAt.put(use, now);
            return;
        }
    }
}

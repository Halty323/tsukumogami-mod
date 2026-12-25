package io.github.halty323.tsukumogami.game.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * Pairs of sandals and what is on its way between them. It's saved with the whole world, so the two ends can be in different dimensions,
 * and nobody has to be there. Something is always either in a chest or here, never in both.
 */
public final class Parcels extends SavedData {
    static final int MOST_STACKS = 54;

    private static final Codec<List<ItemStack>> STACKS = ItemStack.CODEC.listOf();
    public static final Codec<Parcels> CODEC = RecordCodecBuilder.create(it -> it.group(
            Pair.CODEC.listOf().fieldOf("pairs").forGetter(all -> List.copyOf(all.pairs.values())),
            Left.CODEC.listOf().fieldOf("left").forGetter(all -> all.left.entrySet().stream().map(one -> new Left(one.getKey(), one.getValue())).toList())
    ).apply(it, Parcels::new));
    private static final SavedDataType<Parcels> TYPE = new SavedDataType<>(Tsukumogami.id("parcels"), Parcels::new, CODEC);

    /** What came back after a pair had been taken apart, and waits at a stand. */
    private record Left(GlobalPos at, List<ItemStack> items) {
        static final Codec<Left> CODEC = RecordCodecBuilder.create(it -> it.group(
                GlobalPos.CODEC.fieldOf("at").forGetter(Left::at), STACKS.fieldOf("items").forGetter(Left::items)).apply(it, Left::new));
    }

    /** The first sandal has the spirit. */
    static final class Pair {
        static final Codec<Pair> CODEC = RecordCodecBuilder.create(it -> it.group(
                UUIDUtil.CODEC.fieldOf("spirit").forGetter(pair -> pair.spirit),
                GlobalPos.CODEC.optionalFieldOf("first").forGetter(Pair::first),
                GlobalPos.CODEC.fieldOf("second").forGetter(Pair::second),
                STACKS.fieldOf("to_first").forGetter(pair -> pair.toFirst),
                STACKS.fieldOf("to_second").forGetter(pair -> pair.toSecond)).apply(it, Pair::new));

        private final UUID spirit;
        private @Nullable GlobalPos first;
        private GlobalPos second;
        private final List<ItemStack> toFirst;
        private final List<ItemStack> toSecond;

        private Pair(UUID spirit, Optional<GlobalPos> first, GlobalPos second, List<ItemStack> toFirst, List<ItemStack> toSecond) {
            this.spirit = spirit;
            this.first = first.orElse(null);
            this.second = second;
            this.toFirst = new ArrayList<>(toFirst);
            this.toSecond = new ArrayList<>(toSecond);
        }

        Optional<GlobalPos> first() {
            return Optional.ofNullable(first);
        }

        GlobalPos second() {
            return second;
        }

        boolean isComplete() {
            return first != null;
        }

        Optional<GlobalPos> otherSide(GlobalPos here) {
            return here.equals(second) ? first() : Optional.of(second);
        }

        private List<ItemStack> goingTo(GlobalPos there) {
            return there.equals(second) ? toSecond : toFirst;
        }

        /** How many stacks wait on the other side. */
        int waitingBeyond(GlobalPos here) {
            return otherSide(here).map(there -> goingTo(there).size()).orElse(0);
        }

        int waitingAt(GlobalPos here) {
            return goingTo(here).size();
        }
    }

    private final Map<UUID, Pair> pairs = new HashMap<>();
    private final Map<GlobalPos, List<ItemStack>> left = new HashMap<>();

    private Parcels() {}

    private Parcels(List<Pair> pairs, List<Left> left) {
        for (var pair : pairs) this.pairs.put(pair.spirit, pair);
        for (var one : left) this.left.put(one.at(), new ArrayList<>(one.items()));
    }

    public static Parcels of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    // Pairs

    Optional<Pair> pair(UUID spirit) {
        return Optional.ofNullable(pairs.get(spirit));
    }

    /** The second sandal stays here from now on. What was on its way to it comes here, too. */
    void leaveSecond(UUID spirit, GlobalPos here) {
        var pair = pairs.get(spirit);
        if (pair == null) pairs.put(spirit, new Pair(spirit, Optional.empty(), here, List.of(), List.of()));
        else pair.second = here;
        setDirty();
    }

    /** The first sandal sits here now. Without a second one nothing happens. */
    void seatFirst(UUID spirit, GlobalPos here) {
        var pair = pairs.get(spirit);
        if (pair == null || here.equals(pair.first)) return;
        pair.first = here;
        setDirty();
    }

    /**
     * One of the two is taken away, so the pair is together again. What was on its way waits at the stand where the other one was.
     *
     * @return what has to come out right here, because there is no other stand
     */
    List<ItemStack> bringTogether(UUID spirit, GlobalPos here) {
        var pair = pairs.get(spirit);
        if (pair == null || !here.equals(pair.first) && !here.equals(pair.second)) return List.of();
        pairs.remove(spirit);
        setDirty();
        var waiting = new ArrayList<>(pair.toFirst);
        waiting.addAll(pair.toSecond);
        var other = pair.otherSide(here);
        if (other.isEmpty()) return waiting;
        if (!waiting.isEmpty()) left.computeIfAbsent(other.get(), at -> new ArrayList<>()).addAll(waiting);
        return List.of();
    }

    // Parcels

    /** @return what finds no room any more */
    ItemStack send(Pair pair, GlobalPos from, ItemStack stack) {
        var there = pair.otherSide(from).orElse(null);
        if (there == null || stack.isEmpty()) return stack;
        var waiting = pair.goingTo(there);
        var rest = stack.copy();
        for (var known : waiting) {
            if (!ItemStack.isSameItemSameComponents(known, rest)) continue;
            int more = Math.min(rest.getCount(), known.getMaxStackSize() - known.getCount());
            known.grow(more);
            rest.shrink(more);
        }
        if (!rest.isEmpty() && waiting.size() < MOST_STACKS) {
            waiting.add(rest);
            rest = ItemStack.EMPTY;
        }
        setDirty();
        return rest;
    }

    /** What has arrived at a stand. Call {@link #changed} after changing it. */
    List<ItemStack> waitingAt(GlobalPos here, @Nullable UUID spirit) {
        var back = left.get(here);
        if (back != null) return back;
        var pair = spirit == null ? null : pairs.get(spirit);
        return pair == null || !here.equals(pair.first) && !here.equals(pair.second) ? List.of() : pair.goingTo(here);
    }

    boolean hasComeBack(GlobalPos here) {
        return left.containsKey(here);
    }

    void changed() {
        left.values().removeIf(List::isEmpty);
        setDirty();
    }

    /** The stand itself is gone. @return what waited there for nobody */
    List<ItemStack> takeAllLeft(GlobalPos here) {
        var back = left.remove(here);
        if (back != null) setDirty();
        return back == null ? List.of() : back;
    }
}

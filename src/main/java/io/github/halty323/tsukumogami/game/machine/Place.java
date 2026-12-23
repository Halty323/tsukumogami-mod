package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jspecify.annotations.Nullable;

/** Everything inside one rope. It looks at the blocks only once per second, and only at those that can hold something. */
public final class Place {
    public static final int WIDEST = 48;
    public static final int HIGHEST = 24;
    static final int MOST_CONTAINERS = 128;
    static final int MOST_SPIRITS = 3;
    private static final int TICKS_BETWEEN_LOOKS = 20;
    /** A chest is only touched when these blocks around it are loaded, because its other half or a plaque may be there. */
    private static final int AROUND = 2;

    /** Chests that belong to a place just because they are in it. */
    private static final TagKey<Block> SORTED = TagKey.create(Registries.BLOCK, Tsukumogami.id("sorted"));

    /** What a number belongs to. */
    private record Key(BlockPos pos, @Nullable Direction side) {}

    private final ServerLevel level;
    private final YorishiroBlockEntity stand;
    private final BoundingBox box;
    private final Map<Key, Integer> ids = new HashMap<>();
    private int nextId;
    private int ticksUntilLook;
    private List<Storage> containers = List.of();
    private List<YorishiroBlockEntity> stands = List.of();
    private boolean hasTooMany;

    Place(ServerLevel level, YorishiroBlockEntity stand, BoundingBox box) {
        this.level = level;
        this.stand = stand;
        this.box = box;
    }

    public static boolean isSmallEnough(BoundingBox box) {
        return box.getXSpan() <= WIDEST && box.getYSpan() <= HIGHEST && box.getZSpan() <= WIDEST;
    }

    void tick() {
        if (--ticksUntilLook <= 0) lookAgain();
    }

    public List<Storage> containers() {
        return containers;
    }

    /** The one with the rope comes first. */
    public List<YorishiroBlockEntity> stands() {
        return stands;
    }

    /** Whether there are more containers than one place can look after. */
    public boolean hasTooMany() {
        return hasTooMany;
    }

    /** Finds everything that is in this place now. */
    public void lookAgain() {
        ticksUntilLook = TICKS_BETWEEN_LOOKS;
        var found = new ArrayList<BlockEntity>();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    if (box.isInside(entity.getBlockPos())) found.add(entity);
                }
            }
        }
        found.sort(Comparator.comparingDouble(entity -> entity.getBlockPos().distSqr(stand.getBlockPos())));
        stands = found.stream().filter(YorishiroBlockEntity.class::isInstance).map(YorishiroBlockEntity.class::cast).limit(MOST_SPIRITS).toList();
        containers = containersIn(found);
    }

    // Containers

    private List<Storage> containersIn(List<BlockEntity> found) {
        var all = new ArrayList<Storage>();
        var used = new HashSet<Integer>();
        // Whatever isn't loaded right now is still there.
        for (var known : containers) {
            if (isReachable(known.pos())) continue;
            used.add(known.id());
            all.add(new Storage(known.id(), known.pos(), known.otherHalf(), known.side(), known.isMachine(), true));
        }
        var done = new HashSet<BlockPos>();
        for (var entity : found) {
            var pos = entity.getBlockPos();
            if (!entity.getBlockState().is(SORTED) || !isReachable(pos) || !done.add(pos)) continue;
            var other = otherHalf(pos, entity.getBlockState());
            if (other != null) done.add(other);
            if (!mayTouch(pos) || other != null && (!mayTouch(other) || belongsToSomebodyElse(pos, other))) continue;
            if (level.getCapability(Capabilities.Item.BLOCK, pos, null) == null) continue;
            all.add(new Storage(idOf(new Key(pos, null), other == null ? null : new Key(other, null), used), pos, other, null, false, false));
        }
        // Those that were here first stay when there are too many.
        hasTooMany = all.size() > MOST_CONTAINERS;
        return all.stream().sorted(Comparator.comparingInt(Storage::id)).limit(MOST_CONTAINERS).toList();
    }

    /** Large chests keep their number, whichever half is found first, and also when only one half is left. */
    private int idOf(Key key, @Nullable Key other, Set<Integer> used) {
        var known = ids.get(key);
        if ((known == null || used.contains(known)) && other != null) known = ids.get(other);
        int id = known == null || used.contains(known) ? nextId++ : known;
        used.add(id);
        ids.put(key, id);
        if (other != null) ids.put(other, id);
        return id;
    }

    /** Whether everything around it is loaded, too. */
    private boolean isReachable(BlockPos pos) {
        for (int x = pos.getX() - AROUND >> 4; x <= pos.getX() + AROUND >> 4; x++) {
            for (int z = pos.getZ() - AROUND >> 4; z <= pos.getZ() + AROUND >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
            }
        }
        return true;
    }

    private @Nullable BlockPos otherHalf(BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof ChestBlock) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return null;
        var other = ChestBlock.getConnectedBlockPos(pos, state);
        var there = level.getBlockState(other);
        boolean fits = there.is(state.getBlock()) && there.getValue(ChestBlock.TYPE) == state.getValue(ChestBlock.TYPE).getOpposite()
                && there.getValue(ChestBlock.FACING) == state.getValue(ChestBlock.FACING);
        return fits ? other : null;
    }

    /** A chest across a border belongs to the place that has its first half. */
    private boolean belongsToSomebodyElse(BlockPos pos, BlockPos other) {
        return !box.isInside(other) && other.compareTo(pos) < 0 && Places.of(level).overlaps(new BoundingBox(other), stand.getBlockPos());
    }

    /** Never a chest whose treasure nobody has seen yet, and never a locked one. */
    private boolean mayTouch(BlockPos pos) {
        var entity = level.getBlockEntity(pos);
        return !(entity instanceof RandomizableContainer treasure && treasure.getLootTable() != null)
                && !(entity instanceof BaseContainerBlockEntity container && container.isLocked());
    }
}

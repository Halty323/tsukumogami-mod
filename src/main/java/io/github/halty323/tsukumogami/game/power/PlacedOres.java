package io.github.halty323.tsukumogami.game.power;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.ModAttachments;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.PistonEvent;

/** Remembers ores that a player or a piston has put somewhere. Nobody gets more out of them than they put in. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class PlacedOres {
    /** How each chunk saves them. */
    public static final MapCodec<LongSet> CODEC = Codec.LONG_STREAM.fieldOf("positions")
            .xmap(positions -> new LongOpenHashSet(positions.toArray()), positions -> LongStream.of(positions.toLongArray()));

    /** Such as {@code c:ores/iron}, which has the ore in stone and in deepslate. */
    private static final String SAME_ORE = "ores/";
    private static final TagKey<Block> ORES = Tags.BlockItems.ORES.block();
    /** 12 blocks, the arm and the piston itself. */
    private static final int MOST_MOVED = 14;

    private PlacedOres() {}

    public static boolean isOre(BlockState state) {
        return state.is(ORES);
    }

    /** Whether both are the same ore, maybe in different stone. */
    static boolean isSameOre(BlockState one, BlockState other) {
        return one.is(other.getBlock()) || isOre(other) && one.tags().anyMatch(tag -> isKindOfOre(tag) && other.is(tag));
    }

    private static boolean isKindOfOre(TagKey<Block> tag) {
        return tag.location().getNamespace().equals("c") && tag.location().getPath().startsWith(SAME_ORE);
    }

    static boolean isPlaced(ServerLevel level, BlockPos pos) {
        var positions = level.getChunkAt(pos).getExistingDataOrNull(ModAttachments.PLACED_ORES);
        return positions != null && positions.contains(pos.asLong());
    }

    private static void remember(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkAt(pos);
        if (chunk.getData(ModAttachments.PLACED_ORES).add(pos.asLong())) chunk.markUnsaved();
    }

    private static void forget(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkAt(pos);
        var positions = chunk.getExistingDataOrNull(ModAttachments.PLACED_ORES);
        if (positions != null && positions.remove(pos.asLong())) chunk.markUnsaved();
    }

    // Lowest priority: another mod may still forbid it.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var places = event instanceof BlockEvent.EntityMultiPlaceEvent several ? several.getReplacedBlockSnapshots() : List.of(event.getBlockSnapshot());
        for (var place : places) if (isOre(level.getBlockState(place.getPos()))) remember(level, place.getPos());
    }

    /** By now, what the piston moves is on its way, and every block of it touches another one. */
    @SubscribeEvent
    static void onPiston(PistonEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var moved = moved(level, event.getFaceOffsetPos());
        var way = event.getPistonMoveType().isExtend ? event.getDirection() : event.getDirection().getOpposite();
        moved.forEach((pos, state) -> {
            if (isOre(state)) forget(level, pos.relative(way.getOpposite()));
        });
        moved.forEach((pos, state) -> {
            if (isOre(state)) remember(level, pos);
        });
    }

    private static Map<BlockPos, BlockState> moved(Level level, BlockPos arm) {
        var found = new LinkedHashMap<BlockPos, BlockState>();
        var next = new ArrayDeque<>(List.of(arm));
        // An arm that pulls nothing leaves a gap.
        while (!next.isEmpty() && found.size() < MOST_MOVED) {
            var pos = next.remove();
            if (found.containsKey(pos) || !(level.getBlockEntity(pos) instanceof PistonMovingBlockEntity moving)) continue;
            found.put(pos, moving.getMovedState());
            for (var side : Direction.values()) next.add(pos.relative(side));
        }
        return found;
    }

    /** After the talents have asked. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDrops(BlockDropsEvent event) {
        if (isOre(event.getState())) forget(event.getLevel(), event.getPos());
    }
}

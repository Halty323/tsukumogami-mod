package io.github.halty323.tsukumogami.game;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Finds block entities without looking at every block. */
public final class BlocksNearby {
    private BlocksNearby() {}

    /** Those in chunks that are loaded, the nearest first. Works on both sides. */
    public static <T> Stream<T> of(Class<T> type, Level level, BlockPos here, int blocks) {
        var found = new ArrayList<BlockEntity>();
        for (int x = here.getX() - blocks >> 4; x <= here.getX() + blocks >> 4; x++) {
            for (int z = here.getZ() - blocks >> 4; z <= here.getZ() + blocks >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    if (type.isInstance(entity) && entity.getBlockPos().closerThan(here, blocks)) found.add(entity);
                }
            }
        }
        return found.stream().sorted(Comparator.comparingDouble(entity -> entity.getBlockPos().distSqr(here))).map(type::cast);
    }
}

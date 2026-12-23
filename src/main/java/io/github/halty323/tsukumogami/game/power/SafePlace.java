package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;

/** Finds places where a player can appear: two free blocks above solid, harmless ground. */
public final class SafePlace {
    /** Such as magma, fire and portals. */
    private static final TagKey<Block> HARMFUL = TagKey.create(Registries.BLOCK, Tsukumogami.id("harmful"));
    private static final int TRIES = 24;
    private static final int AROUND_TRY = 3;

    private SafePlace() {}

    /** @return the nearest one, for the feet */
    public static Optional<BlockPos> near(ServerLevel level, BlockPos middle, int radius) {
        for (var pos : BlockPos.withinManhattan(middle, radius)) if (isSafe(level, pos)) return Optional.of(pos.immutable());
        return Optional.empty();
    }

    /** @return one that is some way off, if there is one, or else the nearest */
    static Optional<BlockPos> awayFrom(ServerLevel level, BlockPos middle, int radius, RandomSource random) {
        for (int i = 0; i < TRIES; i++) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            float distance = Mth.lerp(random.nextFloat(), radius / 2F, radius - AROUND_TRY);
            var found = near(level, middle.offset(Math.round(Mth.cos(angle) * distance), 0, Math.round(Mth.sin(angle) * distance)), AROUND_TRY);
            if (found.isPresent()) return found;
        }
        return near(level, middle, radius);
    }

    public static boolean isSafe(ServerLevel level, BlockPos feet) {
        if (!level.isLoaded(feet) || !level.getWorldBorder().isWithinBounds(feet)) return false;
        var ground = feet.below();
        var state = level.getBlockState(ground);
        return state.isFaceSturdy(level, ground, Direction.UP) && !state.is(HARMFUL) && isFree(level, feet) && isFree(level, feet.above());
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.isAir() || state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty() && !state.is(HARMFUL);
    }
}

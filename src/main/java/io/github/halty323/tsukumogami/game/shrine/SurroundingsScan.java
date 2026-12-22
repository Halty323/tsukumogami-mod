package io.github.halty323.tsukumogami.game.shrine;

import io.github.halty323.tsukumogami.core.Surroundings;
import io.github.halty323.tsukumogami.core.Wishes.Company;
import io.github.halty323.tsukumogami.core.Wishes.Metal;
import io.github.halty323.tsukumogami.core.Wishes.Warmth;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/** Finds the things around a transfer shrine that spirits care about, in any arrangement. */
public final class SurroundingsScan {
    private static final int RADIUS = 3;
    /** The floor counts too, for ponds and lava pools. */
    private static final int BELOW = 1;
    private static final int ABOVE = 2;

    private SurroundingsScan() {}

    public static Surroundings around(Level level, BlockPos core) {
        var warmth = EnumSet.noneOf(Warmth.class);
        var company = EnumSet.noneOf(Company.class);
        var metals = EnumSet.noneOf(Metal.class);
        for (var pos : BlockPos.betweenClosed(core.offset(-RADIUS, -BELOW, -RADIUS), core.offset(RADIUS, ABOVE, RADIUS))) {
            var state = level.getBlockState(pos);
            if (state.isAir()) continue;
            if (isHot(state)) warmth.add(Warmth.HOT);
            if (state.is(BlockTags.ICE) || state.is(BlockTags.SNOW)) warmth.add(Warmth.COLD);
            if (state.getFluidState().is(FluidTags.WATER)) company.add(Company.WATER);
            if (isPlant(state)) company.add(Company.PLANTS);
            if (state.is(Tags.BlockItems.BOOKSHELVES.block()) || state.is(Blocks.CHISELED_BOOKSHELF)) company.add(Company.BOOKS);
            // Copper counts with and without its green coat, so nothing goes wrong just because time passes.
            if (state.is(BlockTags.COPPER) || state.is(Tags.BlockItems.STORAGE_BLOCKS_COPPER.block())) metals.add(Metal.COPPER);
            if (state.is(Tags.BlockItems.STORAGE_BLOCKS_IRON.block())) metals.add(Metal.IRON);
            if (state.is(Tags.BlockItems.STORAGE_BLOCKS_GOLD.block())) metals.add(Metal.GOLD);
        }
        return new Surroundings(warmth, company, metals);
    }

    private static boolean isHot(BlockState state) {
        return state.getFluidState().is(FluidTags.LAVA) || state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES)
                || state.is(Blocks.MAGMA_BLOCK);
    }

    private static boolean isPlant(BlockState state) {
        return state.is(BlockTags.FLOWERS) || state.is(BlockTags.LEAVES) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CROPS);
    }
}

package io.github.halty323.tsukumogami.game.kakuriyo;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** They swim in the water of the block below. */
public final class PaperFish extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 0.5, 16);

    PaperFish(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}

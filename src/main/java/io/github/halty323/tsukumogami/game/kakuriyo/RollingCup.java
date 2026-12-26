package io.github.halty323.tsukumogami.game.kakuriyo;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Somebody has just knocked it over. It never comes to rest. */
public final class RollingCup extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Block.box(1, 0, 4, 15, 4, 12);

    RollingCup(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Rolling(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Only there to be drawn. */
    public static final class Rolling extends BlockEntity {
        Rolling(BlockPos pos, BlockState state) {
            super(CityBlocks.ROLLING_CUP_ENTITY.get(), pos, state);
        }
    }
}

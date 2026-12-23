package io.github.halty323.tsukumogami.game.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The hollow end of the beam, which the water fills. */
public final class Trough extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 2, 0, 16, 12, 16);

    Trough(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PounderPart.ASSEMBLED, false));
    }

    /** Whether water comes in from above or from any side. It never gets less. */
    public static boolean isRunning(Level level, BlockPos pos) {
        if (level.getFluidState(pos.above()).is(FluidTags.WATER)) return true;
        return Direction.Plane.HORIZONTAL.stream().anyMatch(side -> level.getFluidState(pos.relative(side)).is(FluidTags.WATER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PounderPart.ASSEMBLED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(PounderPart.ASSEMBLED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(PounderPart.ASSEMBLED);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        PounderPart.showIfForgotten(state, level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}

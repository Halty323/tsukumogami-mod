package io.github.halty323.tsukumogami.game.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A piece of the long beam. In a complete pounder the {@link MortarBlockEntity} moves it. */
public final class PounderBeam extends RotatedPillarBlock {
    private static final VoxelShape ALONG_X = Block.box(0, 4, 4, 16, 12, 12);
    private static final VoxelShape ALONG_Y = Block.box(4, 0, 4, 12, 16, 12);
    private static final VoxelShape ALONG_Z = Block.box(4, 4, 0, 12, 12, 16);

    PounderBeam(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PounderPart.ASSEMBLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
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
        return switch (state.getValue(AXIS)) {
            case X -> ALONG_X;
            case Y -> ALONG_Y;
            case Z -> ALONG_Z;
        };
    }
}

package io.github.halty323.tsukumogami.game.ruin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Marks a place in a building where a relic will wait. {@link RelicPlacer} swaps it for a {@link RelicSpot} in the world. */
public final class RelicMarker extends HorizontalDirectionalBlock {
    /** The two relics of a ruin are never of the same kind. */
    public static final IntegerProperty NUMBER = IntegerProperty.create("number", 1, 2);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 1, 15);

    RelicMarker(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(NUMBER, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, NUMBER);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** Using it changes the number. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.canUseGameMasterBlocks()) return InteractionResult.PASS;
        if (!level.isClientSide()) level.setBlock(pos, state.cycle(NUMBER), Block.UPDATE_ALL);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}

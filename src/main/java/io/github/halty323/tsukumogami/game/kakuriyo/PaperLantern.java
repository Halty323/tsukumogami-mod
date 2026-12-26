package io.github.halty323.tsukumogami.game.kakuriyo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Festival streets are full of them. It hangs from what is above it, or stands. */
public final class PaperLantern extends Block {
    public enum Paper implements StringRepresentable {
        WHITE("white"),
        RED("red");

        private final String name;

        Paper(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Paper> PAPER = EnumProperty.create("paper", Paper.class);
    public static final BooleanProperty HANGING = BlockStateProperties.HANGING;
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 14, 13);

    PaperLantern(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PAPER, Paper.WHITE).setValue(HANGING, false));
    }

    /** Clicking on top of something, builders get a red one when they sneak. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var above = context.getClickedPos().above();
        boolean hangs = context.getClickedFace() == Direction.DOWN || context.getClickedFace() != Direction.UP && !context.getLevel().getBlockState(above).isAir();
        return defaultBlockState().setValue(HANGING, hangs).setValue(PAPER, context.isSecondaryUseActive() ? Paper.RED : Paper.WHITE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PAPER, HANGING);
    }
}

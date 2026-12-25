package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.game.BlocksNearby;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** What the moving parts of a pounder have in common. */
final class PounderPart {
    /** While it's part of a complete pounder. Then it's drawn by the mortar, because it moves. */
    static final BooleanProperty ASSEMBLED = BooleanProperty.create("assembled");
    /** From the trough to the mortar. */
    private static final int DISTANCE = 5;

    private PounderPart() {}

    static void assemble(Level level, BlockPos pos, boolean assembled) {
        var state = level.getBlockState(pos);
        if (state.hasProperty(ASSEMBLED) && state.getValue(ASSEMBLED) != assembled) {
            level.setBlock(pos, state.setValue(ASSEMBLED, assembled), Block.UPDATE_CLIENTS);
        }
    }

    /** Commands can copy a part without its mortar. Nobody would see it any more. */
    static void showIfForgotten(BlockState state, ServerLevel level, BlockPos pos) {
        if (state.getValue(ASSEMBLED) && BlocksNearby.of(MortarBlockEntity.class, level, pos, DISTANCE)
                .noneMatch(mortar -> mortar.machine().containsKey(pos))) assemble(level, pos, false);
    }
}

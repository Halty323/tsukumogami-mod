package io.github.halty323.tsukumogami.game.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** One block of something that is only drawn. */
public record Placed(BlockPos pos, BlockState state) {
    static final StreamCodec<ByteBuf, Placed> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Placed::pos,
            ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY::byIdOrThrow, Block.BLOCK_STATE_REGISTRY::getIdOrThrow), Placed::state, Placed::new);
}

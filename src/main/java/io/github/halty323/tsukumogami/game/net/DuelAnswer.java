package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player wants to fight, after a {@link DuelOffer}. */
public record DuelAnswer(BlockPos stand, boolean isForGlass) implements CustomPacketPayload {
    public static final Type<DuelAnswer> TYPE = new Type<>(Tsukumogami.id("duel_answer"));
    static final StreamCodec<RegistryFriendlyByteBuf, DuelAnswer> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, DuelAnswer::stand, ByteBufCodecs.BOOL, DuelAnswer::isForGlass, DuelAnswer::new);

    @Override
    public Type<DuelAnswer> type() {
        return TYPE;
    }
}

package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player's game has started a dash with the wind-up dash. */
public record Dash() implements CustomPacketPayload {
    public static final Type<Dash> TYPE = new Type<>(Tsukumogami.id("dash"));
    static final StreamCodec<ByteBuf, Dash> CODEC = StreamCodec.unit(new Dash());

    @Override
    public Type<Dash> type() {
        return TYPE;
    }
}

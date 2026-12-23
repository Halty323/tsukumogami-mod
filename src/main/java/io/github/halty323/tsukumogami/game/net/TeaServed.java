package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player gets a cup of tea from a tea server. */
public record TeaServed() implements CustomPacketPayload {
    public static final Type<TeaServed> TYPE = new Type<>(Tsukumogami.id("tea_served"));
    static final StreamCodec<ByteBuf, TeaServed> CODEC = StreamCodec.unit(new TeaServed());

    @Override
    public Type<TeaServed> type() {
        return TYPE;
    }
}

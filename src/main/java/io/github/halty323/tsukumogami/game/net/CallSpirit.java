package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player has pressed the key that calls a spirit. */
public record CallSpirit() implements CustomPacketPayload {
    public static final Type<CallSpirit> TYPE = new Type<>(Tsukumogami.id("call_spirit"));
    static final StreamCodec<ByteBuf, CallSpirit> CODEC = StreamCodec.unit(new CallSpirit());

    @Override
    public Type<CallSpirit> type() {
        return TYPE;
    }
}

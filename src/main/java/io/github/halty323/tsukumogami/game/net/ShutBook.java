package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The living book snaps shut in the player's hands. */
public record ShutBook() implements CustomPacketPayload {
    public static final Type<ShutBook> TYPE = new Type<>(Tsukumogami.id("shut_book"));
    static final StreamCodec<ByteBuf, ShutBook> CODEC = StreamCodec.unit(new ShutBook());

    @Override
    public Type<ShutBook> type() {
        return TYPE;
    }
}

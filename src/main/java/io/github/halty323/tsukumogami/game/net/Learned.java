package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Tells a player that they learned something, so that it can fly into their notebook.
 *
 * @param text  what the fortune strip says
 * @param color of the spirit's flame
 */
public record Learned(String text, int color) implements CustomPacketPayload {
    public static final Type<Learned> TYPE = new Type<>(Tsukumogami.id("learned"));
    static final StreamCodec<ByteBuf, Learned> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Learned::text,
            ByteBufCodecs.INT, Learned::color,
            Learned::new);

    @Override
    public Type<Learned> type() {
        return TYPE;
    }
}

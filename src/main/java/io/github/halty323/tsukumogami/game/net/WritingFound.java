package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * A torn page flies into the player's book.
 *
 * @param writing the id of what is written on it, where the book opens next
 */
public record WritingFound(String writing) implements CustomPacketPayload {
    public static final Type<WritingFound> TYPE = new Type<>(Tsukumogami.id("writing_found"));
    static final StreamCodec<ByteBuf, WritingFound> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, WritingFound::writing,
            WritingFound::new);

    @Override
    public Type<WritingFound> type() {
        return TYPE;
    }
}

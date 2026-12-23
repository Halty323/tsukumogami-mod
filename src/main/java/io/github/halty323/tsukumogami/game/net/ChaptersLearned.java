package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Something new is written in the player's book.
 *
 * @param chapter the id of the first new one, where the book opens next
 */
public record ChaptersLearned(String chapter) implements CustomPacketPayload {
    public static final Type<ChaptersLearned> TYPE = new Type<>(Tsukumogami.id("chapters_learned"));
    static final StreamCodec<ByteBuf, ChaptersLearned> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ChaptersLearned::chapter,
            ChaptersLearned::new);

    @Override
    public Type<ChaptersLearned> type() {
        return TYPE;
    }
}

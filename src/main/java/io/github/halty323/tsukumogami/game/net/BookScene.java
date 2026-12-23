package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the living book says when the player opens it and they have become better friends. */
public record BookScene(String text) implements CustomPacketPayload {
    public static final Type<BookScene> TYPE = new Type<>(Tsukumogami.id("book_scene"));
    static final StreamCodec<ByteBuf, BookScene> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, BookScene::text,
            BookScene::new);

    @Override
    public Type<BookScene> type() {
        return TYPE;
    }
}

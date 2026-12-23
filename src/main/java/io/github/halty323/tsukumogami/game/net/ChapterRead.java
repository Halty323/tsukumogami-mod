package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player has looked at a chapter, so it's no longer new. */
public record ChapterRead(String chapter) implements CustomPacketPayload {
    public static final Type<ChapterRead> TYPE = new Type<>(Tsukumogami.id("chapter_read"));
    static final StreamCodec<ByteBuf, ChapterRead> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(256), ChapterRead::chapter,
            ChapterRead::new);

    @Override
    public Type<ChapterRead> type() {
        return TYPE;
    }
}

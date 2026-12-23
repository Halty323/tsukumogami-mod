package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The player has drawn a fortune strip. Its words fly into their notebook.
 *
 * @param text  what the strip says
 * @param color of the spirit's flame
 */
public record FortuneDrawn(UUID spirit, String text, int color) implements CustomPacketPayload {
    public static final Type<FortuneDrawn> TYPE = new Type<>(Tsukumogami.id("fortune_drawn"));
    static final StreamCodec<ByteBuf, FortuneDrawn> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, FortuneDrawn::spirit,
            ByteBufCodecs.STRING_UTF8, FortuneDrawn::text,
            ByteBufCodecs.INT, FortuneDrawn::color,
            FortuneDrawn::new);

    @Override
    public Type<FortuneDrawn> type() {
        return TYPE;
    }
}

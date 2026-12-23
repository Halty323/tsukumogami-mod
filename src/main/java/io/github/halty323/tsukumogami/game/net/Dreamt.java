package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The player dreams of the machine that upgrades the gear of this spirit.
 *
 * @param color of the spirit's flame
 */
public record Dreamt(UUID spirit, int color) implements CustomPacketPayload {
    public static final Type<Dreamt> TYPE = new Type<>(Tsukumogami.id("dreamt"));
    static final StreamCodec<ByteBuf, Dreamt> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, Dreamt::spirit,
            ByteBufCodecs.INT, Dreamt::color,
            Dreamt::new);

    @Override
    public Type<Dreamt> type() {
        return TYPE;
    }
}

package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** How far the player's game is on the way through the dark. A slow one takes its time. */
public record FallNews(What what) implements CustomPacketPayload {
    public enum What {
        /** It knows the new place, and starts to show the way. */
        READY,
        /** It has shown everything, or the player has seen enough. */
        SEEN
    }

    public static final Type<FallNews> TYPE = new Type<>(Tsukumogami.id("fall_news"));
    static final StreamCodec<RegistryFriendlyByteBuf, FallNews> CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> What.values()[Math.floorMod(index, What.values().length)], What::ordinal), FallNews::what, FallNews::new);

    @Override
    public Type<FallNews> type() {
        return TYPE;
    }
}

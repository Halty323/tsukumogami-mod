package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player has seen often enough how their reflection climbs out. */
public record SkipScene() implements CustomPacketPayload {
    public static final Type<SkipScene> TYPE = new Type<>(Tsukumogami.id("skip_scene"));
    static final StreamCodec<RegistryFriendlyByteBuf, SkipScene> CODEC = StreamCodec.unit(new SkipScene());

    @Override
    public Type<SkipScene> type() {
        return TYPE;
    }
}

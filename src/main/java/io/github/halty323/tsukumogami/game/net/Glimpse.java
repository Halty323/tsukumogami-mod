package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Somebody who died stands at the edge of the view for a moment. Nobody else sees it, and it's not really there. */
public record Glimpse(Identifier creature) implements CustomPacketPayload {
    public static final Type<Glimpse> TYPE = new Type<>(Tsukumogami.id("glimpse"));
    static final StreamCodec<RegistryFriendlyByteBuf, Glimpse> CODEC =
            StreamCodec.composite(Identifier.STREAM_CODEC, Glimpse::creature, Glimpse::new);

    @Override
    public Type<Glimpse> type() {
        return TYPE;
    }
}

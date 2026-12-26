package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player has seen who walks behind them. Only their own game knows where their camera looks. */
public record LookedBack() implements CustomPacketPayload {
    public static final Type<LookedBack> TYPE = new Type<>(Tsukumogami.id("looked_back"));
    static final StreamCodec<RegistryFriendlyByteBuf, LookedBack> CODEC = StreamCodec.unit(new LookedBack());

    @Override
    public Type<LookedBack> type() {
        return TYPE;
    }
}

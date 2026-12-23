package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.machine.FightLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

/**
 * The player can fight their reflection now.
 *
 * @param isForGlass whether it's for all that waits behind the glass, or else for the {@code thing} that the player holds
 */
public record DuelOffer(BlockPos stand, boolean isForGlass, FightLevel level, Component thing) implements CustomPacketPayload {
    public static final Type<DuelOffer> TYPE = new Type<>(Tsukumogami.id("duel_offer"));
    static final StreamCodec<RegistryFriendlyByteBuf, DuelOffer> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, DuelOffer::stand,
            ByteBufCodecs.BOOL, DuelOffer::isForGlass,
            NeoForgeStreamCodecs.enumCodec(FightLevel.class), DuelOffer::level,
            ComponentSerialization.TRUSTED_STREAM_CODEC, DuelOffer::thing,
            DuelOffer::new);

    @Override
    public Type<DuelOffer> type() {
        return TYPE;
    }
}

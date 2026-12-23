package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * What the screen of a plaque says beside the sentence, such as what a copy costs.
 *
 * @param menu the number of the open menu
 */
public record PlaqueNews(int menu, List<Component> lines) implements CustomPacketPayload {
    public static final Type<PlaqueNews> TYPE = new Type<>(Tsukumogami.id("plaque_news"));
    static final StreamCodec<RegistryFriendlyByteBuf, PlaqueNews> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PlaqueNews::menu,
            ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), PlaqueNews::lines,
            PlaqueNews::new);

    @Override
    public Type<PlaqueNews> type() {
        return TYPE;
    }
}

package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.machine.Sentence;
import io.github.halty323.tsukumogami.game.machine.Sentences;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * What the screen of a stand shows about its place.
 *
 * @param menu    the number of the open menu
 * @param status  how the work is going, in words
 * @param isFine  whether that is good news
 * @param hasRope whether a rope hangs here that can be taken down
 * @param plaques the most important one first
 */
public record PlaceContents(int menu, Component status, boolean isFine, boolean hasRope, List<Row> plaques) implements CustomPacketPayload {
    /**
     * @param on      the name of what it hangs on
     * @param problem the number of the problem, or 0
     */
    public record Row(BlockPos pos, Component on, Sentence sentence, int problem) {
        static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Row::pos,
                ComponentSerialization.STREAM_CODEC, Row::on,
                Sentences.STREAM_CODEC, Row::sentence,
                ByteBufCodecs.VAR_INT, Row::problem,
                Row::new);
    }

    public static final PlaceContents NOTHING = new PlaceContents(0, Component.empty(), true, false, List.of());

    public static final Type<PlaceContents> TYPE = new Type<>(Tsukumogami.id("place_contents"));
    static final StreamCodec<RegistryFriendlyByteBuf, PlaceContents> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PlaceContents::menu,
            ComponentSerialization.STREAM_CODEC, PlaceContents::status,
            ByteBufCodecs.BOOL, PlaceContents::isFine,
            ByteBufCodecs.BOOL, PlaceContents::hasRope,
            Row.CODEC.apply(ByteBufCodecs.list()), PlaceContents::plaques,
            PlaceContents::new);

    @Override
    public Type<PlaceContents> type() {
        return TYPE;
    }
}

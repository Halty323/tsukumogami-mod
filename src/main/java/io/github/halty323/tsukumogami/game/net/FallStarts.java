package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.fall.FallTimeline;
import io.github.halty323.tsukumogami.game.kakuriyo.Falling;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * It gets dark, and then the player's own game shows them the way.
 *
 * @param seconds how long the first way down takes
 * @param seed    the same one always leads to the same fall
 * @param heard   what the player's own spirits have said lately. Somebody down there repeats it
 * @param things  what sticks out of the walls, by its name
 */
public record FallStarts(Falling.Kind kind, int seconds, long seed, List<String> heard, Map<String, List<Placed>> things) implements CustomPacketPayload {
    public static final Type<FallStarts> TYPE = new Type<>(Tsukumogami.id("fall_starts"));
    static final StreamCodec<RegistryFriendlyByteBuf, FallStarts> CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> Falling.Kind.values()[Math.floorMod(index, Falling.Kind.values().length)], Falling.Kind::ordinal), FallStarts::kind,
            ByteBufCodecs.VAR_INT, FallStarts::seconds,
            ByteBufCodecs.LONG, FallStarts::seed,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), FallStarts::heard,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, Placed.CODEC.apply(ByteBufCodecs.list())), FallStarts::things, FallStarts::new);

    /** Both sides work it out by themselves. It's empty when it's only dark for a moment. */
    public Optional<FallTimeline> timeline() {
        return switch (kind) {
            case FIRST -> Optional.of(FallTimeline.first(seconds, seed, heard));
            case LATER -> Optional.of(FallTimeline.later(seed));
            case HOME -> Optional.of(FallTimeline.home());
            case BLACK, SUDDEN -> Optional.empty();
        };
    }

    @Override
    public Type<FallStarts> type() {
        return TYPE;
    }
}

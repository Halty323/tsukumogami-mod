package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Where somebody walks behind this player, so that their game can show it in the moment they turn around. */
public record FollowerNear(State state, Vec3 place) implements CustomPacketPayload {
    public enum State {
        BEHIND,
        /** Nobody is there anymore. */
        GONE,
        /** The player must have seen it. */
        SEEN
    }

    public static final Type<FollowerNear> TYPE = new Type<>(Tsukumogami.id("follower_near"));
    static final StreamCodec<RegistryFriendlyByteBuf, FollowerNear> CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> State.values()[Math.floorMod(index, State.values().length)], State::ordinal), FollowerNear::state,
            Vec3.STREAM_CODEC, FollowerNear::place, FollowerNear::new);

    @Override
    public Type<FollowerNear> type() {
        return TYPE;
    }
}

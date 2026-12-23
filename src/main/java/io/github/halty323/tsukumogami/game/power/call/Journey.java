package io.github.halty323.tsukumogami.game.power.call;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;

/**
 * What a player's sandals remember.
 *
 * @param mark where the next call goes
 * @param back where the last journey started
 * @param backUntil game time until which the way back is open
 */
public record Journey(Optional<Stop> mark, Optional<Stop> back, long backUntil) {
    public static final Journey NONE = new Journey(Optional.empty(), Optional.empty(), 0);

    /** @param turn where the player looked */
    public record Stop(GlobalPos place, float turn) {
        private static final Codec<Stop> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("place").forGetter(Stop::place),
                Codec.FLOAT.fieldOf("turn").forGetter(Stop::turn)
        ).apply(i, Stop::new));

        static Stop at(ServerPlayer player) {
            return new Stop(GlobalPos.of(player.level().dimension(), player.blockPosition()), player.getYRot());
        }
    }

    public static final MapCodec<Journey> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Stop.CODEC.optionalFieldOf("mark").forGetter(Journey::mark),
            Stop.CODEC.optionalFieldOf("back").forGetter(Journey::back),
            Codec.LONG.optionalFieldOf("back_until", 0L).forGetter(Journey::backUntil)
    ).apply(i, Journey::new));

    Journey withMark(Stop newMark) {
        return new Journey(Optional.of(newMark), back, backUntil);
    }

    Journey withWayBack(Stop start, long until) {
        return new Journey(mark, Optional.of(start), until);
    }

    Journey withoutWayBack() {
        return new Journey(mark, Optional.empty(), 0);
    }

    Optional<Stop> openWayBack(long now) {
        return back.filter(stop -> now < backUntil);
    }
}

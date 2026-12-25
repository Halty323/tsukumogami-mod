package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

/**
 * Paper cranes do something funny. All of it is only a picture, also the seed that they carry around.
 *
 * @param stand  whose cranes they are
 * @param player the number of the one they do it to
 * @param cranes how many there are
 * @param way    only for a procession: where it goes, one place after the other. At the last one they bow.
 */
public record CraneShow(BlockPos stand, Act act, int player, int cranes, List<Vec3> way) implements CustomPacketPayload {
    public enum Act {
        /** A round through somebody's hair. */
        ROUND,
        /** One of them sits down on somebody's head. */
        HEAD,
        /** They carry one seed through the whole room. */
        PROCESSION
    }

    /** Each crane starts a moment after the one before. */
    public static final int BETWEEN = 4;
    public static final int COMING = 24;
    public static final int GOING = 30;
    public static final int CIRCLING = 44;
    /** One minute. */
    public static final int SITTING = 1_200;
    public static final int BOWING = 60;
    private static final double TICKS_PER_BLOCK = 5.5;

    public static final Type<CraneShow> TYPE = new Type<>(Tsukumogami.id("crane_show"));
    static final StreamCodec<RegistryFriendlyByteBuf, CraneShow> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CraneShow::stand,
            NeoForgeStreamCodecs.enumCodec(Act.class), CraneShow::act,
            ByteBufCodecs.VAR_INT, CraneShow::player,
            ByteBufCodecs.VAR_INT, CraneShow::cranes,
            Vec3.STREAM_CODEC.apply(ByteBufCodecs.list()), CraneShow::way,
            CraneShow::new);

    /** @return how long a crane needs from one place to the next */
    public static double ticksBetween(Vec3 from, Vec3 to) {
        return from.distanceTo(to) * TICKS_PER_BLOCK;
    }

    /** From coming to leaving again, for one crane. */
    private int middle() {
        return switch (act) {
            case ROUND -> CIRCLING;
            case HEAD -> SITTING;
            case PROCESSION -> {
                double ticks = BOWING;
                for (int i = 1; i < way.size(); i++) ticks += ticksBetween(way.get(i - 1), way.get(i));
                yield (int) ticks;
            }
        };
    }

    public int ticks() {
        return BETWEEN * cranes + COMING + middle() + GOING;
    }

    @Override
    public Type<CraneShow> type() {
        return TYPE;
    }
}

package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

/**
 * Somebody out of paper goes somewhere and does something there.
 *
 * @param stand  whose paper it is
 * @param number its number there, for each kind
 * @param at     where it stands then
 * @param looks  what it looks at
 * @param item   what it has in its hands
 * @param ticks  how long it takes to get there
 */
public record PaperStep(BlockPos stand, int number, Kind kind, Vec3 at, Vec3 looks, ItemStack item, int ticks) implements CustomPacketPayload {
    public enum Kind { PERSON, FOX }

    private static final double SEEN_DISTANCE = 64;

    public static final Type<PaperStep> TYPE = new Type<>(Tsukumogami.id("paper_step"));
    static final StreamCodec<RegistryFriendlyByteBuf, PaperStep> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PaperStep::stand,
            ByteBufCodecs.VAR_INT, PaperStep::number,
            NeoForgeStreamCodecs.enumCodec(Kind.class), PaperStep::kind,
            Vec3.STREAM_CODEC, PaperStep::at,
            Vec3.STREAM_CODEC, PaperStep::looks,
            ItemStack.OPTIONAL_STREAM_CODEC, PaperStep::item,
            ByteBufCodecs.VAR_INT, PaperStep::ticks,
            PaperStep::new);

    /** To everybody who can see it. */
    public static void show(ServerLevel level, PaperStep step) {
        for (var player : level.players()) {
            if (step.at().closerThan(player.position(), SEEN_DISTANCE)) ModPayloads.send(player, step);
        }
    }

    @Override
    public Type<PaperStep> type() {
        return TYPE;
    }
}

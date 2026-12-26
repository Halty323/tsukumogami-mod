package io.github.halty323.tsukumogami.game.machine.copy;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

/**
 * All that players see of a duel. The reflection carries it, so when it's gone, everything looks as usual again.
 *
 * @param since      game time at which this phase has started
 * @param challenger whose view follows the scene
 * @param mirror     the stand it comes from
 * @param room       what is inside the rope
 * @param creatures  who died for the copy
 * @param line       what it says at the end of the scene
 * @param oddities   how many things about it aren't quite right
 * @param isKnown    whether the challenger has seen the scene before and may skip it
 */
public record DuelPicture(Phase phase, long since, UUID challenger, BlockPos mirror, BoundingBox room, List<String> creatures, String line, int oddities,
                          boolean isKnown) {
    public enum Phase {
        /** It's still in the mirror, or on its way out. */
        SCENE,
        FIGHT,
        /** The lights are out, and there are three of it. */
        DARK,
        /** It has lost. */
        SHATTERS,
        /** It has won, and climbs back in. */
        LEAVES
    }

    // When something happens in the scene, in ticks.
    public static final int SCENE_TICKS = 264;
    public static final int STOPS_MOVING_AT = 48;
    public static final int FACE_GOES_AT = 52;
    public static final int LIGHTS_OUT_AT = 66;
    public static final int HAND_AT = 92;
    public static final int CLIMBS_OUT_AT = 116;
    public static final int CHANGES_AT = 138;
    public static final int IS_YOU_AT = 192;
    public static final int SPEAKS_AT = 198;
    public static final int SCREAMS_AT = 238;
    /** Without the scene it only takes a moment. */
    public static final int SHORT_TICKS = 24;
    public static final int SHATTER_TICKS = 34;
    /** For this long its pieces fly around. */
    public static final int SHARD_TICKS = 32;
    public static final int LEAVE_TICKS = 70;

    static final DuelPicture NONE = new DuelPicture(Phase.LEAVES, 0, new UUID(0, 0), BlockPos.ZERO, new BoundingBox(0, 0, 0, 0, 0, 0), List.of(), "", 0, false);

    private static final StreamCodec<FriendlyByteBuf, BoundingBox> ROOM = StreamCodec.composite(
            BlockPos.STREAM_CODEC, box -> new BlockPos(box.minX(), box.minY(), box.minZ()),
            BlockPos.STREAM_CODEC, box -> new BlockPos(box.maxX(), box.maxY(), box.maxZ()), BoundingBox::fromCorners);
    private static final StreamCodec<FriendlyByteBuf, DuelPicture> STREAM_CODEC = StreamCodec.composite(
            NeoForgeStreamCodecs.enumCodec(Phase.class), DuelPicture::phase,
            ByteBufCodecs.VAR_LONG, DuelPicture::since,
            UUIDUtil.STREAM_CODEC, DuelPicture::challenger,
            BlockPos.STREAM_CODEC, DuelPicture::mirror,
            ROOM, DuelPicture::room,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(16)), DuelPicture::creatures,
            ByteBufCodecs.STRING_UTF8, DuelPicture::line,
            ByteBufCodecs.VAR_INT, DuelPicture::oddities,
            ByteBufCodecs.BOOL, DuelPicture::isKnown,
            DuelPicture::new);
    public static final EntityDataSerializer<DuelPicture> SERIALIZER = EntityDataSerializer.forValueType(STREAM_CODEC);

    DuelPicture with(Phase next, long now) {
        return new DuelPicture(next, now, challenger, mirror, room, creatures, line, oddities, isKnown);
    }

    /** Whether the light is different for this player. It never is for those who only watch. */
    public boolean isAround(Player player) {
        return !player.isSpectator() && room.isInside(player.blockPosition());
    }
}

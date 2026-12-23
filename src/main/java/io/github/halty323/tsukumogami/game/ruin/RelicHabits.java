package io.github.halty323.tsukumogami.game.ruin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What a relic does while it waits. The broom only does it for each player's own eyes, see {@link RelicSpotBlockEntity#sweeping()}. */
final class RelicHabits {
    static final int TICKS_BETWEEN = 5;
    /** At this distance, somebody is in the same room. */
    private static final double CLOSE = 6;
    private static final double GONE = 24;
    /** Nobody has looked for this long. */
    private static final int ALONE_AFTER = 30;
    private static final double HOPS_WITHIN = 16;
    private static final double HOPS_UNTIL = 2.5;
    private static final int MOST_HOPS = 4;
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    static final Codec<RelicHabits> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("hops", 0).forGetter(habits -> habits.hops),
            Codec.BOOL.optionalFieldOf("turned", false).forGetter(habits -> habits.turned)
    ).apply(i, RelicHabits::new));

    private int hops;
    private boolean turned;
    // The rest is over when everybody has left.
    private boolean wasSeen;
    private boolean wasClose;
    private int unseen;

    RelicHabits() {}

    private RelicHabits(int hops, boolean turned) {
        this.hops = hops;
        this.turned = turned;
    }

    void live(ServerLevel level, BlockPos pos, BlockState state, RelicSpotBlockEntity spot) {
        var kind = SpiritItems.spiritOf(spot.relic()).orElseThrow().kind();
        if (kind == SpiritKind.LANTERN) {
            shine(level, pos, state);
            return;
        }
        boolean seen = Watching.anybodySees(level, pos);
        unseen = seen ? 0 : unseen + TICKS_BETWEEN;
        wasSeen |= seen;
        wasClose |= isAnybodyWithin(level, pos, CLOSE);
        switch (kind) {
            case UMBRELLA -> hop(level, pos, spot);
            case LUTE -> sayGoodbye(level, pos);
            case SANDALS -> turnAround(level, pos, state);
            default -> {}
        }
    }

    private static boolean isAnybodyWithin(ServerLevel level, BlockPos pos, double blocks) {
        return level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, blocks, false) != null;
    }

    /** Lights the way for whoever comes in. */
    private static void shine(ServerLevel level, BlockPos pos, BlockState state) {
        boolean shines = isAnybodyWithin(level, pos, CLOSE) && !Ruins.isNearWell(level, pos);
        if (shines != state.getValue(RelicSpot.LIT)) level.setBlock(pos, state.setValue(RelicSpot.LIT, shines), Block.UPDATE_ALL);
    }

    /** A little closer each time when nobody looks any more. */
    private void hop(ServerLevel level, BlockPos pos, RelicSpotBlockEntity spot) {
        if (!wasSeen || unseen < ALONE_AFTER || hops >= MOST_HOPS) return;
        wasSeen = false;
        var player = level.getNearestPlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, HOPS_WITHIN, false);
        if (player == null) return;
        var way = player.position().subtract(Vec3.atBottomCenterOf(pos));
        var to = pos.relative(Direction.getApproximateNearest(way.x, 0, way.z));
        if (way.horizontalDistance() < HOPS_UNTIL || !level.isEmptyBlock(to) || !level.getBlockState(to.below()).isFaceSturdy(level, to.below(), Direction.UP)) return;
        hops++;
        level.playSound(null, to, SoundEvents.ARMOR_STAND_HIT, SoundSource.BLOCKS, 0.7F, 1.3F);
        spot.moveTo(to);
    }

    /** One note for somebody who has been here and turns to leave. */
    private void sayGoodbye(ServerLevel level, BlockPos pos) {
        if (!wasClose || unseen < TICKS_BETWEEN || isAnybodyWithin(level, pos, CLOSE)) return;
        wasClose = false;
        if (!isAnybodyWithin(level, pos, GONE)) return;
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_GUITAR.value(), SoundSource.RECORDS, 1, 0.6F + 0.3F * RNG.nextFloat());
    }

    /** They stand ready for whoever comes in. Later, they stand ready for leaving. */
    private void turnAround(ServerLevel level, BlockPos pos, BlockState state) {
        if (turned || !wasClose || !wasSeen || unseen < ALONE_AFTER) return;
        turned = true;
        level.setBlock(pos, state.setValue(RelicSpot.FACING, state.getValue(RelicSpot.FACING).getOpposite()), Block.UPDATE_ALL);
    }
}

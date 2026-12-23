package io.github.halty323.tsukumogami.game.shrine;

import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.copy.BehindGlass;
import java.util.Comparator;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * The two small shrines beside a transfer shrine.
 *
 * @param from where the spirit is, if there is exactly one
 * @param to   the other one
 */
public record TransferSeats(State state, @Nullable SmallShrineBlockEntity from, @Nullable SmallShrineBlockEntity to) {
    private static final int DISTANCE = 2;

    /** What is missing, from the most to the least. */
    public enum State { NO_SEATS, NO_SPIRIT, OCCUPIED, BEHIND_GLASS, NO_BODY, READY }

    /** With seats on all four sides, the pair that is closest to being ready counts. */
    public static TransferSeats around(Level level, BlockPos core) {
        return Stream.of(Direction.WEST, Direction.NORTH).map(side -> pair(level, core, side))
                .max(Comparator.comparing(TransferSeats::state)).orElseThrow();
    }

    private static TransferSeats pair(Level level, BlockPos core, Direction side) {
        if (!(level.getBlockEntity(core.relative(side, DISTANCE)) instanceof SmallShrineBlockEntity a)
                || !(level.getBlockEntity(core.relative(side.getOpposite(), DISTANCE)) instanceof SmallShrineBlockEntity b)) {
            return new TransferSeats(State.NO_SEATS, null, null);
        }
        boolean inA = SpiritItems.spiritOf(a.item()).isPresent();
        boolean inB = SpiritItems.spiritOf(b.item()).isPresent();
        if (inA == inB) return new TransferSeats(inA ? State.OCCUPIED : State.NO_SPIRIT, null, null);
        var from = inA ? a : b;
        var to = inA ? b : a;
        if (BehindGlass.of(from.item()).isPresent()) return new TransferSeats(State.BEHIND_GLASS, null, null);
        return new TransferSeats(to.item().isEmpty() ? State.NO_BODY : State.READY, from, to);
    }
}

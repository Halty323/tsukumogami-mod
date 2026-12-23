package io.github.halty323.tsukumogami.game.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.EmptyResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * A chest, or one side of a machine with a plaque on it.
 *
 * @param id        the same as long as the place exists
 * @param otherHalf of a large chest
 * @param side      from which it's used. Null for chests, where it doesn't matter
 * @param isFar     whether it's somewhere that isn't loaded right now
 */
public record Storage(int id, BlockPos pos, @Nullable BlockPos otherHalf, @Nullable Direction side, boolean isMachine, boolean isFar) {
    /** What is in it, for everybody who puts things in or takes them out. Empty if it's gone. */
    public ResourceHandler<ItemResource> slots(Level level) {
        var slots = isFar ? null : level.getCapability(Capabilities.Item.BLOCK, pos, side);
        return slots == null ? EmptyResourceHandler.instance() : slots;
    }

    boolean isAt(BlockPos where) {
        return pos.equals(where) || where.equals(otherHalf);
    }
}

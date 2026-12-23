package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Upgrade;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Breaks more blocks than the one that a player mines: the spring hammer, the clockwork saw and the drill. */
final class MoreBlocks {
    /** Blocks that people build with. A log that touches one is no tree any more. */
    private static final TagKey<Block> BUILT = TagKey.create(Registries.BLOCK, Tsukumogami.id("built"));
    /** Bigger things aren't trees, and looking at them takes time. */
    private static final int MOST_LOGS = 1_000;
    /** How many logs lie side by side in the thickest trunks. */
    private static final int THICKEST_TRUNK = 2;

    private MoreBlocks() {}

    /** @param first the block that the player is breaking right now */
    static void breakWith(ServerPlayer player, ItemStack tool, BlockPos first, BlockState state) {
        if (!tool.isCorrectToolForDrops(state)) return;
        float hardest = state.getDestroySpeed(player.level(), first);
        int hammer = UpgradeItems.activeLevel(tool, Upgrade.SPRING_HAMMER);
        int logs = UpgradeItems.activeAmount(tool, Upgrade.CLOCKWORK_SAW);
        int depth = UpgradeItems.activeAmount(tool, Upgrade.DRILL);
        int broken = 0;
        if (hammer > 0) {
            for (var pos : aroundHammer(player, first, hammer)) if (breakToo(player, tool, pos, hardest)) broken++;
            if (broken > 0) play(player, first, SoundEvents.PISTON_EXTEND);
        } else if (logs > 0) {
            for (var pos : tree(player.level(), first, logs)) if (breakToo(player, tool, pos, hardest)) broken++;
            if (broken > 0) play(player, first, SoundEvents.UI_STONECUTTER_TAKE_RESULT);
        } else if (depth > 0) {
            var ahead = side(player, first).getOpposite();
            while (broken < depth && breakToo(player, tool, first.relative(ahead, broken + 1), hardest)) broken++;
            if (broken > 0) play(player, first, SoundEvents.GRINDSTONE_USE);
        }
    }

    private static void play(ServerPlayer player, BlockPos pos, SoundEvent sound) {
        player.level().playSound(null, pos, sound, SoundSource.PLAYERS, 0.3F, 1.2F);
    }

    /** Protection by other mods, drops, wear and memories work as if the player had mined the block. */
    private static boolean breakToo(ServerPlayer player, ItemStack tool, BlockPos pos, float hardest) {
        var level = player.level();
        var state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        boolean wornOut = tool.getDamageValue() >= tool.getMaxDamage() - 1;
        if (wornOut || state.isAir() || hardness < 0 || hardness > hardest || !tool.isCorrectToolForDrops(state)
                || !level.mayInteract(player, pos) || !player.gameMode.destroyBlock(pos)) return false;
        // The player's own client shows only the block that they have mined. So many sounds at once would be too loud.
        player.connection.send(new ClientboundLevelEventPacket(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state), false));
        return true;
    }

    /** The side of the block that the player looks at. */
    private static Direction side(ServerPlayer player, BlockPos pos) {
        return player.pick(player.blockInteractionRange() + 1, 1, false) instanceof BlockHitResult hit && hit.getBlockPos().equals(pos)
                ? hit.getDirection() : Direction.getApproximateNearest(player.getLookAngle()).getOpposite();
    }

    private static List<BlockPos> aroundHammer(ServerPlayer player, BlockPos first, int level) {
        var side = side(player, first);
        var up = side.getAxis().isVertical() ? player.getDirection() : Direction.UP;
        var right = side.getAxis().isVertical() ? up.getClockWise() : side.getClockWise();
        int width = level > 1 ? 1 : 0;
        int depth = level > 2 ? 2 : 1;
        var around = new ArrayList<BlockPos>();
        for (int in = 0; in < depth; in++) {
            for (int x = -width; x <= width; x++) {
                for (int y = -1; y <= 1; y++) {
                    var pos = first.relative(side, -in).relative(right, x).relative(up, y);
                    if (!pos.equals(first)) around.add(pos);
                }
            }
        }
        return around;
    }

    /** The other logs of the same tree from this height up, the nearest first. Empty for a log house. */
    private static List<BlockPos> tree(Level level, BlockPos first, int amount) {
        var log = level.getBlockState(first);
        if (!log.is(BlockTags.LOGS)) return List.of();
        var found = new LinkedHashSet<BlockPos>();
        var next = new ArrayDeque<BlockPos>();
        found.add(first);
        next.add(first);
        int top = first.getY();
        while (!next.isEmpty() && found.size() < MOST_LOGS) {
            var here = next.remove();
            top = Math.max(top, here.getY());
            for (var pos : BlockPos.betweenClosed(here.offset(-1, -1, -1), here.offset(1, 1, 1))) {
                if (pos.getY() < first.getY() || !level.getBlockState(pos).is(log.getBlock()) || found.contains(pos)) continue;
                found.add(pos.immutable());
                next.add(pos.immutable());
            }
        }
        int highest = top;
        boolean isTree = found.stream().anyMatch(pos -> pos.getY() == highest && isInsideLeaves(level, pos))
                && found.stream().noneMatch(pos -> touchesBuiltBlock(level, pos));
        return isTree ? found.stream().skip(1).limit(amount - 1).toList() : List.of();
    }

    /** The top of a tree has leaves on opposite sides. The wall of a house beside a tree has them only on one side. */
    private static boolean isInsideLeaves(Level level, BlockPos log) {
        return hasLeaves(level, log, Direction.NORTH) && hasLeaves(level, log, Direction.SOUTH)
                || hasLeaves(level, log, Direction.EAST) && hasLeaves(level, log, Direction.WEST);
    }

    private static boolean hasLeaves(Level level, BlockPos log, Direction side) {
        var kind = level.getBlockState(log).getBlock();
        for (int i = 1; i <= THICKEST_TRUNK; i++) {
            var pos = log.relative(side, i);
            if (!level.getBlockState(pos).is(kind)) return isGrownLeaf(level.getBlockState(pos)) || isGrownLeaf(level.getBlockState(pos.below()));
        }
        return false;
    }

    /** Leaves that a player has placed never decay. */
    private static boolean isGrownLeaf(BlockState state) {
        return state.is(BlockTags.LEAVES) && !state.getValueOrElse(LeavesBlock.PERSISTENT, true);
    }

    private static boolean touchesBuiltBlock(Level level, BlockPos log) {
        for (var side : Direction.values()) {
            var state = level.getBlockState(log.relative(side));
            if (state.is(BUILT) || state.is(BlockTags.LEAVES) && !isGrownLeaf(state)) return true;
        }
        return false;
    }
}

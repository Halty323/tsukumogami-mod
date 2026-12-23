package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.power.PlacedOres;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Breaks more blocks than the one that a player mines: the spring hammer, the clockwork saw and the drill. */
public final class MoreBlocks {
    /** Blocks that people build with. A log that touches one is no tree any more. */
    private static final TagKey<Block> BUILT = TagKey.create(Registries.BLOCK, Tsukumogami.id("built"));
    /** Bigger things aren't trees, and looking at them takes time. */
    private static final int MOST_LOGS = 1_000;
    /** How many logs lie side by side in the thickest trunks. */
    private static final int THICKEST_TRUNK = 2;

    /** The spring does the rest. Otherwise, a big hammer would need a repair after every few blows. */
    private static final int MOST_HAMMER_WEAR = 9;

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
            for (var pos : aroundHammer(player, tool, first)) {
                int wear = tool.getDamageValue();
                if (!breakToo(player, tool, pos, hardest)) continue;
                broken++;
                if (broken >= MOST_HAMMER_WEAR) tool.setDamageValue(wear);
            }
            if (broken > 0) play(player, first, SoundEvents.PISTON_EXTEND);
        } else if (logs > 0) {
            for (var pos : tree(player.level(), first, logs)) if (breakToo(player, tool, pos, hardest)) broken++;
            if (broken > 0) play(player, first, SoundEvents.UI_STONECUTTER_TAKE_RESULT);
        } else if (depth > 0) {
            var ahead = aim(player, first).getDirection().getOpposite();
            while (broken < depth && breakToo(player, tool, first.relative(ahead, broken + 1), hardest)) broken++;
            if (broken > 0) play(player, first, SoundEvents.GRINDSTONE_USE);
        }
    }

    private static void play(ServerPlayer player, BlockPos pos, SoundEvent sound) {
        player.level().playSound(null, pos, sound, SoundSource.PLAYERS, 0.3F, 1.2F);
    }

    /**
     * Protection by other mods, drops, wear and memories work as if the player had mined the block.
     *
     * @param hardest harder blocks stay, but ores come along
     */
    public static boolean breakToo(ServerPlayer player, ItemStack tool, BlockPos pos, float hardest) {
        var level = player.level();
        var state = level.getBlockState(pos);
        boolean wornOut = tool.getDamageValue() >= tool.getMaxDamage() - 1;
        if (wornOut || !canBreakToo(level, tool, pos, hardest) || !level.mayInteract(player, pos) || !player.gameMode.destroyBlock(pos)) {
            return false;
        }
        // The player's own client shows only the block that they have mined. So many sounds at once would be too loud.
        player.connection.send(new ClientboundLevelEventPacket(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state), false));
        return true;
    }

    /** Whether the tool is made for this block, and good enough. The player's own game asks that too. */
    public static boolean canBreakToo(Level level, ItemStack tool, BlockPos pos, float hardest) {
        var state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        return !state.isAir() && hardness >= 0 && (hardness <= hardest || PlacedOres.isOre(state)) && tool.isCorrectToolForDrops(state);
    }

    /** The point of the block that the player looks at, or its middle. */
    private static BlockHitResult aim(Player player, BlockPos pos) {
        return player.pick(player.blockInteractionRange() + 1, 1, false) instanceof BlockHitResult hit && hit.getBlockPos().equals(pos) ? hit
                : new BlockHitResult(Vec3.atCenterOf(pos), Direction.getApproximateNearest(player.getLookAngle()).getOpposite(), pos, false);
    }

    /**
     * The other blocks that a spring hammer breaks. The square lies around the first block, but it never digs up the floor under
     * somebody who mines a wall. A square of 4 reaches further to the side of the block that the player looks at.
     *
     * @return nothing without an active hammer
     */
    public static List<BlockPos> aroundHammer(Player player, ItemStack tool, BlockPos first) {
        int depth = UpgradeItems.activeAmount(tool, Upgrade.SPRING_HAMMER);
        if (depth == 0) return List.of();
        int size = Upgrade.hammerSize(GrowthTracker.growthOf(tool).rarity());
        var aim = aim(player, first);
        var side = aim.getDirection();
        boolean flat = side.getAxis().isVertical();
        var up = flat ? player.getDirection() : Direction.UP;
        var right = flat ? up.getClockWise() : side.getClockWise();
        int left = before(aim, right, size);
        int below = before(aim, up, size);
        int feet = player.blockPosition().getY();
        if (!flat && first.getY() >= feet) below = Math.min(below, first.getY() - feet);
        var around = new ArrayList<BlockPos>();
        for (int in = 0; in < depth; in++) {
            for (int x = -left; x < size - left; x++) {
                for (int y = -below; y < size - below; y++) {
                    var pos = first.relative(side, -in).relative(right, x).relative(up, y);
                    if (!pos.equals(first)) around.add(pos);
                }
            }
        }
        return around;
    }

    /** How many blocks of the square come before the first one in this direction. */
    private static int before(BlockHitResult aim, Direction direction, int size) {
        boolean firstHalf = aim.getLocation().subtract(Vec3.atCenterOf(aim.getBlockPos())).dot(direction.getUnitVec3()) < 0;
        return size % 2 == 0 && firstHalf ? size / 2 : (size - 1) / 2;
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

package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.game.upgrade.Clockwork;
import io.github.halty323.tsukumogami.game.upgrade.MoreBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A tool that flies ahead, breaks what is in its way and comes back. The real one never leaves the player's hand, so nobody can lose
 * it. What flies is only its picture.
 */
final class FlyingTool {
    private static final double SPEED = 1;
    private static final double SPEED_BACK = 2;
    /** Obsidian and everything harder stops it. */
    private static final float HARDEST = 5;
    /** Flying past a cave mouth shouldn't end at the horizon. */
    private static final int BLOCKS_WITHOUT_WORK = 16;

    private final ServerPlayer player;
    private final ItemStack tool;
    private final Vec3 way;
    private final Apparition picture;
    private int blocksLeft;
    private double idle;
    private boolean returning;

    FlyingTool(ServerPlayer player, ItemStack tool, int blocks) {
        this.player = player;
        this.tool = tool;
        this.way = player.getLookAngle();
        this.blocksLeft = blocks;
        this.picture = Apparition.appear(player.level(), player.getEyePosition(), tool, Apparition.Pose.SPINNING);
        picture.setYRot(player.getYRot());
        player.level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.8F, 1.3F);
    }

    /** @return false when it's back */
    boolean tick() {
        if (!player.isAlive() || player.hasDisconnected() || picture.level() != player.level()) {
            picture.discard();
            return false;
        }
        if (!returning) Clockwork.quietly(player, this::flyOn);
        else if (picture.position().distanceTo(player.getEyePosition()) <= SPEED_BACK) {
            picture.discard();
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 0.8F);
            return false;
        } else {
            picture.moveTo(picture.position().add(player.getEyePosition().subtract(picture.position()).normalize().scale(SPEED_BACK)));
        }
        return true;
    }

    private void flyOn() {
        var start = picture.position();
        var end = start.add(way.scale(SPEED));
        boolean worked = false;
        while (true) {
            var hit = player.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.MISS) break;
            if (!breakBlock(hit.getBlockPos())) {
                picture.moveTo(hit.getLocation());
                returning = true;
                return;
            }
            worked = true;
        }
        picture.moveTo(end);
        idle = worked ? 0 : idle + SPEED;
        if (blocksLeft == 0 || idle >= BLOCKS_WITHOUT_WORK || !player.level().isLoaded(BlockPos.containing(end))) returning = true;
    }

    /** Leaves chests and other blocks alone that hold something. */
    private boolean breakBlock(BlockPos pos) {
        if (blocksLeft == 0 || player.getMainHandItem() != tool || !PowerContext.has(tool, Talent.FLYING_TOOL)
                || player.level().getBlockEntity(pos) != null || !MoreBlocks.breakToo(player, tool, pos, HARDEST)) return false;
        blocksLeft--;
        return true;
    }
}

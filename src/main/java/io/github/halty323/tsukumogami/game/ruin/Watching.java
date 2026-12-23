package io.github.halty323.tsukumogami.game.ruin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Whether somebody sees something. Relics only move when nobody does. */
public final class Watching {
    private static final double FAR = 28;
    /** Half the width of what's on a player's screen, and a bit more. */
    private static final double IN_VIEW = Math.cos(Math.toRadians(58));

    private Watching() {}

    public static boolean sees(Player player, BlockPos pos) {
        if (player.isSpectator()) return false;
        var eyes = player.getEyePosition();
        var target = Vec3.atBottomCenterOf(pos).add(0, 0.4, 0);
        var way = target.subtract(eyes);
        if (way.length() > FAR || player.getLookAngle().dot(way.normalize()) < IN_VIEW) return false;
        var hit = player.level().clip(new ClipContext(eyes, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    static boolean anybodySees(Level level, BlockPos pos) {
        return level.players().stream().anyMatch(player -> sees(player, pos));
    }
}

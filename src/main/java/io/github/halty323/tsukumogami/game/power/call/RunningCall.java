package io.github.halty323.tsukumogami.game.power.call;

import io.github.halty323.tsukumogami.game.power.Apparition;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What a spirit does for a while after it was called. */
public abstract class RunningCall {
    /** Beside the player's shoulder, and far enough ahead that they can see it. */
    private static final Vec3 BESIDE = new Vec3(-1.3, 1.5, 1.8);
    private static final double FOLLOWS = 0.3;
    private static final double LOST = 8;

    final ServerPlayer player;
    final Caller caller;
    private final ServerLevel level;
    private final @Nullable Apparition spirit;
    int ticksLeft;

    /** @param isVisible whether the spirit floats beside the player. A broom that carries them can't do that as well */
    RunningCall(ServerPlayer player, Caller caller, int ticks, boolean isVisible) {
        this.player = player;
        this.caller = caller;
        this.level = player.level();
        this.ticksLeft = ticks;
        this.spirit = isVisible ? Apparition.appear(level, besideThePlayer(), Apparition.itemOf(caller.spirit()), Apparition.Pose.FLOATING) : null;
    }

    private Vec3 besideThePlayer() {
        return player.position().add(BESIDE.yRot(-player.getYRot() * Mth.DEG_TO_RAD));
    }

    /** @return false when it's over */
    final boolean tick() {
        if (!player.isAlive() || player.isRemoved() || player.level() != level || !caller.isStillThere(player)) return false;
        if (spirit != null) {
            var place = besideThePlayer();
            spirit.moveTo(spirit.position().distanceTo(place) > LOST ? place : spirit.position().lerp(place, FOLLOWS));
        }
        ticksLeft--;
        return act() && ticksLeft > 0;
    }

    /** @return false to stop early */
    abstract boolean act();

    /** Whatever the reason, this is always the last thing that happens. */
    void end() {
        if (spirit == null) return;
        level.sendParticles(ParticleTypes.POOF, spirit.getX(), spirit.getY(0.5), spirit.getZ(), 5, 0.1, 0.1, 0.1, 0.02);
        spirit.discard();
    }

    ServerLevel level() {
        return level;
    }

    /** Where the spirit is, or the player's head. */
    Vec3 spirit() {
        return spirit == null ? player.getEyePosition() : spirit.getBoundingBox().getCenter();
    }
}

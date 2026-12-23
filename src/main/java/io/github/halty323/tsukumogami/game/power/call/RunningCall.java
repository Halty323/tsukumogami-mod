package io.github.halty323.tsukumogami.game.power.call;

import io.github.halty323.tsukumogami.game.power.Apparition;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** What a spirit does for a while after it was called, or two of them together. */
public abstract class RunningCall {
    /** Beside the player's shoulder, and far enough ahead that they can see it. A second one is on the other side. */
    private static final Vec3 BESIDE = new Vec3(-1.3, 1.5, 1.8);
    private static final double FOLLOWS = 0.3;
    private static final double LOST = 8;

    protected final ServerPlayer player;
    private final List<Caller> callers;
    private final ServerLevel level;
    /** Those that float beside the player. */
    private final List<Apparition> spirits = new ArrayList<>();
    protected int ticksLeft;

    /** @param isVisible whether the spirits float beside the player. A broom that carries them can't do that as well */
    protected RunningCall(ServerPlayer player, List<Caller> callers, int ticks, boolean isVisible) {
        this.player = player;
        this.callers = List.copyOf(callers);
        this.level = player.level();
        this.ticksLeft = ticks;
        if (!isVisible) return;
        for (int i = 0; i < callers.size(); i++) {
            spirits.add(Apparition.appear(level, besideThePlayer(i), Apparition.itemOf(callers.get(i).spirit()), Apparition.Pose.FLOATING));
        }
    }

    RunningCall(ServerPlayer player, Caller caller, int ticks, boolean isVisible) {
        this(player, List.of(caller), ticks, isVisible);
    }

    private Vec3 besideThePlayer(int number) {
        var beside = number == 0 ? BESIDE : BESIDE.multiply(-1, 1, 1);
        return player.position().add(beside.yRot(-player.getYRot() * Mth.DEG_TO_RAD));
    }

    /** @return false when it's over */
    public final boolean tick() {
        if (!player.isAlive() || player.isRemoved() || player.level() != level || !callers.stream().allMatch(one -> one.isStillThere(player))) return false;
        for (int i = 0; i < spirits.size(); i++) {
            var spirit = spirits.get(i);
            var place = besideThePlayer(i);
            spirit.moveTo(spirit.position().distanceTo(place) > LOST ? place : spirit.position().lerp(place, FOLLOWS));
        }
        ticksLeft--;
        return act() && ticksLeft > 0 && player.isAlive();
    }

    /** @return false to stop early */
    protected abstract boolean act();

    /** Whatever the reason, this is always the last thing that happens. It can come twice, when the player dies in the middle of it. */
    public void end() {
        for (var spirit : spirits) {
            level.sendParticles(ParticleTypes.POOF, spirit.getX(), spirit.getY(0.5), spirit.getZ(), 5, 0.1, 0.1, 0.1, 0.02);
            spirit.discard();
        }
    }

    /** Whether calling this spirit again replaces what it does now. Duets go on. */
    protected boolean isBy(Caller caller) {
        return caller().call() == caller.call();
    }

    protected final Caller caller() {
        return callers.getFirst();
    }

    protected final ServerLevel level() {
        return level;
    }

    /** Where a spirit is, or the player's head. */
    protected final Vec3 spirit(int number) {
        return spirits.isEmpty() ? player.getEyePosition() : spirits.get(number).getBoundingBox().getCenter();
    }

    protected final Vec3 spirit() {
        return spirit(0);
    }
}

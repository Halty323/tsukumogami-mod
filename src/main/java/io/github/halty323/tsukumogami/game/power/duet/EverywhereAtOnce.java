package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.game.power.call.Reflection;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Mirror and sandals: for a moment the player is behind every monster, and strikes. */
final class EverywhereAtOnce extends RunningDuet {
    static final int BLOCKS = 16;
    private static final int STRIKE_TICKS = 40;
    private static final int STAYS_TICKS = 9;
    /** Of the player's own damage, because it comes from behind. */
    private static final float TIMES = 4;

    private static final class Copy {
        private final Reflection reflection;
        private int ticksLeft = STAYS_TICKS;

        private Copy(Reflection reflection) {
            this.reflection = reflection;
        }
    }

    private final Deque<LivingEntity> waiting;
    private final int most;
    private final List<Copy> copies = new ArrayList<>();

    EverywhereAtOnce(ServerPlayer player, Partners partners) {
        super(player, partners, STRIKE_TICKS + STAYS_TICKS);
        waiting = new ArrayDeque<>(near(player.position(), BLOCKS));
        most = waiting.size();
    }

    @Override
    protected boolean act() {
        copies.removeIf(copy -> {
            if (--copy.ticksLeft > 0) return false;
            leave(copy);
            return true;
        });
        // All of them within two seconds, however many there are.
        int left = most * Math.max(0, ticksLeft - STAYS_TICKS) / STRIKE_TICKS;
        while (waiting.size() > left) strike(waiting.removeFirst());
        return !waiting.isEmpty() || !copies.isEmpty();
    }

    private void strike(LivingEntity target) {
        if (!target.isAlive()) return;
        var behind = Vec3.directionFromRotation(0, target.getYRot()).scale(-target.getBbWidth() / 2 - 0.9);
        var copy = new Reflection(player);
        copy.snapTo(target.position().add(behind), target.getYRot(), 0);
        copy.setYHeadRot(target.getYRot());
        copy.setNoGravity(true);
        level().addFreshEntity(copy);
        copies.add(new Copy(copy));
        show(ParticleTypes.CLOUD, copy.position(), 5, 0.2, 0.02);
        show(ParticleTypes.SWEEP_ATTACK, target.getBoundingBox().getCenter(), 1, 0, 0);
        copy.hit(target, TIMES * damage(1));
        play(SoundEvents.PLAYER_ATTACK_CRIT, target.position(), 0.8F, 1.2F);
    }

    private void leave(Copy copy) {
        show(ParticleTypes.END_ROD, copy.reflection.position().add(0, 1, 0), 5, 0.2, 0.03);
        copy.reflection.discard();
    }

    @Override
    public void end() {
        super.end();
        copies.forEach(this::leave);
    }
}

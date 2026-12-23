package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.game.ModAttachments;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Blue fire on one monster. It jumps on when the monster dies or is hit again. */
final class SoulFire {
    private static final int SECOND = 20;
    private static final int TICKS_BETWEEN_FLAMES = 4;
    private static final double SPARKS_PER_BLOCK = 4;

    private final LivingEntity target;
    /** Per second. */
    private final float damage;
    private final int jumps;
    private int ticksLeft;

    /** @param untilItHurts so that somebody who hits all the time doesn't put it off forever */
    private SoulFire(LivingEntity target, float damage, int jumps, int untilItHurts) {
        this.target = target;
        this.damage = damage;
        this.jumps = jumps;
        this.ticksLeft = (TalentNumbers.SOUL_FIRE_SECONDS - 1) * SECOND + untilItHurts;
    }

    static void light(ServerPlayer player, LivingEntity target, float damage, int jumps) {
        var fires = player.getData(ModAttachments.POWER_STATE).fires;
        var before = fires.stream().filter(fire -> fire.target == target).findFirst();
        if (before.isPresent()) {
            fires.remove(before.get());
            before.get().jump(player);
        }
        fires.add(new SoulFire(target, damage, jumps, before.map(SoulFire::untilItHurts).orElse(SECOND)));
        player.level().playSound(null, target.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1, 1.2F);
    }

    private int untilItHurts() {
        return ticksLeft % SECOND == 0 ? SECOND : ticksLeft % SECOND;
    }

    static void tick(ServerPlayer player, List<SoulFire> fires) {
        if (fires.isEmpty()) return;
        // Fires that jump add new ones to the list.
        for (var fire : List.copyOf(fires)) if (!fire.burn(player)) fires.remove(fire);
    }

    /** @return false when it's over */
    private boolean burn(ServerPlayer player) {
        if (target.isRemoved() && !target.isDeadOrDying() || target.level() != player.level()) return false;
        ticksLeft--;
        if (target.isAlive() && ticksLeft % SECOND == 0) SpiritDamage.hurt(player, target, SpiritDamage.SOUL_FIRE, damage);
        if (!target.isAlive()) {
            jump(player);
            return false;
        }
        if (ticksLeft % TICKS_BETWEEN_FLAMES == 0) {
            player.level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getY(0.5), target.getZ(), 4,
                    target.getBbWidth() / 3, target.getBbHeight() / 4, target.getBbWidth() / 3, 0.01);
        }
        return ticksLeft > 0;
    }

    private void jump(ServerPlayer player) {
        var fires = player.getData(ModAttachments.POWER_STATE).fires;
        var start = target.getBoundingBox().getCenter();
        var next = Targets.near(player, target.position(), TalentNumbers.SOUL_FIRE_JUMP_BLOCKS, Integer.MAX_VALUE).stream()
                .filter(one -> one != target && target.hasLineOfSight(one) && fires.stream().noneMatch(fire -> fire.target == one))
                .limit(jumps).toList();
        for (var one : next) {
            fires.add(new SoulFire(one, damage, jumps, SECOND));
            drawLine(player, start, one.getBoundingBox().getCenter());
        }
    }

    private static void drawLine(ServerPlayer player, Vec3 from, Vec3 to) {
        double steps = from.distanceTo(to) * SPARKS_PER_BLOCK;
        for (int i = 0; i <= steps; i++) {
            var spark = from.lerp(to, i / Math.max(1, steps));
            player.level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, spark.x, spark.y, spark.z, 1, 0.03, 0.03, 0.03, 0);
        }
    }
}

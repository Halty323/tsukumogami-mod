package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.game.power.Targets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Broom and umbrella: every monster around goes up, and then down again. */
final class Typhoon extends RunningDuet {
    static final int BLOCKS = 16;
    private static final int RISE_TICKS = 40;
    /** Blocks per tick, so 20 blocks in all. */
    private static final double RISE = 0.5;
    private static final int LONGEST_FALL = 80;
    /** Besides what the fall does by itself. */
    private static final float CRASH_DAMAGE = 25;
    private static final int TICKS_ON_THE_GROUND = 2;
    private final Guests guests;
    private final Map<LivingEntity, Integer> landing = new HashMap<>();

    Typhoon(ServerPlayer player, Partners partners) {
        super(player, partners, RISE_TICKS + LONGEST_FALL);
        guests = new Guests(near(player.position(), BLOCKS), ticksLeft);
        play(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), player.position(), 2, 0.5F);
    }

    @Override
    protected boolean act() {
        guests.calm();
        blow();
        boolean rises = ticksLeft >= LONGEST_FALL;
        boolean anybodyInTheAir = false;
        for (var guest : guests.present()) {
            if (landing.getOrDefault(guest, 0) >= TICKS_ON_THE_GROUND) continue;
            if (Targets.isBoss(guest)) {
                // Too heavy, but the wind hurts all the same.
                if (!rises) crash(guest);
            } else if (rises) {
                var around = guest.position().subtract(player.position()).multiply(1, 0, 1).normalize();
                push(guest, new Vec3(-around.z * 0.3, RISE, around.x * 0.3));
                guest.resetFallDistance();
                if (ticksLeft % 4 == 0) show(ParticleTypes.GUST, guest.position(), 1, 0, 0);
            } else if (guest.onGround() || guest.isInLiquid()) {
                crash(guest);
            } else {
                // Also those who can fly.
                push(guest, new Vec3(0, Math.min(guest.getDeltaMovement().y, 0) - 0.12, 0));
            }
            anybodyInTheAir = true;
        }
        return anybodyInTheAir;
    }

    private void crash(LivingEntity guest) {
        if (landing.merge(guest, 1, Integer::sum) != TICKS_ON_THE_GROUND) return;
        hurt(guest, CRASH_DAMAGE);
        show(ParticleTypes.POOF, guest.position(), 12, 0.4, 0.05);
        play(SoundEvents.MACE_SMASH_GROUND, guest.position(), 0.5F, 1.2F);
    }

    private void blow() {
        for (int i = 0; i < 12; i++) {
            double angle = ticksLeft * 0.35 + i * Mth.TWO_PI / 12;
            double radius = 3 + i % 3 * 4;
            double height = (ticksLeft * 0.4 + i * 1.7) % 14;
            var place = player.position().add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
            level().sendParticles(ParticleTypes.CLOUD, place.x, place.y, place.z, 0, -Math.sin(angle), 0.4, Math.cos(angle), 0.35);
        }
        if (ticksLeft % 10 == 0) play(SoundEvents.BREEZE_IDLE_AIR, player.position(), 1.2F, 0.6F);
    }

    @Override
    public void end() {
        super.end();
        guests.release();
    }
}

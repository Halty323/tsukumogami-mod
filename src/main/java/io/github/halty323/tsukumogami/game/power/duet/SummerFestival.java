package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.game.power.Targets;
import io.github.halty323.tsukumogami.game.power.call.Dance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Lantern and lute: monsters dance around the player, and then they go up as fireworks. */
final class SummerFestival extends RunningDuet {
    static final int BLOCKS = 14;
    private static final int DANCE_SECONDS = 8;
    /** From leaving the ground to the bang. */
    private static final int RISE_TICKS = 16;
    private static final double RISE = 0.6;
    /** Away from the player, who would have to look straight up otherwise. */
    private static final double SPREADS = 0.35;
    private static final float DAMAGE = 60;
    private static final double CIRCLE = 4;
    private static final double SPEED = 0.18;
    private final Guests guests;

    SummerFestival(ServerPlayer player, Partners partners) {
        super(player, partners, DANCE_SECONDS * SECOND + RISE_TICKS);
        guests = new Guests(near(player.position(), BLOCKS), ticksLeft);
    }

    @Override
    protected boolean act() {
        guests.calm();
        if (ticksLeft > RISE_TICKS) {
            Dance.play(player, ticksLeft);
            var dancers = guests.present();
            for (int i = 0; i < dancers.size(); i++) dance(dancers.get(i), i * Mth.TWO_PI / dancers.size());
        } else if (ticksLeft > 0) {
            if (ticksLeft == RISE_TICKS) play(SoundEvents.FIREWORK_ROCKET_LAUNCH, player.position(), 2, 1);
            for (var guest : guests.present()) {
                if (Targets.isBoss(guest)) continue;
                push(guest, guest.position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(SPREADS).add(0, RISE, 0));
                show(ParticleTypes.FIREWORK, guest.position(), 2, 0.1, 0.02);
            }
        }
        if (ticksLeft == 1) for (var guest : guests.present()) burst(guest);
        return true;
    }

    /** Around the player, like the ring around the drum tower of a summer festival. */
    private void dance(LivingEntity guest, float turn) {
        Dance.step(guest, ticksLeft);
        if (Targets.isBoss(guest)) return;
        double angle = turn - ticksLeft * 0.03;
        var way = player.position().add(Math.cos(angle) * CIRCLE, 0, Math.sin(angle) * CIRCLE).subtract(guest.position()).multiply(1, 0, 1);
        push(guest, way.normalize().scale(Math.min(SPEED, way.length())).add(0, guest.getDeltaMovement().y, 0));
    }

    private void burst(LivingEntity guest) {
        Fireworks.burst(level(), guest.getBoundingBox().getCenter());
        hurt(guest, DAMAGE);
        guest.resetFallDistance();
    }

    @Override
    public void end() {
        super.end();
        guests.release();
    }
}

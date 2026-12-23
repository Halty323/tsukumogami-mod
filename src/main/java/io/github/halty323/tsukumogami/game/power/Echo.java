package io.github.halty323.tsukumogami.game.power;

import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

/** A hit that is about to happen again. */
final class Echo {
    private final LivingEntity target;
    private final float damage;
    private int ticksLeft;

    Echo(LivingEntity target, float damage, int ticksLeft) {
        this.target = target;
        this.damage = damage;
        this.ticksLeft = ticksLeft;
    }

    static void tick(ServerPlayer player, List<Echo> echoes) {
        if (echoes.isEmpty()) return;
        for (var echo : echoes) if (--echo.ticksLeft == 0) echo.hit(player);
        echoes.removeIf(echo -> echo.ticksLeft <= 0);
    }

    private void hit(ServerPlayer player) {
        if (!target.isAlive() || target.level() != player.level()) return;
        SpiritDamage.hurt(player, target, SpiritDamage.BLOW, damage);
        player.level().sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.6), target.getZ(), 1, 0, 0, 0, 0);
        player.level().sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY(0.6), target.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
        player.level().playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.6F);
    }
}

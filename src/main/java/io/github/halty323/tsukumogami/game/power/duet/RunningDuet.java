package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.core.Duet;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.power.SpiritDamage;
import io.github.halty323.tsukumogami.game.power.Targets;
import io.github.halty323.tsukumogami.game.power.call.Caller;
import io.github.halty323.tsukumogami.game.power.call.RunningCall;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** What two friends do together for a while. All numbers in the duets are for level 3. */
abstract class RunningDuet extends RunningCall {
    static final int SECOND = 20;

    final Partners partners;

    RunningDuet(ServerPlayer player, Partners partners, int ticks, boolean isVisible) {
        super(player, partners.both(), ticks, isVisible);
        this.partners = partners;
    }

    RunningDuet(ServerPlayer player, Partners partners, int ticks) {
        this(player, partners, ticks, true);
    }

    /** For duets that take longer when the two are stronger. */
    static int longer(Partners partners, int seconds) {
        return Math.round(seconds * SECOND * Duet.strength(partners.level()));
    }

    @Override
    protected final boolean isBy(Caller caller) {
        return false;
    }

    /** With the server's setting for the strength of all powers. */
    final float damage(float usual) {
        return usual * Duet.strength(partners.level()) * ServerConfig.strength();
    }

    final List<LivingEntity> near(Vec3 middle, double blocks) {
        return Targets.near(player, middle, blocks, Integer.MAX_VALUE);
    }

    final void hurt(LivingEntity target, float usual) {
        SpiritDamage.hurt(player, target, SpiritDamage.BLOW, damage(usual));
    }

    final void burn(LivingEntity target, float usual) {
        SpiritDamage.hurt(player, target, SpiritDamage.SOUL_FIRE, damage(usual));
    }

    static void push(LivingEntity target, Vec3 movement) {
        target.setDeltaMovement(movement);
        target.needsSync = true;
    }

    final void line(ParticleOptions particle, Vec3 from, Vec3 to, double perBlock) {
        double steps = Math.max(1, from.distanceTo(to) * perBlock);
        for (int i = 0; i <= steps; i++) {
            var spark = from.lerp(to, i / steps);
            level().sendParticles(particle, spark.x, spark.y, spark.z, 1, 0.02, 0.02, 0.02, 0);
        }
    }

    final void show(ParticleOptions particle, Vec3 place, int count, double spread, double speed) {
        level().sendParticles(particle, place.x, place.y, place.z, count, spread, spread, spread, speed);
    }

    /** A short bright light. */
    final void flash(Vec3 place) {
        show(ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), place, 1, 0, 0);
    }

    final void play(SoundEvent sound, Vec3 place, float volume, float pitch) {
        level().playSound(null, place.x, place.y, place.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** A duet of this player that runs right now. */
    static <T extends RunningDuet> Optional<T> of(ServerPlayer player, Class<T> type) {
        var running = player.getExistingDataOrNull(ModAttachments.RUNNING_CALLS);
        if (running == null) return Optional.empty();
        return running.stream().filter(type::isInstance).map(type::cast).findFirst();
    }
}

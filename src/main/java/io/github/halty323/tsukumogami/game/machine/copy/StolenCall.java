package io.github.halty323.tsukumogami.game.machine.copy;

import io.github.halty323.tsukumogami.core.SpiritKind;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** What the reflection does with the player's own spirit. Short and simple, and always the other way round: against the player. */
final class StolenCall {
    private static final int FIRE_SECONDS = 3;
    private static final double FIRE_BLOCKS = 5;
    private static final double SWEEPS = 1.6;
    private static final int UMBRELLA_TICKS = 60;
    private static final int LUTE_TICKS = 70;

    private StolenCall() {}

    static void by(SpiritKind kind, CursedReflection reflection, ServerPlayer enemy, BoundingBox room) {
        var level = enemy.level();
        reflection.shimmer();
        switch (kind) {
            case LANTERN -> {
                circle(level, reflection, FIRE_BLOCKS);
                sound(level, reflection, SoundEvents.FIRECHARGE_USE, 0.6F);
                if (reflection.distanceTo(enemy) <= FIRE_BLOCKS && !enemy.isBlocking()) enemy.igniteForSeconds(FIRE_SECONDS);
            }
            case BROOM -> {
                sound(level, reflection, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F);
                level.sendParticles(ParticleTypes.CLOUD, enemy.getX(), enemy.getY(0.3), enemy.getZ(), 20, 0.4, 0.2, 0.4, 0.1);
                var away = enemy.position().subtract(reflection.position()).horizontal().normalize().scale(SWEEPS);
                enemy.push(away.x, 0.35, away.z);
                enemy.connection.send(new ClientboundSetEntityMotionPacket(enemy));
            }
            case UMBRELLA -> {
                sound(level, reflection, SoundEvents.SHIELD_BLOCK.value(), 0.6F);
                reflection.block(UMBRELLA_TICKS);
            }
            case LUTE -> {
                sound(level, reflection, SoundEvents.NOTE_BLOCK_GUITAR.value(), 0.5F);
                level.sendParticles(ParticleTypes.NOTE, enemy.getX(), enemy.getY(1.1), enemy.getZ(), 8, 0.4, 0.2, 0.4, 1);
                enemy.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, LUTE_TICKS, 1, false, true, true));
            }
            // Suddenly it's behind you.
            case SANDALS, MIRROR, BOOK -> {
                reflection.appearNear(enemy, room);
                reflection.strikeSoon();
            }
        }
    }

    private static void circle(ServerLevel level, CursedReflection reflection, double radius) {
        for (int i = 0; i < 40; i++) {
            double angle = i * Math.PI / 20;
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, reflection.getX() + Math.cos(angle) * radius * 0.6, reflection.getY() + 0.2,
                    reflection.getZ() + Math.sin(angle) * radius * 0.6, 2, 0.3, 0.1, 0.3, 0.02);
        }
    }

    private static void sound(ServerLevel level, CursedReflection reflection, SoundEvent sound, float pitch) {
        level.playSound(null, reflection.blockPosition(), sound, SoundSource.HOSTILE, 1.5F, pitch);
    }
}

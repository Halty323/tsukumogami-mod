package io.github.halty323.tsukumogami.game.power.call;

import io.github.halty323.tsukumogami.core.Call;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.power.SpiritDamage;
import io.github.halty323.tsukumogami.game.power.Targets;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** An umbrella brings its own weather: rain, and lightning that only hits monsters. */
final class Storm extends RunningCall {
    private static final int TICKS_BETWEEN_STRIKES = 4;
    private static final int LAST_RAIN = 20;
    private static final int DROPS = 30;
    private static final double CLOUD_HEIGHT = 6;

    private int strikesLeft;

    Storm(ServerPlayer player, Caller caller) {
        super(player, caller, caller.amount() * TICKS_BETWEEN_STRIKES * 2 + LAST_RAIN, true);
        strikesLeft = caller.amount();
        level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1, 0.8F);
    }

    static boolean isNeeded(ServerPlayer player) {
        return !targets(player).isEmpty();
    }

    /** Whoever stands in the rain, or in front of the player. */
    private static List<LivingEntity> targets(ServerPlayer player) {
        return Targets.near(player, player.position(), Call.STORM_BLOCKS, Integer.MAX_VALUE).stream()
                .filter(one -> player.level().canSeeSky(one.blockPosition()) || player.hasLineOfSight(one)).toList();
    }

    @Override
    boolean act() {
        rain();
        if (strikesLeft == 0) return ticksLeft > LAST_RAIN || --ticksLeft > 0;
        if (ticksLeft % TICKS_BETWEEN_STRIKES != 0) return true;
        var targets = targets(player);
        if (targets.isEmpty()) return true;
        var target = targets.get((caller.amount() - strikesLeft) % targets.size());
        if (--strikesLeft == 0) ticksLeft = LAST_RAIN;
        level().addFreshEntity(new HarmlessBolt(level(), target.position()));
        SpiritDamage.hurt(player, target, SpiritDamage.BLOW, Call.STORM_DAMAGE * ServerConfig.strength());
        return true;
    }

    private void rain() {
        level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + CLOUD_HEIGHT, player.getZ(), 6, Call.STORM_BLOCKS / 2.0, 0.2,
                Call.STORM_BLOCKS / 2.0, 0.01);
        level().sendParticles(ParticleTypes.FALLING_WATER, player.getX(), player.getY() + CLOUD_HEIGHT, player.getZ(), DROPS,
                Call.STORM_BLOCKS / 2.0, 0.5, Call.STORM_BLOCKS / 2.0, 0);
        if (ticksLeft % 5 == 0) level().playSound(null, player.blockPosition(), SoundEvents.WEATHER_RAIN, SoundSource.PLAYERS, 0.4F, 1.2F);
    }

    /** Only looks and sounds like lightning: no fire, no witches, no charged creepers, and copper stays green. */
    private static final class HarmlessBolt extends LightningBolt {
        private static final int LASTS_TICKS = 10;

        HarmlessBolt(ServerLevel level, Vec3 place) {
            super(EntityTypes.LIGHTNING_BOLT, level);
            setVisualOnly(true);
            setPos(place);
        }

        @Override
        public void tick() {
            if (tickCount >= LASTS_TICKS) discard();
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }
    }
}

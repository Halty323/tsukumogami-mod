package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.power.Hits;
import io.github.halty323.tsukumogami.game.power.Targets;
import io.github.halty323.tsukumogami.game.power.call.HarmlessBolt;
import java.util.LinkedHashSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Umbrella and lute: every hit is a beat, and lightning strikes with it. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class ThunderDrums extends RunningDuet {
    private static final int SECONDS = 12;
    private static final int MOST_BOLTS = 6;
    private static final int BLOCKS = 12;
    private static final float DAMAGE = 20;
    /** Hitting faster than that is only noise. */
    private static final int TICKS_BETWEEN_BEATS = 8;
    private static final int TICKS_BETWEEN_DRUMS = 5;
    private int lastBeat = Integer.MAX_VALUE;

    ThunderDrums(ServerPlayer player, Partners partners) {
        super(player, partners, longer(partners, SECONDS));
        play(SoundEvents.TRIDENT_THUNDER.value(), player.position(), 1, 0.7F);
    }

    @Override
    protected boolean act() {
        if (ticksLeft % TICKS_BETWEEN_DRUMS == 0) {
            boolean isStrong = ticksLeft % (TICKS_BETWEEN_DRUMS * 4) == 0;
            play(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), player.position(), isStrong ? 1.5F : 0.7F, isStrong ? 0.6F : 0.9F);
            if (isStrong) show(ParticleTypes.NOTE, player.position().add(0, 2.4, 0), 2, 0.6, 1);
        }
        level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 6, player.getZ(), 4, 4, 0.2, 4, 0.01);
        return true;
    }

    private void beat(LivingEntity hit) {
        if (lastBeat - ticksLeft < TICKS_BETWEEN_BEATS) return;
        lastBeat = ticksLeft;
        var struck = new LinkedHashSet<LivingEntity>();
        if (hit.isAlive()) struck.add(hit);
        struck.addAll(near(hit.position(), BLOCKS));
        struck.stream().limit(MOST_BOLTS).forEach(monster -> {
            HarmlessBolt.strike(level(), monster.position());
            hurt(monster, DAMAGE);
        });
        play(SoundEvents.TRIDENT_THUNDER.value(), hit.position(), 0.8F, 1.3F);
    }

    @SubscribeEvent
    static void onHit(LivingDamageEvent.Post event) {
        Hits.attacker(event.getSource()).filter(player -> Targets.isFairGame(player, event.getEntity()))
                .flatMap(player -> of(player, ThunderDrums.class)).ifPresent(drums -> drums.beat(event.getEntity()));
    }
}

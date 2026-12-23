package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.game.ModEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A lute spirit plays: for more experience, for new friends, and to make everybody sleepy. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class LutePower {
    private static final int TICKS_BETWEEN_VERSES = 20;
    /** Until a bit after the next verse. */
    private static final int LULLABY_TICKS = 30;

    private LutePower() {}

    // Tools

    /** Ores that give no experience by themselves, such as iron, count as one point. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onOreDrops(BlockDropsEvent event) {
        OreDrops.with(Talent.APPLAUSE, event).filter(OreDrops::natural).ifPresent(ore -> {
            event.setDroppedExperience(applaud(ore.power(), Math.max(1, event.getDroppedExperience())));
            var middle = Vec3.atCenterOf(event.getPos());
            event.getLevel().sendParticles(ParticleTypes.NOTE, middle.x, middle.y, middle.z, 3, 0.4, 0.4, 0.4, 1);
            event.getLevel().playSound(null, event.getPos(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
        });
    }

    @SubscribeEvent
    static void onExperience(LivingExperienceDropEvent event) {
        if (!(event.getAttackingPlayer() instanceof ServerPlayer player) || event.getDroppedExperience() == 0) return;
        PowerContext.ofTool(player, Talent.APPLAUSE)
                .ifPresent(power -> event.setDroppedExperience(applaud(power, event.getDroppedExperience())));
    }

    private static int applaud(PowerContext power, int experience) {
        power.used();
        return Math.round(experience * (1 + power.scaled(TalentNumbers.experienceTimes(power.level()) - 1)));
    }

    // Swords

    @SubscribeEvent
    static void onHit(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof Mob monster) || !(monster instanceof Enemy) || !monster.isAlive() || Targets.isBoss(monster)) return;
        Hits.with(Talent.CHARM, event).ifPresent(power -> {
            if (power.isLucky(TalentNumbers.charmChance(power.level()))) {
                Charmed.charm((ServerPlayer) event.getSource().getEntity(), monster);
                power.used();
            } else {
                power.tried();
            }
        });
    }

    // Armor

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % TICKS_BETWEEN_VERSES == 0) playLullaby(player);
    }

    static void playLullaby(ServerPlayer player) {
        float slower = Math.min(TalentNumbers.SLOWEST, PowerContext.together(player, Talent.LULLABY, TalentNumbers::lullaby));
        int percent = Math.round(slower * 100);
        if (percent == 0) return;
        for (var monster : Targets.near(player, player.position(), TalentNumbers.LULLABY_BLOCKS, Integer.MAX_VALUE)) {
            if (Targets.isBoss(monster)) continue;
            monster.addEffect(new MobEffectInstance(ModEffects.LULLABY, LULLABY_TICKS, percent - 1, true, false, false));
            player.level().sendParticles(ParticleTypes.NOTE, monster.getX(), monster.getY(1) + 0.3, monster.getZ(), 1, 0.2, 0, 0.2, 1);
        }
    }

    /** Minecraft has no number for how fast monsters attack. So a sleepy one misses as many hits as it would be slower. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onAttack(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof LivingEntity monster)) return;
        var sleepy = monster.getEffect(ModEffects.LULLABY);
        if (sleepy != null && monster.getRandom().nextInt(100) <= sleepy.getAmplifier()) event.setCanceled(true);
    }
}

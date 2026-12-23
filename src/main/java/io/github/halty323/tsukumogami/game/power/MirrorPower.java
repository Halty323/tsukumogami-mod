package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.game.ModAttachments;
import java.util.ArrayList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** A mirror spirit does everything twice: ores, hits, and what others do to the player. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class MirrorPower {
    private MirrorPower() {}

    // Before the broom collects everything.
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onOreDrops(BlockDropsEvent event) {
        OreDrops.with(Talent.COPY, event).filter(OreDrops::natural).ifPresent(ore -> {
            var power = ore.power();
            if (event.getDrops().isEmpty() || !power.isLucky(TalentNumbers.copyChance(power.level()))) {
                power.tried();
                return;
            }
            for (var drop : new ArrayList<>(event.getDrops())) {
                event.getDrops().add(new ItemEntity(event.getLevel(), drop.getX(), drop.getY(), drop.getZ(), drop.getItem().copy()));
            }
            power.used();
            var middle = Vec3.atCenterOf(event.getPos());
            event.getLevel().sendParticles(ParticleTypes.END_ROD, middle.x, middle.y, middle.z, 10, 0.3, 0.3, 0.3, 0.05);
            event.getLevel().playSound(null, event.getPos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 1.4F);
        });
    }

    @SubscribeEvent
    static void onHit(LivingDamageEvent.Post event) {
        Hits.with(Talent.ECHO, event).ifPresent(power -> {
            ((ServerPlayer) event.getSource().getEntity()).getData(ModAttachments.POWER_STATE).echoes.add(new Echo(event.getEntity(),
                    event.getInflictedDamage() * power.scaled(TalentNumbers.echoDamage(power.level())), TalentNumbers.ECHO_TICKS));
            power.used();
        });
    }

    /** The attacker gets back what they meant to do. What armor takes away from it doesn't matter. */
    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getSource().getEntity() instanceof LivingEntity attacker)
                || attacker == player || SpiritDamage.is(event.getSource()) || !Targets.isFairGame(player, attacker)) return;
        var pieces = PowerContext.ofArmor(player, Talent.THROW_BACK);
        if (pieces.isEmpty()) return;
        float share = 0;
        for (var piece : pieces) share += piece.scaled(TalentNumbers.thrownBack(piece.level()));
        pieces.forEach(PowerContext::used);
        SpiritDamage.hurt(player, attacker, SpiritDamage.BLOW,
                event.getOriginalDamage() * Math.min(share, TalentNumbers.MOST_THROWN_BACK));
        player.level().sendParticles(ParticleTypes.END_ROD, attacker.getX(), attacker.getY(0.6), attacker.getZ(), 8, 0.3, 0.3, 0.3, 0.08);
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 1.5F);
    }
}

package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.power.SpiritDamage;
import io.github.halty323.tsukumogami.game.power.Targets;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Umbrella and mirror: a dome that throws everything back, three times as hard. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class HouseOfMirrors extends RunningDuet {
    private static final int SECONDS = 10;
    private static final double RADIUS = 4;
    private static final float TIMES = 3;
    private static final int RIBS = 8;
    private static final int TICKS_BETWEEN_PICTURES = 2;
    private static final ParticleOptions GLASS = new DustColorTransitionOptions(0xF4FBFF, 0x8FB8E8, 1.1F);
    /** What it has already thrown back. */
    private final Set<Projectile> thrown = new HashSet<>();
    /** Two players with mirrors would never stop otherwise. */
    private boolean isThrowing;

    HouseOfMirrors(ServerPlayer player, Partners partners) {
        super(player, partners, longer(partners, SECONDS));
        play(SoundEvents.AMETHYST_BLOCK_RESONATE, player.position(), 2, 0.7F);
    }

    private Vec3 middle() {
        return player.position().add(0, 0.9, 0);
    }

    @Override
    protected boolean act() {
        draw();
        var around = player.getBoundingBox().inflate(RADIUS + 1);
        for (var projectile : level().getEntitiesOfClass(Projectile.class, around, one -> one.getOwner() != player && !thrown.contains(one))) {
            var toPlayer = middle().subtract(projectile.position());
            if (projectile.getDeltaMovement().dot(toPlayer) > 0 && toPlayer.length() <= RADIUS + projectile.getDeltaMovement().length()) throwBack(projectile);
        }
        for (var monster : near(player.position(), RADIUS)) {
            if (!Targets.isBoss(monster)) push(monster, monster.position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(0.7).add(0, 0.2, 0));
        }
        return true;
    }

    private void throwBack(Projectile projectile) {
        thrown.add(projectile);
        projectile.setData(ModAttachments.THROWN_BACK, TIMES);
        projectile.deflect(ProjectileDeflection.REVERSE, player, EntityReference.of(player), true, 1);
        projectile.setDeltaMovement(projectile.getDeltaMovement().normalize().scale(1.6));
        projectile.needsSync = true;
        ring(projectile.position());
    }

    private void ring(Vec3 place) {
        flash(place);
        show(ParticleTypes.END_ROD, place, 10, 0.1, 0.12);
        play(SoundEvents.AMETHYST_BLOCK_CHIME, place, 2, 1.3F);
    }

    /** The ribs of an umbrella, which turn slowly, and the rim. */
    private void draw() {
        if (ticksLeft % TICKS_BETWEEN_PICTURES != 0) return;
        for (int rib = 0; rib < RIBS; rib++) {
            double angle = ticksLeft * 0.02 + rib * Mth.TWO_PI / RIBS;
            for (int i = 0; i < RIBS; i++) spark(angle, i * Mth.HALF_PI / RIBS);
            for (int i = 1; i < 4; i++) spark(angle + i * Mth.TWO_PI / RIBS / 4, 0);
        }
    }

    private void spark(double angle, double up) {
        double flat = Math.cos(up) * RADIUS;
        level().sendParticles(GLASS, player.getX() + Math.cos(angle) * flat, player.getY() + 0.1 + Math.sin(up) * RADIUS,
                player.getZ() + Math.sin(angle) * flat, 1, 0, 0, 0, 0);
    }

    @SubscribeEvent
    static void onHitByProjectile(LivingIncomingDamageEvent event) {
        var thing = event.getSource().getDirectEntity();
        if (thing != null && thing.hasData(ModAttachments.THROWN_BACK)) event.setAmount(event.getAmount() * thing.getData(ModAttachments.THROWN_BACK));
    }

    /** Whoever reaches the player anyway hits a mirror. Hunger, poison and falling come from inside. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onHurt(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        if (!(event.getEntity() instanceof ServerPlayer player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.getEntity() == player
                || source.getEntity() == null && source.getSourcePosition() == null) return;
        of(player, HouseOfMirrors.class).ifPresent(house -> {
            event.setCanceled(true);
            if (!(source.getEntity() instanceof LivingEntity attacker) || !Targets.isFairGame(player, attacker)) return;
            if (house.isThrowing) return;
            house.isThrowing = true;
            SpiritDamage.hurt(player, attacker, SpiritDamage.BLOW, event.getAmount() * TIMES);
            house.isThrowing = false;
            house.ring(attacker.getBoundingBox().getCenter());
        });
    }
}

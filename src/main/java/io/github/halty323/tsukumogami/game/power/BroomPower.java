package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Powers;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.game.BondKeeper;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig.Power;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.upgrade.Clockwork;
import io.github.halty323.tsukumogami.game.upgrade.MoreBlocks;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** A broom spirit sweeps: whole veins, drops into the inventory, monsters away, and arrows and hits aside. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class BroomPower {
    private static final double SPEED_AFTER_SWEEP = 0.5;

    /** More than any vein in Minecraft, so nobody has to wait for a mountain of ore from another mod. */
    private static final int MOST_VEIN_BLOCKS = 512;
    private static final double SWEEP_PUSH = 1;

    private BroomPower() {}

    // Tools

    /**
     * Each ore starts its vein, also one that a spring hammer breaks. All of them in the same tick share one limit. The vein starts no
     * hammer, and sneaking leaves it alone.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BreakBlockEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isSecondaryUseActive() || !PlacedOres.isOre(event.getState())) return;
        var state = player.getData(ModAttachments.POWER_STATE);
        if (state.sweepingVein) return;
        PowerContext.ofTool(player, Talent.VEIN).ifPresent(power -> {
            long now = player.level().getGameTime();
            if (state.veinStarted != now) {
                state.veinStarted = now;
                state.veinBlocksLeft = Math.min(MOST_VEIN_BLOCKS, Math.round(power.scaled(TalentNumbers.veinBlocks(power.level())))) - 1;
                power.used();
            }
            state.sweepingVein = true;
            try {
                Clockwork.quietly(player, () -> sweepVein(player, event.getPos(), event.getState(), state));
            } finally {
                state.sweepingVein = false;
            }
        });
    }

    /** The nearest blocks first. */
    private static void sweepVein(ServerPlayer player, BlockPos first, BlockState ore, PowerState state) {
        var level = player.level();
        var seen = new HashSet<BlockPos>(Set.of(first));
        var next = new ArrayDeque<BlockPos>(Set.of(first));
        int before = state.veinBlocksLeft;
        while (!next.isEmpty() && state.veinBlocksLeft > 0) {
            var here = next.remove();
            for (var pos : BlockPos.betweenClosed(here.offset(-1, -1, -1), here.offset(1, 1, 1))) {
                if (state.veinBlocksLeft == 0 || seen.contains(pos) || !PlacedOres.isSameOre(level.getBlockState(pos), ore)) continue;
                var found = pos.immutable();
                seen.add(found);
                if (!MoreBlocks.breakToo(player, player.getMainHandItem(), found, Float.MAX_VALUE)) continue;
                state.veinBlocksLeft--;
                next.add(found);
            }
        }
        if (state.veinBlocksLeft < before) level.playSound(null, first, SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 1, 0.8F);
    }

    // What it collects

    // Lowest priority: everything else that looks at the drops comes first, such as the memory of the first diamond.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBlockDrops(BlockDropsEvent event) {
        if (event.getBreaker() instanceof ServerPlayer player) collect(player, event.getDrops());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onMonsterDrops(LivingDropsEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && !(event.getEntity() instanceof Player)) {
            collect(player, event.getDrops());
        }
    }

    /** What doesn't fit stays in the drops and falls to the ground as usual. */
    private static void collect(ServerPlayer player, Collection<ItemEntity> drops) {
        var tool = player.getMainHandItem();
        if (SpiritPower.level(tool, SpiritKind.BROOM) == 0 || !SpiritPower.isTool(tool)
                || !ServerConfig.isEnabled(Power.COLLECT_DROPS)) return;
        boolean any = drops.removeIf(drop -> {
            var rest = drop.getItem().copy();
            player.getInventory().add(rest);
            drop.setItem(rest);
            return rest.isEmpty();
        });
        if (any) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F,
                    1.5F + player.getRandom().nextFloat());
        }
    }

    // Swords

    @SubscribeEvent
    static void onHit(LivingDamageEvent.Post event) {
        Hits.with(Talent.THIRD_SWEEP, event).ifPresent(power -> {
            var player = (ServerPlayer) event.getSource().getEntity();
            var state = player.getData(ModAttachments.POWER_STATE);
            if (++state.hits < TalentNumbers.SWEEP_EVERY) return;
            state.hits = 0;
            float damage = event.getInflictedDamage() * power.scaled(TalentNumbers.sweepDamage(power.level()));
            var swept = new LinkedHashSet<LivingEntity>(Targets.near(player, player.position(), TalentNumbers.SWEEP_BLOCKS, Integer.MAX_VALUE));
            swept.add(event.getEntity());
            for (var one : swept) {
                SpiritDamage.hurt(player, one, SpiritDamage.BLOW, damage);
                one.knockback(SWEEP_PUSH, player.getX() - one.getX(), player.getZ() - one.getZ(), event.getSource(), 0);
                one.syncVelocity = true; // Another player is moved by their own game, which has to hear about it.
            }
            drawSweep(player);
            power.used();
        });
    }

    private static void drawSweep(ServerPlayer player) {
        for (int i = 0; i < 24; i++) {
            float angle = i * Mth.TWO_PI / 24;
            player.level().sendParticles(ParticleTypes.CLOUD, player.getX() + Mth.cos(angle) * 1.5, player.getY() + 0.3,
                    player.getZ() + Mth.sin(angle) * 1.5, 0, Mth.cos(angle), 0.1, Mth.sin(angle), 0.35);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1, 0.7F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 1.5F, 0.6F);
    }

    // Armor. The speed is in PowerAttributes.

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onAttacked(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().getEntity() == null
                || event.getSource().getEntity() == player || player.damageCooldownTime > Hits.COOLDOWN_THAT_PROTECTS) return;
        var pieces = PowerContext.ofArmor(player, Talent.SWEPT_AWAY);
        if (pieces.isEmpty()) return;
        float chance = 0;
        for (var piece : pieces) chance += piece.scaled(TalentNumbers.dodgeChance(piece.level()));
        if (player.getRandom().nextFloat() >= Math.min(chance, TalentNumbers.MOST_DODGES)) {
            pieces.forEach(PowerContext::tried);
            return;
        }
        event.setCanceled(true);
        pieces.forEach(PowerContext::used);
        BondKeeper.scored(player, pieces.getFirst().spirit());
        player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(0.5), player.getZ(), 10, 0.3, 0.4, 0.3, 0.05);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.6F, 1.8F);
    }

    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow)
                || !(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer player)) return;
        if (arrow.getData(ModAttachments.SWEPT_ASIDE)) {
            event.setCanceled(true);
            return;
        }
        if (!ServerConfig.isEnabled(Power.SWEEP_ARROWS)) return;
        if (player.getRandom().nextFloat() >= Powers.sweepChance(SpiritPower.armorLevels(player, SpiritKind.BROOM))) return;
        event.setCanceled(true);
        arrow.setData(ModAttachments.SWEPT_ASIDE, true);
        var movement = arrow.getDeltaMovement();
        int side = player.getRandom().nextBoolean() ? 1 : -1;
        arrow.setDeltaMovement(new Vec3(-movement.z * side, movement.y, movement.x * side).scale(SPEED_AFTER_SWEEP));
        arrow.needsSync = true;
        player.level().playSound(null, player.blockPosition(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 1, 1.4F);
    }
}

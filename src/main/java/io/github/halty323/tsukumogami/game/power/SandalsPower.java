package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.game.ModAttachments;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/** A sandals spirit walks: the tool flies ahead, the sword is suddenly behind its target, and the armor runs from death. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class SandalsPower {
    private static final int SECOND = 20;
    private static final int[] AROUND_THE_BACK = {180, 135, -135, 90, -90};
    private static final double BEHIND = 1;

    private SandalsPower() {}

    // Tools

    /** @return whether it flew. The player's own game also asks, to know if the hand moves */
    public static boolean throwTool(ServerPlayer player, ItemStack tool) {
        var state = player.getData(ModAttachments.POWER_STATE);
        var power = PowerContext.of(player, tool, Talent.FLYING_TOOL);
        if (power.isEmpty() || state.flyingTool != null || tool != player.getMainHandItem()) return false;
        int blocks = Math.round(power.get().scaled(TalentNumbers.flyingToolBlocks(power.get().level())));
        state.flyingTool = new FlyingTool(player, tool, blocks);
        player.getCooldowns().addCooldown(tool, TalentNumbers.FLYING_TOOL_COOLDOWN_SECONDS * SECOND);
        power.get().used();
        return true;
    }

    /** Whether sneaking and using this tool throws it. */
    public static boolean canThrow(ItemStack tool) {
        return PowerContext.has(tool, Talent.FLYING_TOOL);
    }

    // Swords

    /** How much further the player's hits reach while a far strike is ready. */
    static double moreReach(ServerPlayer player) {
        var sword = player.getMainHandItem();
        if (player.getCooldowns().isOnCooldown(sword)) return 0;
        return PowerContext.ofTool(player, Talent.FAR_STRIKE)
                .map(power -> Math.max(0, TalentNumbers.farStrikeBlocks(power.level()) - usualReach(player))).orElse(0.0);
    }

    private static double usualReach(ServerPlayer player) {
        var reach = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        var ours = reach.getModifier(PowerAttributes.SANDALS);
        return reach.getValue() - (ours == null ? 0 : ours.amount());
    }

    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getTarget() instanceof LivingEntity target)
                || player.getCooldowns().isOnCooldown(player.getMainHandItem()) || !Targets.isFairGame(player, target)
                || !PowerContext.has(player.getMainHandItem(), Talent.FAR_STRIKE)) return;
        boolean far = target.getBoundingBox().distanceToSqr(player.getEyePosition()) > Mth.square(usualReach(player));
        if (far) player.getData(ModAttachments.POWER_STATE).farTarget = target;
    }

    @SubscribeEvent
    static void onStrike(LivingIncomingDamageEvent event) {
        Hits.attacker(event.getSource()).filter(player -> player.getData(ModAttachments.POWER_STATE).farTarget == event.getEntity())
                .flatMap(player -> PowerContext.ofTool(player, Talent.FAR_STRIKE)).ifPresent(power ->
                        event.setAmount(event.getAmount() * (1 + power.scaled(TalentNumbers.FAR_STRIKE_BONUS))));
    }

    @SubscribeEvent
    static void onHit(LivingDamageEvent.Post event) {
        var attacker = Hits.attacker(event.getSource());
        if (attacker.isEmpty()) return;
        var player = attacker.get();
        var state = player.getData(ModAttachments.POWER_STATE);
        if (state.farTarget != event.getEntity()) return;
        state.farTarget = null;
        PowerContext.ofTool(player, Talent.FAR_STRIKE).ifPresent(PowerContext::used);
        player.getCooldowns().addCooldown(player.getMainHandItem(), TalentNumbers.FAR_STRIKE_COOLDOWN_SECONDS * SECOND);
        PowerAttributes.refresh(player);
        behind(player, event.getEntity()).ifPresent(place -> move(player, place, event.getEntity().getEyePosition()));
    }

    /** A safe place at the target's back, or at its side when there's a wall. */
    private static Optional<Vec3> behind(ServerPlayer player, LivingEntity target) {
        double distance = target.getBbWidth() / 2 + BEHIND;
        for (int angle : AROUND_THE_BACK) {
            var place = target.position().add(Vec3.directionFromRotation(0, target.getYHeadRot() + angle).scale(distance));
            var found = SafePlace.near(player.level(), BlockPos.containing(place), 1).map(Vec3::atBottomCenterOf);
            if (found.isPresent() && canSee(target, found.get().add(0, player.getEyeHeight(), 0))) return found;
        }
        return Optional.empty();
    }

    private static boolean canSee(LivingEntity target, Vec3 eye) {
        return target.level().clip(new ClipContext(target.getEyePosition(), eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target))
                .getType() == HitResult.Type.MISS;
    }

    /** With a small cloud at both ends. */
    private static void move(ServerPlayer player, Vec3 place, Vec3 lookAt) {
        puff(player);
        var way = lookAt.subtract(place.add(0, player.getEyeHeight(), 0));
        float turn = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        float tilt = (float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
        player.stopRiding();
        player.teleportTo(player.level(), place.x, place.y, place.z, Set.of(), turn, tilt, false);
        player.resetFallDistance();
        puff(player);
    }

    private static void puff(ServerPlayer player) {
        player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(0.2), player.getZ(), 15, 0.3, 0.2, 0.3, 0.05);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 1.6F);
    }

    // Armor

    /** A totem comes first, because Minecraft only gets here when there is none. Before the memories of other spirits. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !PowerContext.isReady(player, Talent.RESCUE)) return;
        PowerContext.ofArmor(player, Talent.RESCUE).stream()
                .min((one, other) -> Float.compare(waiting(one), waiting(other))).ifPresent(power -> {
                    event.setCanceled(true);
                    power.rest(waiting(power));
                    player.setHealth(Math.min(player.getMaxHealth(), power.scaled(TalentNumbers.RESCUED_HEARTS * 2)));
                    player.clearFire();
                    SafePlace.awayFrom(player.level(), player.blockPosition(), TalentNumbers.RESCUE_BLOCKS, player.getRandom())
                            .ifPresent(place -> move(player, Vec3.atBottomCenterOf(place), player.getEyePosition()));
                    power.used();
                });
    }

    private static float waiting(PowerContext power) {
        return power.shortened(TalentNumbers.rescueSeconds(power.level()));
    }
}

package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.game.BondKeeper;
import io.github.halty323.tsukumogami.game.ModAttachments;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** An umbrella spirit keeps things away: lava and gravel, blows, and the ground. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class UmbrellaPower {
    private static final int SECOND = 20;
    private static final float QUICKER_THAN_A_SHIELD = 0.1F;

    private UmbrellaPower() {}

    // Tools

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BreakBlockEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        PowerContext.ofTool(player, Talent.HOLD_BACK).ifPresent(power -> {
            HeldBack.around(player.level(), event.getPos(), TalentNumbers.holdBackBlocks(power.level()),
                    Math.round(power.scaled(TalentNumbers.HOLD_BACK_SECONDS) * SECOND));
            power.used();
        });
    }

    // Swords

    /** Minecraft lets every item with this component block, so a sword has it as long as an awake umbrella lives in it. */
    public static void keepShield(ItemStack sword, ServerLevel level) {
        boolean blocks = PowerContext.has(sword, Talent.PARRY);
        if (blocks == sword.has(DataComponents.BLOCKS_ATTACKS)) return;
        if (blocks) sword.set(DataComponents.BLOCKS_ATTACKS, shield(level));
        else sword.remove(DataComponents.BLOCKS_ATTACKS);
    }

    /** Like Minecraft's shield, but quicker. */
    private static BlocksAttacks shield(ServerLevel level) {
        return new BlocksAttacks(QUICKER_THAN_A_SHIELD, 1, List.of(new BlocksAttacks.DamageReduction(90, Optional.empty(), 0, 1)),
                new BlocksAttacks.ItemDamageFunction(3, 1, 1),
                Optional.of(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypeTags.BYPASSES_SHIELD)),
                Optional.of(SoundEvents.SHIELD_BLOCK), Optional.of(SoundEvents.SHIELD_BREAK));
    }

    /** A sword that blocks must not keep the player from eating, or from placing the torches in their other hand. */
    public static boolean otherHandComesFirst(Player player) {
        var other = player.getItemInHand(InteractionHand.OFF_HAND);
        var food = other.get(DataComponents.CONSUMABLE);
        if (food != null) return food.canConsume(player, other);
        return other.has(DataComponents.BLOCKS_ATTACKS) || other.getItem() instanceof BlockItem
                && player.pick(player.blockInteractionRange(), 1, false).getType() == HitResult.Type.BLOCK;
    }

    @SubscribeEvent
    static void onBlock(LivingShieldBlockEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getBlocked() || event.getBlockedDamage() <= 0
                || player.getUseItem() != player.getMainHandItem()) return;
        PowerContext.ofTool(player, Talent.PARRY).ifPresent(power -> {
            var state = player.getData(ModAttachments.POWER_STATE);
            state.parried = Math.max(state.parried, power.scaled(TalentNumbers.parryBonus(power.level())));
            power.used();
            player.level().sendParticles(ParticleTypes.SPLASH, player.getX(), player.getEyeY(), player.getZ(), 20, 0.6, 0.4, 0.6, 0.1);
            player.level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.8F, 1.6F);
        });
    }

    /** The charge waits for a full swing. */
    @SubscribeEvent
    static void onStrike(LivingIncomingDamageEvent event) {
        Hits.attacker(event.getSource()).filter(Hits::isFullSwing).ifPresent(player -> {
            var state = player.getData(ModAttachments.POWER_STATE);
            if (state.parried == 0 || !PowerContext.has(player.getMainHandItem(), Talent.PARRY)
                    || !Targets.isFairGame(player, event.getEntity())) return;
            event.setAmount(event.getAmount() * (1 + state.parried));
            state.parried = 0;
            var target = event.getEntity();
            player.level().sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 25, 0.3, 0.4, 0.3, 0.5);
            player.level().playSound(null, target.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.3F, 1.8F);
        });
    }

    // Armor

    /** After the dodge of a broom, and never for a hit that Minecraft ignores or a shield may stop. */
    @SubscribeEvent
    static void onHurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isBlow(event.getSource()) || event.getAmount() <= 0
                || player.damageCooldownTime > Hits.COOLDOWN_THAT_PROTECTS || player.isBlocking()
                || !PowerContext.isReady(player, Talent.SHELTER)) return;
        PowerContext.ofArmor(player, Talent.SHELTER).stream()
                .min((one, other) -> Float.compare(waiting(one), waiting(other))).ifPresent(power -> {
                    event.setCanceled(true);
                    power.rest(waiting(power));
                    power.used();
                    BondKeeper.scored(player, power.spirit());
                    player.level().sendParticles(ParticleTypes.SPLASH, player.getX(), player.getY(0.9), player.getZ(), 40, 0.5, 0.2, 0.5, 0.2);
                    player.level().playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.7F, 1.5F);
                });
    }

    private static float waiting(PowerContext power) {
        return power.shortened(TalentNumbers.shelterSeconds(power.level()));
    }

    /** Fire, poison and hunger only trickle. They would use it up for nothing. */
    private static boolean isBlow(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && (source.getEntity() != null || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_EXPLOSION));
    }

    /** Whether the player's armor lets them glide while they hold jump. Their own game moves them. */
    public static boolean glides(Player player) {
        return SpiritPower.worn(player).filter(armor -> PowerContext.has(armor, Talent.SHELTER)).count() >= TalentNumbers.PIECES_TO_GLIDE;
    }

    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && glides(player)) event.setCanceled(true);
    }
}

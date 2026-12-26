package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Jump;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.kakuriyo.Falling;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import io.github.halty323.tsukumogami.game.net.TeaServed;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What the upgrades in armor do. In Minecraft each player's own game moves them, so it also does the dash and the high jump,
 * and draws what the clockwork eye shows.
 */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class ArmorUpgrades {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final int SECOND = 20;
    private static final int DASH_COOLDOWN = 3 * SECOND;
    private static final int STEAM_DISTANCE = 3;
    private static final double STEAM_PUSH = 1.2;
    private static final int CALM_TICKS = 5 * SECOND;
    private static final int TEA_HEALTH = 4;
    private static final int EYE_LEVEL_FOR_THE_DARK = 2;
    private static final int DARK = 7;
    private static final int SEEING_TICKS = 15 * SECOND;
    /** Minecraft lets night vision blink for its last 10 seconds. */
    private static final int BLINKING_TICKS = 10 * SECOND;

    private ArmorUpgrades() {}

    private static int amount(Player player, EquipmentSlot slot, Upgrade upgrade) {
        return UpgradeItems.activeAmount(player.getItemBySlot(slot), upgrade);
    }

    /**
     * Unwinds the wind-up dash, if it's there and wound up. The player's game asks this before it moves them, and the server when it
     * hears about it. A gliding player would only become slower.
     */
    public static boolean startDash(Player player) {
        var boots = player.getItemBySlot(EquipmentSlot.FEET);
        if (UpgradeItems.activeLevel(boots, Upgrade.WIND_UP_DASH) == 0 || player.getCooldowns().isOnCooldown(boots)
                || player.isPassenger() || player.isFallFlying() || player.isSpectator() || Falling.isHelpless(player)) return false;
        player.getCooldowns().addCooldown(boots, DASH_COOLDOWN);
        if (player instanceof ServerPlayer serverPlayer) puff(serverPlayer, SoundEvents.CROSSBOW_SHOOT, 1.4F, 8, 0.02);
        return true;
    }

    /** Both sides notice when a player leaves the ground. */
    @SubscribeEvent
    static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player player) || !player.isShiftKeyDown()) return;
        int blocks = amount(player, EquipmentSlot.LEGS, Upgrade.PISTONS);
        if (blocks == 0) return;
        var movement = player.getDeltaMovement();
        player.setDeltaMovement(movement.x, Math.max(movement.y, Jump.speedFor(blocks)), movement.z);
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        // Minecraft's own rule for wind charges: a fall only counts from here on.
        player.setIgnoreFallDamageFromCurrentImpulse(true, player.position());
        puff(serverPlayer, SoundEvents.PISTON_EXTEND, 1.2F, 8, 0.02);
    }

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getSource().getEntity() instanceof LivingEntity attacker)
                || attacker == player || attacker.distanceTo(player) > STEAM_DISTANCE) return;
        var heart = player.getItemBySlot(EquipmentSlot.CHEST);
        int seconds = UpgradeItems.activeAmount(heart, Upgrade.STEAM_HEART);
        if (seconds == 0 || player.getCooldowns().isOnCooldown(heart)) return;
        player.getCooldowns().addCooldown(heart, seconds * SECOND);
        var attackers = player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(STEAM_DISTANCE),
                other -> other == attacker || other instanceof Mob mob && mob.getTarget() == player && mob.distanceTo(player) <= STEAM_DISTANCE);
        for (var one : attackers) {
            one.knockback(STEAM_PUSH, player.getX() - one.getX(), player.getZ() - one.getZ(), event.getSource(), 0);
            one.syncVelocity = true; // Another player is moved by their own game, which has to hear about it.
        }
        puff(player, SoundEvents.FIRE_EXTINGUISH, 0.8F, 40, 0.15);
    }

    private static void puff(ServerPlayer player, SoundEvent sound, float pitch, int clouds, double speed) {
        player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 0.5F, pitch);
        player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(0.1), player.getZ(), clouds, 0.25, 0.1, 0.25, speed);
    }

    /** Resting gyroscopes stay as zeros, for the same reason as the extending arm. */
    @SubscribeEvent
    static void onAttributes(ItemAttributeModifierEvent event) {
        var armor = event.getItemStack();
        if (!(armor.getItem() instanceof GearItem gear) || !armor.has(DataComponents.EQUIPPABLE)
                || UpgradeItems.installedIn(armor).level(Upgrade.GYROSCOPE) == 0) return;
        // One id for each piece of armor, because the same id counts only once.
        event.addModifier(Attributes.KNOCKBACK_RESISTANCE,
                new AttributeModifier(Tsukumogami.id("gyroscope_" + Codecs.lowerCase(gear.body())),
                        UpgradeItems.activeAmount(armor, Upgrade.GYROSCOPE) / 100.0, Operation.ADD_VALUE),
                EquipmentSlotGroup.bySlot(armor.get(DataComponents.EQUIPPABLE).slot()));
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        lookIntoTheDark(player);
        serveTea(player);
    }

    /** Night vision without particles. It's renewed in time and taken away in time, so it never blinks. */
    private static void lookIntoTheDark(ServerPlayer player) {
        boolean hasEye = UpgradeItems.activeLevel(player.getItemBySlot(EquipmentSlot.HEAD), Upgrade.CLOCKWORK_EYE) >= EYE_LEVEL_FOR_THE_DARK;
        var vision = player.getEffect(MobEffects.NIGHT_VISION);
        if (!hasEye && vision == null) return;
        boolean ours = vision != null && vision.isAmbient() && !vision.isVisible() && !vision.isInfiniteDuration()
                && vision.getDuration() <= SEEING_TICKS;
        if (vision != null && !ours) return; // A potion.
        if (hasEye && player.level().getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition())) <= DARK) {
            if (vision == null || vision.getDuration() <= SEEING_TICKS - SECOND) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SEEING_TICKS, 0, true, false, false));
            }
        } else if (ours && (!hasEye || vision.getDuration() <= BLINKING_TICKS + 1)) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    /** All tea servers share one timer, the shortest. */
    private static void serveTea(ServerPlayer player) {
        if (!player.isAlive() || player.getHealth() >= player.getMaxHealth()) return;
        long now = player.level().getGameTime();
        var clockwork = player.getData(ModAttachments.CLOCKWORK);
        if (now < clockwork.nextTea || now - player.getData(ModAttachments.LAST_HURT) < CALM_TICKS) return;
        var server = ItemStack.EMPTY;
        int seconds = Integer.MAX_VALUE;
        for (var slot : EquipmentSlotGroup.ARMOR) {
            int amount = amount(player, slot, Upgrade.TEA_SERVER);
            if (amount == 0 || amount >= seconds) continue;
            seconds = amount;
            server = player.getItemBySlot(slot);
        }
        if (server.isEmpty()) return;
        clockwork.nextTea = now + (long) seconds * SECOND;
        player.heal(TEA_HEALTH);
        ModPayloads.send(player, new TeaServed());
        player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.5F, 1);
        player.level().sendParticles(ParticleTypes.HEART, player.getX(), player.getEyeY() + 0.4, player.getZ(), 2, 0.3, 0.1, 0.3, 0);
        SpiritItems.spiritOf(server).ifPresent(spirit -> Speech.sayLine(player, spirit, LineUse.TEA, RNG));
    }
}

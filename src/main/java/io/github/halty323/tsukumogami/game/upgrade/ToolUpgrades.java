package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.ModAttachments;
import java.util.Comparator;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** What the upgrades in tools do. The spirit lens is in the spirit's power, and the oil can in the gear itself. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class ToolUpgrades {
    private static final Identifier ARM = Tsukumogami.id("extending_arm");
    private static final Identifier FLYWHEEL = Tsukumogami.id("flywheel");
    private static final double HIT_REACH_PER_BLOCK = 0.5;
    private static final int JUMP_DISTANCE = 5;
    private static final int TICKS_TO_FULL_SPEED = 200;
    /** The client hears about each new speed, so it doesn't change every tick. */
    private static final int SPEEDS = 10;
    /** The time between two blocks or two hits is still work. */
    private static final int WORKING_TICKS = 15;
    private static final int PAUSE_TICKS = 40;
    private static final int SLOWDOWN = 5;

    /** What the upgrades in a player's tools are doing. Not saved. */
    public static final class Clockwork {
        /** While an upgrade breaks blocks or a spark jumps, so they don't start each other again. */
        private boolean running;
        private boolean sparkUsed;
        private int spin;
        private int idleTicks = PAUSE_TICKS;
    }

    private ToolUpgrades() {}

    // Lowest priority: another mod may still protect the block.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BreakBlockEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isSecondaryUseActive()) return;
        var clockwork = player.getData(ModAttachments.CLOCKWORK);
        if (clockwork.running) return;
        clockwork.running = true;
        try {
            MoreBlocks.breakWith(player, player.getMainHandItem(), event.getPos(), event.getState());
        } finally {
            clockwork.running = false;
        }
    }

    @SubscribeEvent
    static void onHit(LivingDamageEvent.Post event) {
        var source = event.getSource();
        if (!source.is(DamageTypeTags.IS_PLAYER_ATTACK) || !(source.getEntity() instanceof ServerPlayer player)) return;
        var clockwork = player.getData(ModAttachments.CLOCKWORK);
        clockwork.idleTicks = 0;
        int level = UpgradeItems.activeLevel(player.getMainHandItem(), Upgrade.LIGHTNING_COIL);
        // A sweeping sword hits several monsters at once. Only the first one lets it jump.
        if (level == 0 || clockwork.sparkUsed) return;
        clockwork.sparkUsed = true;
        jump(player, event.getEntity(), event.getInflictedDamage() * Upgrade.LIGHTNING_COIL.amount(level) / 100, level);
    }

    private static void jump(ServerPlayer player, LivingEntity from, float damage, int monsters) {
        var level = player.level();
        var targets = level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(JUMP_DISTANCE),
                        target -> target != from && target.isAlive() && target.distanceTo(from) <= JUMP_DISTANCE && isHostile(target, player)
                                && from.hasLineOfSight(target))
                .stream().sorted(Comparator.comparingDouble(from::distanceToSqr)).limit(monsters).toList();
        for (var target : targets) {
            target.hurtServer(level, level.damageSources().source(DamageTypes.LIGHTNING_BOLT, player), damage);
            var start = from.getBoundingBox().getCenter();
            var way = target.getBoundingBox().getCenter().subtract(start);
            for (double done = 0; done <= 1; done += 0.25 / way.length()) {
                var spark = start.add(way.scale(done));
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, spark.x, spark.y, spark.z, 1, 0.05, 0.05, 0.05, 0);
            }
        }
        if (!targets.isEmpty()) level.playSound(null, from.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.3F, 1.8F);
    }

    /** Leaves out endermen and others that do nothing until somebody hits them, and a monster with a name, because it's somebody's pet. */
    private static boolean isHostile(LivingEntity target, ServerPlayer player) {
        if (!(target instanceof Enemy) || target.hasCustomName()) return false;
        if (target instanceof NeutralMob neutral) return neutral.isAngryAt(player, player.level());
        return !(target instanceof AbstractPiglin piglin) || piglin.getTarget() != null;
    }

    /** While somebody mines a block, the server asks for their speed every tick. */
    @SubscribeEvent
    static void onMining(PlayerEvent.BreakSpeed event) {
        if (event.getEntity() instanceof ServerPlayer player) player.getData(ModAttachments.CLOCKWORK).idleTicks = 0;
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var clockwork = player.getData(ModAttachments.CLOCKWORK);
        clockwork.sparkUsed = false;
        turnFlywheel(player, clockwork);
    }

    private static void turnFlywheel(ServerPlayer player, Clockwork clockwork) {
        int percent = UpgradeItems.activeAmount(player.getMainHandItem(), Upgrade.FLYWHEEL);
        if (percent == 0) clockwork.spin = 0;
        else if (clockwork.idleTicks < WORKING_TICKS) clockwork.spin = Math.min(clockwork.spin + 1, TICKS_TO_FULL_SPEED);
        else if (clockwork.idleTicks >= PAUSE_TICKS) clockwork.spin = Math.max(clockwork.spin - SLOWDOWN, 0);
        clockwork.idleTicks++;
        int speed = clockwork.spin * SPEEDS / TICKS_TO_FULL_SPEED;
        double faster = percent / 100.0 * speed / SPEEDS;
        speedUp(player, Attributes.BLOCK_BREAK_SPEED, faster);
        speedUp(player, Attributes.ATTACK_SPEED, faster);
    }

    private static void speedUp(ServerPlayer player, Holder<Attribute> attribute, double faster) {
        var value = player.getAttribute(attribute);
        var before = value.getModifier(FLYWHEEL);
        if (faster == (before == null ? 0 : before.amount())) return;
        value.removeModifier(FLYWHEEL);
        if (faster > 0) value.addTransientModifier(new AttributeModifier(FLYWHEEL, faster, Operation.ADD_MULTIPLIED_BASE));
    }

    /** Minecraft takes the same numbers away again when the player holds something else. So they're here even while the arm rests, as zeros. */
    @SubscribeEvent
    static void onAttributes(ItemAttributeModifierEvent event) {
        if (UpgradeItems.installedIn(event.getItemStack()).level(Upgrade.EXTENDING_ARM) == 0) return;
        int blocks = UpgradeItems.activeAmount(event.getItemStack(), Upgrade.EXTENDING_ARM);
        event.addModifier(Attributes.BLOCK_INTERACTION_RANGE, new AttributeModifier(ARM, blocks, Operation.ADD_VALUE),
                EquipmentSlotGroup.MAINHAND);
        event.addModifier(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(ARM, blocks * HIT_REACH_PER_BLOCK, Operation.ADD_VALUE),
                EquipmentSlotGroup.MAINHAND);
    }
}

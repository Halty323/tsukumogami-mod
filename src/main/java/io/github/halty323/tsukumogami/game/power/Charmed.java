package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.game.ModAttachments;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** A monster that fights for a player for a while. Then it forgets. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Charmed {
    /**
     * Kept on the monster, and not saved.
     *
     * @param until game time
     */
    public record Spell(UUID player, long until) {}

    private static final int SECOND = 20;
    private static final int TICKS_BETWEEN_ORDERS = 10;
    private static final double SEES = 16;

    private final Mob monster;
    private int ticksLeft = TalentNumbers.CHARMED_SECONDS * SECOND;

    private Charmed(Mob monster) {
        this.monster = monster;
    }

    static void charm(ServerPlayer player, Mob monster) {
        var charmed = new Charmed(monster);
        monster.setData(ModAttachments.CHARMED, new Spell(player.getUUID(), monster.level().getGameTime() + charmed.ticksLeft));
        player.getData(ModAttachments.POWER_STATE).charmed.add(charmed);
        charmed.order(player);
        player.level().playSound(null, monster.blockPosition(), SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.PLAYERS, 1, 1.3F);
    }

    static boolean isCharmed(LivingEntity monster) {
        var spell = monster.getExistingDataOrNull(ModAttachments.CHARMED);
        return spell != null && monster.level().getGameTime() < spell.until();
    }

    private static boolean isCharmedBy(LivingEntity monster, LivingEntity player) {
        return isCharmed(monster) && monster.getData(ModAttachments.CHARMED).player().equals(player.getUUID());
    }

    static void tick(ServerPlayer player, List<Charmed> all) {
        if (all.isEmpty()) return;
        for (var one : List.copyOf(all)) if (!one.serve(player)) all.remove(one);
    }

    private boolean serve(ServerPlayer player) {
        if (!monster.isAlive()) return false;
        if (--ticksLeft <= 0) {
            monster.removeData(ModAttachments.CHARMED);
            monster.setTarget(null);
            return false;
        }
        if (ticksLeft % TICKS_BETWEEN_ORDERS == 0) order(player);
        return true;
    }

    /** The nearest monster is its enemy now. */
    private void order(ServerPlayer player) {
        player.level().sendParticles(ParticleTypes.NOTE, monster.getX(), monster.getY(1) + 0.4, monster.getZ(), 1, 0.2, 0.1, 0.2, 1);
        var target = monster.getTarget();
        if (target != null && target.isAlive() && !(target instanceof Player)) return;
        var enemies = Targets.near(player, monster.position(), SEES, Integer.MAX_VALUE);
        monster.setTarget(enemies.stream().filter(one -> one != monster).findFirst().orElse(null));
    }

    /** It leaves its friends alone, whatever its old habits say. */
    @SubscribeEvent
    static void onTarget(LivingChangeTargetEvent event) {
        var target = event.getNewAboutToBeSetTarget();
        if (target != null && isCharmed(event.getEntity()) && (target instanceof Player || isCharmed(target))) event.setCanceled(true);
    }

    /** Also from an arrow that was already flying. */
    @SubscribeEvent
    static void onHurt(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity monster && isCharmedBy(monster, event.getEntity())) event.setCanceled(true);
    }
}

package io.github.halty323.tsukumogami.game.power.call;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Call;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModEffects;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.power.Targets;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** A lute plays, and every monster around has to dance. Bosses only sway. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Dance extends RunningCall {
    /**
     * Kept on whoever dances, and not saved.
     *
     * @param until game time
     * @param bonus how much more every hit does
     */
    public record Steps(long until, float bonus) {
        public static final Steps NONE = new Steps(Long.MIN_VALUE, 0);
    }

    private static final int SECOND = 20;
    private static final int TICKS_BETWEEN_NOTES = 4;
    private static final int TICKS_BETWEEN_HOPS = 8;
    private static final double HOP = 0.25;
    private static final float TURN = 24;
    /** Half tones above the lowest one that a note block plays, in an old Japanese scale. */
    private static final int[] MELODY = {9, 10, 14, 16, 17, 16, 14, 10, 9, 5, 9, 10, 16, 14, 10, 9};

    private final List<LivingEntity> dancers;

    Dance(ServerPlayer player, Caller caller) {
        super(player, caller, caller.amount() * SECOND, true);
        dancers = guests(player);
        long until = level().getGameTime() + ticksLeft;
        for (var dancer : dancers) {
            boolean isBoss = Targets.isBoss(dancer);
            dancer.setData(ModAttachments.DANCES, new Steps(until, (isBoss ? Call.SWAYING_BOSS_BONUS : Call.DANCER_BONUS) * ServerConfig.strength()));
            if (!isBoss) dancer.addEffect(new MobEffectInstance(ModEffects.DANCING, ticksLeft, 0, false, false, false));
        }
    }

    /** Keeps a monster from fighting without making it weaker. */
    public static void distract(LivingEntity monster, int ticks) {
        monster.setData(ModAttachments.DANCES, new Steps(monster.level().getGameTime() + ticks, 0));
    }

    public static void letGo(LivingEntity monster) {
        monster.removeData(ModAttachments.DANCES);
        monster.removeEffect(ModEffects.DANCING);
    }

    static boolean isNeeded(ServerPlayer player) {
        return !guests(player).isEmpty();
    }

    /** Music goes through walls. */
    private static List<LivingEntity> guests(ServerPlayer player) {
        return Targets.near(player, player.position(), Call.DANCE_BLOCKS, Integer.MAX_VALUE);
    }

    @Override
    protected boolean act() {
        play(player, ticksLeft);
        for (var dancer : dancers) if (dancer.isAlive()) step(dancer, ticksLeft);
        return true;
    }

    /** One note of the melody now and then. */
    public static void play(ServerPlayer player, int ticksLeft) {
        if (ticksLeft % TICKS_BETWEEN_NOTES != 0) return;
        float pitch = (float) Math.pow(2, (MELODY[MELODY.length - 1 - ticksLeft / TICKS_BETWEEN_NOTES % MELODY.length] - 12) / 12.0);
        player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BANJO.value(), SoundSource.PLAYERS, 1.5F, pitch);
    }

    public static void step(LivingEntity dancer, int ticksLeft) {
        boolean isBoss = Targets.isBoss(dancer);
        if (!isBoss) {
            if (dancer instanceof Mob mob) {
                mob.getNavigation().stop();
                mob.setTarget(null);
            }
            if (dancer instanceof Creeper creeper) creeper.setSwellDir(-1);
            dancer.setYRot(dancer.getYRot() + TURN);
            dancer.setYHeadRot(dancer.getYRot());
            if (dancer.onGround() && (ticksLeft + dancer.getId()) % TICKS_BETWEEN_HOPS == 0) {
                dancer.setDeltaMovement(0, HOP, 0);
                dancer.needsSync = true;
            }
        }
        if ((ticksLeft + dancer.getId()) % TICKS_BETWEEN_NOTES == 0) {
            ((ServerLevel) dancer.level()).sendParticles(ParticleTypes.NOTE, dancer.getX(), dancer.getY(1) + 0.4, dancer.getZ(), 1, 0.3, 0.1, 0.3, 1);
        }
    }

    @Override
    public void end() {
        super.end();
        dancers.forEach(Dance::letGo);
    }

    public static boolean isDancing(LivingEntity entity) {
        var steps = entity.getExistingDataOrNull(ModAttachments.DANCES);
        return steps != null && entity.level().getGameTime() < steps.until();
    }

    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker && isDancing(attacker) && !Targets.isBoss(attacker)) {
            event.setCanceled(true);
        } else if (isDancing(event.getEntity())) {
            event.setAmount(event.getAmount() * (1 + event.getEntity().getData(ModAttachments.DANCES).bonus()));
        }
    }

    /** Nobody thinks of fighting. */
    @SubscribeEvent
    static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() != null && isDancing(event.getEntity()) && !Targets.isBoss(event.getEntity())) event.setCanceled(true);
    }
}

package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.upgrade.Clockwork;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Which hits wake up the talent of a sword: the player's own, once for each swing. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Hits {
    /** Minecraft's own limit for a swing that sweeps. Hitting faster only does less damage. */
    private static final float FULL_SWING = 0.9F;

    /** For this long after a hit, Minecraft ignores the next one unless it's stronger. */
    static final int COOLDOWN_THAT_PROTECTS = 10;

    private Hits() {}

    /** @return who hit somebody by hand, unless it's the work of an upgrade or another spirit */
    public static Optional<ServerPlayer> attacker(DamageSource source) {
        return source.is(DamageTypeTags.IS_PLAYER_ATTACK) && source.getEntity() instanceof ServerPlayer player && !Clockwork.isRunning(player)
                ? Optional.of(player) : Optional.empty();
    }

    /** @return empty when this hit doesn't count or the player's sword doesn't have this talent */
    static Optional<PowerContext> with(Talent talent, LivingDamageEvent.Post event) {
        return attacker(event.getSource())
                .filter(player -> player.getData(ModAttachments.POWER_STATE).hitNow == event.getEntity() && isFullSwing(player)
                        && Targets.isFairGame(player, event.getEntity()))
                .flatMap(player -> PowerContext.ofTool(player, talent));
    }

    static boolean isFullSwing(ServerPlayer player) {
        return player.getAttackStrengthScale(0.5F) > FULL_SWING;
    }

    // Before the talents ask.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onHit(LivingDamageEvent.Post event) {
        attacker(event.getSource()).map(player -> player.getData(ModAttachments.POWER_STATE))
                .filter(state -> state.hitNow == null).ifPresent(state -> state.hitNow = event.getEntity());
        if (event.getEntity() instanceof ServerPlayer player && event.getInflictedDamage() > 0) {
            player.getData(ModAttachments.POWER_STATE).streak = 0;
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer player) {
            player.getData(ModAttachments.POWER_STATE).streak++;
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var state = player.getData(ModAttachments.POWER_STATE);
        state.hitNow = null;
        state.farTarget = null;
        SoulFire.tick(player, state.fires);
        Echo.tick(player, state.echoes);
        Charmed.tick(player, state.charmed);
        if (state.flyingTool != null && !state.flyingTool.tick()) state.flyingTool = null;
    }
}

package io.github.halty323.tsukumogami.game.terror;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** When it ends before its time. The rest is checked in every tick. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class TerrorEvents {
    private TerrorEvents() {}

    // Lowest priority: another mod may still cancel the death.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) FollowerScene.stop(player);
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) FollowerScene.stop(player);
    }

    @SubscribeEvent
    static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) FollowerScene.stop(player);
    }

    /** Players who only watch don't live, so nothing would ever end for them. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onGameMode(PlayerEvent.PlayerChangeGameModeEvent event) {
        FollowerScene.stop(event.getEntity());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onChat(ServerChatEvent event) {
        FollowerScene.isAsked(event.getPlayer(), event.getRawText());
    }
}

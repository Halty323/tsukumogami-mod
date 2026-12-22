package io.github.halty323.tsukumogami.client;

import com.google.common.reflect.TypeToken;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.power.LanternPower;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/** Outlines monsters through walls, for this player only. The monsters themselves get no effect. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class MonsterGlow {
    private static final int IN_THE_DARK = 0xFFC850;
    private static final int DARK_LIGHT_LEVEL = 7;

    private record Mark(int color, long until) {}

    /** What the player has hit with a lantern sword. */
    private static final Map<UUID, Mark> MARKED = new HashMap<>();
    /** Counted once per tick, because it's asked for each monster in every picture. */
    private static int radius;

    private MonsterGlow() {}

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;
        radius = LanternPower.monsterRadius(minecraft.player);
        long now = minecraft.level.getGameTime();
        MARKED.values().removeIf(mark -> mark.until() <= now);
    }

    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        var player = event.getEntity();
        if (player != Minecraft.getInstance().player || !(event.getTarget() instanceof Enemy)) return;
        int ticks = LanternPower.markTicks(player);
        if (ticks > 0) {
            MARKED.put(event.getTarget().getUUID(),
                    new Mark(OreGlow.wispColor(player.getMainHandItem()), player.level().getGameTime() + ticks));
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        MARKED.clear();
        radius = 0;
    }

    @SubscribeEvent
    static void register(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>>() {},
                MonsterGlow::outline);
    }

    private static void outline(LivingEntity entity, LivingEntityRenderState state) {
        if (state.appearsGlowing() || !(entity instanceof Enemy)) return;
        var mark = MARKED.get(entity.getUUID());
        if (mark != null) {
            state.outlineColor = ARGB.opaque(mark.color());
        } else if (radius > 0 && isNearInTheDark(entity)) {
            state.outlineColor = ARGB.opaque(IN_THE_DARK);
        }
    }

    private static boolean isNearInTheDark(LivingEntity entity) {
        var player = Minecraft.getInstance().player;
        return player != null && entity.distanceToSqr(player) <= radius * radius
                && entity.level().getMaxLocalRawBrightness(entity.blockPosition()) <= DARK_LIGHT_LEVEL;
    }
}

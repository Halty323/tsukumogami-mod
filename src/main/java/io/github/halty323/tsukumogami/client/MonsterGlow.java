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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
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
    /** The outline colour of each monster by its id. Entity Culling reads it from its own thread. */
    private static volatile Map<Integer, Integer> outlines = Map.of();

    private MonsterGlow() {}

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;
        int radius = LanternPower.monsterRadius(minecraft.player);
        long now = minecraft.level.getGameTime();
        MARKED.values().removeIf(mark -> mark.until() <= now);

        var found = new HashMap<Integer, Integer>();
        if (radius > 0 || !MARKED.isEmpty()) {
            for (var entity : minecraft.level.entitiesForRendering()) {
                if (!(entity instanceof Enemy)) continue;
                var mark = MARKED.get(entity.getUUID());
                if (mark != null) found.put(entity.getId(), ARGB.opaque(mark.color()));
                else if (isNearInTheDark(entity, minecraft.player, radius)) found.put(entity.getId(), ARGB.opaque(IN_THE_DARK));
            }
        }
        outlines = found;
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
        outlines = Map.of();
    }

    @SubscribeEvent
    static void register(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>>() {},
                MonsterGlow::outline);
    }

    private static void outline(LivingEntity entity, LivingEntityRenderState state) {
        var color = outlines.get(entity.getId());
        if (color != null && !state.appearsGlowing()) state.outlineColor = color;
    }

    static boolean isOutlined(Entity entity) {
        return outlines.containsKey(entity.getId());
    }

    private static boolean isNearInTheDark(Entity entity, Player player, int radius) {
        return entity.distanceToSqr(player) <= radius * radius
                && entity.level().getMaxLocalRawBrightness(entity.blockPosition()) <= DARK_LIGHT_LEVEL;
    }
}

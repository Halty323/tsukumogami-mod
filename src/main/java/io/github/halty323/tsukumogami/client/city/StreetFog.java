package io.github.halty323.tsukumogami.client.city;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Streets;
import io.github.halty323.tsukumogami.game.kakuriyo.Kakuriyo;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** The further somebody goes into a street, the less they see. The fog hides that all streets lead back to the square. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class StreetFog {
    /** Nobody walks that far in a tick. */
    private static final double JUMP = 16;
    private static final float HALF_TURN = 150;
    /** After that, the fog opens even if the houses aren't there yet. */
    private static final int LONGEST_WAIT = 60;
    private static final float OPENS_BY = 1.12F;
    /** Thick fog begins right in front of the eyes, thin fog far away. */
    private static final float BEGINS_AFTER = 0.15F;
    private static final float THIN = 60;
    private static final float THIN_BEGINS_AFTER = 0.4F;
    /** So far somebody has to see to see the stars, too. Minecraft doesn't hide them behind fog. */
    private static final float NO_STARS = 20;
    private static final float ALL_STARS = 110;

    private static Vec3 last = Vec3.ZERO;
    private static float lastYaw;
    private static int waitTicks;
    private static float before;
    private static float sight;

    private StreetFog() {}

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || !Kakuriyo.isIn(player)) {
            sight = 0;
            return;
        }
        var here = player.position();
        float wanted = Streets.sight(here.x, here.z);
        boolean isNew = sight == 0;
        if (!isNew && here.distanceToSqr(last) > JUMP * JUMP && wanted < JUMP) waitTicks = LONGEST_WAIT;
        last = here;
        // When a street turns them around, their hand would swing after them.
        if (Math.abs(player.getYRot() - lastYaw) > HALF_TURN && wanted < JUMP) player.yBob = player.yBobO = player.getYRot();
        lastYaw = player.getYRot();
        if (waitTicks > 0 && (waitTicks-- == 1 || minecraft.levelRenderer.isSectionCompiledAndVisible(player.blockPosition(), 0))) waitTicks = 0;
        before = isNew ? wanted : sight;
        sight = isNew ? wanted : waitTicks > 0 ? sight : Math.min(wanted, sight * OPENS_BY);
    }

    @SubscribeEvent
    static void onFog(ViewportEvent.RenderFog event) {
        if (sight == 0 || event.getType() != FogType.ATMOSPHERIC) return;
        var fog = event.getFogData();
        float now = Mth.lerp(event.getPartialTick(), before, sight);
        if (now >= fog.environmentalEnd) return;
        fog.environmentalEnd = now;
        fog.environmentalStart = Math.min(fog.environmentalStart, now * BEGINS_AFTER + Math.max(0, now - THIN) * THIN_BEGINS_AFTER);
        fog.skyEnd = Math.min(fog.skyEnd, now);
    }

    @SubscribeEvent
    static void onSky(ExtractLevelRenderStateEvent event) {
        if (sight != 0) event.getRenderState().skyRenderState.starBrightness *= Math.clamp((sight - NO_STARS) / (ALL_STARS - NO_STARS), 0, 1);
    }
}

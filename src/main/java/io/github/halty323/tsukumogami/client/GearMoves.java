package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.power.LanternPower;
import io.github.halty323.tsukumogami.game.power.UmbrellaPower;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Moves the player where their armor lets them: slowly down with umbrellas, and through lava with lanterns. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class GearMoves {
    /** Blocks per tick. */
    private static final double GLIDE_DOWN = -0.1;
    /** On top of what Minecraft lets everybody do in the air. */
    private static final double GLIDE_PUSH = 0.013;
    private static final double LAVA_PUSH = 0.08;
    private static final float LAVA_SIGHT_BLOCKS = 40;

    private GearMoves() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player || player.isPassenger()
                || player.isSpectator() || player.getAbilities().flying) return;
        if (player.isInLava()) {
            if (LanternPower.swimsInLava(player)) swim(player);
        } else if (player.getDeltaMovement().y < GLIDE_DOWN && player.input.keyPresses.jump() && !player.onGround() && !player.isInWater()
                && !player.isFallFlying() && !player.onClimbable() && UmbrellaPower.glides(player)) {
            var speed = player.getDeltaMovement().add(way(player, false).scale(GLIDE_PUSH));
            player.setDeltaMovement(speed.x, GLIDE_DOWN, speed.z);
        }
    }

    /** Where the player looks, like swimming in water. */
    private static void swim(LocalPlayer player) {
        player.addDeltaMovement(way(player, true).scale(LAVA_PUSH));
    }

    private static Vec3 way(LocalPlayer player, boolean alsoUpAndDown) {
        var keys = player.input.getMoveVector();
        var forward = Vec3.directionFromRotation(alsoUpAndDown ? player.getXRot() : 0, player.getYRot());
        var left = Vec3.directionFromRotation(0, player.getYRot() - 90);
        return forward.scale(keys.y).add(left.scale(keys.x));
    }

    @SubscribeEvent
    static void onFog(ViewportEvent.RenderFog event) {
        var player = Minecraft.getInstance().player;
        if (event.getType() != FogType.LAVA || player == null || event.getCamera().entity() != player || !LanternPower.swimsInLava(player)) return;
        event.setNearPlaneDistance(0);
        event.setFarPlaneDistance(LAVA_SIGHT_BLOCKS);
    }
}

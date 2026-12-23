package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.power.call.BroomFlight;
import io.github.halty323.tsukumogami.game.power.call.BroomRide;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Something that carries the player where the duet wants, or where they steer it. They always come down softly. */
final class Carriage {
    private static final int SOFT_TICKS = 1_200;
    private final ServerPlayer player;
    private final BroomRide ride;

    Carriage(ServerPlayer player, Spirit spirit) {
        this.player = player;
        player.stopRiding();
        ride = BroomRide.carrying(player.level(), player, BroomFlight.ridden(spirit));
        player.level().addFreshEntity(ride);
        player.startRiding(ride, true, true);
    }

    /** Whether the player hasn't got off. */
    boolean carries() {
        return player.getVehicle() == ride;
    }

    void moveTo(Vec3 place) {
        ride.setYRot(player.getYRot());
        ride.moveTo(place);
    }

    /** From now on, the player steers and sinks slowly. */
    void glide() {
        ride.glide();
    }

    void stay() {
        ride.stay();
    }

    void stopGliding() {
        ride.carry();
    }

    boolean isOnGround() {
        return ride.onGround();
    }

    Vec3 place() {
        return ride.position();
    }

    void unload(Vec3 place) {
        player.stopRiding();
        player.teleportTo(place.x, place.y, place.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
    }

    void leave() {
        if (carries()) player.stopRiding();
        ride.discard();
        player.resetFallDistance();
        if (player.isAlive()) player.setData(ModAttachments.LANDS_SOFTLY_UNTIL, player.level().getGameTime() + SOFT_TICKS);
    }
}

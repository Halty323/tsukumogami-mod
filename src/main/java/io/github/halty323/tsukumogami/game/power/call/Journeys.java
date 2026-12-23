package io.github.halty323.tsukumogami.game.power.call;

import io.github.halty323.tsukumogami.core.Call;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.power.SafePlace;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Sandals mark a place, walk the player there, and back again. */
final class Journeys {
    private static final int SECOND = 20;
    private static final int SAFE_RADIUS = 4;

    private Journeys() {}

    /** Marking costs nothing, and neither does the way back. */
    static boolean isFree(ServerPlayer player) {
        var journey = player.getData(ModAttachments.JOURNEY);
        return marksNow(player, journey) || journey.openWayBack(player.level().getGameTime()).isPresent();
    }

    /** The first time, and whenever the player sneaks. */
    private static boolean marksNow(ServerPlayer player, Journey journey) {
        return journey.mark().isEmpty() || player.isShiftKeyDown();
    }

    /** @return whether something happened */
    static boolean call(ServerPlayer player, Caller caller) {
        var journey = player.getData(ModAttachments.JOURNEY);
        long now = player.level().getGameTime();
        if (marksNow(player, journey)) {
            player.setData(ModAttachments.JOURNEY, journey.withMark(Journey.Stop.at(player)));
            drawSteps(player);
            Calls.tell(player, "marked");
            return true;
        }
        var back = journey.openWayBack(now);
        if (back.isPresent()) {
            if (!go(player, back.get(), Integer.MAX_VALUE)) return false;
            player.setData(ModAttachments.JOURNEY, journey.withoutWayBack());
            return true;
        }
        var start = Journey.Stop.at(player);
        if (!go(player, journey.mark().orElseThrow(), caller.amount())) return false;
        player.setData(ModAttachments.JOURNEY, journey.withWayBack(start, now + Call.WAY_BACK_TICKS));
        Calls.tell(player, "way_back", Call.WAY_BACK_TICKS / SECOND);
        return true;
    }

    private static boolean go(ServerPlayer player, Journey.Stop stop, int most) {
        if (!stop.place().dimension().equals(player.level().dimension())) return Calls.tell(player, "other_dimension");
        var place = stop.place().pos();
        int distance = Mth.ceil(Math.sqrt(player.blockPosition().distSqr(place)));
        if (distance > most) return Calls.tell(player, "too_far", distance, most);
        for (var corner : BlockPos.betweenClosed(place.offset(-SAFE_RADIUS, 0, -SAFE_RADIUS), place.offset(SAFE_RADIUS, 0, SAFE_RADIUS))) {
            player.level().getChunkAt(corner);
        }
        var safe = SafePlace.near(player.level(), place, SAFE_RADIUS);
        if (safe.isEmpty()) return Calls.tell(player, "not_safe");
        drawSteps(player);
        player.stopRiding();
        var feet = Vec3.atBottomCenterOf(safe.get());
        player.teleportTo(player.level(), feet.x, feet.y, feet.z, Set.of(), stop.turn(), 0, false);
        player.resetFallDistance();
        drawSteps(player);
        return true;
    }

    private static void drawSteps(ServerPlayer player) {
        player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(0.1), player.getZ(), 25, 0.4, 0.1, 0.4, 0.05);
        player.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY(0.4), player.getZ(), 12, 0.5, 0.5, 0.5, 0);
        player.level().playSound(null, player.blockPosition(), SoundEvents.HORSE_STEP_WOOD, SoundSource.PLAYERS, 1, 1.4F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.4F, 1.6F);
    }
}

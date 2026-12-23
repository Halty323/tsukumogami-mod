package io.github.halty323.tsukumogami.game.growth;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A ritual that goes on at a small shrine right now. Never saved, so an interrupted one just starts over. */
public final class ShrineRitual {
    /** Who holds it. */
    private @Nullable UUID player;
    private @Nullable UUID spirit;
    /** How long the player has listened. */
    int ticks;
    /** The candles that have told their tale. */
    final Set<BlockPos> told = new HashSet<>();

    boolean isRunning() {
        return player != null;
    }

    boolean isHeldBy(ServerPlayer someone) {
        return someone.getUUID().equals(player);
    }

    void start(ServerPlayer holder, UUID ofSpirit) {
        player = holder.getUUID();
        spirit = ofSpirit;
        ticks = 0;
        told.clear();
    }

    /** Somebody else may go on where the last one stopped. */
    void goOnWith(ServerPlayer someone) {
        if (isHeldBy(someone)) return;
        var before = holder(someone.level());
        if (before != null) Rituals.forget(before, spirit);
        player = someone.getUUID();
    }

    /** The holder, as long as they stay this close to the shrine, or else the nearest other player. */
    @Nullable ServerPlayer whoStays(ServerLevel level, BlockPos shrine, int distance) {
        var canStay = EntitySelector.NO_SPECTATORS.and(Entity::isAlive);
        var holder = nearest(level, shrine, distance, canStay.and(someone -> someone.getUUID().equals(player)));
        return holder != null ? holder : nearest(level, shrine, distance, canStay);
    }

    private static @Nullable ServerPlayer nearest(ServerLevel level, BlockPos shrine, int distance, Predicate<Entity> who) {
        var center = Vec3.atCenterOf(shrine);
        return (ServerPlayer) level.getNearestPlayer(center.x, center.y, center.z, distance, who);
    }

    @Nullable ServerPlayer holder(ServerLevel level) {
        return player == null ? null : level.getServer().getPlayerList().getPlayer(player);
    }

    /** Forgets everything. Also called when the item is taken from the shrine. */
    public void stop(ServerLevel level) {
        if (!isRunning()) return;
        var holder = holder(level);
        if (holder != null) Rituals.forget(holder, spirit);
        player = null;
        spirit = null;
        ticks = 0;
        told.clear();
    }
}

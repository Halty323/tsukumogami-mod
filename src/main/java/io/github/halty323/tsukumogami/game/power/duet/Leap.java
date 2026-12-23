package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.game.power.SafePlace;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Finds out where somebody can land. */
final class Leap {
    private static final int AROUND = 5;

    private Leap() {}

    /** @return a harmless place for the feet, right below or near it */
    static Optional<Vec3> landing(ServerLevel level, Vec3 above) {
        if (!level.isLoaded(BlockPos.containing(above))) return Optional.empty();
        var down = new Vec3(above.x, level.getMinY(), above.z);
        var ground = level.clip(new ClipContext(above, down, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
        if (ground.getType() == HitResult.Type.MISS) return Optional.empty();
        return SafePlace.near(level, BlockPos.containing(ground.getLocation().add(0, 0.1, 0)), AROUND).map(Vec3::atBottomCenterOf);
    }

    /** Whether somebody who stands there fits in, and the world is loaded. */
    static boolean isFree(ServerPlayer player, Vec3 feet) {
        return player.level().isLoaded(BlockPos.containing(feet))
                && player.level().noCollision(player, player.getDimensions(Pose.STANDING).makeBoundingBox(feet).deflate(0.05));
    }
}

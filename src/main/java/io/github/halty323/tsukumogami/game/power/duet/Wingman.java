package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.power.Apparition;
import io.github.halty323.tsukumogami.game.power.Targets;
import io.github.halty323.tsukumogami.game.power.call.Reflection;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The player's reflection on a broom. It flies beside them, and dives at monsters. */
final class Wingman extends Reflection {
    private static final int SEES_BLOCKS = 18;
    private static final double REACH = 2.2;
    private static final double BESIDE = 2.6;
    /** Blocks per tick. */
    private static final double DIVES = 0.9;
    private static final double RETURNS = 1.1;
    private static final double LOST = 40;
    private static final int TICKS_BETWEEN_HITS = 14;
    /** Below its feet, because it sits on it. */
    private static final double SEAT = 0.55;
    private final ServerPlayer pilot;
    private final int side;
    private final Apparition broom;
    private @Nullable LivingEntity prey;
    private int ticksUntilHit;

    /** @param side -1 for left and 1 for right */
    Wingman(ServerPlayer pilot, Spirit broom, int side) {
        super(pilot);
        this.pilot = pilot;
        this.side = side;
        this.ticksUntilHit = side > 0 ? TICKS_BETWEEN_HITS / 2 : 0;
        setNoGravity(true);
        noPhysics = true;
        snapTo(place(), pilot.getYRot(), 0);
        this.broom = Apparition.appear(pilot.level(), position(), Apparition.itemOf(broom), Apparition.Pose.RIDDEN);
        pilot.level().addFreshEntity(this);
    }

    private Vec3 place() {
        return pilot.position().add(Vec3.directionFromRotation(0, pilot.getYRot() + 90).scale(side * BESIDE)).add(0, 0.2, 0);
    }

    /** Once per tick. */
    void fly(float strength) {
        if (ticksUntilHit > 0) ticksUntilHit--;
        if (prey == null || !prey.isAlive() || prey.distanceTo(pilot) > SEES_BLOCKS + 4) {
            var all = Targets.near(pilot, pilot.position(), SEES_BLOCKS, Integer.MAX_VALUE).stream().filter(pilot::hasLineOfSight).toList();
            // They don't take the same one, if there are several.
            prey = all.isEmpty() ? null : all.get(side > 0 ? all.size() / 2 : 0);
        }
        boolean attacks = prey != null && ticksUntilHit == 0;
        var goal = attacks ? prey.getBoundingBox().getCenter().add(0, 0.4, 0) : place();
        var way = goal.subtract(position());
        double speed = attacks ? DIVES : RETURNS;
        var next = way.length() > LOST ? goal : way.length() <= speed ? goal : position().add(way.normalize().scale(speed));
        float turn = attacks ? (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90 : pilot.getYRot();
        setDeltaMovement(Vec3.ZERO);
        setPos(next);
        setYRot(turn);
        setYHeadRot(turn);
        broom.moveTo(next.subtract(0, SEAT, 0));
        broom.setYRot(turn);
        if (attacks && way.length() - prey.getBbWidth() / 2 <= REACH) {
            hit(prey, strength);
            ticksUntilHit = TICKS_BETWEEN_HITS;
        }
    }

    void shine() {
        pilot.level().sendParticles(ParticleTypes.END_ROD, getX(), getY(0.5), getZ(), 20, 0.3, 0.6, 0.3, 0.05);
    }

    void leave() {
        broom.discard();
        discard();
    }
}

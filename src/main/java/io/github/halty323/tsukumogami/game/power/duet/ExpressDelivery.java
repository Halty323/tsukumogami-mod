package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.game.power.Targets;
import io.github.halty323.tsukumogami.game.power.call.BroomFlight;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Broom and sandals: one jump to where the player looks, with a crash at the end. */
final class ExpressDelivery extends RunningDuet {
    private static final int BLOCKS = 200;
    private static final int SHORTEST = 8;
    /** Blocks per tick. */
    private static final double SPEED = 4;
    private static final int SHORTEST_FLIGHT = 14;
    private static final double CRASH_BLOCKS = 7;
    private static final float DAMAGE = 40;
    /** How high the jump goes, in parts of its length. The highest one that has room is taken. */
    private static final double[] ARCS = {0.3, 0.15, 0.06, 0};

    /** @param height above the straight line, in the middle of the way */
    record Way(Vec3 start, Vec3 end, double height) {
        Vec3 at(double part) {
            return start.lerp(end, part).add(0, height * 4 * part * (1 - part), 0);
        }

        double length() {
            return start.distanceTo(end);
        }
    }

    private final Way way;
    private final int flight;
    private final Carriage carriage;

    ExpressDelivery(ServerPlayer player, Partners partners) {
        super(player, partners, Integer.MAX_VALUE, false);
        way = way(player).orElseThrow();
        flight = Math.max(SHORTEST_FLIGHT, (int) (way.length() / SPEED));
        ticksLeft = flight;
        carriage = new Carriage(player, BroomFlight.ridden(partners.first().spirit()));
        play(SoundEvents.FIREWORK_ROCKET_LAUNCH, player.position(), 1.5F, 0.7F);
        show(ParticleTypes.CLOUD, player.position(), 30, 0.5, 0.15);
    }

    /** @return empty when it would be a short one, or right into a wall */
    static Optional<Way> way(ServerPlayer player) {
        var start = player.position();
        var eyes = player.getEyePosition();
        var ahead = player.getLookAngle();
        // Only as far as the world is loaded.
        double most = 0;
        while (most < BLOCKS && player.level().isLoaded(BlockPos.containing(eyes.add(ahead.scale(most + 8))))) most += 8;
        var hit = player.level().clip(new ClipContext(eyes, eyes.add(ahead.scale(most)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        // On top of what the player looks at, if somebody can stand there.
        var above = hit.getLocation().subtract(ahead.scale(0.5)).add(0, hit.getType() == HitResult.Type.MISS ? 0 : 1.5, 0);
        return Leap.landing(player.level(), above).or(() -> Leap.landing(player.level(), hit.getLocation().subtract(ahead)))
                .filter(end -> end.distanceTo(start) >= SHORTEST).flatMap(end -> way(player, start, end));
    }

    private static Optional<Way> way(ServerPlayer player, Vec3 start, Vec3 end) {
        for (var arc : ARCS) {
            var way = new Way(start, end, start.distanceTo(end) * arc);
            int steps = (int) (way.length() * 1.5);
            if (IntStream.rangeClosed(1, steps).allMatch(step -> Leap.isFree(player, way.at((double) step / steps)))) return Optional.of(way);
        }
        return Optional.empty();
    }

    @Override
    protected boolean act() {
        if (!carriage.carries()) return false;
        var place = way.at(1 - (double) ticksLeft / flight);
        carriage.moveTo(place);
        show(ParticleTypes.CLOUD, place.add(0, 0.4, 0), 6, 0.2, 0.03);
        if (ticksLeft % 3 == 0) play(SoundEvents.HORSE_GALLOP, place, 0.8F, 1.3F);
        if (ticksLeft > 0) return true;
        carriage.unload(way.end());
        crash();
        return false;
    }

    private void crash() {
        for (var monster : near(way.end(), CRASH_BLOCKS)) {
            hurt(monster, DAMAGE);
            if (Targets.isBoss(monster)) continue;
            var out = monster.position().subtract(way.end()).multiply(1, 0, 1).normalize();
            push(monster, out.scale(0.9).add(0, 0.45, 0));
        }
        for (int i = 0; i < 40; i++) {
            double angle = i * Mth.TWO_PI / 40;
            level().sendParticles(ParticleTypes.CLOUD, way.end().x, way.end().y + 0.2, way.end().z, 0, Math.cos(angle), 0.05, Math.sin(angle), 0.8);
        }
        show(ParticleTypes.EXPLOSION, way.end().add(0, 0.5, 0), 4, 1, 0);
        play(SoundEvents.MACE_SMASH_GROUND_HEAVY, way.end(), 1.5F, 0.8F);
    }

    @Override
    public void end() {
        super.end();
        carriage.leave();
    }
}

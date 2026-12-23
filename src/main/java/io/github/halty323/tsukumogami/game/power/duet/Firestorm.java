package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.game.power.Targets;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/** Lantern and broom: a burning whirlwind goes where the player looks, and pulls monsters in. */
final class Firestorm extends RunningDuet {
    static final int SEES_BLOCKS = 32;
    private static final int SECONDS = 10;
    private static final double PULLS_BLOCKS = 8;
    private static final double BURNS_BLOCKS = 3;
    private static final double HEIGHT = 7;
    private static final float DAMAGE_PER_SECOND = 20;
    private static final int TICKS_BETWEEN_BURNS = 10;
    /** Blocks per tick. */
    private static final double SPEED = 0.9;
    private static final double PULL = 0.35;
    private static final ParticleOptions GLOW = new DustColorTransitionOptions(0xFFC23A, 0xD8300C, 3);
    private static final ParticleOptions SMOKE = new DustColorTransitionOptions(0xE0480F, 0x2A1512, 4);
    private Vec3 place;

    Firestorm(ServerPlayer player, Partners partners) {
        super(player, partners, SECONDS * SECOND);
        place = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(3));
        play(SoundEvents.FIRECHARGE_USE, place, 1.5F, 0.5F);
    }

    /** On the ground, wherever the player looks. */
    private Vec3 goal() {
        var hit = player.pick(SEES_BLOCKS, 1, false).getLocation();
        // Whoever aims at a monster wants to hit it, and not the hill behind it.
        var aimed = near(hit, PULLS_BLOCKS).stream().findFirst().map(LivingEntity::position);
        if (aimed.isPresent()) return aimed.get();
        var ground = level().clip(new ClipContext(hit.add(0, 0.5, 0), hit.subtract(0, 24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        return ground.getLocation();
    }

    @Override
    protected boolean act() {
        var way = goal().subtract(place);
        place = way.length() <= SPEED ? place.add(way) : place.add(way.normalize().scale(SPEED));
        draw();
        boolean burns = ticksLeft % TICKS_BETWEEN_BURNS == 0;
        for (var monster : near(place, PULLS_BLOCKS)) {
            var in = place.subtract(monster.position());
            if (burns && in.horizontalDistance() <= BURNS_BLOCKS) burn(monster, DAMAGE_PER_SECOND * TICKS_BETWEEN_BURNS / SECOND);
            if (Targets.isBoss(monster)) continue;
            // Once around while it comes nearer.
            var around = new Vec3(-in.z, 0, in.x).normalize().scale(0.25);
            push(monster, in.multiply(1, 0, 1).normalize().scale(Math.min(PULL, in.horizontalDistance() / 4)).add(around).add(0, 0.05, 0));
        }
        if (ticksLeft % 8 == 0) play(SoundEvents.BLAZE_SHOOT.value(), place, 0.5F, 0.6F);
        return true;
    }

    /** A funnel of glowing dust with flames in it. It's narrow at the ground, and wide where the smoke is. */
    private void draw() {
        for (int i = 0; i < 24; i++) {
            double up = (i + level().getRandom().nextDouble()) / 24;
            double angle = ticksLeft * 0.55 + up * 8 + i % 3 * Mth.TWO_PI / 3;
            double radius = 0.4 + up * up * 3.2;
            var spark = place.add(Math.cos(angle) * radius, up * HEIGHT, Math.sin(angle) * radius);
            show(up > 0.7 ? SMOKE : GLOW, spark, 2, 0.25, 0);
            if (i % 2 != 0) continue;
            level().sendParticles(i % 8 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, spark.x, spark.y, spark.z, 0,
                    -Math.sin(angle), 0.25, Math.cos(angle), 0.12);
        }
        show(ParticleTypes.LARGE_SMOKE, place.add(0, HEIGHT, 0), 2, 1.2, 0.02);
        show(ParticleTypes.LAVA, place.add(0, 0.3, 0), 1, 0.8, 0);
    }
}

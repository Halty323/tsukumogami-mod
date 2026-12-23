package io.github.halty323.tsukumogami.game.power.duet;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Lantern and mirror: a beam of light that jumps from monster to monster. */
final class HallOfFlames extends RunningDuet {
    static final int BLOCKS = 20;
    private static final int JUMPS = 12;
    private static final int TICKS_BETWEEN_JUMPS = 8;
    private static final int JUMP_BLOCKS = 14;
    private static final float DAMAGE = 30;
    private Vec3 light;
    private @Nullable LivingEntity last;
    /** How often it was at each of them. */
    private final Map<LivingEntity, Integer> visits = new HashMap<>();

    HallOfFlames(ServerPlayer player, Partners partners) {
        super(player, partners, JUMPS * TICKS_BETWEEN_JUMPS + 1);
        light = spirit(0);
    }

    @Override
    protected boolean act() {
        if (ticksLeft % TICKS_BETWEEN_JUMPS != 0) return true;
        // From the lantern into the mirror, and from there to the first one.
        if (last == null) {
            line(ParticleTypes.END_ROD, spirit(0), spirit(1), 6);
            light = spirit(1);
        }
        var next = near(light, last == null ? BLOCKS : JUMP_BLOCKS).stream().filter(one -> one != last || visits.size() <= 1).filter(this::isInReach)
                .min(Comparator.<LivingEntity>comparingInt(one -> visits.getOrDefault(one, 0)).thenComparingDouble(one -> one.distanceToSqr(light)));
        if (next.isEmpty()) {
            // It starts again from the mirror, because the next one may be on the other side.
            boolean wasAway = last != null;
            last = null;
            return wasAway;
        }
        var target = next.get();
        var place = target.getBoundingBox().getCenter();
        line(ParticleTypes.END_ROD, light, place, 5);
        line(ParticleTypes.FLAME, light, place, 3);
        flash(place);
        show(ParticleTypes.FLAME, place, 15, 0.3, 0.08);
        play(SoundEvents.AMETHYST_BLOCK_CHIME, place, 1.5F, 0.8F + visits.values().stream().mapToInt(one -> one).sum() * 0.08F);
        play(SoundEvents.FIRECHARGE_USE, place, 0.4F, 1.5F);
        burn(target, DAMAGE);
        visits.merge(target, 1, Integer::sum);
        last = target;
        light = place;
        return true;
    }

    /** Light doesn't go through walls. */
    private boolean isInReach(LivingEntity target) {
        return level().clip(new ClipContext(light, target.getBoundingBox().getCenter(), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player))
                .getType() == HitResult.Type.MISS;
    }
}

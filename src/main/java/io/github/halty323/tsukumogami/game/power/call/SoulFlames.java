package io.github.halty323.tsukumogami.game.power.call;

import io.github.halty323.tsukumogami.core.Call;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.power.SpiritDamage;
import io.github.halty323.tsukumogami.game.power.Targets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** A lantern sends soul flames to the nearest monsters, one after another. */
final class SoulFlames extends RunningCall {
    private static final int TICKS_BETWEEN_FLAMES = 3;
    /** Blocks per tick. */
    private static final double SPEED = 0.9;
    private static final int LONGEST_FLIGHT = 60;

    private static final class Flame {
        private Vec3 place;
        private LivingEntity target;
        private int age;

        private Flame(Vec3 place, LivingEntity target) {
            this.place = place;
            this.target = target;
        }
    }

    private final List<Flame> flying = new ArrayList<>();
    private int flamesLeft;

    SoulFlames(ServerPlayer player, Caller caller) {
        super(player, caller, caller.amount() * TICKS_BETWEEN_FLAMES + LONGEST_FLIGHT, true);
        flamesLeft = caller.amount();
    }

    static boolean isNeeded(ServerPlayer player) {
        return !targets(player).isEmpty();
    }

    /** Those behind a wall are safe. */
    private static List<LivingEntity> targets(ServerPlayer player) {
        return Targets.near(player, player.position(), Call.FLAME_BLOCKS, Integer.MAX_VALUE).stream().filter(player::hasLineOfSight).toList();
    }

    @Override
    protected boolean act() {
        if (flamesLeft > 0 && ticksLeft % TICKS_BETWEEN_FLAMES == 0) {
            var targets = targets(player);
            if (!targets.isEmpty()) {
                // Each one gets a flame before the first one gets its second.
                flying.add(new Flame(spirit(), targets.get((caller().amount() - flamesLeft) % targets.size())));
                flamesLeft--;
                level().playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2F, 1.5F);
            }
        }
        flying.removeIf(flame -> !fly(flame));
        return flamesLeft > 0 || !flying.isEmpty();
    }

    private boolean fly(Flame flame) {
        if (!flame.target.isAlive()) {
            var others = targets(player);
            if (others.isEmpty()) return false;
            flame.target = others.getFirst();
        }
        var way = flame.target.getBoundingBox().getCenter().subtract(flame.place);
        if (++flame.age > LONGEST_FLIGHT) return false;
        if (way.length() <= SPEED) {
            SpiritDamage.hurt(player, flame.target, SpiritDamage.SOUL_FIRE, Call.FLAME_DAMAGE * ServerConfig.strength());
            level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, flame.place.x, flame.place.y, flame.place.z, 12, 0.2, 0.3, 0.2, 0.05);
            level().playSound(null, flame.target.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.4F, 1.6F);
            return false;
        }
        var next = flame.place.add(way.normalize().scale(SPEED));
        for (int i = 1; i <= 3; i++) {
            var spark = flame.place.lerp(next, i / 3.0);
            level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, spark.x, spark.y, spark.z, 1, 0.04, 0.04, 0.04, 0.003);
        }
        flame.place = next;
        return true;
    }
}

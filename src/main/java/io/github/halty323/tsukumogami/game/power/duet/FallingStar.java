package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.game.power.Apparition;
import io.github.halty323.tsukumogami.game.power.Targets;
import io.github.halty323.tsukumogami.game.power.call.HarmlessBolt;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Umbrella and sandals: high up, a short glide to aim, and down as a thunderbolt. */
final class FallingStar extends RunningDuet {
    private static final int HEIGHT = 40;
    private static final int LOWEST = 12;
    private static final int RISE_TICKS = 20;
    private static final int GLIDE_TICKS = 60;
    private static final int LONGEST_DIVE = 60;
    /** Blocks per tick. */
    private static final double DIVES = 3.5;
    private static final double CRASH_BLOCKS = 8;
    private static final float DAMAGE = 80;
    private static final ParticleOptions MARK = new DustParticleOptions(0xFFE36B, 3);
    private static final Vec3 TAIL = new Vec3(0, 12, 0);
    private final Vec3 start;
    private final double height;
    private final Carriage carriage;
    private final Apparition umbrella;
    /** Where it goes down, once that's clear. */
    private @Nullable Vec3 goal;

    FallingStar(ServerPlayer player, Partners partners) {
        super(player, partners, RISE_TICKS + GLIDE_TICKS + LONGEST_DIVE, false);
        start = player.position();
        height = room(player);
        // Something below the player would hide the place where they want to land.
        carriage = new Carriage(player, ItemStack.EMPTY);
        umbrella = Apparition.appear(level(), aboveThePlayer(), Apparition.itemOf(partners.first().spirit()), Apparition.Pose.FLOATING);
        play(SoundEvents.FIREWORK_ROCKET_LAUNCH, start, 1.5F, 0.6F);
        show(ParticleTypes.CLOUD, start, 30, 0.5, 0.15);
    }

    private Vec3 aboveThePlayer() {
        return player.position().add(0, 2.4, 0);
    }

    static boolean hasRoom(ServerPlayer player) {
        return room(player) >= LOWEST;
    }

    /** How many blocks above the player are free. */
    private static double room(ServerPlayer player) {
        int free = 0;
        while (free < HEIGHT && Leap.isFree(player, player.position().add(0, free + 1, 0))) free++;
        return free;
    }

    @Override
    protected boolean act() {
        if (!carriage.carries()) return false;
        umbrella.moveTo(aboveThePlayer());
        int age = RISE_TICKS + GLIDE_TICKS + LONGEST_DIVE - ticksLeft;
        if (age <= RISE_TICKS) {
            carriage.moveTo(start.add(0, height * Mth.sin((float) age / RISE_TICKS * Mth.HALF_PI), 0));
            show(ParticleTypes.ELECTRIC_SPARK, carriage.place(), 4, 0.3, 0.1);
            if (age == RISE_TICKS) {
                carriage.glide();
                player.sendOverlayMessage(Component.translatable("tsukumogami.duet.falling_star.aim"));
            }
            return true;
        }
        if (age < RISE_TICKS + GLIDE_TICKS && !carriage.isOnGround()) {
            carriage.stay();
            aim();
            return true;
        }
        if (goal == null) dive();
        var way = goal.subtract(carriage.place());
        var next = way.length() <= DIVES ? goal : carriage.place().add(way.normalize().scale(DIVES));
        // Behind the player, who wants to see where they are going.
        line(ParticleTypes.ELECTRIC_SPARK, carriage.place().add(TAIL), next.add(TAIL), 6);
        line(ParticleTypes.END_ROD, carriage.place().add(TAIL), next.add(TAIL), 2);
        carriage.moveTo(next);
        if (next != goal) return true;
        crash();
        return false;
    }

    /** A ring around everything that will be hit. */
    private void aim() {
        if (ticksLeft % 4 != 0) return;
        Leap.landing(level(), carriage.place()).ifPresent(place -> {
            for (int i = 0; i < 32; i++) {
                double angle = i * Mth.TWO_PI / 32;
                level().sendParticles(player, MARK, true, true, place.x + Math.cos(angle) * CRASH_BLOCKS, place.y + 0.4,
                        place.z + Math.sin(angle) * CRASH_BLOCKS, 1, 0, 0, 0, 0);
            }
        });
    }

    /** Over the void or a lake of lava, it goes back to where it began. */
    private void dive() {
        carriage.stopGliding();
        goal = Leap.landing(level(), carriage.place()).orElse(start);
        play(SoundEvents.TRIDENT_RIPTIDE_3.value(), carriage.place(), 2, 0.7F);
    }

    private void crash() {
        carriage.unload(goal);
        HarmlessBolt.strike(level(), goal);
        for (var monster : near(goal, CRASH_BLOCKS)) {
            hurt(monster, DAMAGE);
            if (!Targets.isBoss(monster)) push(monster, monster.position().subtract(goal).multiply(1, 0, 1).normalize().scale(1.1).add(0, 0.5, 0));
        }
        show(ParticleTypes.EXPLOSION_EMITTER, goal, 1, 0, 0);
        for (int i = 0; i < 48; i++) {
            double angle = i * Mth.TWO_PI / 48;
            level().sendParticles(ParticleTypes.CLOUD, goal.x, goal.y + 0.2, goal.z, 0, Math.cos(angle), 0.05, Math.sin(angle), 1);
        }
        play(SoundEvents.MACE_SMASH_GROUND_HEAVY, goal, 2, 0.6F);
    }

    @Override
    public void end() {
        super.end();
        umbrella.discard();
        carriage.leave();
    }
}

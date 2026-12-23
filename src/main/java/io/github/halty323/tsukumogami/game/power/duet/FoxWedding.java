package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.core.Duet;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritFactory;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.LookFile;
import io.github.halty323.tsukumogami.game.SpiritNamesFile;
import io.github.halty323.tsukumogami.game.power.Apparition;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Lantern and umbrella: rain out of a clear sky, and a procession of paper lanterns that walks from one monster to the next. The
 * umbrella goes first, as it should be. In Japan, rain in sunshine means that foxes are getting married.
 */
final class FoxWedding extends RunningDuet {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final int SECONDS = 20;
    private static final int GUESTS = 11;
    private static final int SEES_BLOCKS = 16;
    private static final float DAMAGE = 15;
    private static final double BURNS_BLOCKS = 1.8;
    private static final int TICKS_BETWEEN_BURNS = 10;
    private static final float HEALTH_PER_SECOND = 2;
    /** Blocks per tick. */
    private static final double SPEED = 0.32;
    private static final int TICKS_BETWEEN_GUESTS = 4;
    private static final double CIRCLE = 4;
    private static final int RAIN_BLOCKS = 9;
    private static final int DROPS = 12;
    /** Enough for real drops, but the sky stays clear. */
    private static final float DRIZZLE = 0.3F;

    private final List<Apparition> procession = new ArrayList<>();
    /** Where the first one was, the newest place first. */
    private final Deque<Vec3> trail = new ArrayDeque<>();
    private final Map<LivingEntity, Integer> burnt = new HashMap<>();

    FoxWedding(ServerPlayer player, Partners partners) {
        super(player, partners, SECONDS * SECOND, false);
        var start = player.position().add(Vec3.directionFromRotation(0, player.getYRot() - 90).scale(CIRCLE)).add(0, 0.9, 0);
        trail.add(start);
        procession.add(appear(start, partners.second().spirit()));
        procession.add(appear(start, partners.first().spirit()));
        for (int i = 2; i < GUESTS; i++) {
            procession.add(appear(start, SpiritFactory.create(SpiritKind.LANTERN, SpiritNamesFile.names(), 0, RNG).withFace(LookFile.book().randomFace(RNG))));
        }
    }

    private Apparition appear(Vec3 place, Spirit spirit) {
        return Apparition.appear(level(), place, Apparition.itemOf(spirit), Apparition.Pose.FLOATING);
    }

    @Override
    protected boolean act() {
        lead();
        var places = List.copyOf(trail);
        for (int i = 0; i < procession.size(); i++) {
            var place = places.get(Math.min(i * TICKS_BETWEEN_GUESTS, places.size() - 1));
            procession.get(i).moveTo(place.add(0, 0.12 * Math.sin((ticksLeft + i * 5) * 0.4), 0));
            if ((ticksLeft + i) % 5 == 0) show(ParticleTypes.SMALL_FLAME, place.add(0, 0.3, 0), 1, 0.1, 0.005);
            if (i > 0) burnAround(place);
        }
        while (trail.size() > GUESTS * TICKS_BETWEEN_GUESTS) trail.removeLast();
        if (ticksLeft % SECOND == 0) {
            player.heal(HEALTH_PER_SECOND * Duet.strength(partners.level()));
            show(ParticleTypes.HEART, player.getEyePosition().add(0, 0.4, 0), 1, 0.3, 0);
        }
        rain();
        if (ticksLeft % SECOND == 0 && ticksLeft > SECOND) showRain(Math.max(DRIZZLE, level().getRainLevel(1)));
        // Small bells, and a drum for every other step.
        if (ticksLeft % 16 == 0) play(SoundEvents.NOTE_BLOCK_CHIME.value(), trail.getFirst(), 0.7F, ticksLeft % 32 == 0 ? 1.2F : 0.9F);
        if (ticksLeft % 32 == 8) play(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), trail.getFirst(), 0.5F, 0.8F);
        return true;
    }

    /** To the nearest monster that wasn't just visited, or around the player. */
    private void lead() {
        var place = trail.getFirst();
        burnt.replaceAll((monster, ticks) -> ticks - 1);
        burnt.values().removeIf(ticks -> ticks <= 0);
        var next = near(player.position(), SEES_BLOCKS).stream().filter(monster -> !burnt.containsKey(monster) && player.hasLineOfSight(monster))
                .min(Comparator.comparingDouble(monster -> monster.distanceToSqr(place)));
        Vec3 goal;
        if (next.isPresent()) {
            goal = next.get().position().add(0, 0.9, 0);
        } else {
            double angle = ticksLeft * SPEED / CIRCLE;
            goal = player.position().add(Math.cos(angle) * CIRCLE, 0.9, Math.sin(angle) * CIRCLE);
        }
        var way = goal.subtract(place);
        trail.addFirst(way.length() <= SPEED ? goal : place.add(way.normalize().scale(SPEED)));
    }

    private void burnAround(Vec3 place) {
        for (var monster : near(place, BURNS_BLOCKS + 1)) {
            if (burnt.containsKey(monster) || monster.getBoundingBox().distanceToSqr(place) > BURNS_BLOCKS * BURNS_BLOCKS) continue;
            burn(monster, DAMAGE);
            burnt.put(monster, TICKS_BETWEEN_BURNS);
            show(ParticleTypes.SOUL_FIRE_FLAME, monster.getBoundingBox().getCenter(), 12, 0.3, 0.04);
        }
    }

    private void rain() {
        // The others, and players in a desert, only see these drops. They don't fall right in front of anybody's eyes.
        for (int i = 0; i < DROPS; i++) {
            double angle = RNG.nextDouble() * Mth.TWO_PI;
            double distance = RAIN_BLOCKS * (0.4 + 0.6 * RNG.nextDouble());
            show(ParticleTypes.FALLING_WATER, player.position().add(Math.cos(angle) * distance, 5 + RNG.nextDouble() * 3, Math.sin(angle) * distance), 1, 0, 0);
        }
        level().sendParticles(ParticleTypes.WAX_OFF, player.getX(), player.getY() + 3, player.getZ(), 1, RAIN_BLOCKS / 2.0, 2, RAIN_BLOCKS / 2.0, 0);
        if (ticksLeft % 5 == 0) play(SoundEvents.WEATHER_RAIN, player.position(), 0.25F, 1.4F);
    }

    /** Only this player's game believes in it, so it waters no field and puts out no fire. */
    private void showRain(float strength) {
        player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, strength));
    }

    @Override
    public void end() {
        super.end();
        showRain(player.level().getRainLevel(1));
        for (var guest : procession) {
            show(ParticleTypes.POOF, guest.position().add(0, 0.25, 0), 3, 0.1, 0.02);
            guest.discard();
        }
    }
}

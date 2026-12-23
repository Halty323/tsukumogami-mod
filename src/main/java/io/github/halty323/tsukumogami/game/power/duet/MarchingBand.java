package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.game.power.Targets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Lute and sandals: every monster marches behind the player in a line, wherever that goes. */
final class MarchingBand extends RunningDuet {
    private static final int BLOCKS = 16;
    private static final int SECONDS = 15;
    private static final double DISTANCE = 1.4;
    private static final double STEP = 0.25;
    private static final double SPEED = 0.38;
    private static final double JUMP = 0.42;
    private static final double LOST = 32;
    private static final int TICKS_BETWEEN_STEPS = 6;
    private final Guests guests;
    /** In the order of the line. */
    private final List<LivingEntity> line;
    /** Where the player was, the newest place first. */
    private final Deque<Vec3> trail = new ArrayDeque<>();

    MarchingBand(ServerPlayer player, Partners partners) {
        super(player, partners, longer(partners, SECONDS));
        var monsters = marchers(player);
        guests = new Guests(monsters, ticksLeft);
        line = new ArrayList<>(monsters);
        var back = Vec3.directionFromRotation(0, player.getYRot()).scale(-STEP);
        for (int i = 0; i <= places(monsters.size()); i++) trail.addLast(player.position().add(back.scale(i)));
    }

    /** Bosses march to nobody's drum. */
    static List<LivingEntity> marchers(ServerPlayer player) {
        return Targets.near(player, player.position(), BLOCKS, Integer.MAX_VALUE).stream().filter(one -> !Targets.isBoss(one)).toList();
    }

    /** How many places of the trail the line needs. */
    private static int places(int monsters) {
        return (int) ((monsters + 1) * DISTANCE / STEP);
    }

    @Override
    protected boolean act() {
        guests.calm();
        if (player.position().distanceTo(trail.getFirst()) >= STEP) trail.addFirst(player.position());
        while (trail.size() > places(line.size()) + 1) trail.removeLast();
        line.removeIf(one -> !one.isAlive() || one.isRemoved() || one.distanceTo(player) > LOST);
        var places = List.copyOf(trail);
        for (int i = 0; i < line.size(); i++) march(line.get(i), places.get(Math.min((int) ((i + 1) * DISTANCE / STEP), places.size() - 1)));
        if (ticksLeft % TICKS_BETWEEN_STEPS == 0) {
            boolean isLeft = ticksLeft % (TICKS_BETWEEN_STEPS * 2) == 0;
            play(SoundEvents.NOTE_BLOCK_SNARE.value(), player.position(), 0.9F, isLeft ? 0.9F : 1.1F);
            play(SoundEvents.NOTE_BLOCK_FLUTE.value(), player.position(), 0.9F, isLeft ? 1 : 1.33F);
        }
        return !line.isEmpty();
    }

    /** Straight ahead. They look neither left nor right, and not down either. */
    private void march(LivingEntity monster, Vec3 place) {
        var way = place.subtract(monster.position());
        var flat = way.multiply(1, 0, 1);
        double up = monster.getDeltaMovement().y;
        if (monster.isNoGravity()) up = Math.clamp(way.y, -SPEED, SPEED);
        else if (monster.horizontalCollision && monster.onGround() && flat.length() > 0.5) up = JUMP;
        push(monster, flat.length() < 0.1 ? new Vec3(0, up, 0) : flat.normalize().scale(Math.min(SPEED, flat.length())).add(0, up, 0));
        if (flat.length() > 0.2) {
            float turn = (float) (Mth.atan2(flat.z, flat.x) * Mth.RAD_TO_DEG) - 90;
            monster.setYRot(turn);
            monster.setYHeadRot(turn);
            monster.setYBodyRot(turn);
        }
        if ((ticksLeft + monster.getId()) % 16 == 0) show(ParticleTypes.NOTE, monster.getEyePosition().add(0, 0.6, 0), 1, 0.2, 1);
    }

    @Override
    public void end() {
        super.end();
        guests.release();
    }
}

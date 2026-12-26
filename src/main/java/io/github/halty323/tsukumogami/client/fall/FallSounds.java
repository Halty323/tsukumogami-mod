package io.github.halty323.tsukumogami.client.fall;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.Stage;
import io.github.halty323.tsukumogami.core.fall.FallScene;
import io.github.halty323.tsukumogami.core.fall.FallTimeline;
import io.github.halty323.tsukumogami.core.fall.FallTimeline.Cue;
import io.github.halty323.tsukumogami.core.fall.FallTimeline.Moment;
import io.github.halty323.tsukumogami.core.fall.FallTimeline.Thing;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** All of them are Minecraft's own, only slower or lower. */
final class FallSounds {
    private static final SoundEvent WHISPERS = SoundEvent.createVariableRangeEvent(Tsukumogami.id("whispers"));
    private static final SoundEvent BREATH = SoundEvent.createVariableRangeEvent(Tsukumogami.id("breath"));
    private static final SoundEvent SOMETHING_LARGE = SoundEvent.createVariableRangeEvent(Tsukumogami.id("something_large"));
    private static final SoundEvent SOMETHING_LARGER = SoundEvent.createVariableRangeEvent(Tsukumogami.id("something_larger"));
    /** Nothing can be lower than that. */
    private static final float LOWEST = 0.5F;
    /** Notes that belong to an old Japanese scale. */
    private static final float[] LUTE = {0.707F, 0.749F, 0.944F, 1.059F, 1.122F, 1.414F};
    private static final int BETWEEN_NOTES = 27;
    /** So long before and after a room, nothing can be heard. */
    private static final int ROOM_IS_SILENT = 30;

    /** Goes on until the scene is over, and is where the scene says. */
    private static final class Running extends AbstractTickableSoundInstance {
        private final Runnable update;

        Running(SoundEvent sound, boolean isLoop, float volume, float pitch, IntFunction<Vec3> where, FallSounds sounds) {
            super(sound, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            looping = isLoop;
            this.volume = volume;
            this.pitch = pitch;
            update = () -> {
                var player = Minecraft.getInstance().player;
                if (player == null || sounds.isOver) {
                    stop();
                    return;
                }
                var at = player.position().add(where.apply(sounds.now));
                x = at.x;
                y = at.y;
                z = at.z;
                if (isLoop) {
                    float wind = sounds.fall.wind(sounds.now);
                    this.volume = Math.max(0.001F, wind * (0.35F + 0.65F * Math.min(1, sounds.fall.speed(sounds.now) / 22)));
                    this.pitch = 0.7F + 0.45F * this.volume;
                    if (wind <= 0 && sounds.now > 40) stop();
                }
            };
            update.run();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            update.run();
        }
    }

    private final FallTimeline fall;
    private final Passers passers;
    private final LargeOne large;
    private final RandomSource random = RandomSource.create();
    private final List<Integer> rooms = new ArrayList<>();
    private int now;
    private boolean isOver;

    FallSounds(FallTimeline fall, FallScene scene, Passers passers, LargeOne large) {
        this.fall = fall;
        this.passers = passers;
        this.large = large;
        scene.passings().stream().filter(passing -> passing.what().thing() == Thing.ROOM).forEach(passing -> rooms.add(passing.tick()));
    }

    /** By then, Minecraft has stopped all sounds, because the player is somewhere else. */
    void start() {
        Minecraft.getInstance().getMusicManager().stopPlaying();
        Stage.play(new Running(SoundEvents.ELYTRA_FLYING, true, 0.001F, 0.7F, tick -> new Vec3(0, 1, 0), this));
    }

    void tick(int tick) {
        now = tick;
        for (var cue : fall.at(tick)) {
            switch (cue) {
                case Cue.Whisper whisper -> {
                    IntFunction<Vec3> where = time -> passers.whereItIsSaid(whisper, time);
                    boolean isLow = random.nextInt(3) == 0;
                    play(isLow ? BREATH : WHISPERS, isLow ? 0.9F : 0.4F, (isLow ? 0.55F : 0.85F) + 0.3F * random.nextFloat(), where);
                }
                case Cue.Groan groan -> {
                    // Each is closer than the last one, but never suddenly loud.
                    float away = 13 - 3.5F * groan.number();
                    play(groan.number() == 2 ? SOMETHING_LARGER : SOMETHING_LARGE, 0.7F + 0.2F * groan.number(), LOWEST + 0.08F * (3 - groan.number()), time -> large.where(away));
                }
                case Cue.Stop stop -> stop();
                default -> {}
            }
        }
        if (fall.moment(tick) == Moment.LEAKS && tick % BETWEEN_NOTES == 0 && !isBesideRoom(tick)) {
            play(SoundEvents.NOTE_BLOCK_GUITAR.value(), 0.16F, LUTE[random.nextInt(LUTE.length)], time -> new Vec3(3, -5, 4));
        }
    }

    private boolean isBesideRoom(int tick) {
        return rooms.stream().anyMatch(room -> Math.abs(room - tick) < ROOM_IS_SILENT);
    }

    private void play(SoundEvent sound, float volume, float pitch, IntFunction<Vec3> where) {
        Stage.play(new Running(sound, false, volume, pitch, where, this));
    }

    /** Everything, at once. */
    void stop() {
        isOver = true;
        Minecraft.getInstance().getSoundManager().stop();
    }
}

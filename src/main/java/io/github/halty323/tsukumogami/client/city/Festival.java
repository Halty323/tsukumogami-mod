package io.github.halty323.tsukumogami.client.city;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.Stage;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.kakuriyo.Kakuriyo;
import io.github.halty323.tsukumogami.game.kakuriyo.Visits;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Drums and a flute, very far away. Wherever somebody goes, it doesn't get closer. Whoever stands still to listen notices after a while that it has
 * stopped.
 */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class Festival {
    private static final SoundEvent DRUM = SoundEvent.createVariableRangeEvent(Tsukumogami.id("festival_drum"));
    private static final SoundEvent RIM = SoundEvent.createVariableRangeEvent(Tsukumogami.id("festival_rim"));
    private static final SoundEvent BELL = SoundEvent.createVariableRangeEvent(Tsukumogami.id("festival_bell"));
    private static final SoundEvent FLUTE = SoundEvent.createVariableRangeEvent(Tsukumogami.id("festival_flute"));

    private static final int TICKS_PER_STEP = 4;
    private static final int STEPS_PER_BAR = 16;
    private static final int STILL_TICKS = 200;
    /** It begins again only after a few steps. */
    private static final int AGAIN_AFTER = 50;
    private static final double STEP = 0.02;
    private static final float LOUDNESS = 0.14F;

    /** O is a deep beat, o a light one, x the rim of the drum. */
    private static final String[] DRUMS = {"O..o..O.O..oo.x.", "O..o..O.o.x.x.x.", "O..o..O.O..oo.x.", "O.oo.oO.O.O.xxx."};
    private static final String BELLS = "b.bbb.b.b.bbb.b.";
    /** Steps on an old scale of five notes. A dot is a breath, a minus holds the note. */
    private static final String[] TUNES = {"4--34-5-4--2----", "2--34---3-2-1---", "1--23-4-3--2----", "5--65-4-5---4-3-", "4-5-4-3-2---....", "................"};
    private static final int[] SCALE = {-7, -5, -2, 0, 2, 5, 7};

    private static final RandomSource RANDOM = RandomSource.create();
    private static Vec3 last = Vec3.ZERO;
    private static int stillTicks;
    private static int movedTicks;
    private static boolean isPlaying;
    private static int tick;
    private static String tune = TUNES[0];

    private Festival() {}

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || !Kakuriyo.isIn(player) || Stage.isWatching()
                || player.getData(ModAttachments.KAKURIYO).state() == Visits.State.TAKEN) {
            isPlaying = false;
            stillTicks = movedTicks = 0;
            return;
        }
        if (minecraft.isPaused()) return;
        listen(player.position());
        if (isPlaying) play();
    }

    private static void listen(Vec3 here) {
        boolean isStill = here.distanceToSqr(last) < STEP * STEP;
        last = here;
        stillTicks = isStill ? stillTicks + 1 : 0;
        if (!isStill) movedTicks++;
        if (stillTicks >= STILL_TICKS) {
            isPlaying = false;
            movedTicks = 0;
        } else if (!isPlaying && movedTicks >= AGAIN_AFTER) {
            isPlaying = true;
            tick = 0;
        }
    }

    private static void play() {
        int step = tick / TICKS_PER_STEP;
        if (tick++ % TICKS_PER_STEP != 0) return;
        int inBar = step % STEPS_PER_BAR;
        int bar = step / STEPS_PER_BAR;
        // The wind brings it and takes it away again.
        float loud = LOUDNESS * (0.75F + 0.25F * Mth.sin(step * 0.05F));
        if (inBar == 0) tune = TUNES[bar % 4 == 3 ? TUNES.length - 1 - RANDOM.nextInt(2) : RANDOM.nextInt(TUNES.length)];
        switch (DRUMS[bar % DRUMS.length].charAt(inBar)) {
            case 'O' -> note(DRUM, loud, 0.62F);
            case 'o' -> note(DRUM, loud * 0.55F, 0.8F);
            case 'x' -> note(RIM, loud * 0.35F, 0.9F);
            default -> {}
        }
        if (BELLS.charAt(inBar) == 'b') note(BELL, loud * (inBar % 4 == 0 ? 0.16F : 0.09F), 1.5F);
        char note = tune.charAt(inBar);
        if (Character.isDigit(note)) note(FLUTE, loud * 0.8F, pitch(note - '0'));
    }

    private static float pitch(int note) {
        return (float) Math.pow(2, SCALE[note] / 12.0);
    }

    /** From no direction, and equally loud everywhere. Subtitles would show where it comes from, so it's always where the player is. */
    private static void note(SoundEvent sound, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound.location(), SoundSource.AMBIENT, volume, pitch, RANDOM, false, 0,
                SoundInstance.Attenuation.NONE, last.x, last.y, last.z, false));
    }
}

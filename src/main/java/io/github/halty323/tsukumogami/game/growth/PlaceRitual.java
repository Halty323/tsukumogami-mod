package io.github.halty323.tsukumogami.game.growth;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Goes back with an item to where something happened, and listens to what its spirit remembers. */
public final class PlaceRitual {
    /** How far away the small shrine may be, measured without height. */
    public static final int NEAR_ENOUGH = 16;
    private static final int LISTENING_DISTANCE = 8;
    public static final int SECONDS = 15;

    private PlaceRitual() {}

    static void tick(ServerLevel level, SmallShrineBlockEntity shrine, ShrineRitual state) {
        var pos = shrine.getBlockPos();
        var ritual = Rituals.readyFor(shrine.item(), Ritual.Remembered.class).orElseThrow();
        if (!ritual.place().isWithin(NEAR_ENOUGH, Memories.placeOf(level, pos))) return;
        var center = Vec3.atCenterOf(pos);
        var listener = level.getNearestPlayer(center.x, center.y, center.z, LISTENING_DISTANCE, false);
        if (!(listener instanceof ServerPlayer player) || !player.isAlive()) {
            if (state.isRunning()) state.stop(level);
            return;
        }
        var spirit = SpiritItems.spiritOf(shrine.item()).orElseThrow();
        if (!state.isHeldBy(player)) {
            state.stop(level);
            state.start(player, spirit.id());
            level.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 0.6F, 0.7F);
        }
        state.ticks++;
        if (state.ticks % (SECONDS * 20 / 3) == 20) tell(player, spirit, ritual);
        if (state.ticks % 4 == 0) Rituals.sparkle(level, pos, spirit, 2);
        if (state.ticks % 20 == 0) {
            Rituals.showProgress(player, spirit.id(), state.ticks / 20);
            player.sendOverlayMessage(Component.translatable("tsukumogami.ritual.remembered.seconds", state.ticks / 20, SECONDS));
        }
        if (state.ticks >= SECONDS * 20) Rituals.finish(player, shrine);
    }

    /** Only about what happened here, even if the spirit remembers more. */
    private static void tell(ServerPlayer player, Spirit spirit, Ritual.Remembered ritual) {
        var onlyThis = spirit.withNewestMemories(0);
        Speech.sayLine(player, ritual.memory().map(onlyThis::remember).orElse(onlyThis), LineUse.REMEMBER, Rituals.RNG);
    }
}

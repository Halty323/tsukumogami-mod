package io.github.halty323.tsukumogami.game.kakuriyo;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.WellDoor;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.ruin.Ruins;
import java.util.Comparator;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The old wells of the farms. Most of the time, they are only holes with hay in them. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class DryWell {
    private static final int SECOND = 20;
    /** From the top of the rim. */
    private static final int DEEP_ENOUGH = 5;
    /** So much of that is above the shaft. */
    private static final int RIM_HEIGHT = 2;
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    private DryWell() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) return;
        boolean isTimeToTalk = player.tickCount % SECOND == 0;
        // Somebody who jumps down is past it in a moment.
        if (!isTimeToTalk && player.onGround() || Falling.isRunning(player)) return;
        Ruins.shaftNear(player.level(), player.blockPosition()).ifPresent(shaft -> {
            if (isDeepIn(shaft, player.blockPosition()) && goDown(player, middleOf(shaft))) return;
            if (isTimeToTalk) speakAbout(player);
        });
    }

    static boolean isDeepIn(BoundingBox shaft, BlockPos feet) {
        return shaft.isInside(feet) && feet.getY() <= shaft.maxY() + 1 + RIM_HEIGHT - DEEP_ENOUGH;
    }

    /** At the height of the ground around it, where its four columns meet. */
    private static BlockPos middleOf(BoundingBox shaft) {
        return new BlockPos(shaft.getCenter().getX(), shaft.maxY() + 1, shaft.getCenter().getZ());
    }

    /** @return whether it is more than a hole for this player right now */
    public static boolean goDown(ServerPlayer player, BlockPos well) {
        return ServerConfig.isKakuriyoEnabled()
                && WellDoor.isOpen(player.level().getDefaultClockTime(), player.getData(ModAttachments.KAKURIYO).hasBeenThere())
                && friendliest(player).filter(spirit -> MoodLevel.of(spirit.mood()) == MoodLevel.DEVOTED).isPresent()
                && Kakuriyo.enter(player, Optional.of(GlobalPos.of(player.level().dimension(), well)));
    }

    /** Of those who are awake. The living book prefers not to say anything about it. */
    static Optional<Spirit> friendliest(ServerPlayer player) {
        return SpiritItems.awakeCarriedBy(player).stream().map(stack -> SpiritItems.spiritOf(stack).orElseThrow())
                .filter(spirit -> spirit.kind() != SpiritKind.BOOK).max(Comparator.comparingInt(Spirit::mood));
    }

    /** Each of these once a day, because they are the only hints. */
    public static void speakAbout(ServerPlayer player) {
        if (!ServerConfig.isKakuriyoEnabled()) return;
        long time = player.level().getDefaultClockTime();
        long today = Math.floorDiv(time, Mood.TICKS_PER_DAY);
        friendliest(player).ifPresent(spirit -> WellDoor.says(time, player.getData(ModAttachments.KAKURIYO).hasBeenThere(), MoodLevel.of(spirit.mood())).ifPresent(use -> {
            var said = player.getData(ModAttachments.LAST_SAID);
            if (said.getOrDefault(use, -1L) != today && Speech.sayLine(player, spirit, use, RNG)) said.put(use, today);
        }));
    }
}

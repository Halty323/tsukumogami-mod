package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.core.MischiefScheduler;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import java.util.random.RandomGenerator;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** The rarest and worst thing spirits do. It strikes by pure chance and never hurts anyone. */
public final class Terror {
    /** The player hears something first, and has time to look around for it. */
    private static final int TICKS_UNTIL_STARE = 40;
    private static final int STARE_TICKS = 200;

    private Terror() {}

    /** Runs 20 times per second for every player. */
    static void tick(ServerPlayer player, int spirits, RandomGenerator rng) {
        if (spirits >= 2 && ServerConfig.isTerrorEnabled()
                && MischiefScheduler.strikes(ServerConfig.ticksBetweenTerror(), rng)) {
            stare(player, rng);
        }
    }

    /**
     * All spirits fall silent, turn uncanny at once and stare at the player.
     *
     * @return false when it can't happen right now
     */
    public static boolean stare(ServerPlayer player, RandomGenerator rng) {
        var carried = SpiritItems.awakeCarriedBy(player);
        if (carried.size() < 2 || Pranks.isBadMoment(player)) return false;
        player.getData(ModAttachments.SPEECH).clear();
        player.connection.send(new ClientboundStopSoundPacket(null, SoundSource.MUSIC));
        player.connection.send(new ClientboundSoundPacket(SoundEvents.AMBIENT_CAVE, SoundSource.AMBIENT,
                player.getX(), player.getY(), player.getZ(), 1, 1, rng.nextLong()));
        long start = player.level().getGameTime() + TICKS_UNTIL_STARE;
        for (var stack : carried) {
            Expressions.set(stack, new Expression(Expression.Type.UNCANNY, start, STARE_TICKS));
        }
        return true;
    }
}

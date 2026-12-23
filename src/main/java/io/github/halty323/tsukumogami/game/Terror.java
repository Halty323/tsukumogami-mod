package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.core.MischiefScheduler;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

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
        stare(player, carried, rng);
        return true;
    }

    /**
     * What waits behind the last candle. Here the player asked for it, so a single spirit is enough.
     *
     * @param listener the item on the shrine
     * @return whether they stare
     */
    public static boolean stareAfterTheLastTale(ServerPlayer player, ItemStack listener, RandomGenerator rng) {
        if (!ServerConfig.isTerrorEnabled()) return false;
        var all = new ArrayList<>(SpiritItems.awakeCarriedBy(player));
        all.add(listener);
        stare(player, all, rng);
        return true;
    }

    private static void stare(ServerPlayer player, List<ItemStack> spirits, RandomGenerator rng) {
        player.getData(ModAttachments.SPEECH).clear();
        player.connection.send(new ClientboundStopSoundPacket(null, SoundSource.MUSIC));
        player.connection.send(new ClientboundSoundPacket(SoundEvents.AMBIENT_CAVE, SoundSource.AMBIENT,
                player.getX(), player.getY(), player.getZ(), 1, 1, rng.nextLong()));
        long start = player.level().getGameTime() + TICKS_UNTIL_STARE;
        for (var stack : spirits) {
            Expressions.set(stack, new Expression(Expression.Type.UNCANNY, start, STARE_TICKS));
        }
    }
}

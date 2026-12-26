package io.github.halty323.tsukumogami.game.terror;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.core.MischiefScheduler;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.Expressions;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** The rarest and worst things that happen around spirits. They strike by pure chance and never hurt anyone. */
public final class Terror {
    public enum Kind {
        /** All spirits stare at the player. */
        STARE,
        /** Somebody walks behind the player, see {@link FollowerScene}. */
        FOLLOWER
    }

    /** It has struck, and waits for its moment. */
    public record Waiting(Kind kind, int ticksLeft) {
        private static final MapCodec<Waiting> SOMETHING = RecordCodecBuilder.mapCodec(i -> i.group(
                Codecs.TERROR.fieldOf("kind").forGetter(Waiting::kind),
                Codec.INT.fieldOf("ticks_left").forGetter(Waiting::ticksLeft)
        ).apply(i, Waiting::new));
        public static final MapCodec<Optional<Waiting>> CODEC = SOMETHING.codec().optionalFieldOf("waiting");
    }

    /** One hour of playing. After that, it's forgotten. */
    private static final int LONGEST_WAIT = 72_000;
    private static final int TICKS_BETWEEN_LOOKS = 10;
    /** So many out of three are the follower. */
    private static final int FOLLOWERS = 2;

    /** The player hears something first, and has time to look around for it. */
    private static final int TICKS_UNTIL_STARE = 40;
    private static final int STARE_TICKS = 200;

    private Terror() {}

    /** Runs 20 times per second for every player. */
    public static void tick(ServerPlayer player, int spirits, RandomGenerator rng) {
        if (FollowerScene.tick(player)) return;
        var waiting = player.getData(ModAttachments.WAITING_TERROR);
        if (waiting.isPresent()) {
            player.setData(ModAttachments.WAITING_TERROR, waitOn(player, waiting.get(), rng));
        } else if (ServerConfig.isTerrorEnabled() && spirits > 0 && MischiefScheduler.strikes(ServerConfig.ticksBetweenTerror(), rng)) {
            strike(player, spirits, rng);
        }
    }

    /** From now on, it waits for a moment that fits. */
    public static void strike(ServerPlayer player, int spirits, RandomGenerator rng) {
        choose(spirits, rng).ifPresent(kind -> player.setData(ModAttachments.WAITING_TERROR, Optional.of(new Waiting(kind, LONGEST_WAIT))));
    }

    private static Optional<Kind> choose(int spirits, RandomGenerator rng) {
        boolean canStare = spirits >= 2;
        if (!ServerConfig.isFollowerEnabled()) return canStare ? Optional.of(Kind.STARE) : Optional.empty();
        return Optional.of(canStare && rng.nextInt(3) >= FOLLOWERS ? Kind.STARE : Kind.FOLLOWER);
    }

    /** @return what still waits after this tick */
    private static Optional<Waiting> waitOn(ServerPlayer player, Waiting waiting, RandomGenerator rng) {
        if (waiting.ticksLeft() <= 1 || !ServerConfig.isTerrorEnabled()) return Optional.empty();
        if (player.tickCount % TICKS_BETWEEN_LOOKS == 0) {
            boolean happens = switch (waiting.kind()) {
                case STARE -> stare(player, rng);
                case FOLLOWER -> FollowerScene.startWhileWalking(player);
            };
            if (happens) return Optional.empty();
        }
        return Optional.of(new Waiting(waiting.kind(), waiting.ticksLeft() - 1));
    }

    /**
     * All spirits fall silent, turn uncanny at once and stare at the player.
     *
     * @return false when it can't happen right now
     */
    public static boolean stare(ServerPlayer player, RandomGenerator rng) {
        var carried = SpiritItems.awakeCarriedBy(player);
        if (carried.size() < 2 || Pranks.isBadMoment(player) || FollowerScene.isRunning(player)) return false;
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
        stopMusic(player);
        player.connection.send(new ClientboundSoundPacket(SoundEvents.AMBIENT_CAVE, SoundSource.AMBIENT,
                player.getX(), player.getY(), player.getZ(), 1, 1, rng.nextLong()));
        long start = player.level().getGameTime() + TICKS_UNTIL_STARE;
        for (var stack : spirits) {
            Expressions.set(stack, new Expression(Expression.Type.UNCANNY, start, STARE_TICKS));
        }
    }

    static void stopMusic(ServerPlayer player) {
        player.connection.send(new ClientboundStopSoundPacket(null, SoundSource.MUSIC));
    }
}

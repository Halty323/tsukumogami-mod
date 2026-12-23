package io.github.halty323.tsukumogami.game.book;

import io.github.halty323.tsukumogami.core.Conversation;
import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.prank.SnapShut;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** What the living book makes of the mischief around it: it sulks when it's teased, and it warns its friends. Not saved. */
public final class Thoughts {
    /** Long enough to read the warning and wonder. */
    private static final int TICKS_FROM_WARNING_TO_PRANK = 160;
    private static final long TICKS_BETWEEN_WARNINGS = 72_000;
    private static final double SULKS_CHANCE = 0.5;
    private static final long NEVER = Long.MAX_VALUE;

    private long sulksAt = NEVER;
    private long warnedAt = -TICKS_BETWEEN_WARNINGS;
    private @Nullable UUID suspect;

    /** The spirit that the player was warned about does it, and nobody else. */
    public static Optional<UUID> takeSuspect(ServerPlayer player) {
        var thoughts = player.getData(ModAttachments.THOUGHTS);
        var suspect = Optional.ofNullable(thoughts.suspect);
        thoughts.suspect = null;
        return suspect;
    }

    /**
     * Tells a friend who is about to play a prank, at most once in an hour. It never stops anybody.
     *
     * @return the timers with a little time to look around, or empty without a warning
     */
    public static Optional<MischiefState> warn(ServerPlayer player, Spirit prankster, MischiefState timers, RandomGenerator rng) {
        var thoughts = player.getData(ModAttachments.THOUGHTS);
        long now = player.level().getGameTime();
        if (!LivingBook.stage(player).isAtLeast(Friendship.FRIEND) || prankster.kind() == SpiritKind.BOOK
                || now - thoughts.warnedAt < TICKS_BETWEEN_WARNINGS) return Optional.empty();
        var book = LivingBook.carriedBy(player).flatMap(SpiritItems::spiritOf);
        var warning = book.flatMap(spirit -> Speech.linesFor(player, SpiritKind.BOOK).pick(LineUse.BOOK_WARNS, spirit, rng));
        if (warning.isEmpty()) return Optional.empty();
        Speech.say(player, book.get(), warning.get().replace("{name}", prankster.name()));
        thoughts.warnedAt = now;
        thoughts.suspect = prankster.id();
        return Optional.of(timers.with(MischiefKind.PRANK, TICKS_FROM_WARNING_TO_PRANK));
    }

    /** @param ticks until the last word is said */
    public static void listen(ServerPlayer player, Conversation conversation, int ticks, RandomGenerator rng) {
        boolean teasesTheBook = conversation.friendship().contains(Friendship.STRANGER)
                && conversation.roles().stream().anyMatch(role -> role.kind().equals(Optional.of(SpiritKind.BOOK)));
        if (teasesTheBook && rng.nextDouble() < SULKS_CHANCE) {
            player.getData(ModAttachments.THOUGHTS).sulksAt = player.level().getGameTime() + ticks;
        }
    }

    /** Closes itself after somebody has teased it. That's a prank too, so the next one takes its time. */
    public static void sulkIfTeased(ServerPlayer player, RandomGenerator rng) {
        var thoughts = player.getData(ModAttachments.THOUGHTS);
        if (player.level().getGameTime() < thoughts.sulksAt) return;
        thoughts.sulksAt = NEVER;
        var prank = new SnapShut();
        LivingBook.carriedBy(player).filter(book -> ServerConfig.isEnabled(MischiefKind.PRANK) && prank.canRun(player, book)).ifPresent(book -> {
            prank.run(player, book, rng);
            var timers = player.getData(ModAttachments.MISCHIEF);
            player.setData(ModAttachments.MISCHIEF, timers.with(MischiefKind.PRANK, ServerConfig.timings().prank().next(rng)));
        });
    }
}

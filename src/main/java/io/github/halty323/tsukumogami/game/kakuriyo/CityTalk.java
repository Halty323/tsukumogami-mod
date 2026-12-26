package io.github.halty323.tsukumogami.game.kakuriyo;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.Expressions;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;

/** What spirits say about the city. They only whisper there, and nobody plays pranks. */
public final class CityTalk {
    private static final int SECOND = 20;
    private static final int FIRST_WORDS_AFTER = 8 * SECOND;
    private static final int BOOK_AFTER = 40 * SECOND;
    private static final int BETWEEN_REMARKS = 150 * SECOND;
    private static final int BACK_HOME_AFTER = 5 * SECOND;
    private static final int BETWEEN_REQUESTS = 30 * SECOND;
    private static final int SCARED_TICKS = 4 * SECOND;
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    private CityTalk() {}

    /** On the square, after the way down. */
    static void arrive(ServerPlayer player) {
        say(player, LineUse.IN_KAKURIYO, FIRST_WORDS_AFTER);
        LivingBook.carriedBy(player).filter(stack -> !SpiritItems.isAsleep(stack)).flatMap(SpiritItems::spiritOf).filter(spirit -> spirit.kind() == SpiritKind.BOOK)
                .ifPresent(book -> Speech.linesFor(player, SpiritKind.BOOK).pick(LineUse.BOOK_IN_KAKURIYO, book, RNG)
                        .ifPresent(text -> Speech.sayLater(player, book, text, BOOK_AFTER)));
    }

    /** At home again, however they got there. */
    static void comeBack(ServerPlayer player) {
        say(player, LineUse.BACK_HOME, BACK_HOME_AFTER);
        player.setData(ModAttachments.BOOK_WAS_THERE_SINCE, Optional.of(player.level().getGameTime()));
    }

    private static void say(ServerPlayer player, LineUse use, int ticks) {
        DryWell.friendliest(player).ifPresent(spirit -> Speech.linesFor(player, spirit.kind()).pick(use, spirit, RNG)
                .ifPresent(text -> Speech.sayLater(player, spirit, text, ticks)));
    }

    /** Runs 20 times per second for every player who is there, instead of everything else that spirits do. */
    public static void tick(ServerPlayer player) {
        if (player.tickCount % BETWEEN_REMARKS != 0 || !player.getData(ModAttachments.SPEECH).isEmpty()) return;
        var spirits = SpiritItems.awakeCarriedBy(player).stream().map(stack -> SpiritItems.spiritOf(stack).orElseThrow())
                .filter(spirit -> spirit.kind() != SpiritKind.BOOK).toList();
        if (!spirits.isEmpty()) Speech.sayLine(player, spirits.get(RNG.nextInt(spirits.size())), LineUse.IN_KAKURIYO, RNG);
    }

    /** One of them says it, and all of them look worried. */
    static void askNotToBreak(ServerPlayer player) {
        long now = player.level().getGameTime();
        var said = player.getData(ModAttachments.LAST_SAID);
        if (said.containsKey(LineUse.PLEASE_DONT_BREAK) && Math.abs(now - said.get(LineUse.PLEASE_DONT_BREAK)) < BETWEEN_REQUESTS) return;
        said.put(LineUse.PLEASE_DONT_BREAK, now);
        SpiritItems.awakeCarriedBy(player).forEach(stack -> Expressions.scare(stack, now, SCARED_TICKS));
        DryWell.friendliest(player).ifPresent(spirit -> Speech.sayLine(player, spirit, LineUse.PLEASE_DONT_BREAK, RNG));
    }
}

package io.github.halty323.tsukumogami.game.book;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.growth.Rituals;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentType;

/** Something that the living book has on its mind, and says in the evening. */
public final class EveningWords {
    private static final int SECOND = 20;
    private static final int NOT_BEFORE = 5 * 60 * SECOND;
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    private EveningWords() {}

    /**
     * Runs 20 times per second for every player.
     *
     * @param since when it has happened, such as {@link ModAttachments#BOOK_KNOWS_SINCE}
     */
    public static void tick(ServerPlayer player, Supplier<AttachmentType<Optional<Long>>> since, LineUse words) {
        if (player.tickCount % SECOND != 0) return;
        var happened = player.getData(since);
        if (happened.isEmpty() || player.level().getGameTime() - happened.get() < NOT_BEFORE || !Rituals.isNow(Ritual.TimeOfDay.EVENING, player.level())) return;
        var book = LivingBook.carriedBy(player).filter(stack -> !SpiritItems.isAsleep(stack)).flatMap(SpiritItems::spiritOf);
        if (book.filter(spirit -> spirit.kind() == SpiritKind.BOOK && Speech.sayLine(player, spirit, words, RNG)).isPresent()) {
            player.setData(since, Optional.empty());
        }
    }
}

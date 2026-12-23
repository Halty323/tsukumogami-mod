package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.Conversation;
import io.github.halty323.tsukumogami.core.LineBook;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import java.util.function.UnaryOperator;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Lets spirits talk to one player through chat. */
public final class Speech {
    private static final ChatFormatting[] COLORS = {
            ChatFormatting.GOLD, ChatFormatting.AQUA, ChatFormatting.GREEN,
            ChatFormatting.LIGHT_PURPLE, ChatFormatting.YELLOW, ChatFormatting.RED};

    public record Pending(Spirit spirit, String text, long at) {}

    private static final int TICKS_BETWEEN_LINES = 60;

    private Speech() {}

    public static void say(ServerPlayer player, Spirit spirit, String text) {
        player.sendSystemMessage(Component.literal("<").append(nameOf(spirit)).append("> " + text));
    }

    /** Everything that a spirit of this kind could say to this player. */
    public static LineBook linesFor(ServerPlayer player, SpiritKind kind) {
        return LineLoader.book(kind, LivingBook.stage(player));
    }

    /** @return false when the spirit has nothing to say */
    public static boolean sayLine(ServerPlayer player, Spirit spirit, LineUse use, RandomGenerator rng) {
        return sayLine(player, spirit, use, rng, UnaryOperator.identity());
    }

    /** @param words puts names and numbers where the line has gaps for them */
    public static boolean sayLine(ServerPlayer player, Spirit spirit, LineUse use, RandomGenerator rng, UnaryOperator<String> words) {
        var line = linesFor(player, spirit.kind()).pick(use, spirit, rng);
        line.ifPresent(text -> say(player, spirit, words.apply(text)));
        return line.isPresent();
    }

    public static void sayLater(ServerPlayer player, Spirit spirit, String text, int ticks) {
        player.getData(ModAttachments.SPEECH).add(new Pending(spirit, text, player.level().getGameTime() + ticks));
    }

    /** One line after another. @return ticks until the last word is said */
    public static int converse(ServerPlayer player, Conversation.Cast cast) {
        var lines = cast.conversation().lines();
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            sayLater(player, cast.actors().get(line.role()).spirit(), line.text(), i * TICKS_BETWEEN_LINES);
        }
        return lines.size() * TICKS_BETWEEN_LINES;
    }

    static void sayWhatIsDue(ServerPlayer player) {
        var pending = player.getData(ModAttachments.SPEECH);
        long now = player.level().getGameTime();
        for (var line : pending) {
            if (line.at() <= now) say(player, line.spirit(), line.text());
        }
        pending.removeIf(line -> line.at() <= now);
    }

    /** The spirit's name in its own colour, which never changes. */
    public static Component nameOf(Spirit spirit) {
        var color = COLORS[Math.floorMod(spirit.id().hashCode(), COLORS.length)];
        return Component.literal(spirit.name()).withStyle(color);
    }
}

package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.Conversation;
import io.github.halty323.tsukumogami.core.LineBook;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import io.github.halty323.tsukumogami.game.kakuriyo.Falling;
import io.github.halty323.tsukumogami.game.kakuriyo.Kakuriyo;
import io.github.halty323.tsukumogami.game.kakuriyo.TakenAway;
import io.github.halty323.tsukumogami.game.machine.copy.CopyVoice;
import io.github.halty323.tsukumogami.game.terror.FollowerScene;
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

    /** @param echo whether it only repeats something. Nobody repeats that again */
    public record Pending(Component speaker, String text, long at, boolean echo) {}

    private static final int TICKS_BETWEEN_LINES = 60;
    private static final int LONGEST_REMEMBERED = 80;
    private static final int MOST_REMEMBERED = 12;

    private Speech() {}

    public static void say(ServerPlayer player, Spirit spirit, String text) {
        say(player, nameOf(spirit), text, false);
    }

    private static void say(ServerPlayer player, Component speaker, String text, boolean isEcho) {
        if (FollowerScene.isRunning(player) || Falling.isRunning(player) || TakenAway.isRunning(player)) {
            // Nobody dares to. It isn't forgotten, though.
            player.getData(ModAttachments.SPEECH).add(new Pending(speaker, text, player.level().getGameTime(), isEcho));
            return;
        }
        if (Kakuriyo.isIn(player)) {
            whisper(player, speaker, Component.literal(text));
            if (!isEcho) remember(player, text);
            return;
        }
        tell(player, speaker, text);
        if (isEcho) return;
        remember(player, text);
        CopyVoice.hear(player, text, RandomGenerator.getDefault());
    }

    private static void tell(ServerPlayer player, Component speaker, String text) {
        player.sendSystemMessage(Component.literal("<").append(speaker).append("> " + text));
    }

    /** Right now, even though everybody else keeps quiet. */
    public static void sayAnyway(ServerPlayer player, Spirit spirit, LineUse use, RandomGenerator rng) {
        linesFor(player, spirit.kind()).pick(use, spirit, rng).ifPresent(text -> tell(player, nameOf(spirit), text));
    }

    /** So quietly that nobody repeats it, and also when everybody else is silent. It looks like a message from another player. */
    public static void whisper(ServerPlayer player, Component speaker, Component text) {
        player.sendSystemMessage(Component.translatable("commands.message.display.incoming", speaker, text).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** Something in a mirror may say it once more. */
    private static void remember(ServerPlayer player, String text) {
        var heard = player.getData(ModAttachments.HEARD);
        if (text.length() > LONGEST_REMEMBERED || heard.contains(text)) return;
        heard.add(text);
        if (heard.size() > MOST_REMEMBERED) heard.removeFirst();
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
        player.getData(ModAttachments.SPEECH).add(new Pending(nameOf(spirit), text, player.level().getGameTime() + ticks, false));
    }

    /** For a voice that is no spirit. */
    public static void echoLater(ServerPlayer player, Component speaker, String text, int ticks) {
        player.getData(ModAttachments.SPEECH).add(new Pending(speaker, text, player.level().getGameTime() + ticks, true));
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
        var due = pending.stream().filter(line -> line.at() <= now).toList();
        pending.removeAll(due);
        // An echo of these can be the next one in the list.
        for (var line : due) say(player, line.speaker(), line.text(), line.echo());
    }

    /** The spirit's name in its own colour, which never changes. */
    public static Component nameOf(Spirit spirit) {
        var color = COLORS[Math.floorMod(spirit.id().hashCode(), COLORS.length)];
        return Component.literal(spirit.name()).withStyle(color);
    }
}

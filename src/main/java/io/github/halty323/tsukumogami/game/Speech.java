package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Spirit;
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

    private Speech() {}

    public static void say(ServerPlayer player, Spirit spirit, String text) {
        player.sendSystemMessage(Component.literal("<").append(nameOf(spirit)).append("> " + text));
    }

    /** @return false when the spirit has nothing to say */
    public static boolean sayLine(ServerPlayer player, Spirit spirit, LineUse use, RandomGenerator rng) {
        var line = LineLoader.book(spirit.kind()).pick(use, spirit, rng);
        line.ifPresent(text -> say(player, spirit, text));
        return line.isPresent();
    }

    public static void sayLater(ServerPlayer player, Spirit spirit, String text, int ticks) {
        player.getData(ModAttachments.SPEECH).add(new Pending(spirit, text, player.level().getGameTime() + ticks));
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

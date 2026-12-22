package io.github.halty323.tsukumogami.game;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.SpiritKind;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;

/** {@code /tsukumogami}, for operators who test the mod. */
final class ModCommands {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    private ModCommands() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var give = Commands.literal("give");
        for (var kind : SpiritKind.values()) {
            give.then(Commands.literal(Codecs.lowerCase(kind)).executes(c -> give(c.getSource(), kind)));
        }
        var trigger = Commands.literal("trigger");
        for (var kind : MischiefKind.values()) {
            trigger.then(Commands.literal(Codecs.lowerCase(kind)).executes(c -> trigger(c.getSource(), player -> Mischief.run(player, kind, RNG))));
        }
        trigger.then(Commands.literal("stare").executes(c -> trigger(c.getSource(), player -> Terror.stare(player, RNG))));
        dispatcher.register(Commands.literal("tsukumogami")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(give)
                .then(Commands.literal("inspect").executes(c -> inspect(c.getSource())))
                .then(trigger));
    }

    private static int give(CommandSourceStack source, SpiritKind kind) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var stack = new ItemStack(ModItems.of(kind).get());
        if (!player.getInventory().add(stack)) player.drop(stack, false, Prediction.SERVER_ONLY);
        return 1;
    }

    private static int inspect(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var carried = SpiritItems.carriedBy(player);
        for (var stack : carried) {
            var spirit = SpiritItems.spiritOf(stack).orElseThrow();
            source.sendSuccess(() -> Component.empty().append(Speech.nameOf(spirit)).append(
                    ": " + Codecs.lowerCase(spirit.kind()) + ", " + Codecs.lowerCase(spirit.temperament()) + ", "
                            + Codecs.lowerCase(spirit.quirk()) + ", mood " + spirit.mood()), false);
            for (var memory : spirit.memories()) {
                source.sendSuccess(() -> Component.literal("  " + Codecs.lowerCase(memory.type()) + ": " + memory.detail()), false);
            }
        }
        var timers = player.getData(ModAttachments.MISCHIEF);
        source.sendSuccess(() -> Component.literal("Minutes left: prank " + timers.prankIn() / 1_200
                + ", cryptic " + timers.crypticIn() / 1_200 + ", conversation " + timers.conversationIn() / 1_200
                + ", chatter " + timers.chatterIn() / 1_200), false);
        return carried.size();
    }

    private static int trigger(CommandSourceStack source, Predicate<ServerPlayer> event) throws CommandSyntaxException {
        if (event.test(source.getPlayerOrException())) return 1;
        source.sendFailure(Component.translatable("tsukumogami.command.cannot_trigger"));
        return 0;
    }
}

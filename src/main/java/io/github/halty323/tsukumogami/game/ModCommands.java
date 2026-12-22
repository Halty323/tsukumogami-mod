package io.github.halty323.tsukumogami.game;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.GearParts;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.core.SpiritFactory;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.gear.CraftsmansBenchMenu;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.gear.GearMaterials;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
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
        for (var type : CraftsmansBenchMenu.TYPES) give.then(giveGear(type));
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
        give(player, new ItemStack(ModItems.of(kind).get()));
        return 1;
    }

    /** {@code give <gear> <main> <second> <binding> [spirit]} */
    private static LiteralArgumentBuilder<CommandSourceStack> giveGear(BodyType type) {
        var binding = material(type, PartSlot.BINDING).executes(c -> giveGear(c, type, Optional.empty()));
        for (var kind : SpiritKind.values()) {
            binding.then(Commands.literal(Codecs.lowerCase(kind)).executes(c -> giveGear(c, type, Optional.of(kind))));
        }
        return Commands.literal(Codecs.lowerCase(type))
                .then(material(type, PartSlot.MAIN).then(material(type, PartSlot.SECOND).then(binding)));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> material(BodyType type, PartSlot slot) {
        return Commands.argument(Codecs.lowerCase(slot), StringArgument.word()).suggests(SuggestionProviders.serverOnly((server, c, builder) ->
                SuggestionContext.suggest(GearMaterials.all().entrySet().stream()
                        .filter(entry -> entry.getValue().fits(slot, type)).map(Map.Entry::getKey), builder)));
    }

    private static int giveGear(CommandContext<CommandSourceStack> context, BodyType type, Optional<SpiritKind> spirit)
            throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var names = new String[PartSlot.values().length];
        for (var slot : PartSlot.values()) {
            var name = StringArgument.getString(context, Codecs.lowerCase(slot));
            var material = GearMaterials.all().get(name);
            if (material == null || !material.fits(slot, type)) {
                context.getSource().sendFailure(Component.translatable("tsukumogami.command.wrong_material", name));
                return 0;
            }
            names[slot.ordinal()] = name;
        }
        var stack = GearItems.create(type, new GearParts(names[0], names[1], names[2]), RNG);
        spirit.ifPresent(kind -> SpiritItems.setSpirit(stack, SpiritFactory.create(kind, player.level().getGameTime(), RNG)
                .withFace(LookFile.book().randomFace(RNG))));
        give(player, stack);
        return 1;
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false, Prediction.SERVER_ONLY);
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

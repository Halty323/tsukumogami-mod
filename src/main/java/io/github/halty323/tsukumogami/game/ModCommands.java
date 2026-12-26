package io.github.halty323.tsukumogami.game;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.GearParts;
import io.github.halty323.tsukumogami.core.Growth;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritFactory;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Temperament;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import io.github.halty323.tsukumogami.game.gear.CraftsmansBenchMenu;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.gear.GearMaterials;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.kakuriyo.City;
import io.github.halty323.tsukumogami.game.kakuriyo.Kakuriyo;
import io.github.halty323.tsukumogami.game.kakuriyo.TakenAway;
import io.github.halty323.tsukumogami.game.machine.MachinePranks;
import io.github.halty323.tsukumogami.game.machine.Place;
import io.github.halty323.tsukumogami.game.power.call.Calls;
import io.github.halty323.tsukumogami.game.power.duet.Duets;
import io.github.halty323.tsukumogami.game.terror.FollowerScene;
import io.github.halty323.tsukumogami.game.terror.Terror;
import io.github.halty323.tsukumogami.game.upgrade.Dreams;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.random.RandomGenerator;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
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
    private static final int TICKS_PER_MINUTE = 1_200;

    private ModCommands() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var give = Commands.literal("give");
        for (var kind : SpiritKind.relics()) {
            give.then(withPersonality(Commands.literal(Codecs.lowerCase(kind)), (c, personality) -> give(c, kind, personality)));
        }
        for (var type : CraftsmansBenchMenu.TYPES) give.then(giveGear(type));
        var trigger = Commands.literal("trigger");
        for (var kind : MischiefKind.values()) {
            trigger.then(Commands.literal(Codecs.lowerCase(kind)).executes(c -> trigger(c.getSource(), player -> Mischief.run(player, kind, RNG))));
        }
        trigger.then(Commands.literal("stare").executes(c -> trigger(c.getSource(), player -> Terror.stare(player, RNG))));
        trigger.then(Commands.literal("follower").executes(c -> follower(c.getSource())));
        for (var trick : MachinePranks.Trick.values()) {
            trigger.then(Commands.literal(Codecs.lowerCase(trick)).executes(c -> trigger(c.getSource(),
                    player -> Place.seatsOf(player).stream().findFirst().filter(seat -> MachinePranks.run(player, seat, trick, RNG)).isPresent())));
        }
        var grow = Commands.literal("grow").then(Commands.argument("minutes", IntegerArgument.integer(1, 1_000))
                .executes(c -> grow(c.getSource(), IntegerArgument.getInteger(c, "minutes"))));
        var rarity = Commands.literal("rarity");
        for (var each : Rarity.values()) {
            rarity.then(Commands.literal(Codecs.lowerCase(each)).executes(c -> rarity(c.getSource(), each)));
        }
        var mood = Commands.literal("mood").then(Commands.argument("mood", IntegerArgument.integer(Spirit.MIN_MOOD, Spirit.MAX_MOOD))
                .executes(c -> mood(c.getSource(), IntegerArgument.getInteger(c, "mood"))));
        var friendship = Commands.literal("friendship");
        for (var stage : Friendship.values()) {
            friendship.then(Commands.literal(Codecs.lowerCase(stage)).executes(c -> friendship(c.getSource(), stage)));
        }
        var knowledge = Commands.literal("knowledge");
        for (var id : List.of(Knowledge.LUCKY_STEEL, Knowledge.JEWEL_STEEL)) {
            knowledge.then(Commands.literal(id).executes(c -> Knowledge.learn(c.getSource().getPlayerOrException(), id) ? 1 : 0));
        }
        var kakuriyo = Commands.literal("kakuriyo")
                .then(Commands.literal("enter").executes(c -> trigger(c.getSource(), player -> Kakuriyo.enter(player, Optional.empty()))))
                .then(Commands.literal("leave").executes(c -> trigger(c.getSource(), Kakuriyo::goHome)))
                .then(Commands.literal("taken").executes(c -> trigger(c.getSource(), TakenAway::take)))
                .then(Commands.literal("first").executes(c -> {
                    Kakuriyo.forget(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("rebuild").executes(c -> {
                    var level = c.getSource().getServer().getLevel(Kakuriyo.LEVEL);
                    if (level == null) return 0;
                    City.buildAgain(level);
                    return 1;
                }));
        dispatcher.register(Commands.literal("tsukumogami")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(give)
                .then(Commands.literal("inspect").executes(c -> inspect(c.getSource())))
                .then(grow)
                .then(rarity)
                .then(mood)
                .then(friendship)
                .then(knowledge)
                .then(Commands.literal("befriend").executes(c -> bond(c.getSource(), false)))
                .then(Commands.literal("rival").executes(c -> bond(c.getSource(), true)))
                .then(Commands.literal("call").executes(c -> call(c.getSource())))
                .then(Commands.literal("duet").executes(c -> duet(c.getSource())))
                .then(Commands.literal("dream").executes(c -> dream(c.getSource())))
                .then(kakuriyo)
                .then(trigger));
    }

    /** What to do for the player once it's clear how the spirit should be. */
    private interface Giver {
        int give(CommandContext<CommandSourceStack> context, UnaryOperator<Spirit> personality) throws CommandSyntaxException;
    }

    /** {@code … [temperament] [quirk]}. What nobody asks for is up to chance. */
    private static LiteralArgumentBuilder<CommandSourceStack> withPersonality(LiteralArgumentBuilder<CommandSourceStack> spirit, Giver giver) {
        spirit.executes(c -> giver.give(c, UnaryOperator.identity()));
        for (var temperament : Temperament.values()) {
            var next = Commands.literal(Codecs.lowerCase(temperament))
                    .executes(c -> giver.give(c, one -> one.withPersonality(temperament, one.quirk())));
            for (var quirk : Quirk.values()) {
                next.then(Commands.literal(Codecs.lowerCase(quirk)).executes(c -> giver.give(c, one -> one.withPersonality(temperament, quirk))));
            }
            spirit.then(next);
        }
        return spirit;
    }

    private static Spirit newSpirit(CommandContext<CommandSourceStack> context, SpiritKind kind) {
        return SpiritFactory.create(kind, SpiritNamesFile.names(), context.getSource().getLevel().getGameTime(), RNG)
                .withFace(LookFile.book().randomFace(RNG));
    }

    private static int give(CommandContext<CommandSourceStack> context, SpiritKind kind, UnaryOperator<Spirit> personality)
            throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var stack = new ItemStack(ModItems.of(kind).get());
        SpiritItems.setSpirit(stack, personality.apply(newSpirit(context, kind)));
        give(player, stack);
        return 1;
    }

    /** As if the player had pressed the key, but without waiting for the spirit. */
    private static int call(CommandSourceStack source) throws CommandSyntaxException {
        Calls.call(source.getPlayerOrException(), true);
        return 1;
    }

    /** The same for two friends. */
    private static int duet(CommandSourceStack source) throws CommandSyntaxException {
        return Duets.start(source.getPlayerOrException(), true) ? 1 : 0;
    }

    /** {@code give <gear> <main> <second> <binding> [spirit] [temperament] [quirk]} */
    private static LiteralArgumentBuilder<CommandSourceStack> giveGear(BodyType type) {
        var binding = material(type, PartSlot.BINDING).executes(c -> giveGear(c, type, Optional.empty()));
        for (var kind : SpiritKind.relics()) {
            binding.then(withPersonality(Commands.literal(Codecs.lowerCase(kind)), (c, personality) -> giveGear(c, type,
                    Optional.of(personality.apply(newSpirit(c, kind))))));
        }
        return Commands.literal(Codecs.lowerCase(type))
                .then(material(type, PartSlot.MAIN).then(material(type, PartSlot.SECOND).then(binding)));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> material(BodyType type, PartSlot slot) {
        return Commands.argument(Codecs.lowerCase(slot), StringArgument.word()).suggests(SuggestionProviders.serverOnly((server, c, builder) ->
                SuggestionContext.suggest(GearMaterials.all().entrySet().stream()
                        .filter(entry -> entry.getValue().fits(slot, type)).map(Map.Entry::getKey), builder)));
    }

    private static int giveGear(CommandContext<CommandSourceStack> context, BodyType type, Optional<Spirit> spirit)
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
        spirit.ifPresent(one -> SpiritItems.setSpirit(stack, one));
        give(player, stack);
        return 1;
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false, Prediction.SERVER_ONLY);
    }

    /** As if the item in the hand had been used for so long. */
    private static int grow(CommandSourceStack source, int minutes) throws CommandSyntaxException {
        var stack = source.getPlayerOrException().getMainHandItem();
        if (!(stack.getItem() instanceof GearItem)) return holdsNothingFitting(source);
        stack.set(ModComponents.GROWTH.get(), GrowthTracker.growthOf(stack).afterUse(minutes * TICKS_PER_MINUTE));
        return 1;
    }

    /** As if the rituals until then had been held. */
    private static int rarity(CommandSourceStack source, Rarity rarity) throws CommandSyntaxException {
        var stack = source.getPlayerOrException().getMainHandItem();
        if (!(stack.getItem() instanceof GearItem)) return holdsNothingFitting(source);
        stack.set(ModComponents.GROWTH.get(), new Growth(rarity, 0));
        return 1;
    }

    private static int mood(CommandSourceStack source, int mood) throws CommandSyntaxException {
        var stack = source.getPlayerOrException().getMainHandItem();
        if (SpiritItems.spiritOf(stack).isEmpty()) return holdsNothingFitting(source);
        SpiritItems.update(stack, spirit -> spirit.withMood(mood));
        return 1;
    }

    /** Between the player and their living book, whatever they have done. */
    private static int friendship(CommandSourceStack source, Friendship stage) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        LivingBook.arrive(player);
        LivingBook.showScene(player, LivingBook.carriedBy(player).orElseThrow(), stage);
        return 1;
    }

    /** The dream of its machine, without a bed. */
    private static int dream(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof GearItem) || SpiritItems.spiritOf(stack).isEmpty()) return holdsNothingFitting(source);
        Dreams.show(player, stack);
        return 1;
    }

    private static int holdsNothingFitting(CommandSourceStack source) {
        source.sendFailure(Component.translatable("tsukumogami.command.hold_gear"));
        return 0;
    }

    private static int inspect(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var carried = SpiritItems.carriedBy(player);
        for (var stack : carried) {
            var spirit = SpiritItems.spiritOf(stack).orElseThrow();
            source.sendSuccess(() -> Component.empty().append(Speech.nameOf(spirit)).append(
                    ": " + Codecs.lowerCase(spirit.kind()) + ", " + Codecs.lowerCase(spirit.temperament()) + ", "
                            + Codecs.lowerCase(spirit.quirk()) + ", mood " + spirit.mood()), false);
            if (stack.getItem() instanceof GearItem) {
                var growth = GrowthTracker.growthOf(stack);
                source.sendSuccess(() -> Component.literal("  " + Codecs.lowerCase(growth.rarity()) + ", used for "
                        + growth.usedTicks() / TICKS_PER_MINUTE + " minutes"), false);
            }
            for (var memory : spirit.memories()) {
                source.sendSuccess(() -> Component.literal("  " + Codecs.lowerCase(memory.type()) + ": " + memory.detail()), false);
            }
        }
        var timers = player.getData(ModAttachments.MISCHIEF);
        source.sendSuccess(() -> Component.literal("Minutes left: prank " + timers.prankIn() / TICKS_PER_MINUTE
                + ", cryptic " + timers.crypticIn() / TICKS_PER_MINUTE + ", conversation " + timers.conversationIn() / TICKS_PER_MINUTE
                + ", chatter " + timers.chatterIn() / TICKS_PER_MINUTE), false);
        return carried.size();
    }

    /** Everybody whom the player holds or wears. */
    private static int bond(CommandSourceStack source, boolean rivals) throws CommandSyntaxException {
        int pairs = BondKeeper.make(source.getPlayerOrException(), rivals);
        if (pairs == 0) source.sendFailure(Component.translatable("tsukumogami.command.needs_two"));
        return pairs;
    }

    /** Says what is missing, because there are many conditions. */
    private static int follower(CommandSourceStack source) throws CommandSyntaxException {
        var missing = FollowerScene.start(source.getPlayerOrException());
        missing.ifPresent(one -> source.sendFailure(one.text()));
        return missing.isEmpty() ? 1 : 0;
    }

    private static int trigger(CommandSourceStack source, Predicate<ServerPlayer> event) throws CommandSyntaxException {
        if (event.test(source.getPlayerOrException())) return 1;
        source.sendFailure(Component.translatable("tsukumogami.command.cannot_trigger"));
        return 0;
    }
}

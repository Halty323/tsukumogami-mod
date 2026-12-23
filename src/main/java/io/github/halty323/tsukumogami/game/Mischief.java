package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.Actor;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Look;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.MischiefScheduler;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritChooser;
import io.github.halty323.tsukumogami.core.SpiritFactory;
import io.github.halty323.tsukumogami.core.SpiritNames;
import io.github.halty323.tsukumogami.game.book.Thoughts;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import io.github.halty323.tsukumogami.game.prank.RefuseSwing;
import io.github.halty323.tsukumogami.game.prank.RenameItself;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The daily life of a player's spirits. */
public final class Mischief {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final int TICKS_PER_MINUTE = 1_200;
    private static final int TICKS_BETWEEN_CONVERSATION_LINES = 60;

    private Mischief() {}

    /** Runs 20 times per second for every player. */
    public static void tick(ServerPlayer player) {
        wakeNewSpirits(player);
        var carried = SpiritItems.carriedBy(player);
        long now = player.level().getGameTime();
        for (var stack : carried) {
            giveName(player, stack);
            RenameItself.restoreIfOver(stack, now);
            RefuseSwing.endIfOver(stack, now);
            spendTime(stack, now);
        }
        if (player.tickCount % 20 == 0) Memories.trackTrips(player);
        Speech.sayWhatIsDue(player);
        Thoughts.sulkIfTeased(player, RNG);
        int awake = SpiritItems.awakeCarriedBy(player).size();
        runTimers(player, awake);
        Terror.tick(player, awake, RNG);
    }

    private static void wakeNewSpirits(ServerPlayer player) {
        for (var stack : player.getInventory()) {
            if (!(stack.getItem() instanceof SpiritItem item)) continue;
            giveLook(stack, item.body());
            if (SpiritItems.spiritOf(stack).isPresent() || stack.has(ModComponents.EMPTIED.get())) continue;
            var spirit = SpiritFactory.create(item.kind(), SpiritNamesFile.names(), player.level().getGameTime(), RNG)
                    .withFace(LookFile.book().randomFace(RNG));
            SpiritItems.setSpirit(stack, spirit);
            Speech.sayLine(player, spirit, LineUse.WAKE, RNG);
        }
    }

    /** Also reaches items from versions that had no looks yet. */
    private static void giveLook(ItemStack stack, BodyType type) {
        if (!stack.has(ModComponents.BODY_LOOK.get())) {
            stack.set(ModComponents.BODY_LOOK.get(), LookFile.book().randomBody(type, RNG));
        }
        if (SpiritItems.spiritOf(stack).filter(spirit -> spirit.face().equals(Look.EMPTY)).isPresent()) {
            SpiritItems.update(stack, spirit -> spirit.withFace(LookFile.book().randomFace(RNG)));
        }
    }

    /** Up to version 0.6.0, spirits had no real names. Notebooks know the new one too. */
    static void giveName(ServerPlayer player, ItemStack stack) {
        var spirit = SpiritItems.spiritOf(stack).orElseThrow();
        if (!SpiritNames.hasNoName(spirit)) return;
        var name = SpiritNamesFile.names().nameFor(spirit.kind(), spirit.id());
        SpiritItems.setSpirit(stack, spirit.withName(name));
        for (var reader : player.level().getServer().getPlayerList().getPlayers()) {
            var notes = reader.getData(ModAttachments.NOTES);
            if (notes.page(spirit.id()).isPresent()) reader.setData(ModAttachments.NOTES, notes.rename(spirit.id(), name));
        }
    }

    /** Once per minute, so the item isn't sent to the client all the time. */
    private static void spendTime(ItemStack stack, long now) {
        long lastCarried = SpiritItems.spiritOf(stack).orElseThrow().lastCarried();
        // The clock runs backwards when an item was brought over from another world.
        if (now >= lastCarried && now - lastCarried < TICKS_PER_MINUTE) return;
        SpiritItems.update(stack, spirit -> Mood.afterCarriedMinute(Mood.afterReunion(spirit, now)));
    }

    private static void runTimers(ServerPlayer player, int spirits) {
        var before = player.getData(ModAttachments.MISCHIEF);
        var tick = MischiefScheduler.tick(before, spirits, ServerConfig.timings(), RNG);
        var next = tick.next();
        if (tick.due().isPresent()) {
            var kind = tick.due().get();
            var warned = kind == MischiefKind.PRANK && ServerConfig.isEnabled(kind) ? warnAboutPrank(player, next) : Optional.<MischiefState>empty();
            if (warned.isPresent()) {
                next = warned.get();
            } else if (ServerConfig.isEnabled(kind) && !run(player, kind, RNG)) {
                next = MischiefScheduler.retrySoon(next, kind);
            }
        }
        if (!next.equals(before)) player.setData(ModAttachments.MISCHIEF, next);
    }

    /** @return the timers after a warning by the living book, or empty when it says nothing */
    private static Optional<MischiefState> warnAboutPrank(ServerPlayer player, MischiefState timers) {
        var spirits = spirits(SpiritItems.awakeCarriedBy(player));
        if (spirits.isEmpty() || Pranks.isBadMoment(player)) return Optional.empty();
        return Thoughts.warn(player, spirits.get(SpiritChooser.choose(spirits, RNG)), timers, RNG);
    }

    private static List<Spirit> spirits(List<ItemStack> carried) {
        return carried.stream().map(stack -> SpiritItems.spiritOf(stack).orElseThrow()).toList();
    }

    /** The one that the living book has warned about, or any. */
    private static ItemStack prankster(ServerPlayer player, List<ItemStack> carried, int chosen) {
        return Thoughts.takeSuspect(player).flatMap(id -> carried.stream()
                .filter(stack -> SpiritItems.spiritOf(stack).orElseThrow().id().equals(id)).findFirst()).orElseGet(() -> carried.get(chosen));
    }

    /** @return false when it can't happen right now */
    public static boolean run(ServerPlayer player, MischiefKind kind, RandomGenerator rng) {
        var carried = SpiritItems.awakeCarriedBy(player);
        if (carried.isEmpty() || Pranks.isBadMoment(player)) return false;
        var spirits = spirits(carried);
        int chosen = SpiritChooser.choose(spirits, rng);
        return switch (kind) {
            case PRANK -> Pranks.runOne(player, prankster(player, carried, chosen), rng);
            case CRYPTIC -> sayCrypticLine(player, carried.get(chosen), rng);
            case CHATTER -> Speech.sayLine(player, spirits.get(chosen), LineUse.CHATTER, rng);
            case CONVERSATION -> converse(player, carried, rng);
        };
    }

    private static boolean sayCrypticLine(ServerPlayer player, ItemStack stack, RandomGenerator rng) {
        if (!Speech.sayLine(player, SpiritItems.spiritOf(stack).orElseThrow(), LineUse.CRYPTIC, rng)) return false;
        Expressions.turnCreepy(player, stack);
        return true;
    }

    /** Who talks is up to the conversation, so any spirit can be left out. */
    private static boolean converse(ServerPlayer player, List<ItemStack> carried, RandomGenerator rng) {
        var actors = carried.stream().map(stack -> actor(player, stack)).toList();
        var found = Speech.linesFor(player, actors.getFirst().spirit().kind()).conversation(actors, rng);
        if (found.isEmpty()) return false;
        var lines = found.get().conversation().lines();
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            Speech.sayLater(player, found.get().actors().get(line.role()).spirit(), line.text(), i * TICKS_BETWEEN_CONVERSATION_LINES);
        }
        Thoughts.listen(player, found.get().conversation(), lines.size() * TICKS_BETWEEN_CONVERSATION_LINES, rng);
        return true;
    }

    private static Actor actor(ServerPlayer player, ItemStack stack) {
        var body = ((SpiritBody) stack.getItem()).body();
        boolean worn = body.isArmor() && SpiritItems.isWorn(player, stack);
        return new Actor(SpiritItems.spiritOf(stack).orElseThrow(), body, worn);
    }
}

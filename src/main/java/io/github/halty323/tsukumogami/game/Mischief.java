package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Look;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.MischiefScheduler;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritChooser;
import io.github.halty323.tsukumogami.core.SpiritFactory;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import io.github.halty323.tsukumogami.game.prank.RenameItself;
import java.util.List;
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
            RenameItself.restoreIfOver(stack, now);
            spendTime(stack, now);
        }
        if (player.tickCount % 20 == 0) Memories.trackTrips(player);
        Speech.sayWhatIsDue(player);
        runTimers(player, carried.size());
        Terror.tick(player, carried.size(), RNG);
    }

    private static void wakeNewSpirits(ServerPlayer player) {
        for (var stack : player.getInventory()) {
            if (!(stack.getItem() instanceof SpiritItem item)) continue;
            giveLook(stack, item.kind());
            if (SpiritItems.spiritOf(stack).isPresent()) continue;
            var spirit = SpiritFactory.create(item.kind(), player.level().getGameTime(), RNG)
                    .withFace(LookFile.book().randomFace(RNG));
            SpiritItems.setSpirit(stack, spirit);
            sayLine(player, spirit, LineUse.WAKE, RNG);
        }
    }

    /** Also reaches items from versions that had no looks yet. */
    private static void giveLook(ItemStack stack, SpiritKind kind) {
        if (!stack.has(ModComponents.BODY_LOOK.get())) {
            stack.set(ModComponents.BODY_LOOK.get(), LookFile.book().randomBody(kind, RNG));
        }
        if (SpiritItems.spiritOf(stack).filter(spirit -> spirit.face().equals(Look.EMPTY)).isPresent()) {
            SpiritItems.update(stack, spirit -> spirit.withFace(LookFile.book().randomFace(RNG)));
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
            if (ServerConfig.isEnabled(kind) && !run(player, kind, RNG)) {
                next = MischiefScheduler.retrySoon(next, kind);
            }
        }
        if (!next.equals(before)) player.setData(ModAttachments.MISCHIEF, next);
    }

    /** @return false when it can't happen right now */
    public static boolean run(ServerPlayer player, MischiefKind kind, RandomGenerator rng) {
        var carried = SpiritItems.carriedBy(player);
        if (carried.isEmpty() || Pranks.isBadMoment(player)) return false;
        var spirits = carried.stream().map(stack -> SpiritItems.spiritOf(stack).orElseThrow()).toList();
        int chosen = SpiritChooser.choose(spirits, rng);
        return switch (kind) {
            case PRANK -> Pranks.runOne(player, carried.get(chosen), rng);
            case CRYPTIC -> sayCrypticLine(player, carried.get(chosen), rng);
            case CHATTER -> sayLine(player, spirits.get(chosen), LineUse.CHATTER, rng);
            case CONVERSATION -> converse(player, spirits, chosen, rng);
        };
    }

    private static boolean sayCrypticLine(ServerPlayer player, ItemStack stack, RandomGenerator rng) {
        if (!sayLine(player, SpiritItems.spiritOf(stack).orElseThrow(), LineUse.CRYPTIC, rng)) return false;
        Expressions.turnCreepy(player, stack);
        return true;
    }

    private static boolean sayLine(ServerPlayer player, Spirit spirit, LineUse use, RandomGenerator rng) {
        var line = LineLoader.book(spirit.kind()).pick(use, spirit, rng);
        line.ifPresent(text -> Speech.say(player, spirit, text));
        return line.isPresent();
    }

    private static boolean converse(ServerPlayer player, List<Spirit> spirits, int first, RandomGenerator rng) {
        if (spirits.size() < 2) return false;
        int second = (first + 1 + rng.nextInt(spirits.size() - 1)) % spirits.size();
        return converse(player, spirits.get(first), spirits.get(second), rng)
                || converse(player, spirits.get(second), spirits.get(first), rng);
    }

    private static boolean converse(ServerPlayer player, Spirit first, Spirit second, RandomGenerator rng) {
        var conversation = LineLoader.book(first.kind()).conversation(first, second, rng);
        if (conversation.isEmpty()) return false;
        var lines = conversation.get().lines();
        for (int i = 0; i < lines.size(); i++) {
            Speech.sayLater(player, i % 2 == 0 ? first : second, lines.get(i), i * TICKS_BETWEEN_CONVERSATION_LINES);
        }
        return true;
    }
}

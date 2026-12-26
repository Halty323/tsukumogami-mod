package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.Actor;
import io.github.halty323.tsukumogami.core.BondStage;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.MischiefScheduler;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritChooser;
import io.github.halty323.tsukumogami.core.SpiritNames;
import io.github.halty323.tsukumogami.game.book.EveningWords;
import io.github.halty323.tsukumogami.game.book.Thoughts;
import io.github.halty323.tsukumogami.game.kakuriyo.CityTalk;
import io.github.halty323.tsukumogami.game.kakuriyo.Falling;
import io.github.halty323.tsukumogami.game.kakuriyo.Kakuriyo;
import io.github.halty323.tsukumogami.game.kakuriyo.TakenAway;
import io.github.halty323.tsukumogami.game.machine.BookMachineBlockEntity;
import io.github.halty323.tsukumogami.game.machine.MachinePranks;
import io.github.halty323.tsukumogami.game.machine.Place;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import io.github.halty323.tsukumogami.game.machine.copy.CopyVoice;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import io.github.halty323.tsukumogami.game.prank.RefuseSwing;
import io.github.halty323.tsukumogami.game.prank.RenameItself;
import io.github.halty323.tsukumogami.game.terror.FollowerScene;
import io.github.halty323.tsukumogami.game.terror.Terror;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The daily life of a player's spirits. */
public final class Mischief {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final int TICKS_PER_MINUTE = 1_200;
    private static final int CHATTER_PER_MACHINE_TALK = 3;
    private static final int MACHINE_TALK_DISTANCE = 12;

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
        CopyVoice.tick(player, RNG);
        if (player.tickCount % 20 == 0) Memories.trackTrips(player);
        if (Falling.isRunning(player) || TakenAway.isRunning(player)) return;
        if (Kakuriyo.isIn(player)) {
            Speech.sayWhatIsDue(player);
            CityTalk.tick(player);
            return;
        }
        int awake = SpiritItems.awakeCarriedBy(player).size();
        Terror.tick(player, awake, RNG);
        // All clocks stand still then.
        if (FollowerScene.isRunning(player)) return;
        Speech.sayWhatIsDue(player);
        EveningWords.tick(player, ModAttachments.BOOK_WAS_THERE_SINCE, LineUse.BOOK_AFTER_KAKURIYO);
        Thoughts.sulkIfTeased(player, RNG);
        // One that sits at home counts, too, and so does the echo in a copy, but only when there's no other. So neither a machine nor a mirror
        // ever makes anything happen more often.
        runTimers(player, awake == 0 && (!Place.seatsOf(player).isEmpty() || !CopyVoice.carriedBy(player).isEmpty()) ? 1 : awake);
    }

    private static void wakeNewSpirits(ServerPlayer player) {
        for (var stack : player.getInventory()) {
            if (!(stack.getItem() instanceof SpiritItem item)) continue;
            SpiritItems.giveLook(stack, item.body(), RNG);
            if (SpiritItems.spiritOf(stack).isPresent() || stack.has(ModComponents.EMPTIED.get())) continue;
            var spirit = SpiritItems.awaken(stack, item, player.level().getGameTime(), RNG);
            Speech.sayLine(player, spirit, LineUse.WAKE, RNG);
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
        var spirits = spirits(company(player, MischiefKind.PRANK));
        if (spirits.isEmpty() || Pranks.isBadMoment(player)) return Optional.empty();
        return Thoughts.warn(player, spirits.get(SpiritChooser.choose(spirits, RNG)), timers, RNG);
    }

    /** Everybody who could be up to something: those that the player carries, and those that sit on a stand close by. */
    private static List<ItemStack> company(ServerPlayer player, MischiefKind kind) {
        var company = new ArrayList<>(SpiritItems.awakeCarriedBy(player));
        if (kind == MischiefKind.PRANK && ServerConfig.arePlacePranksEnabled() || kind == MischiefKind.CHATTER || kind == MischiefKind.CRYPTIC) {
            Place.seatsOf(player).forEach(seat -> company.add(seat.item()));
        }
        return company;
    }

    private static Optional<YorishiroBlockEntity> seatOf(ServerPlayer player, ItemStack stack) {
        return Place.seatsOf(player).stream().filter(seat -> seat.item() == stack).findFirst();
    }

    private static List<Spirit> spirits(List<ItemStack> carried) {
        return carried.stream().map(stack -> SpiritItems.spiritOf(stack).orElseThrow()).toList();
    }

    /** The one that the living book has warned about, or any. */
    private static ItemStack prankster(ServerPlayer player, List<ItemStack> company, int chosen) {
        return Thoughts.takeSuspect(player).flatMap(id -> company.stream()
                .filter(stack -> SpiritItems.spiritOf(stack).orElseThrow().id().equals(id)).findFirst()).orElseGet(() -> company.get(chosen));
    }

    /** @return false when it can't happen right now */
    public static boolean run(ServerPlayer player, MischiefKind kind, RandomGenerator rng) {
        if (FollowerScene.isRunning(player) || Kakuriyo.isIn(player)) return false;
        var company = company(player, kind);
        var echoes = kind == MischiefKind.PRANK ? CopyVoice.carriedBy(player) : List.<ItemStack>of();
        if (!echoes.isEmpty() && !Pranks.isBadMoment(player) && rng.nextInt(company.size() + 1) == 0) {
            return CopyVoice.playPrank(player, echoes.get(rng.nextInt(echoes.size())), rng);
        }
        if (company.isEmpty() || Pranks.isBadMoment(player)) return false;
        var spirits = spirits(company);
        int chosen = SpiritChooser.choose(spirits, rng);
        return switch (kind) {
            case PRANK -> playPrank(player, prankster(player, company, chosen), rng);
            case CRYPTIC -> sayCrypticLine(player, company.get(chosen), rng);
            case CHATTER -> BondKeeper.brag(player, spirits.get(chosen), rng) || talkAboutMachine(player, spirits.get(chosen), rng)
                    || Speech.sayLine(player, spirits.get(chosen), LineUse.CHATTER, rng);
            case CONVERSATION -> converse(player, company, rng);
        };
    }

    /** Now and then, instead of something else, so nobody talks more than usual because of a machine. */
    private static boolean talkAboutMachine(ServerPlayer player, Spirit spirit, RandomGenerator rng) {
        if (rng.nextInt(CHATTER_PER_MACHINE_TALK) != 0) return false;
        return BlocksNearby.of(BookMachineBlockEntity.class, player.level(), player.blockPosition(), MACHINE_TALK_DISTANCE)
                .filter(BookMachineBlockEntity::wasComplete).findFirst()
                .filter(machine -> Speech.sayLine(player, spirit, machine.talk(), rng)).isPresent();
    }

    /** Those who are inseparable do it together. It counts as one. */
    private static boolean playPrank(ServerPlayer player, ItemStack prankster, RandomGenerator rng) {
        var seat = seatOf(player, prankster);
        if (seat.isPresent()) return MachinePranks.runOne(player, seat.get(), rng);
        if (!Pranks.runOne(player, prankster, rng)) return false;
        var spirit = SpiritItems.spiritOf(prankster).orElseThrow();
        var bonds = player.getData(ModAttachments.BONDS);
        BondKeeper.bestFriend(player, spirit, kind -> true)
                .filter(friend -> bonds.stage(spirit.id(), SpiritItems.spiritOf(friend).orElseThrow().id()) == BondStage.INSEPARABLE)
                .ifPresent(friend -> Pranks.runOne(player, friend, rng));
        return true;
    }

    private static boolean sayCrypticLine(ServerPlayer player, ItemStack stack, RandomGenerator rng) {
        if (!Speech.sayLine(player, SpiritItems.spiritOf(stack).orElseThrow(), LineUse.CRYPTIC, rng)) return false;
        Expressions.turnCreepy(player, stack);
        seatOf(player, stack).ifPresent(YorishiroBlockEntity::spiritChanged);
        return true;
    }

    /** Who talks is up to the conversation, so any spirit can be left out. */
    private static boolean converse(ServerPlayer player, List<ItemStack> carried, RandomGenerator rng) {
        var actors = carried.stream().map(stack -> actor(player, stack)).toList();
        var found = Speech.linesFor(player, actors.getFirst().spirit().kind()).conversation(actors, player.getData(ModAttachments.BONDS), rng);
        if (found.isEmpty()) return false;
        Thoughts.listen(player, found.get().conversation(), Speech.converse(player, found.get()), rng);
        BondKeeper.talked(player, found.get().actors());
        return true;
    }

    private static Actor actor(ServerPlayer player, ItemStack stack) {
        var body = ((SpiritBody) stack.getItem()).body();
        boolean worn = body.isArmor() && SpiritItems.isWorn(player, stack);
        return new Actor(SpiritItems.spiritOf(stack).orElseThrow(), body, worn);
    }
}

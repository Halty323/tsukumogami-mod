package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Actor;
import io.github.halty323.tsukumogami.core.Bond;
import io.github.halty323.tsukumogami.core.BondStage;
import io.github.halty323.tsukumogami.core.Bonds;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.game.book.Steps;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.power.PlacedOres;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Notices what a player's spirits go through together, and makes friends and rivals of them. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class BondKeeper {
    public static final int TALK_MINUTES = 5;
    public static final int NIGHT_MINUTES = 5;
    public static final int SURVIVED_MINUTES = 10;
    /** For a call, when two spirits of the same kind are friends. */
    public static final int FRIEND_LEVELS = 2;
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final int SECOND = 20;
    private static final int SECONDS_PER_MINUTE = 60;
    private static final float TWO_HEARTS = 4;
    private static final int SURVIVED_AFTER_SECONDS = 10;
    /** So that nobody has to hurt themselves for it. */
    private static final int SECONDS_BETWEEN_RESCUES = 600;
    private static final double BRAGS_CHANCE = 0.5;

    /** What the player's spirits do right now. Not saved. */
    public static final class Company {
        /** Below a minute, by the ids of both. */
        private final Map<Set<UUID>, Integer> seconds = new HashMap<>();
        /** Two that have become something else, but it isn't a good moment to say so. */
        private final List<Moment> moments = new ArrayList<>();
        private int secondsSinceDanger = SURVIVED_AFTER_SECONDS;
        private int secondsUntilRescue;
        private final Map<UUID, Integer> score = new HashMap<>();
        private long today = Long.MIN_VALUE;
    }

    private record Moment(BondStage stage, Actor one, Actor other) {}

    private BondKeeper() {}

    // Who is there

    /** What the player holds or wears with a spirit that is awake. The living book has its own friendship with the player. */
    private static Stream<ItemStack> atHand(Player player) {
        return Arrays.stream(EquipmentSlot.values()).filter(slot -> slot.isArmor() || slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND)
                .map(player::getItemBySlot).filter(stack -> !SpiritItems.isAsleep(stack) && stack.getItem() instanceof SpiritBody
                        && SpiritItems.spiritOf(stack).filter(spirit -> spirit.kind() != SpiritKind.BOOK).isPresent());
    }

    private static List<Actor> actors(Player player) {
        return atHand(player).map(stack -> {
            var body = ((SpiritBody) stack.getItem()).body();
            return new Actor(SpiritItems.spiritOf(stack).orElseThrow(), body, body.isArmor());
        }).toList();
    }

    private interface Meeting {
        void of(Actor one, Actor other);
    }

    private static void forEachPair(List<Actor> all, Meeting meeting) {
        for (int i = 0; i < all.size(); i++) {
            for (int j = i + 1; j < all.size(); j++) {
                if (!all.get(i).spirit().id().equals(all.get(j).spirit().id())) meeting.of(all.get(i), all.get(j));
            }
        }
    }

    /** Whether a rival of this spirit is held or worn too. That makes both of them stronger. */
    public static boolean hasRival(Player player, Spirit spirit) {
        return rival(player, spirit).isPresent();
    }

    private static Optional<Spirit> rival(Player player, Spirit spirit) {
        var bonds = player.getData(ModAttachments.BONDS);
        if (!bonds.anyRivals()) return Optional.empty();
        return atHand(player).map(stack -> SpiritItems.spiritOf(stack).orElseThrow())
                .filter(other -> bonds.stage(spirit.id(), other.id()) == BondStage.RIVALS).findFirst();
    }

    /** @return the gear of its best friend that is held or worn, and awake */
    public static Optional<ItemStack> bestFriend(Player player, Spirit spirit, Predicate<SpiritKind> kind) {
        var bonds = player.getData(ModAttachments.BONDS);
        return atHand(player).filter(stack -> stack.getItem() instanceof GearItem).filter(stack -> {
            var other = SpiritItems.spiritOf(stack).orElseThrow();
            return kind.test(other.kind()) && bonds.stage(spirit.id(), other.id()).isFriendly();
        }).max(Comparator.comparingInt(stack -> bonds.minutes(spirit.id(), SpiritItems.spiritOf(stack).orElseThrow().id())));
    }

    // Time together

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % SECOND == 0 && player.isAlive() && !player.isSpectator()) {
            spendSecond(player);
        }
    }

    public static void spendSecond(ServerPlayer player) {
        var company = player.getData(ModAttachments.COMPANY);
        var present = actors(player);
        if (GrowthTracker.isBusy(player)) {
            forEachPair(present, (one, other) -> {
                int seconds = company.seconds.merge(Set.of(one.spirit().id(), other.spirit().id()), 1, Integer::sum);
                if (seconds % SECONDS_PER_MINUTE == 0) spend(player, one, other, 1);
            });
        }
        survive(player, company, present);
        if (!company.moments.isEmpty() && !Pranks.isBadMoment(player)) announce(player, company.moments.removeFirst());
    }

    private static void survive(ServerPlayer player, Company company, List<Actor> present) {
        if (company.secondsUntilRescue > 0) company.secondsUntilRescue--;
        if (player.getHealth() < TWO_HEARTS) {
            company.secondsSinceDanger = 0;
        } else if (company.secondsSinceDanger < SURVIVED_AFTER_SECONDS && ++company.secondsSinceDanger == SURVIVED_AFTER_SECONDS
                && company.secondsUntilRescue == 0) {
            company.secondsUntilRescue = SECONDS_BETWEEN_RESCUES;
            forEachPair(present, (one, other) -> spend(player, one, other, SURVIVED_MINUTES));
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) player.getData(ModAttachments.COMPANY).secondsSinceDanger = SURVIVED_AFTER_SECONDS;
        if (event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer player) scoredWithTool(player);
    }

    @SubscribeEvent
    static void onWakeUp(PlayerWakeUpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.updateLevel() && !event.wakeImmediately()) {
            forEachPair(actors(player), (one, other) -> spend(player, one, other, NIGHT_MINUTES));
        }
    }

    static void talked(ServerPlayer player, List<Actor> actors) {
        forEachPair(actors.stream().filter(actor -> actor.spirit().kind() != SpiritKind.BOOK).toList(),
                (one, other) -> spend(player, one, other, TALK_MINUTES));
    }

    static void spend(ServerPlayer player, Actor one, Actor other, int minutes) {
        change(player, one, other, player.getData(ModAttachments.BONDS).after(one.spirit(), other.spirit(), minutes));
    }

    private static void change(ServerPlayer player, Actor one, Actor other, Bonds after) {
        var before = player.getData(ModAttachments.BONDS).stage(one.spirit().id(), other.spirit().id());
        player.setData(ModAttachments.BONDS, after);
        var stage = after.stage(one.spirit().id(), other.spirit().id());
        if (stage == before || stage == BondStage.STRANGERS) return;
        Steps.did(player, Step.COMPANY);
        if (stage != BondStage.ACQUAINTED) player.getData(ModAttachments.COMPANY).moments.add(new Moment(stage, one, other));
    }

    /** For operators: everybody that the player holds or wears. @return how many pairs */
    static int make(ServerPlayer player, boolean rivals) {
        var pairs = new ArrayList<Moment>();
        forEachPair(actors(player), (one, other) -> pairs.add(new Moment(BondStage.STRANGERS, one, other)));
        for (var pair : pairs) {
            var bonds = player.getData(ModAttachments.BONDS);
            var id = pair.one().spirit().id();
            var otherId = pair.other().spirit().id();
            int minutes = rivals ? BondStage.ACQUAINTED_MINUTES
                    : bonds.stage(id, otherId).isFriendly() ? BondStage.INSEPARABLE_MINUTES : BondStage.FRIENDS_MINUTES;
            change(player, pair.one(), pair.other(), bonds.with(new Bond(id, otherId, minutes, rivals)));
        }
        return pairs.size();
    }

    // What they say about it

    /** Plainly what it means, and then what the two think of it. */
    private static void announce(ServerPlayer player, Moment moment) {
        var name = Speech.nameOf(moment.one().spirit());
        var other = Speech.nameOf(moment.other().spirit());
        boolean sameKind = moment.one().spirit().kind() == moment.other().spirit().kind();
        var key = "tsukumogami.bond." + Codecs.lowerCase(moment.stage()) + (sameKind && moment.stage().isFriendly() ? ".same_kind" : "");
        player.sendSystemMessage(Component.translatable(key, name, other, Component.keybind("key.tsukumogami.call")).withStyle(ChatFormatting.GRAY));
        Speech.linesFor(player, moment.one().spirit().kind())
                .beginning(moment.stage(), List.of(moment.one(), moment.other()), player.getData(ModAttachments.BONDS), RNG)
                .ifPresent(cast -> Speech.converse(player, cast));
    }

    // Rivals keep the score

    /** This spirit has done something that its rival can only envy. */
    public static void scored(ServerPlayer player, Spirit spirit) {
        if (!player.getData(ModAttachments.BONDS).anyRivals()) return;
        var company = player.getData(ModAttachments.COMPANY);
        startNewDay(player, company);
        company.score.merge(spirit.id(), 1, Integer::sum);
    }

    private static void startNewDay(ServerPlayer player, Company company) {
        long today = Math.floorDiv(player.level().getDefaultClockTime(), Mood.TICKS_PER_DAY);
        if (today != company.today) company.score.clear();
        company.today = today;
    }

    private static void scoredWithTool(ServerPlayer player) {
        var tool = player.getMainHandItem();
        if (tool.getItem() instanceof GearItem && !SpiritItems.isAsleep(tool)) SpiritItems.spiritOf(tool).ifPresent(spirit -> scored(player, spirit));
    }

    // Lowest priority: another mod may still protect the block.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BreakBlockEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && PlacedOres.isOre(event.getState())) scoredWithTool(player);
    }

    /** Instead of the usual chatter, whoever is ahead of a rival sometimes says so. */
    public static boolean brag(ServerPlayer player, Spirit spirit, RandomGenerator rng) {
        var rival = rival(player, spirit);
        if (rival.isEmpty() || rng.nextDouble() >= BRAGS_CHANCE) return false;
        var company = player.getData(ModAttachments.COMPANY);
        startNewDay(player, company);
        int mine = company.score.getOrDefault(spirit.id(), 0);
        int theirs = company.score.getOrDefault(rival.get().id(), 0);
        if (mine == theirs) return false;
        var winner = mine > theirs ? spirit : rival.get();
        var loser = winner == spirit ? rival.get() : spirit;
        var line = Speech.linesFor(player, winner.kind()).pick(LineUse.SCORE, winner, rng);
        line.ifPresent(text -> Speech.say(player, winner, text.replace("{name}", loser.name())
                .replace("{score}", Math.max(mine, theirs) + " to " + Math.min(mine, theirs))));
        return line.isPresent();
    }
}

package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.core.Page;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.growth.Rituals;
import io.github.halty323.tsukumogami.game.net.Dreamt;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import io.github.halty323.tsukumogami.game.notes.Notebook;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A spirit on a small shrine beside the bed shows its owner the machine that upgrades it. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Dreams {
    /** How far the shrine may be from the bed. */
    public static final int DISTANCE = 4;
    private static final int TICKS_BETWEEN_REMINDERS = 40;
    /** The sun sets, and beds can be used soon. */
    private static final int EVENING = 12_000;
    /** Long enough for the player to get to know it. */
    private static final int USED_TICKS = 6_000;
    /** When the dream is over. */
    private static final int SPEAKS_AFTER_TICKS = 170;
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    /** What happened in the nights of one player. Not saved. */
    public static final class Nights {
        private final List<UUID> asked = new ArrayList<>();
        private long lastEvening = -1;
        private boolean isAsleep;
        private boolean hasDreamt;

        /** The spirits that have asked for a place beside the bed. */
        public List<UUID> asked() {
            return Collections.unmodifiableList(asked);
        }

        /** Whether they have seen a machine tonight. */
        public boolean hasDreamt() {
            return hasDreamt;
        }
    }

    private Dreams() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()) tick(player);
    }

    /** Runs 20 times per second for every player. */
    public static void tick(ServerPlayer player) {
        var nights = player.getData(ModAttachments.NIGHTS);
        if (!player.isSleeping()) {
            nights.isAsleep = nights.hasDreamt = false;
            if (player.tickCount % TICKS_BETWEEN_REMINDERS == 0) askForANight(player, nights);
        } else if (player.isSleepingLongEnough() && !nights.isAsleep) {
            nights.isAsleep = true;
            player.getSleepingPos().flatMap(bed -> nearestUnknown(player, bed)).ifPresent(gear -> {
                nights.hasDreamt = true;
                show(player, gear);
            });
        }
    }

    private static boolean knowsMachine(ServerPlayer player, ItemStack gear) {
        return player.getData(ModAttachments.NOTES).page(SpiritItems.spiritOf(gear).orElseThrow().id())
                .filter(Page::machineKnown).isPresent();
    }

    /** Worn-out spirits sleep too deeply to dream. */
    private static boolean wantsToShow(ServerPlayer player, ItemStack gear) {
        return gear.getItem() instanceof GearItem && SpiritItems.spiritOf(gear).isPresent() && !SpiritItems.isAsleep(gear)
                && !knowsMachine(player, gear);
    }

    private static Optional<ItemStack> nearestUnknown(ServerPlayer player, BlockPos bed) {
        return shrinesBeside(player.level(), bed)
                .filter(shrine -> wantsToShow(player, shrine.item()))
                .min(Comparator.comparingDouble(shrine -> shrine.getBlockPos().distSqr(bed)))
                .map(SmallShrineBlockEntity::item);
    }

    private static Stream<SmallShrineBlockEntity> shrinesBeside(Level level, BlockPos bed) {
        return around(bed).flatMap(pos -> level.getBlockEntity(pos) instanceof SmallShrineBlockEntity shrine ? Stream.of(shrine) : Stream.empty());
    }

    /** What lies on the small shrines that are near enough for a dream. */
    public static Stream<ItemStack> gearBeside(Level level, BlockPos bed) {
        return shrinesBeside(level, bed).map(SmallShrineBlockEntity::item);
    }

    /** Whether somebody could dream of what's on this shrine. */
    public static boolean hasBedNear(Level level, BlockPos shrine) {
        return around(shrine).map(level::getBlockState)
                .anyMatch(state -> state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD);
    }

    private static Stream<BlockPos> around(BlockPos middle) {
        return BlockPos.betweenClosedStream(middle.offset(-DISTANCE, -DISTANCE, -DISTANCE), middle.offset(DISTANCE, DISTANCE, DISTANCE));
    }

    /** @param gear with a spirit */
    public static void show(ServerPlayer player, ItemStack gear) {
        var spirit = SpiritItems.spiritOf(gear).orElseThrow();
        Notebook.learnMachine(player, spirit, ((GearItem) gear.getItem()).body());
        ModPayloads.send(player, new Dreamt(spirit.id(), Rituals.lightColor(spirit)));
        player.sendSystemMessage(Component.translatable("tsukumogami.dream.shown", gear.getHoverName()).withStyle(ChatFormatting.GRAY));
        Speech.linesFor(player, spirit.kind()).pick(LineUse.DREAM, spirit, RNG)
                .ifPresent(text -> Speech.sayLater(player, spirit, text, SPEAKS_AFTER_TICKS));
    }

    /** One of the spirits asks each evening, until its owner has seen the machine. */
    private static void askForANight(ServerPlayer player, Nights nights) {
        long time = player.level().getDefaultClockTime();
        long day = Math.floorDiv(time, Mood.TICKS_PER_DAY);
        if (Math.floorMod(time, Mood.TICKS_PER_DAY) < EVENING || nights.lastEvening == day || Pranks.isBadMoment(player)) return;
        for (var stack : SpiritItems.awakeCarriedBy(player)) {
            if (!wantsToShow(player, stack)) continue;
            var id = SpiritItems.spiritOf(stack).orElseThrow().id();
            var growth = GrowthTracker.growthOf(stack);
            if (nights.asked.contains(id) || growth.rarity() == Rarity.COMMON && growth.usedTicks() < USED_TICKS) continue;
            nights.asked.add(id);
            nights.lastEvening = day;
            player.sendSystemMessage(Component.translatable("tsukumogami.dream.ask", stack.getHoverName(), DISTANCE).withStyle(ChatFormatting.GRAY));
            return;
        }
    }
}

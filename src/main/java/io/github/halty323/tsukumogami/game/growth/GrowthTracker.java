package io.github.halty323.tsukumogami.game.growth;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Growth;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/** Lets gear grow while it's used: tools while the player works or fights with them, armor while they walk around in it. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class GrowthTracker {
    /** A tool grows for this long after each block or hit, and armor after each step. */
    private static final int TICKS_PER_USE = 200;
    /** The item is sent to the client each time it changes, so that shouldn't happen all the time. */
    private static final int TICKS_BETWEEN_CHANGES = 200;

    /** What the player did a moment ago, by the ids of their spirits. Not saved. */
    public static final class Activity {
        private final Map<UUID, Integer> toolTicksLeft = new HashMap<>();
        private final Map<UUID, Integer> notWritten = new HashMap<>();
        private @Nullable Vec3 position;
        private int movingTicksLeft;
        private final Map<UUID, Rarity> announced = new HashMap<>();
        private int announcements;

        /** How often gear has said that it's ready. */
        public int announced() {
            return announcements;
        }
    }

    private GrowthTracker() {}

    public static Growth growthOf(ItemStack stack) {
        return stack.getOrDefault(ModComponents.GROWTH.get(), Growth.NEW);
    }

    /** Whether the spirit in this item would hold a ritual right now. */
    public static boolean isReady(ItemStack stack) {
        return stack.getItem() instanceof GearItem && !SpiritItems.isAsleep(stack) && SpiritItems.spiritOf(stack)
                .filter(spirit -> growthOf(stack).isReady(MoodLevel.of(spirit.mood()))).isPresent();
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()) {
            tick(player);
            WaterfallRitual.tick(player);
        }
    }

    /** Runs 20 times per second for every player. */
    public static void tick(ServerPlayer player) {
        var activity = player.getData(ModAttachments.ACTIVITY);
        boolean moved = activity.position != null && !activity.position.equals(player.position());
        activity.position = player.position();
        if (moved) activity.movingTicksLeft = TICKS_PER_USE;
        for (var stack : SpiritItems.awakeCarriedBy(player)) {
            if (stack.getItem() instanceof GearItem gear) {
                var id = SpiritItems.spiritOf(stack).orElseThrow().id();
                boolean used = gear.body().isTool() ? activity.toolTicksLeft.containsKey(id)
                        : activity.movingTicksLeft > 0 && SpiritItems.isWorn(player, stack);
                grow(stack, id, used, activity);
                announce(player, stack, id, activity);
            }
        }
        activity.toolTicksLeft.replaceAll((id, left) -> left - 1);
        activity.toolTicksLeft.values().removeIf(left -> left <= 0);
        if (activity.movingTicksLeft > 0) activity.movingTicksLeft--;
    }

    /** Whether the player works, fights or walks around, or did so a moment ago. */
    public static boolean isBusy(ServerPlayer player) {
        var activity = player.getData(ModAttachments.ACTIVITY);
        return activity.movingTicksLeft > 0 || !activity.toolTicksLeft.isEmpty();
    }

    private static void grow(ItemStack stack, UUID id, boolean used, Activity activity) {
        var growth = growthOf(stack);
        if (growth.isUsedEnough() || growth.rarity().next().isEmpty()) return;
        int waiting = activity.notWritten.getOrDefault(id, 0) + (used ? 1 : 0);
        if (waiting == 0) return;
        var after = growth.afterUse(waiting);
        if (used && waiting < TICKS_BETWEEN_CHANGES && !after.isUsedEnough()) {
            activity.notWritten.put(id, waiting);
            return;
        }
        activity.notWritten.remove(id);
        stack.set(ModComponents.GROWTH.get(), after);
    }

    /** Once for each step, or again after the player comes back another day. */
    private static void announce(ServerPlayer player, ItemStack stack, UUID id, Activity activity) {
        var growth = growthOf(stack);
        if (activity.announced.get(id) == growth.rarity() || growth.ritual().isPresent() || !isReady(stack)
                || Pranks.isBadMoment(player)) return;
        activity.announced.put(id, growth.rarity());
        activity.announcements++;
        Speech.sayLine(player, SpiritItems.spiritOf(stack).orElseThrow(), LineUse.READY, Rituals.RNG);
        player.sendSystemMessage(Component.translatable("tsukumogami.ready", stack.getHoverName()).withStyle(ChatFormatting.GRAY));
    }

    private static void useTool(ServerPlayer player) {
        var tool = player.getMainHandItem();
        if (!(tool.getItem() instanceof GearItem gear) || !gear.body().isTool()) return;
        SpiritItems.spiritOf(tool).ifPresent(spirit ->
                player.getData(ModAttachments.ACTIVITY).toolTicksLeft.put(spirit.id(), TICKS_PER_USE));
    }

    // Lowest priority: another mod may still protect the block.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BreakBlockEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player) useTool(player);
    }

    @SubscribeEvent
    static void onHit(LivingDamageEvent.Post event) {
        if (event.getSource().isDirect() && event.getSource().getEntity() instanceof ServerPlayer player) useTool(player);
    }
}

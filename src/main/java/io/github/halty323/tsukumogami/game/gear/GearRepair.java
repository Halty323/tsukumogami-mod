package io.github.halty323.tsukumogami.game.gear;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.Speech;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

/** Gear never breaks. When it's worn out it falls asleep, and does nothing until somebody repairs it. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class GearRepair {
    /** Well above "worn out", so gear that repairs itself doesn't fall asleep and wake up all the time. */
    private static final double WAKES_AT = 0.1;
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    private GearRepair() {}

    /** Runs every tick for each piece of gear a player carries. */
    static void tick(ItemStack stack, ServerPlayer player) {
        repairItself(stack, player.level().getGameTime());
        int left = stack.getMaxDamage() - stack.getDamageValue();
        if (!SpiritItems.isAsleep(stack) && left <= 1) {
            fallAsleep(stack, player);
        } else if (SpiritItems.isAsleep(stack) && left > 1 && left >= stack.getMaxDamage() * WAKES_AT) {
            wakeUp(stack, player);
        }
    }

    /** With a binding of vines. */
    public static void repairItself(ItemStack stack, long gameTime) {
        if (!stack.isDamaged()) return;
        int every = GearItems.statsOf(stack).repairEveryTicks();
        if (every > 0 && gameTime % every == 0) stack.setDamageValue(stack.getDamageValue() - 1);
    }

    private static void fallAsleep(ItemStack stack, ServerPlayer player) {
        stack.set(ModComponents.ASLEEP.get(), Unit.INSTANCE);
        stack.remove(ModComponents.EXPRESSION.get());
        GearItems.refresh(stack);
        boolean hasSpirit = SpiritItems.spiritOf(stack).isPresent();
        if (hasSpirit) {
            SpiritItems.update(stack, Mood::afterWearingOut);
            Memories.remember(player, stack, MemoryType.WORN_OUT);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 1, 1);
        player.sendSystemMessage(Component.translatable(
                hasSpirit ? "tsukumogami.asleep.spirit" : "tsukumogami.asleep.gear", stack.getHoverName())
                .withStyle(ChatFormatting.GRAY));
    }

    private static void wakeUp(ItemStack stack, ServerPlayer player) {
        stack.remove(ModComponents.ASLEEP.get());
        GearItems.refresh(stack);
        SpiritItems.spiritOf(stack).ifPresent(spirit -> Speech.sayLine(player, spirit, LineUse.WOKEN, RNG));
    }

    @SubscribeEvent
    static void onAnvil(AnvilUpdateEvent event) {
        if (!(event.getLeft().getItem() instanceof GearItem)) return;
        // Minecraft would merge two pieces of gear into one, and the second spirit would be gone.
        if (event.getRight().getItem() instanceof GearItem) {
            event.setCanceled(true);
            return;
        }
        var output = event.getOutput().copy();
        if (output.isEmpty() || !isMainMaterial(event.getLeft(), event.getRight())) return;
        SpiritItems.update(output, Mood::afterRepair);
        event.setOutput(output);
    }

    private static boolean isMainMaterial(ItemStack gear, ItemStack paid) {
        return GearItems.materialOf(paid, PartSlot.MAIN, GearItems.typeOf(gear))
                .filter(material -> material.equals(GearItems.partsOf(gear).main())).isPresent();
    }
}

package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.Spirit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Finds and changes the spirits inside item stacks. */
public final class SpiritItems {
    private SpiritItems() {}

    public static Optional<Spirit> spiritOf(ItemStack stack) {
        return Optional.ofNullable(stack.get(ModComponents.SPIRIT.get()));
    }

    public static void setSpirit(ItemStack stack, Spirit spirit) {
        stack.set(ModComponents.SPIRIT.get(), spirit);
    }

    public static void update(ItemStack stack, UnaryOperator<Spirit> change) {
        spiritOf(stack).ifPresent(spirit -> setSpirit(stack, change.apply(spirit)));
    }

    /** The spirits that can do something right now. Those in worn-out gear sleep. */
    public static List<ItemStack> awakeCarriedBy(ServerPlayer player) {
        return carriedBy(player).stream().filter(stack -> !isAsleep(stack)).toList();
    }

    public static boolean isAsleep(ItemStack stack) {
        return stack.has(ModComponents.ASLEEP.get());
    }

    /** Whether the player wears exactly this stack as armor. */
    public static boolean isWorn(ServerPlayer player, ItemStack stack) {
        return Arrays.stream(EquipmentSlot.values()).anyMatch(slot -> slot.isArmor() && player.getItemBySlot(slot) == stack);
    }

    /** A living book keeps quiet among strangers. */
    private static boolean talksTo(ServerPlayer player, ItemStack stack) {
        var copy = stack.get(ModComponents.BOOK_COPY.get());
        return copy == null || copy.belongsTo(player);
    }

    /** Every stack with a spirit in the hotbar, inventory, armor slots and offhand. */
    public static List<ItemStack> carriedBy(ServerPlayer player) {
        var inventory = player.getInventory();
        var carried = new ArrayList<ItemStack>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (spiritOf(stack).isPresent() && talksTo(player, stack)) carried.add(stack);
        }
        return carried;
    }
}

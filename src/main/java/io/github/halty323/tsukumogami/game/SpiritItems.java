package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.Spirit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import net.minecraft.server.level.ServerPlayer;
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

    static void update(ItemStack stack, UnaryOperator<Spirit> change) {
        spiritOf(stack).ifPresent(spirit -> setSpirit(stack, change.apply(spirit)));
    }

    /** Makes the face uncanny for a moment. */
    public static void turnCreepy(ItemStack stack, long now) {
        stack.set(ModComponents.CREEPY_SINCE.get(), now);
    }

    /** Every stack with a spirit in the hotbar, inventory, armor slots and offhand. */
    public static List<ItemStack> carriedBy(ServerPlayer player) {
        var inventory = player.getInventory();
        var carried = new ArrayList<ItemStack>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (spiritOf(stack).isPresent()) carried.add(stack);
        }
        return carried;
    }
}

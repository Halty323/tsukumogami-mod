package io.github.halty323.tsukumogami.game.prank;

import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** The spirit item and some food in the hotbar trade places. */
public final class SwapWithFood implements Prank {
    @Override
    public boolean canRun(ServerPlayer player, ItemStack spiritItem) {
        return slotOf(player.getInventory(), spiritItem) >= 0 && foodSlots(player.getInventory()).length > 0;
    }

    @Override
    public void run(ServerPlayer player, ItemStack spiritItem, RandomGenerator rng) {
        var inventory = player.getInventory();
        int spiritSlot = slotOf(inventory, spiritItem);
        var foodSlots = foodSlots(inventory);
        int foodSlot = foodSlots[rng.nextInt(foodSlots.length)];
        var food = inventory.getItem(foodSlot);
        inventory.setItem(foodSlot, spiritItem);
        inventory.setItem(spiritSlot, food);
    }

    /** Compares with ==, because a copied item can hold the same spirit. Armor slots don't count. */
    private static int slotOf(Inventory inventory, ItemStack stack) {
        return IntStream.concat(IntStream.range(0, Inventory.INVENTORY_SIZE), IntStream.of(Inventory.SLOT_OFFHAND))
                .filter(slot -> inventory.getItem(slot) == stack)
                .findFirst().orElse(-1);
    }

    private static int[] foodSlots(Inventory inventory) {
        return IntStream.range(0, Inventory.SELECTION_SIZE)
                .filter(slot -> inventory.getItem(slot).has(DataComponents.FOOD))
                .toArray();
    }
}

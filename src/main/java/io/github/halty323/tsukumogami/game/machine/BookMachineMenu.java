package io.github.halty323.tsukumogami.game.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Container;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;

/** What the menus of the book's machines have in common: the slots, and where things go with a shift click. */
public abstract class BookMachineMenu<T extends BookMachineBlockEntity> extends AbstractContainerMenu {
    protected static final int SLOT = 18;
    private static final int IN_A_ROW = 3;
    private static final int INVENTORY_SLOTS = 27;
    private static final int HOTBAR_SLOTS = 9;

    protected final T machine;
    private final ContainerData data;

    /** @param data what the server tells the player's own game. The first one is the {@link MachineStatus}. */
    protected BookMachineMenu(MenuType<?> type, int id, Inventory inventory, T machine, ContainerData data, int inventoryY) {
        super(type, id);
        this.machine = machine;
        this.data = data;
        addMachineSlots();
        addStandardInventorySlots(inventory, 8, inventoryY);
        addDataSlots(data);
    }

    protected abstract void addMachineSlots();

    /** Adds slots in rows of three. */
    protected void addSlots(int first, int count, int x, int y, Slot.Section section) {
        var slots = machine.slots();
        for (int i = 0; i < count; i++) {
            int slotX = x + i % IN_A_ROW * SLOT;
            int slotY = y + i / IN_A_ROW * SLOT;
            addSlot(section == Slot.Section.RESULT ? new ResultSlot(first + i, slotX, slotY)
                    : new ResourceHandlerSlot(slots, slots::set, first + i, slotX, slotY, section));
        }
    }

    /** Nothing can be put here. Whoever takes something gets the experience. */
    private final class ResultSlot extends ResourceHandlerSlot {
        private int taken;

        ResultSlot(int slot, int x, int y) {
            super(machine.slots(), machine.slots()::set, slot, x, y, Slot.Section.RESULT);
        }

        @Override
        public ItemStack remove(int amount) {
            var removed = super.remove(amount);
            taken += removed.getCount();
            return removed;
        }

        @Override
        public void onQuickCraft(ItemStack left, ItemStack before) {
            taken += before.getCount() - left.getCount();
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            if (taken > 0) machine.onResultTaken(player, stack, taken);
            taken = 0;
            super.onTake(player, stack);
        }
    }

    public T machine() {
        return machine;
    }

    protected int data(int index) {
        return data.get(index);
    }

    public MachineStatus status() {
        return MachineStatus.values()[data(0)];
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        var slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var before = stack.copy();
        var machineSlots = machine.slots();
        int inventory = machineSlots.size();
        int hotbar = inventory + INVENTORY_SLOTS;
        int end = hotbar + HOTBAR_SLOTS;
        boolean moved;
        if (index >= machineSlots.results() && index < inventory) {
            moved = moveItemStackTo(stack, inventory, end, true);
            slot.onQuickCraft(stack, before);
        } else if (index < inventory) {
            moved = moveItemStackTo(stack, inventory, end, false);
        } else if (machine.isInput(stack)) {
            moved = moveItemStackTo(stack, 0, machineSlots.inputs(), false);
        } else if (machine.isFuel(stack)) {
            moved = moveItemStackTo(stack, machineSlots.inputs(), machineSlots.results(), false);
        } else {
            moved = index < hotbar ? moveItemStackTo(stack, hotbar, end, false) : moveItemStackTo(stack, inventory, hotbar, false);
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, before);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(machine, player);
    }

    /** The machine that the server has opened, in the player's own game. */
    protected static <T extends BookMachineBlockEntity> T find(Class<T> type, Inventory inventory, BlockPos pos) {
        return type.cast(inventory.player.level().getBlockEntity(pos));
    }
}

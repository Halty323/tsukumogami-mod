package io.github.halty323.tsukumogami.game.machine;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;

/** Nine slots for what is smelted, three for fuel, nine for results. */
public final class TataraMenu extends BookMachineMenu<TataraBlockEntity> {
    public static final int INPUT_X = 17;
    public static final int RESULT_X = 107;
    public static final int SLOTS_Y = 20;
    public static final int FUEL_Y = 82;
    public static final int INVENTORY_Y = 114;
    static final int FIRST_PROGRESS = 4;
    static final int DATA = FIRST_PROGRESS + TataraBlockEntity.INPUTS;
    private static final float FULL_BAR = 1_000;

    /** On the client. */
    TataraMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, find(TataraBlockEntity.class, inventory, buffer.readBlockPos()), new SimpleContainerData(DATA));
    }

    TataraMenu(int id, Inventory inventory, TataraBlockEntity tatara, ContainerData data) {
        super(MachineItems.TATARA_MENU.get(), id, inventory, tatara, data, INVENTORY_Y);
    }

    @Override
    protected void addMachineSlots() {
        addSlots(0, TataraBlockEntity.INPUTS, INPUT_X, SLOTS_Y, Slot.Section.INPUT);
        addSlots(TataraBlockEntity.INPUTS, TataraBlockEntity.FUELS, INPUT_X, FUEL_Y, Slot.Section.FUEL);
        addSlots(machine.slots().results(), TataraBlockEntity.RESULTS, RESULT_X, SLOTS_Y, Slot.Section.RESULT);
    }

    /** From 0 to 1, like the others. */
    public float warmth() {
        return data(1) / FULL_BAR;
    }

    public int airTicks() {
        return data(2);
    }

    /** What is left of the piece that burns. */
    public float fuel() {
        return data(3) / FULL_BAR;
    }

    /** How far the items in this slot are. */
    public float progress(int slot) {
        return data(FIRST_PROGRESS + slot) / FULL_BAR;
    }
}

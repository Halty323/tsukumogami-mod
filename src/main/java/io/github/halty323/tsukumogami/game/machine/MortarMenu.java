package io.github.halty323.tsukumogami.game.machine;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;

/** Nine slots for what is pounded, nine for results. */
public final class MortarMenu extends BookMachineMenu<MortarBlockEntity> {
    public static final int INPUT_X = 17;
    public static final int RESULT_X = 107;
    public static final int SLOTS_Y = 20;
    public static final int INVENTORY_Y = 92;
    static final int DATA = 2;
    private static final float FULL_BAR = 1_000;

    /** On the client. */
    MortarMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, find(MortarBlockEntity.class, inventory, buffer.readBlockPos()), new SimpleContainerData(DATA));
    }

    MortarMenu(int id, Inventory inventory, MortarBlockEntity mortar, ContainerData data) {
        super(MachineItems.MORTAR_MENU.get(), id, inventory, mortar, data, INVENTORY_Y);
    }

    @Override
    protected void addMachineSlots() {
        addSlots(0, MortarBlockEntity.INPUTS, INPUT_X, SLOTS_Y, Slot.Section.INPUT);
        addSlots(machine.slots().results(), MortarBlockEntity.RESULTS, RESULT_X, SLOTS_Y, Slot.Section.RESULT);
    }

    /** From 0, right after a blow, to 1. */
    public float swing() {
        return data(1) / FULL_BAR;
    }
}

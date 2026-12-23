package io.github.halty323.tsukumogami.game.machine;

import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** What lies in a machine: first the things to work on, then the fuel, then the results. */
public final class MachineSlots extends ItemStacksResourceHandler {
    /** What a machine takes. */
    public interface Rules {
        boolean isInput(ItemStack stack);

        boolean isFuel(ItemStack stack);

        /** Something has changed, and has to be saved. */
        void changed();

        /** Somebody has put something else into this slot. */
        default void replaced(int slot) {}
    }

    private final int inputs;
    private final int fuels;
    private final Rules rules;

    MachineSlots(int inputs, int fuels, int results, Rules rules) {
        super(inputs + fuels + results);
        this.inputs = inputs;
        this.fuels = fuels;
        this.rules = rules;
    }

    public int inputs() {
        return inputs;
    }

    public int fuels() {
        return fuels;
    }

    /** The first slot for results. */
    public int results() {
        return inputs + fuels;
    }

    /** Nobody but the machine puts results into their slots. */
    @Override
    public boolean isValid(int slot, ItemResource resource) {
        if (slot >= results()) return false;
        return slot < inputs ? resource.test(rules::isInput) : resource.test(rules::isFuel);
    }

    /** Call {@link #changed} after changing it. */
    ItemStack stack(int slot) {
        return stacks.get(slot);
    }

    void put(int slot, ItemStack stack) {
        stacks.set(slot, stack);
        rules.changed();
    }

    void take(int slot, int count) {
        stacks.get(slot).shrink(count);
        rules.changed();
    }

    /** All or nothing. @return whether there was room */
    boolean addResults(List<ItemStack> results) {
        var after = NonNullList.withSize(size(), ItemStack.EMPTY);
        for (int slot = results(); slot < size(); slot++) after.set(slot, stacks.get(slot).copy());
        for (var result : results) {
            if (!add(after, result.copy())) return false;
        }
        for (int slot = results(); slot < size(); slot++) stacks.set(slot, after.get(slot));
        rules.changed();
        return true;
    }

    /** How many of it still fit into the slots for results. */
    int roomFor(ItemStack result) {
        int room = 0;
        for (int slot = results(); slot < size(); slot++) {
            var there = stacks.get(slot);
            if (there.isEmpty()) room += result.getMaxStackSize();
            else if (ItemStack.isSameItemSameComponents(there, result)) room += there.getMaxStackSize() - there.getCount();
        }
        return room;
    }

    private boolean add(NonNullList<ItemStack> slots, ItemStack result) {
        for (int slot = results(); slot < slots.size() && !result.isEmpty(); slot++) {
            var there = slots.get(slot);
            if (!ItemStack.isSameItemSameComponents(there, result)) continue;
            int moved = Math.min(result.getCount(), there.getMaxStackSize() - there.getCount());
            there.grow(moved);
            result.shrink(moved);
        }
        for (int slot = results(); slot < slots.size() && !result.isEmpty(); slot++) {
            if (slots.get(slot).isEmpty()) slots.set(slot, result.split(result.getMaxStackSize()));
        }
        return result.isEmpty();
    }

    @Override
    protected void onContentsChanged(int slot, ItemStack before) {
        if (!ItemStack.isSameItemSameComponents(before, stacks.get(slot))) rules.replaced(slot);
        rules.changed();
    }

    /** The number of slots stays the same, whatever was saved. */
    @Override
    public void deserialize(ValueInput input) {
        int size = size();
        super.deserialize(input);
        if (stacks.size() == size) return;
        var all = NonNullList.withSize(size, ItemStack.EMPTY);
        for (int slot = 0; slot < Math.min(size, stacks.size()); slot++) all.set(slot, stacks.get(slot));
        setStacks(all);
    }

    /** For hoppers and pipes that bring something. What could be both is an input. */
    ResourceHandler<ItemResource> entrance() {
        return new Side(0, results()) {
            @Override
            public boolean isValid(int slot, ItemResource resource) {
                return super.isValid(slot, resource) && (slot < inputs || !resource.test(rules::isInput));
            }

            @Override
            public int extract(int slot, ItemResource resource, int amount, TransactionContext transaction) {
                return 0;
            }
        };
    }

    /** For those that take the results away. */
    ResourceHandler<ItemResource> exit() {
        return new Side(results(), size()) {
            @Override
            public int insert(int slot, ItemResource resource, int amount, TransactionContext transaction) {
                return 0;
            }
        };
    }

    /** Some of the slots. */
    private class Side implements ResourceHandler<ItemResource> {
        private final int start;
        private final int end;

        Side(int start, int end) {
            this.start = start;
            this.end = end;
        }

        @Override
        public int size() {
            return end - start;
        }

        @Override
        public ItemResource getResource(int slot) {
            return MachineSlots.this.getResource(start + slot);
        }

        @Override
        public long getAmountAsLong(int slot) {
            return MachineSlots.this.getAmountAsLong(start + slot);
        }

        @Override
        public long getCapacityAsLong(int slot, ItemResource resource) {
            return resource.isEmpty() || isValid(slot, resource) ? MachineSlots.this.getCapacityAsLong(start + slot, resource) : 0;
        }

        @Override
        public boolean isValid(int slot, ItemResource resource) {
            return MachineSlots.this.isValid(start + slot, resource);
        }

        @Override
        public int insert(int slot, ItemResource resource, int amount, TransactionContext transaction) {
            return isValid(slot, resource) ? MachineSlots.this.insert(start + slot, resource, amount, transaction) : 0;
        }

        @Override
        public int extract(int slot, ItemResource resource, int amount, TransactionContext transaction) {
            return MachineSlots.this.extract(start + slot, resource, amount, transaction);
        }
    }
}

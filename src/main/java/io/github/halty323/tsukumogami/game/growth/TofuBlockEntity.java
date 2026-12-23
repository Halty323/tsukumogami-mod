package io.github.halty323.tsukumogami.game.growth;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Holds what was laid to rest in the tofu so far. It's saved, so nothing is lost when the ritual is interrupted. */
public final class TofuBlockEntity extends BlockEntity {
    private static final String ITEMS = "items";

    private List<ItemStack> items = List.of();

    TofuBlockEntity(BlockPos pos, BlockState state) {
        super(GrowthItems.TOFU_ENTITY.get(), pos, state);
    }

    /** In the order in which they were laid down. */
    public List<ItemStack> items() {
        return items;
    }

    void lay(ItemStack item) {
        var more = new ArrayList<>(items);
        more.add(item);
        setItems(more);
    }

    ItemStack takeNewest() {
        if (items.isEmpty()) return ItemStack.EMPTY;
        var newest = items.getLast();
        setItems(items.subList(0, items.size() - 1));
        return newest;
    }

    void setItems(List<ItemStack> newItems) {
        items = List.copyOf(newItems);
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level == null) return;
        for (var item : items) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), item);
        items = List.of();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items = input.read(ITEMS, ItemStack.CODEC.listOf()).orElse(List.of());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store(ITEMS, ItemStack.CODEC.listOf(), items);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

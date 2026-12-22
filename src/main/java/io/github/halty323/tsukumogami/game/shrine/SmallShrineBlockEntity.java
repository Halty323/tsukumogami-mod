package io.github.halty323.tsukumogami.game.shrine;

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

/** Holds the item on a small shrine. It's no container, so hoppers can't pull a spirit out. */
public final class SmallShrineBlockEntity extends BlockEntity {
    private static final String ITEM = "item";

    private ItemStack item = ItemStack.EMPTY;

    SmallShrineBlockEntity(BlockPos pos, BlockState state) {
        super(Shrines.SMALL_SHRINE_ENTITY.get(), pos, state);
    }

    /** Call {@link #setItem} after changing it. */
    public ItemStack item() {
        return item;
    }

    public void setItem(ItemStack newItem) {
        item = newItem;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    ItemStack takeItem() {
        var taken = item;
        setItem(ItemStack.EMPTY);
        return taken;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), takeItem());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        item = input.read(ITEM, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store(ITEM, ItemStack.OPTIONAL_CODEC, item);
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

package io.github.halty323.tsukumogami.game.shrine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Holds one item where everybody can see it. It's no container, so hoppers can't pull a spirit out. */
public abstract class SeatBlockEntity extends BlockEntity {
    private static final String ITEM = "item";

    private ItemStack item = ItemStack.EMPTY;

    protected SeatBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Those around the player in chunks that are loaded, the nearest first. Works on both sides. */
    public static Stream<SeatBlockEntity> near(Player player, int blocks) {
        var here = player.blockPosition();
        var found = new ArrayList<SeatBlockEntity>();
        for (int x = here.getX() - blocks >> 4; x <= here.getX() + blocks >> 4; x++) {
            for (int z = here.getZ() - blocks >> 4; z <= here.getZ() + blocks >> 4; z++) {
                var chunk = player.level().getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof SeatBlockEntity seat && seat.getBlockPos().closerThan(here, blocks)) found.add(seat);
                }
            }
        }
        return found.stream().sorted(Comparator.comparingDouble(seat -> seat.getBlockPos().distSqr(here)));
    }

    /** Call {@link #setItem} after changing it. */
    public ItemStack item() {
        return item;
    }

    public void setItem(ItemStack newItem) {
        item = newItem;
        saveAndSend();
    }

    protected ItemStack takeItem() {
        var taken = item;
        setItem(ItemStack.EMPTY);
        return taken;
    }

    protected void saveAndSend() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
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

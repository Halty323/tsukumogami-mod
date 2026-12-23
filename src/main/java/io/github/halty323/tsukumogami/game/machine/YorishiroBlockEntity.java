package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.Bonds;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.shrine.SeatBlockEntity;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Knows who sits here, whose spirit that is, and what is inside the rope. */
public final class YorishiroBlockEntity extends SeatBlockEntity {
    private static final String ROPE = "rope";
    private static final String OWNER = "owner";
    private static final String BONDS = "bonds";
    private static final int TICKS_PER_MINUTE = 1_200;

    private @Nullable BoundingBox rope;
    private @Nullable UUID owner;
    /** The friends and rivals of its owner's spirits. Remembered here for when the owner is away. */
    private Bonds bonds = Bonds.NONE;
    /** Only while a rope hangs, and only on the server. */
    private @Nullable Place place;

    YorishiroBlockEntity(BlockPos pos, BlockState state) {
        super(MachineItems.YORISHIRO_ENTITY.get(), pos, state);
    }

    // The spirit

    void seat(ServerPlayer player, ItemStack spirit) {
        owner = player.getUUID();
        bonds = player.getData(ModAttachments.BONDS);
        setItem(spirit);
    }

    /** The player who seated the spirit. */
    public Optional<UUID> owner() {
        return Optional.ofNullable(owner);
    }

    /** @return the player who seated the spirit, if they are in the same world */
    Optional<ServerPlayer> ownerNearby() {
        return owner == null || level == null || !(level.getPlayerByUUID(owner) instanceof ServerPlayer player) ? Optional.empty() : Optional.of(player);
    }

    ItemStack takeSpirit() {
        return takeItem();
    }

    /** Sitting here is never neglect, not even when nobody came by for a long time. */
    @Override
    protected ItemStack takeItem() {
        if (level != null) SpiritItems.update(item(), spirit -> spirit.withLastCarried(level.getGameTime()));
        return super.takeItem();
    }

    /** Once per minute, so that nothing has to be sent all the time. Work makes as happy as being carried. */
    private void spendTime(ServerLevel level) {
        var spirit = SpiritItems.spiritOf(item());
        long now = level.getGameTime();
        if (spirit.isEmpty() || now >= spirit.get().lastCarried() && now - spirit.get().lastCarried() < TICKS_PER_MINUTE) return;
        ownerNearby().ifPresent(player -> bonds = player.getData(ModAttachments.BONDS));
        SpiritItems.setSpirit(item(), Mood.afterCarriedMinute(spirit.get().withLastCarried(now)));
        saveAndSend();
    }

    // The rope

    /** Works on both sides. */
    public Optional<BoundingBox> rope() {
        return Optional.ofNullable(rope);
    }

    public Optional<Place> place() {
        if (place == null && rope != null && level instanceof ServerLevel serverLevel) {
            Places.of(serverLevel).put(worldPosition, rope);
            place = new Place(serverLevel, this, rope);
        }
        return Optional.ofNullable(place);
    }

    public void hangRope(BoundingBox box) {
        rope = box;
        place = null;
        if (level instanceof ServerLevel serverLevel) Places.of(serverLevel).put(worldPosition, box);
        saveAndSend();
    }

    void takeRopeDown() {
        rope = null;
        place = null;
        if (level instanceof ServerLevel serverLevel) Places.of(serverLevel).remove(worldPosition);
        saveAndSend();
    }

    void tick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        spendTime(serverLevel);
        if (rope == null) return;
        if (place == null && Places.of(serverLevel).overlaps(rope, worldPosition)) {
            // Somebody has copied the stand, for example with a command.
            Containers.dropItemStack(serverLevel, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(),
                    new ItemStack(MachineItems.SHIMENAWA.get()));
            takeRopeDown();
            return;
        }
        place().ifPresent(Place::tick);
    }

    // Saving

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (rope == null || level == null) return;
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(MachineItems.SHIMENAWA.get()));
        takeRopeDown();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        rope = input.read(ROPE, BoundingBox.CODEC).orElse(null);
        owner = input.read(OWNER, UUIDUtil.CODEC).orElse(null);
        bonds = input.read(BONDS, Codecs.BONDS.codec()).orElse(Bonds.NONE);
        place = null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable(ROPE, BoundingBox.CODEC, rope);
        output.storeNullable(OWNER, UUIDUtil.CODEC, owner);
        output.store(BONDS, Codecs.BONDS.codec(), bonds);
    }

    /** The client only needs to know what it draws. */
    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        var tag = super.getUpdateTag(registries);
        tag.remove(BONDS);
        return tag;
    }
}

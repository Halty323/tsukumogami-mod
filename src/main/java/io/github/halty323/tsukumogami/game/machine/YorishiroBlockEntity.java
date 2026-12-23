package io.github.halty323.tsukumogami.game.machine;

import com.mojang.serialization.Codec;
import io.github.halty323.tsukumogami.core.Bonds;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.shrine.SeatBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Knows who sits here, whose spirit that is, and what is inside the rope. */
public final class YorishiroBlockEntity extends SeatBlockEntity implements MenuProvider {
    private static final String ROPE = "rope";
    private static final String OWNER = "owner";
    private static final String BONDS = "bonds";
    private static final String ORDER = "order";
    private static final String HOMES = "homes";
    private static final Codec<List<BlockPos>> POSITIONS = BlockPos.CODEC.listOf();
    private static final Codec<Map<String, List<BlockPos>>> HOMES_CODEC = Codec.unboundedMap(Codec.STRING, POSITIONS);
    private static final int TICKS_PER_MINUTE = 1_200;

    private @Nullable BoundingBox rope;
    private @Nullable UUID owner;
    /** The friends and rivals of its owner's spirits. Remembered here for when the owner is away. */
    private Bonds bonds = Bonds.NONE;
    /** Where the plaques hang, the most important one first. */
    private List<BlockPos> order = List.of();
    /** Which kind of item lives in which chests. */
    private Map<String, List<BlockPos>> homes = Map.of();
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

    void giveSpiritTo(ServerPlayer player) {
        if (item().isEmpty()) return;
        if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, takeItem());
        else player.getInventory().placeItemBackInInventory(takeItem(), Prediction.SERVER_ONLY);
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

    /** The place that this stand works in. The rope may hang on another stand. */
    public Optional<Place> around() {
        if (rope != null) return place();
        return level instanceof ServerLevel serverLevel ? Place.at(serverLevel, worldPosition) : Optional.empty();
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

    List<BlockPos> order() {
        return order;
    }

    void arrange(List<BlockPos> newOrder) {
        if (order.equals(newOrder)) return;
        order = List.copyOf(newOrder);
        setChanged();
    }

    Map<String, List<BlockPos>> homes() {
        return homes;
    }

    void rememberHomes(Map<String, List<BlockPos>> newHomes) {
        if (homes.equals(newHomes)) return;
        homes = Map.copyOf(newHomes);
        setChanged();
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

    // The menu

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new YorishiroMenu(id, inventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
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
        order = input.read(ORDER, POSITIONS).orElse(List.of());
        homes = input.read(HOMES, HOMES_CODEC).orElse(Map.of());
        place = null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable(ROPE, BoundingBox.CODEC, rope);
        output.storeNullable(OWNER, UUIDUtil.CODEC, owner);
        output.store(BONDS, Codecs.BONDS.codec(), bonds);
        output.store(ORDER, POSITIONS, order);
        output.store(HOMES, HOMES_CODEC, homes);
    }

    /** The client only needs to know what it draws. */
    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        var tag = super.getUpdateTag(registries);
        for (var secret : List.of(BONDS, ORDER, HOMES)) tag.remove(secret);
        return tag;
    }
}

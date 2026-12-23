package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.machine.Hanging;
import io.github.halty323.tsukumogami.core.machine.Problem;
import io.github.halty323.tsukumogami.core.machine.Sentence;
import io.github.halty323.tsukumogami.game.ModComponents;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** What stands on a plaque that hangs somewhere. */
public final class EmaBlockEntity extends BlockEntity implements MenuProvider {
    private static final String SENTENCE = "sentence";

    private @Nullable Sentence sentence;
    /** How many players are changing it right now. Until they are done, nothing happens here. */
    private int writers;

    EmaBlockEntity(BlockPos pos, BlockState state) {
        super(MachineItems.EMA_ENTITY.get(), pos, state);
    }

    /** Empty on a new one. */
    public Optional<Sentence> sentence() {
        return Optional.ofNullable(sentence);
    }

    public void write(Sentence newSentence) {
        sentence = newSentence;
        setChanged();
        if (level == null) return;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        place().ifPresent(Place::lookSoon);
    }

    // Where it hangs

    public BlockPos hangsOn() {
        return worldPosition.relative(side().getOpposite());
    }

    /** Which side of the other block it hangs on. */
    public Direction side() {
        return getBlockState().getValue(Ema.FACING);
    }

    public Hanging where() {
        return level == null ? Hanging.BLOCK : Place.whereIs(level, hangsOn(), side());
    }

    Optional<Place> place() {
        return level instanceof ServerLevel serverLevel ? Place.at(serverLevel, hangsOn()) : Optional.empty();
    }

    /** Why it doesn't do what it says. */
    public Optional<Problem> problem() {
        return sentence().flatMap(written -> place().map(place -> place.problem(this))
                .orElseGet(() -> Optional.of(written.fits(where()) ? Problem.NO_ROPE : Problem.WRONG_PLACE)));
    }

    // The menu

    void open(ServerPlayer player) {
        if (sentence == null) Sentence.usual(where()).ifPresent(this::write);
        player.openMenu(this);
    }

    void startWriting() {
        writers++;
    }

    void stopWriting() {
        writers--;
        place().ifPresent(Place::lookSoon);
    }

    boolean isBeingWritten() {
        return writers > 0;
    }

    @Override
    public Component getDisplayName() {
        var there = level == null ? null : level.getBlockState(hangsOn()).getBlock().getName();
        return there == null ? getBlockState().getBlock().getName() : Component.translatable("tsukumogami.ema.title", there);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new EmaMenu(id, inventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        ((EmaMenu) menu).about().write(buffer);
    }

    // Saving

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        sentence = input.read(SENTENCE, Sentences.CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable(SENTENCE, Sentences.CODEC, sentence);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        sentence = components.get(ModComponents.SENTENCE.get());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(ModComponents.SENTENCE.get(), sentence);
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard(SENTENCE);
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

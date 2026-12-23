package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.upgrade.MachineBuilder;
import io.github.halty323.tsukumogami.game.upgrade.Machines;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Holds everything that lies in a machine from the living book, and works while the machine around it is complete. */
public abstract class BookMachineBlockEntity extends BlockEntity implements BuildingSite, MenuProvider, MachineSlots.Rules {
    private static final int TICKS_BETWEEN_CHECKS = 10;
    /** Holding the key repeats it every 4 ticks. */
    private static final int STILL_HELD_TICKS = 10;
    private static final int BUILDERS_DISTANCE = 16;

    private final String id;
    private final MachineSlots slots;
    private final ResourceHandler<ItemResource> entrance;
    private final ResourceHandler<ItemResource> exit;
    private @Nullable Map<BlockPos, BlockState> machine;
    private @Nullable Direction facing;
    private boolean complete;
    private MachineStatus status = MachineStatus.NOT_COMPLETE;
    private long lastUse = -STILL_HELD_TICKS;

    protected BookMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, String id, int inputs, int fuels, int results) {
        super(type, pos, state);
        this.id = id;
        slots = new MachineSlots(inputs, fuels, results, this);
        entrance = slots.entrance();
        exit = slots.exit();
    }

    /** Which machine this is, such as "tatara". */
    public String id() {
        return id;
    }

    public MachineSlots slots() {
        return slots;
    }

    /** For hoppers and pipes the core is the whole machine. What comes out leaves at the bottom. */
    ResourceHandler<ItemResource> side(@Nullable Direction side) {
        return side == null ? slots : side == Direction.DOWN ? exit : entrance;
    }

    @Override
    public Map<BlockPos, BlockState> machine() {
        var facingNow = getBlockState().getValue(BookMachineBlock.FACING);
        if (machine == null || facing != facingNow) {
            machine = Machines.around(worldPosition, facingNow, BookMachinesFile.machines().layout(id));
            facing = facingNow;
        }
        return machine;
    }

    /** The book explains it to everybody. */
    @Override
    public boolean isKnownTo(Player player) {
        return true;
    }

    /** Whether it was complete when it last looked, which costs nothing to ask. */
    public boolean wasComplete() {
        return complete;
    }

    /** Runs 20 times per second on the server. */
    void tick() {
        if (look()) {
            level.playSound(null, worldPosition, complete ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                    SoundSource.BLOCKS, 0.6F, 0.8F);
            completed(complete);
            if (complete) praiseBuilders();
        }
        boolean mayWork = complete && ServerConfig.isMachineEnabled(id);
        var now = work(mayWork);
        status = mayWork ? now : complete ? MachineStatus.SWITCHED_OFF : MachineStatus.NOT_COMPLETE;
    }

    /** Everybody who stands around it gets its advancement. It has the same name as the machine. */
    private void praiseBuilders() {
        if (!(level instanceof ServerLevel here)) return;
        var advancement = here.getServer().getAdvancements().get(Tsukumogami.id(id));
        if (advancement == null) return;
        for (var player : here.getPlayers(player -> player.blockPosition().closerThan(worldPosition, BUILDERS_DISTANCE))) {
            for (var criterion : advancement.value().criteria().keySet()) player.getAdvancements().award(advancement, criterion);
        }
    }

    /** What spirits nearby may say about it. */
    public abstract LineUse talk();

    /** What the menu says about it. */
    public MachineStatus status() {
        return status;
    }

    /** Runs 20 times per second in each player's own game. */
    void clientTick() {
        look();
        animate(complete);
    }

    /** @return whether the machine was just finished or damaged */
    private boolean look() {
        if (level.getGameTime() % TICKS_BETWEEN_CHECKS != 0) return false;
        boolean before = complete;
        complete = isComplete();
        return complete != before;
    }

    /** Looks at the machine now, for tests and for the moment after the last block. */
    public void lookAgain() {
        complete = isComplete();
        completed(complete);
    }

    /**
     * One tick on the server.
     *
     * @param mayWork whether it's complete and switched on
     */
    protected abstract MachineStatus work(boolean mayWork);

    protected void animate(boolean complete) {}

    /** The machine was just finished or damaged. */
    protected void completed(boolean complete) {}

    /** A player uses the core: builds the next block, or opens the menu. */
    void use(ServerPlayer player) {
        long now = level.getGameTime();
        boolean stillHeld = now - lastUse < STILL_HELD_TICKS;
        lastUse = now;
        if (!isComplete() && !player.isSecondaryUseActive() && MachineBuilder.placeNext(player, machine())) {
            if (isComplete()) {
                lookAgain();
                praiseBuilders();
            }
            return;
        }
        if (stillHeld) return;
        if (!isComplete()) {
            player.sendSystemMessage(Component.translatable("tsukumogami.machine.build", Component.keybind("key.use")).withStyle(ChatFormatting.GRAY));
            player.sendSystemMessage(whatIsMissing().withStyle(ChatFormatting.GRAY));
            if (isEmpty()) return;
        }
        player.openMenu(this);
    }

    private boolean isEmpty() {
        return slots.copyToList().stream().allMatch(ItemStack::isEmpty);
    }

    // Slots

    @Override
    public void changed() {
        setChanged();
    }

    @Override
    public boolean isFuel(ItemStack stack) {
        return false;
    }

    /** A player has taken results out of the menu. */
    void onResultTaken(Player player, ItemStack stack, int count) {
        stack.onCraftedBy(player, count);
        EventHooks.firePlayerSmeltedEvent(player, stack, count);
    }

    // Menu

    @Override
    public Component getDisplayName() {
        return Component.translatable("tsukumogami.machine." + id());
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
    }

    // Saving

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("slots").ifPresent(slots::deserialize);
        if (input.child("slots").isPresent()) complete = input.getBooleanOr("complete", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        slots.serialize(output.child("slots"));
        output.putBoolean("complete", complete);
    }

    /** Only what other players can see. */
    protected abstract CompoundTag visible();

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return visible();
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    protected void show() {
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null) return;
        completed(false);
        for (int slot = 0; slot < slots.size(); slot++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), slots.stack(slot));
            slots.put(slot, ItemStack.EMPTY);
        }
    }
}

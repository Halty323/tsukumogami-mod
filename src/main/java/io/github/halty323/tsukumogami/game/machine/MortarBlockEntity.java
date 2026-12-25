package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.BookMachines;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.game.ServerConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Pounds eight items with every blow, for as long as water runs into the trough. */
public final class MortarBlockEntity extends BookMachineBlockEntity {
    public static final int INPUTS = 9;
    public static final int RESULTS = 9;
    public static final int TICKS_PER_BLOW = 40;
    public static final int ITEMS_PER_BLOW = 8;
    private static final int FULL_BAR = 1_000;
    private static final int BLOW = 1;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return index == 0 ? status().ordinal() : (int) (swing / TICKS_PER_BLOW * FULL_BAR);
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return MortarMenu.DATA;
        }
    };

    /** How far the next blow is, in ticks. */
    private float swing;
    private float swingBefore;
    /** Whether the beam moves. */
    private boolean moving;
    private @Nullable BlockPos trough;

    public MortarBlockEntity(BlockPos pos, BlockState state) {
        super(MachineItems.MORTAR_ENTITY.get(), pos, state, BookMachines.POUNDER, INPUTS, 0, RESULTS);
    }

    @Override
    public boolean isInput(ItemStack stack) {
        return level != null && Pounding.of(level, stack).isPresent();
    }

    private boolean hasWater() {
        if (trough == null || !(level.getBlockState(trough).getBlock() instanceof Trough)) {
            trough = machine().entrySet().stream().filter(part -> part.getValue().getBlock() instanceof Trough).findFirst().orElseThrow().getKey();
        }
        return Trough.isRunning(level, trough);
    }

    // Work

    @Override
    protected MachineStatus work(boolean mayWork) {
        if (!mayWork) {
            move(false);
            return MachineStatus.IDLE;
        }
        if (!hasWater()) {
            move(false);
            return MachineStatus.NO_WATER;
        }
        float next = swing + ServerConfig.machineSpeed(id());
        if (next < TICKS_PER_BLOW) {
            swing = next;
            move(true);
            return isIdle() ? MachineStatus.IDLE : MachineStatus.RUNNING;
        }
        var status = pound();
        if (status == MachineStatus.FULL) {
            swing = TICKS_PER_BLOW - 1;
            move(false);
            return status;
        }
        swing = next - TICKS_PER_BLOW;
        move(true);
        level.blockEvent(worldPosition, getBlockState().getBlock(), BLOW, 0);
        return status;
    }

    private boolean isIdle() {
        for (int slot = 0; slot < INPUTS; slot++) {
            if (!slots().stack(slot).isEmpty()) return false;
        }
        return true;
    }

    /** One blow. */
    private MachineStatus pound() {
        int left = ITEMS_PER_BLOW;
        boolean blocked = false;
        for (int slot = 0; slot < INPUTS && left > 0; slot++) {
            var stack = slots().stack(slot);
            if (stack.isEmpty()) continue;
            var result = Pounding.of(level, stack).orElse(null);
            if (result == null) continue;
            var pieces = ItemStackTemplate.fromNonEmptyStack(stack);
            int pounded = pound(result, Math.min(left, stack.getCount()));
            if (pounded == 0) {
                blocked = true;
                continue;
            }
            slots().take(slot, pounded);
            left -= pounded;
            var bowl = Vec3.atCenterOf(worldPosition);
            ((ServerLevel) level).sendParticles(new ItemParticleOption(ParticleTypes.ITEM, pieces),
                    bowl.x(), bowl.y() + 0.45, bowl.z(), 8, 0.15, 0.05, 0.15, 0.06);
        }
        if (left == ITEMS_PER_BLOW) return blocked ? MachineStatus.FULL : MachineStatus.IDLE;
        level.playSound(null, worldPosition, SoundEvents.MACE_SMASH_GROUND, SoundSource.BLOCKS, 0.35F, 0.6F);
        level.playSound(null, worldPosition, SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.BLOCKS, 0.7F, 0.6F + level.getRandom().nextFloat() * 0.2F);
        return MachineStatus.RUNNING;
    }

    /** @return how many items there was room for */
    private int pound(Pounding.Result result, int most) {
        for (int count = most; count > 0; count--) {
            var results = new ArrayList<ItemStack>(List.of(result.result(count)));
            var extra = result.extra(count, level.getRandom());
            if (!extra.isEmpty()) results.add(extra);
            if (slots().addResults(results)) return count;
        }
        return 0;
    }

    private void move(boolean moving) {
        if (this.moving == moving) return;
        this.moving = moving;
        show();
    }

    /** The mortar draws the parts that move, and nobody else. */
    @Override
    protected void completed(boolean complete) {
        for (var part : machine().keySet()) PounderPart.assemble(level, part, complete);
    }

    // Look

    @Override
    protected void animate(boolean complete) {
        swingBefore = swing;
        if (moving && complete) swing = Math.min(TICKS_PER_BLOW, swing + ServerConfig.machineSpeed(id()));
    }

    /** Whether the parts that move are drawn by the mortar. */
    public boolean isAssembled() {
        var beam = worldPosition.relative(getBlockState().getValue(BookMachineBlock.FACING).getOpposite(), 2).above();
        var state = level.getBlockState(beam);
        return state.hasProperty(PounderPart.ASSEMBLED) && state.getValue(PounderPart.ASSEMBLED);
    }

    /** From 0, right after a blow, to 1, right before the next one. */
    public float swing(float partialTicks) {
        return (swingBefore + (swing - swingBefore) * partialTicks) / TICKS_PER_BLOW;
    }

    @Override
    public boolean triggerEvent(int event, int value) {
        if (event != BLOW) return super.triggerEvent(event, value);
        if (level.isClientSide()) {
            swing = 0;
            swingBefore = 0;
        }
        return true;
    }

    @Override
    public LineUse talk() {
        return LineUse.POUNDER;
    }

    // Menu and saving

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MortarMenu(id, inventory, this, data);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        swing = input.getFloatOr("swing", 0);
        swingBefore = swing;
        moving = input.getBooleanOr("moving", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putFloat("swing", swing);
    }

    @Override
    protected CompoundTag visible() {
        var tag = new CompoundTag();
        tag.putFloat("swing", swing);
        tag.putBoolean("moving", moving);
        return tag;
    }
}

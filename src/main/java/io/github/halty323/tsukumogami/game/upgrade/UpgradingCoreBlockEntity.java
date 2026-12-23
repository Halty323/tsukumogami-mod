package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.core.Page;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.shrine.SeatBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Holds the gear that gets an upgrade, and knows which machine has to stand around it. */
public final class UpgradingCoreBlockEntity extends SeatBlockEntity {
    private static final String SPIRIT = "spirit";
    private static final int TICKS_BETWEEN_CHECKS = 10;
    /** Holding the key repeats it every 4 ticks. */
    private static final int STILL_HELD_TICKS = 10;

    /** Whose machine this is. It stays when the gear is taken away, because building the machine may need that gear. */
    private @Nullable UUID spirit;
    private @Nullable Map<BlockPos, BlockState> machine;
    private @Nullable Direction facing;
    private long lastUse;

    UpgradingCoreBlockEntity(BlockPos pos, BlockState state) {
        super(UpgradeItems.UPGRADING_CORE_ENTITY.get(), pos, state);
    }

    /** What belongs around this core, from the ground up. Empty until the first gear lies on it. */
    public Map<BlockPos, BlockState> machine() {
        if (spirit == null) return Map.of();
        var facingNow = getBlockState().getValue(UpgradingCore.FACING);
        if (machine == null || facing != facingNow) {
            machine = Machines.around(worldPosition, facingNow, spirit);
            facing = facingNow;
        }
        return machine;
    }

    public boolean isComplete() {
        return spirit != null && level != null && missingAt().isEmpty();
    }

    /** How many of which blocks don't stand here yet. */
    public Map<Block, Integer> missing() {
        return Machines.count(missingAt().stream().map(machine()::get).toList());
    }

    private List<BlockPos> missingAt() {
        return machine().entrySet().stream().filter(block -> !Machines.fits(level.getBlockState(block.getKey()), block.getValue()))
                .map(Map.Entry::getKey).toList();
    }

    public boolean isFor(UUID spirit) {
        return spirit.equals(this.spirit);
    }

    /** Whether the player has dreamt of the machine that belongs here. */
    public boolean isKnownTo(Player player) {
        return spirit != null && player.getData(ModAttachments.NOTES).page(spirit).filter(Page::machineKnown).isPresent();
    }

    /** Runs 20 times per second on the server. */
    void tick() {
        if (level.getGameTime() % TICKS_BETWEEN_CHECKS != 0) return;
        boolean complete = isComplete();
        if (getBlockState().getValue(UpgradingCore.LIT) == complete) return;
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(UpgradingCore.LIT, complete));
        level.playSound(null, worldPosition, complete ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                SoundSource.BLOCKS, 0.6F, 1.4F);
    }

    /** The player lays some gear on this core. */
    void put(ServerPlayer player, ItemStack held) {
        if (!item().isEmpty()) return;
        var inside = SpiritItems.spiritOf(held);
        if (inside.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("tsukumogami.machine.no_spirit"));
            return;
        }
        lastUse = level.getGameTime();
        spirit = inside.get().id();
        machine = null;
        setItem(held.split(1));
        if (isComplete()) return;
        player.sendSystemMessage((isKnownTo(player) ? Component.translatable("tsukumogami.machine.build", Component.keybind("key.use"))
                : Component.translatable("tsukumogami.machine.unknown", item().getHoverName(), Dreams.DISTANCE)).withStyle(ChatFormatting.GRAY));
    }

    /** The player uses this core with an empty hand: builds the next block, or gives the gear back. */
    void use(ServerPlayer player) {
        boolean stillHeld = level.getGameTime() - lastUse < STILL_HELD_TICKS;
        lastUse = level.getGameTime();
        boolean mayBuild = isKnownTo(player) && !player.isSecondaryUseActive();
        if (mayBuild && MachineBuilder.placeNext(player, machine())) return;
        if (stillHeld) return;
        if (mayBuild && !isComplete()) player.sendSystemMessage(whatIsMissing().withStyle(ChatFormatting.GRAY));
        if (!item().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, takeItem());
    }

    private MutableComponent whatIsMissing() {
        var list = missing().entrySet().stream()
                .map(block -> (Component) Component.translatable("tsukumogami.machine.blocks", block.getValue(), block.getKey().getName())).toList();
        var text = Component.translatable("tsukumogami.machine.missing", ComponentUtils.formatList(list, Component.literal(", ")));
        boolean inTheWay = missingAt().stream().anyMatch(pos -> !level.getBlockState(pos).canBeReplaced());
        return inTheWay ? text.append(" ").append(Component.translatable("tsukumogami.machine.in_the_way")) : text;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        spirit = input.read(SPIRIT, UUIDUtil.CODEC).orElse(null);
        machine = null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable(SPIRIT, UUIDUtil.CODEC, spirit);
    }
}

package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Page;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.shrine.SeatBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Containers;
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
    private static final String UPGRADE = "upgrade";
    private static final String DONE_AT = "done_at";
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final int TICKS_BETWEEN_CHECKS = 10;
    private static final int INSTALLING_TICKS = 80;
    private static final int TICKS_BETWEEN_CLICKS = 8;
    /** From here on the spirit thinks that it has too many gears in its body. */
    private static final int TOO_MANY = 4;
    /** Holding the key repeats it every 4 ticks. */
    private static final int STILL_HELD_TICKS = 10;

    /** Whose machine this is. It stays when the gear is taken away, because building the machine may need that gear. */
    private @Nullable UUID spirit;
    private @Nullable Map<BlockPos, BlockState> machine;
    private @Nullable Direction facing;
    private long lastUse;
    /** What the clockwork is building into the gear right now. */
    private ItemStack upgrade = ItemStack.EMPTY;
    private long doneAt;
    /** Who hears about it. Not saved. */
    private @Nullable UUID owner;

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

    /** The upgrade that is on its way into the gear, or an empty stack. */
    public ItemStack upgrade() {
        return upgrade;
    }

    /** How much of the upgrade is built in, from 0 to 1. */
    public float progress(float partialTicks) {
        return Math.clamp(1 - (doneAt - level.getGameTime() - partialTicks) / INSTALLING_TICKS, 0, 1);
    }

    /** Runs 20 times per second on the server. */
    void tick() {
        if (level.getGameTime() % TICKS_BETWEEN_CHECKS == 0) checkMachine();
        if (upgrade.isEmpty()) return;
        long left = doneAt - level.getGameTime();
        if (left <= 0) finish();
        else if (left % TICKS_BETWEEN_CLICKS == 0) {
            level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3F, 0.8F + progress(0));
        }
    }

    private void checkMachine() {
        boolean complete = isComplete();
        if (!complete && !upgrade.isEmpty()) stop();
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

    /** The player gives the machine an upgrade for the gear on this core. */
    void install(ServerPlayer player, ItemStack held) {
        if (isStillHeld()) return;
        var problem = problemWith(player, ((UpgradeItem) held.getItem()).upgrade());
        if (problem.isPresent()) {
            player.sendSystemMessage(problem.get().withStyle(ChatFormatting.GRAY));
            return;
        }
        upgrade = held.consumeAndReturn(1, player);
        doneAt = level.getGameTime() + INSTALLING_TICKS;
        owner = player.getUUID();
        saveAndSend();
        level.playSound(null, worldPosition, SoundEvents.CRAFTER_CRAFT, SoundSource.BLOCKS, 0.6F, 0.8F);
    }

    /** Says plainly why an upgrade can't be installed now. */
    private Optional<MutableComponent> problemWith(ServerPlayer player, Upgrade wanted) {
        if (!(item().getItem() instanceof GearItem gear)) return Optional.of(text("no_gear"));
        if (!isComplete()) return Optional.of(isKnownTo(player) ? whatIsMissing() : text("no_machine"));
        if (!upgrade.isEmpty()) return Optional.of(text("busy"));
        if (with(wanted).isPresent()) return Optional.empty();
        var name = Component.translatable(UpgradeItems.of(wanted).getDescriptionId());
        if (!wanted.fits(gear.body())) return Optional.of(text("does_not_fit", name, UpgradeItem.fittingGear(wanted)));
        if (UpgradeItems.installedIn(item()).level(wanted) == wanted.maxLevel()) {
            return Optional.of(text("strongest", name, wanted.maxLevel()));
        }
        var rarity = GrowthTracker.growthOf(item()).rarity();
        return Optional.of(text(rarity.next().isPresent() ? "full" : "full_legendary", rarity.sockets()));
    }

    /** The upgrades of this gear with one more, or empty if it can't have that one. */
    private Optional<Installed> with(Upgrade added) {
        if (!(item().getItem() instanceof GearItem gear)) return Optional.empty();
        return UpgradeItems.installedIn(item()).add(added, gear.body(), GrowthTracker.growthOf(item()).rarity());
    }

    private void finish() {
        var installed = upgrade.getItem() instanceof UpgradeItem added ? with(added.upgrade()) : Optional.<Installed>empty();
        if (!isComplete() || installed.isEmpty()) {
            stop();
            return;
        }
        var name = upgrade.getHoverName();
        upgrade = ItemStack.EMPTY;
        UpgradeItems.setInstalled(item(), installed.get());
        saveAndSend();
        level.playSound(null, worldPosition, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.8F, 1);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.WAX_ON, worldPosition.getX() + 0.5, worldPosition.getY() + 1.3,
                    worldPosition.getZ() + 0.5, 14, 0.25, 0.25, 0.25, 4);
        }
        int used = installed.get().sockets().size();
        int sockets = GrowthTracker.growthOf(item()).rarity().sockets();
        owner().ifPresent(player -> {
            player.sendOverlayMessage(text("installed", name, used, sockets));
            SpiritItems.spiritOf(item()).ifPresent(spirit ->
                    Speech.sayLine(player, spirit, used < TOO_MANY ? LineUse.UPGRADED : LineUse.TOO_MANY_GEARS, RNG));
        });
    }

    private Optional<ServerPlayer> owner() {
        return owner != null && level.getPlayerByUUID(owner) instanceof ServerPlayer player ? Optional.of(player) : Optional.empty();
    }

    /** The machine was damaged, so the upgrade comes back. */
    private void stop() {
        Block.popResource(level, worldPosition.above(), upgrade);
        upgrade = ItemStack.EMPTY;
        saveAndSend();
        owner().ifPresent(player -> player.sendSystemMessage(text("stopped").withStyle(ChatFormatting.GRAY)));
    }

    private void takeOut(ServerPlayer player) {
        var installed = UpgradeItems.installedIn(item());
        int last = installed.sockets().size() - 1;
        var removed = new ItemStack(UpgradeItems.of(installed.sockets().get(last)));
        UpgradeItems.setInstalled(item(), installed.remove(last));
        saveAndSend();
        level.playSound(null, worldPosition, SoundEvents.CRAFTER_FAIL, SoundSource.BLOCKS, 0.6F, 1.2F);
        player.sendOverlayMessage(text("taken_out", removed.getHoverName()));
        giveBack(player, removed);
    }

    /** Leaves the hand empty if there's another free slot. Otherwise the next click would put the upgrade in again. */
    private static void giveBack(ServerPlayer player, ItemStack stack) {
        var inventory = player.getInventory();
        var items = inventory.getNonEquipmentItems();
        boolean joinsOthers = inventory.getSlotWithRemainingSpace(stack) >= 0;
        for (int slot = 0; !joinsOthers && slot < items.size(); slot++) {
            if (items.get(slot).isEmpty() && slot != inventory.getSelectedSlot()) {
                inventory.setItem(slot, stack);
                return;
            }
        }
        inventory.placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
    }

    /** Holding the key uses the core again and again. Most things happen only the first time. */
    private boolean isStillHeld() {
        boolean stillHeld = level.getGameTime() - lastUse < STILL_HELD_TICKS;
        lastUse = level.getGameTime();
        return stillHeld;
    }

    private static MutableComponent text(String key, Object... values) {
        return Component.translatable("tsukumogami.upgrade." + key, values);
    }

    /** The player uses this core with an empty hand: builds the next block, takes out an upgrade, or gets the gear back. */
    void use(ServerPlayer player) {
        boolean stillHeld = isStillHeld();
        boolean sneaking = player.isSecondaryUseActive();
        boolean mayBuild = isKnownTo(player) && !sneaking;
        if (mayBuild && MachineBuilder.placeNext(player, machine())) return;
        if (stillHeld) return;
        if (!upgrade.isEmpty()) {
            player.sendOverlayMessage(text("busy"));
            return;
        }
        if (sneaking && isComplete() && !UpgradeItems.installedIn(item()).sockets().isEmpty()) {
            takeOut(player);
            return;
        }
        if (mayBuild && !isComplete()) player.sendSystemMessage(whatIsMissing().withStyle(ChatFormatting.GRAY));
        if (!item().isEmpty() && player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, takeItem());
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
        upgrade = input.read(UPGRADE, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        doneAt = input.getLongOr(DONE_AT, 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable(SPIRIT, UUIDUtil.CODEC, spirit);
        if (upgrade.isEmpty()) return;
        output.store(UPGRADE, ItemStack.OPTIONAL_CODEC, upgrade);
        output.putLong(DONE_AT, doneAt);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), upgrade);
        upgrade = ItemStack.EMPTY;
    }
}

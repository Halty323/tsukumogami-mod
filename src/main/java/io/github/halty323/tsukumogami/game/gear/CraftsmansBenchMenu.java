package io.github.halty323.tsukumogami.game.gear;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Builds new gear from three materials. With gear in the first slot, it swaps the parts of that gear instead,
 * for as many materials as there are.
 */
public final class CraftsmansBenchMenu extends ItemCombinerMenu {
    public static final int GEAR = 0;
    public static final int MAIN = 1;
    public static final int SECOND = 2;
    public static final int BINDING = 3;
    public static final int RESULT = 4;
    /** What can be built. The index is the id of the button. */
    public static final List<BodyType> TYPES = Arrays.stream(BodyType.values()).filter(type -> type.isTool() || type.isArmor()).toList();
    public static final int SLOTS_Y = 48;

    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    private final DataSlot chosen = DataSlot.standalone();

    /** On the client. */
    public CraftsmansBenchMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public CraftsmansBenchMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(GearItems.BENCH_MENU.get(), id, inventory, access, ItemCombinerMenuSlotDefinition.create()
                .withSlot(GEAR, 17, SLOTS_Y, stack -> stack.getItem() instanceof GearItem)
                .withSlot(MAIN, 53, SLOTS_Y, stack -> fitsSomewhere(stack, PartSlot.MAIN))
                .withSlot(SECOND, 75, SLOTS_Y, stack -> fitsSomewhere(stack, PartSlot.SECOND))
                .withSlot(BINDING, 97, SLOTS_Y, stack -> fitsSomewhere(stack, PartSlot.BINDING))
                .withResultSlot(RESULT, 143, SLOTS_Y)
                .build());
        addDataSlot(chosen);
    }

    private static boolean fitsSomewhere(ItemStack stack, PartSlot part) {
        return TYPES.stream().anyMatch(type -> GearItems.materialOf(stack, part, type).isPresent());
    }

    /** The kind of the gear in the first slot, or else what the buttons say. */
    public BodyType type() {
        var gear = inputSlots.getItem(GEAR);
        return gear.isEmpty() ? TYPES.get(chosen.get()) : GearItems.typeOf(gear);
    }

    public boolean isSwapping() {
        return !inputSlots.getItem(GEAR).isEmpty();
    }

    /** @return null for the slots of the gear and the result */
    public static PartSlot part(int slot) {
        return slot >= MAIN && slot <= BINDING ? PartSlot.values()[slot - MAIN] : null;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button < 0 || button >= TYPES.size() || isSwapping()) return false;
        chosen.set(button);
        createResult();
        return true;
    }

    /** Only the server decides, because the look of a new part is random. */
    @Override
    public void createResult() {
        if (player.level().isClientSide()) return;
        resultSlots.setItem(0, isSwapping() ? swapped() : built());
        broadcastChanges();
    }

    private ItemStack built() {
        var parts = GearItems.partsOf(new ItemStack(GearItems.of(type())));
        for (var part : PartSlot.values()) {
            if (!isPaid(part)) return ItemStack.EMPTY;
            parts = parts.with(part, material(part));
        }
        return GearItems.create(type(), parts, RNG);
    }

    private ItemStack swapped() {
        var gear = inputSlots.getItem(GEAR);
        var before = GearItems.partsOf(gear);
        var after = before;
        for (var part : paidParts()) {
            if (!isPaid(part) || before.get(part).equals(material(part))) return ItemStack.EMPTY;
            after = after.with(part, material(part));
        }
        if (after.equals(before)) return ItemStack.EMPTY;
        var result = gear.copy();
        GearItems.setParts(result, after, RNG);
        if (!after.main().equals(before.main())) feelNewMetal(result, after.main());
        return result;
    }

    /** Changes the shown result already, so it's part of the gear however it is taken. */
    private void feelNewMetal(ItemStack gear, String metal) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        boolean hates = SpiritItems.spiritOf(gear).filter(spirit -> Mood.hates(spirit, metal)).isPresent();
        SpiritItems.update(gear, spirit -> Mood.afterNewMetal(spirit, metal));
        if (hates) Memories.remember(serverPlayer, gear, MemoryType.PART_SWAPPED);
    }

    private ItemStack paidWith(PartSlot part) {
        return inputSlots.getItem(MAIN + part.ordinal());
    }

    private List<PartSlot> paidParts() {
        return Arrays.stream(PartSlot.values()).filter(part -> !paidWith(part).isEmpty()).toList();
    }

    private boolean isPaid(PartSlot part) {
        var stack = paidWith(part);
        return GearItems.materialOf(stack, part, type()).isPresent() && stack.getCount() >= part.amount(type());
    }

    private String material(PartSlot part) {
        return GearItems.materialOf(paidWith(part), part, type()).orElseThrow();
    }

    @Override
    protected void onTake(Player player, ItemStack taken) {
        var type = type();
        var gear = inputSlots.getItem(GEAR);
        var returned = new ArrayList<ItemStack>();
        for (var part : paidParts()) {
            if (!gear.isEmpty()) returned.add(GearItems.returned(gear, part));
            paidWith(part).shrink(part.amount(type));
        }
        inputSlots.removeItemNoUpdate(GEAR);
        inputSlots.setChanged();
        access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1, 1));
        if (player instanceof ServerPlayer serverPlayer) {
            for (var stack : returned) player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
            SpiritItems.spiritOf(gear).filter(spirit -> !SpiritItems.isAsleep(gear)).ifPresent(spirit -> Speech.sayLine(serverPlayer, spirit, LineUse.PART, RNG));
        }
    }

    /** One at a time. Otherwise a swap would go on and build new gear from what is left. */
    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        var moved = super.quickMoveStack(player, slot);
        return slot == RESULT ? ItemStack.EMPTY : moved;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
        return target.container != resultSlots && super.canTakeItemForPickAll(carried, target);
    }

    @Override
    protected boolean isValidBlock(BlockState state) {
        return state.is(GearItems.BENCH.get());
    }
}

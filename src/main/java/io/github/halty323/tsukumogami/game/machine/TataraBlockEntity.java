package io.github.halty323.tsukumogami.game.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.BookMachines;
import io.github.halty323.tsukumogami.core.Heat;
import io.github.halty323.tsukumogami.core.JewelSteel;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.game.Knowledge;
import io.github.halty323.tsukumogami.game.ServerConfig;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.floats.ResolvableFloat;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.NeoForgeLootContextParams;

/** Smelts eight items at once, and gets faster the longer it runs. */
public final class TataraBlockEntity extends BookMachineBlockEntity {
    public static final int INPUTS = 9;
    public static final int FUELS = 3;
    public static final int RESULTS = 9;
    /** So many items are in work at the same time. */
    public static final int LANES = 8;
    /** A furnace needs 200 ticks for what takes 100 here. */
    private static final float SPEED = 2;
    /** Charcoal is what a tatara was made for. */
    private static final int WITH_CHARCOAL = 2;
    /** Adding up many small steps is never exact. */
    private static final float NOTHING = 0.01F;
    private static final int FULL_BAR = 1_000;
    private static final int NO_STEEL = -1;
    private static final TagKey<Item> IRON_DUSTS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "dusts/iron"));

    /** What is in work in one slot: so many items at once, and how much of the work is done, in ticks of a furnace. */
    private static final class Batch {
        static final Codec<Batch> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("count").forGetter(batch -> batch.count),
                Codec.FLOAT.fieldOf("done").forGetter(batch -> batch.done)
        ).apply(i, Batch::new));

        int count;
        float done;
        /** What it needs, only for the menu. */
        int needed = 1;

        Batch(int count, float done) {
            this.count = count;
            this.done = done;
        }

        void stop() {
            count = 0;
            done = 0;
        }
    }

    /** What the menu shows. */
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> status().ordinal();
                case 1 -> (int) (heat.share() * FULL_BAR);
                case 2 -> heat.airTicks();
                case TataraMenu.STEEL -> steelTicks < 0 ? 0 : 1 + (FULL_BAR - 1) * steelTicks / JewelSteel.SMELT_TICKS;
                case 3 -> fuelOfPiece > 0 ? Mth.ceil(fuel / fuelOfPiece * FULL_BAR) : 0;
                default -> {
                    var batch = batches[index - TataraMenu.FIRST_PROGRESS];
                    yield batch.count > 0 ? Math.min(FULL_BAR, Math.round(batch.done / batch.needed * FULL_BAR)) : 0;
                }
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return TataraMenu.DATA;
        }
    };

    private final Batch[] batches = new Batch[INPUTS];
    private final List<RecipeManager.CachedCheck<SingleRecipeInput, ? extends AbstractCookingRecipe>> recipes;
    private Heat heat = Heat.COLD;
    /** In ticks of a furnace, like the batches. */
    private float fuel;
    private float fuelOfPiece;
    private float experience;
    /** How long the jewel steel in it has been smelting, or {@link #NO_STEEL}. */
    private int steelTicks = NO_STEEL;
    /** What the steel is made of. It comes back when somebody breaks the core. */
    private List<ItemStack> steelParts = List.of();
    /** The slot that gets the next free lane first, so that none has to wait forever. */
    private int turn;

    public TataraBlockEntity(BlockPos pos, BlockState state) {
        super(MachineItems.TATARA_ENTITY.get(), pos, state, BookMachines.TATARA, INPUTS, FUELS, RESULTS);
        Arrays.setAll(batches, slot -> new Batch(0, 0));
        recipes = Arrays.stream(batches).<RecipeManager.CachedCheck<SingleRecipeInput, ? extends AbstractCookingRecipe>>map(
                batch -> RecipeManager.createCheck(RecipeType.SMELTING)).toList();
    }

    public Heat heat() {
        return heat;
    }

    /** For tests and commands. */
    public void setHeat(Heat heat) {
        this.heat = heat;
        setChanged();
        show();
    }

    public float experience() {
        return experience;
    }

    @Override
    public boolean isInput(ItemStack stack) {
        return level != null && level.recipeAccess().propertySet(RecipePropertySet.FURNACE_INPUT).test(stack);
    }

    @Override
    public boolean isFuel(ItemStack stack) {
        return stack.has(DataComponents.COOKING_FUEL);
    }

    @Override
    public void replaced(int slot) {
        if (slot < INPUTS) batches[slot].stop();
    }

    // Work

    @Override
    protected MachineStatus work(boolean mayWork) {
        var status = !mayWork ? MachineStatus.IDLE : steelTicks == NO_STEEL ? smelt() : smeltSteel();
        boolean running = status == MachineStatus.RUNNING;
        if (running || !heat.equals(Heat.COLD)) {
            heat = heat.next(running);
            setChanged();
        }
        if (getBlockState().getValue(TataraBlock.LIT) != running) {
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(TataraBlock.LIT, running));
            show();
        }
        return status;
    }

    private MachineStatus smelt() {
        var status = fillLanes();
        float ticks = SPEED * heat.speed() * ServerConfig.machineSpeed(id());
        float needed = 0;
        for (int slot = 0; slot < INPUTS; slot++) needed += ticksToDo(slot, ticks) * batches[slot].count;
        if (needed < NOTHING) {
            // Everything is done, but had no room yet.
            for (int slot = 0; slot < INPUTS; slot++) finish(slot);
            return status;
        }
        while (fuel < needed - NOTHING && burnNext()) {}
        if (fuel <= 0) return MachineStatus.NO_FUEL;
        float share = Math.min(1, fuel / needed);
        for (int slot = 0; slot < INPUTS; slot++) {
            var batch = batches[slot];
            float done = ticksToDo(slot, ticks) * share;
            batch.done += done;
            fuel -= done * batch.count;
        }
        if (share < 1) fuel = 0;
        for (int slot = 0; slot < INPUTS; slot++) finish(slot);
        return MachineStatus.RUNNING;
    }

    // Jewel steel

    public boolean isSmeltingSteel() {
        return steelTicks != NO_STEEL;
    }

    /** Whether enough iron dust lies in the tatara, and enough charcoal. */
    public boolean hasEnoughForSteel() {
        return countForSteel(0, INPUTS, IRON_DUSTS) >= JewelSteel.SMELT_AMOUNT
                && countForSteel(INPUTS, INPUTS + FUELS, MachineItems.CHARCOAL) >= JewelSteel.SMELT_AMOUNT;
    }

    private int countForSteel(int from, int to, TagKey<Item> wanted) {
        int count = 0;
        for (int slot = from; slot < to; slot++) if (slots().stack(slot).is(wanted)) count += slots().stack(slot).getCount();
        return count;
    }

    /** Puts everything for one ingot into the fire. That always works, for those who know how. @return whether it has begun */
    boolean startSteel(Player player) {
        if (!Knowledge.has(player, Knowledge.JEWEL_STEEL) || !wasComplete() || isSmeltingSteel() || !hasEnoughForSteel()) return false;
        var parts = new ArrayList<ItemStack>();
        takeForSteel(0, INPUTS, IRON_DUSTS, parts);
        takeForSteel(INPUTS, INPUTS + FUELS, MachineItems.CHARCOAL, parts);
        steelParts = List.copyOf(parts);
        steelTicks = 0;
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1, 0.6F);
        return true;
    }

    private void takeForSteel(int from, int to, TagKey<Item> wanted, List<ItemStack> parts) {
        int left = JewelSteel.SMELT_AMOUNT;
        for (int slot = from; slot < to && left > 0; slot++) {
            var stack = slots().stack(slot);
            if (!stack.is(wanted)) continue;
            int taken = Math.min(left, stack.getCount());
            parts.add(stack.copyWithCount(taken));
            slots().take(slot, taken);
            left -= taken;
        }
    }

    /** Everything else waits until it's done. */
    private MachineStatus smeltSteel() {
        if (steelTicks < JewelSteel.SMELT_TICKS) {
            steelTicks = Math.min(JewelSteel.SMELT_TICKS, steelTicks + Math.max(1, Math.round(ServerConfig.machineSpeed(id()))));
            return MachineStatus.RUNNING;
        }
        if (!slots().addResults(List.of(new ItemStack(MachineItems.JEWEL_STEEL_INGOT.get())))) return MachineStatus.FULL;
        steelTicks = NO_STEEL;
        steelParts = List.of();
        level.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.4F, 1.4F);
        return MachineStatus.RUNNING;
    }

    /** What luck makes of iron dust while the tatara is as hot as it gets. */
    public int lumpsFrom(ItemStack stack, int count, RandomGenerator rng) {
        return heat.isFull() && stack.is(IRON_DUSTS) ? JewelSteel.lumps(count, rng) : 0;
    }

    // Everything else

    /** A batch that is done but has no room for its results needs no more fuel. */
    private float ticksToDo(int slot, float ticks) {
        var batch = batches[slot];
        return batch.count == 0 ? 0 : Math.min(ticks, Math.max(0, batch.needed - batch.done));
    }

    private Optional<? extends AbstractCookingRecipe> recipe(int slot, ItemStack stack) {
        return stack.isEmpty() ? Optional.empty() : recipes.get(slot).getRecipeFor(new SingleRecipeInput(stack), (ServerLevel) level)
                .map(recipe -> recipe.value());
    }

    /** Gives the free lanes to the slots that have something to smelt, one after another. */
    private MachineStatus fillLanes() {
        int free = LANES;
        for (int slot = 0; slot < INPUTS; slot++) {
            var batch = batches[slot];
            var stack = slots().stack(slot);
            var recipe = recipe(slot, stack);
            if (recipe.isEmpty()) batch.stop();
            else batch.needed = Math.max(1, recipe.get().cookingTime());
            if (batch.count > stack.getCount()) batch.count = stack.getCount();
            free -= batch.count;
        }
        var status = MachineStatus.IDLE;
        var wanted = new int[INPUTS];
        boolean found = true;
        while (free > 0 && found) {
            found = false;
            for (int i = 0; i < INPUTS && free > 0; i++) {
                int slot = (turn + i) % INPUTS;
                var stack = slots().stack(slot);
                if (batches[slot].count > 0 || wanted[slot] >= stack.getCount() || recipe(slot, stack).isEmpty()) continue;
                if (!hasRoomFor(slot, wanted[slot] + 1)) {
                    status = MachineStatus.FULL;
                    continue;
                }
                wanted[slot]++;
                free--;
                found = true;
            }
        }
        for (int slot = 0; slot < INPUTS; slot++) {
            if (wanted[slot] == 0) {
                if (batches[slot].count > 0 && !hasRoomFor(slot, batches[slot].count)) status = MachineStatus.FULL;
                continue;
            }
            batches[slot].count = wanted[slot];
            batches[slot].done = 0;
            turn = (slot + 1) % INPUTS;
        }
        return status;
    }

    private ItemStack result(int slot, int count) {
        var stack = slots().stack(slot);
        var result = recipe(slot, stack).map(recipe -> recipe.assemble(new SingleRecipeInput(stack))).orElse(ItemStack.EMPTY).copy();
        result.setCount(result.getCount() * count);
        return result;
    }

    private boolean hasRoomFor(int slot, int count) {
        var result = result(slot, count);
        return !result.isEmpty() && slots().roomFor(result) >= result.getCount();
    }

    /** The items leave their slot in the same moment in which the results arrive. */
    private void finish(int slot) {
        var batch = batches[slot];
        if (batch.count == 0 || batch.done < batch.needed - NOTHING) return;
        var recipe = recipe(slot, slots().stack(slot)).orElseThrow();
        int lumps = lumpsFrom(slots().stack(slot), batch.count, RandomGenerator.getDefault());
        var lucky = List.of(result(slot, batch.count - lumps), new ItemStack(MachineItems.JEWEL_STEEL_LUMP.get(), lumps));
        // No luck when there's no room for it.
        if ((lumps == 0 || !slots().addResults(lucky)) && !slots().addResults(List.of(result(slot, batch.count)))) return;
        experience += recipe.experience() * batch.count;
        slots().take(slot, batch.count);
        batch.stop();
    }

    /** Lights the next piece of fuel. @return whether there was one */
    private boolean burnNext() {
        for (int slot = INPUTS; slot < INPUTS + FUELS; slot++) {
            var stack = slots().stack(slot);
            if (stack.isEmpty()) continue;
            float ticks = ticksOf(stack);
            if (ticks <= 0) continue;
            var remainder = stack.getCraftingRemainder();
            slots().take(slot, 1);
            if (remainder != null) returnRemainder(slot, remainder.create());
            // What is left of the piece before burns, too.
            fuel += ticks;
            fuelOfPiece = Math.max(ticks, fuel);
            return true;
        }
        return false;
    }

    private void returnRemainder(int slot, ItemStack remainder) {
        if (slots().addResults(List.of(remainder))) return;
        if (slots().stack(slot).isEmpty()) slots().put(slot, remainder);
        else Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), remainder);
    }

    /** How long a furnace would burn with it, or twice as long for charcoal. */
    private float ticksOf(ItemStack stack) {
        var context = new LootContext.Builder(new LootParams.Builder((ServerLevel) level)
                .withParameter(LootContextParams.BLOCK_STATE, getBlockState())
                .withParameter(LootContextParams.BLOCK_ENTITY, this)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                .withParameter(LootContextParams.CONTAINER, slot -> null)
                .withOptionalParameter(NeoForgeLootContextParams.QUERIED_STACK, stack)
                .create(LootContextParamSets.CONTAINER_PROCESS)).create(Optional.empty());
        int ticks = ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime, context, 0);
        float speed = ResolvableFloat.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::speedMultiplier, context, 1);
        return ticks * speed * (stack.is(MachineItems.CHARCOAL) ? WITH_CHARCOAL : 1);
    }

    /** Somebody has stepped on one of its bellows. */
    void blow() {
        heat = heat.step();
        setChanged();
        show();
    }

    @Override
    void onResultTaken(Player player, ItemStack stack, int count) {
        super.onResultTaken(player, stack, count);
        giveExperience(player.position());
    }

    private void giveExperience(Vec3 where) {
        if (!(level instanceof ServerLevel serverLevel) || experience <= 0) return;
        int whole = Mth.floor(experience);
        if (level.getRandom().nextFloat() < experience - whole) whole++;
        experience = 0;
        setChanged();
        ExperienceOrb.award(serverLevel, where, whole);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        giveExperience(Vec3.atCenterOf(pos));
        for (var stack : steelParts) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
        steelParts = List.of();
        steelTicks = NO_STEEL;
    }

    // Look

    /** The player's own game counts the heat itself, and only hears about steps on the bellows. */
    @Override
    protected void animate(boolean complete) {
        boolean lit = getBlockState().getValue(TataraBlock.LIT);
        heat = heat.next(lit);
        if (!lit) return;
        var random = level.getRandom();
        var tub = Vec3.atCenterOf(worldPosition).relative(getBlockState().getValue(BookMachineBlock.FACING).getOpposite(), 1);
        boolean alongX = getBlockState().getValue(BookMachineBlock.FACING).getAxis() == Direction.Axis.Z;
        float strength = 0.2F + 0.3F * heat.share() + (heat.airTicks() > 0 ? 0.4F : 0);
        if (random.nextFloat() < strength) {
            double along = random.nextDouble() * 2.6 - 1.3;
            double across = random.nextDouble() * 0.6 - 0.3;
            level.addParticle(random.nextInt(4) == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, tub.x() + (alongX ? along : across),
                    tub.y() + 1.6, tub.z() + (alongX ? across : along), 0, 0.03 + 0.05 * strength, 0);
        }
        if (random.nextInt(4) == 0) {
            level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, tub.x(), tub.y() + 2.4, tub.z(), 0, 0.05, 0);
        }
        if (random.nextInt(20) == 0) {
            level.playLocalSound(worldPosition, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1, 0.7F, false);
        }
    }

    @Override
    public LineUse talk() {
        return LineUse.TATARA;
    }

    // Menu and saving

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new TataraMenu(id, inventory, this, data);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        heat = new Heat(input.getFloatOr("warmth", heat.warmth()), input.getIntOr("air", 0));
        fuel = input.getFloatOr("fuel", 0);
        fuelOfPiece = input.getFloatOr("fuel_of_piece", 0);
        experience = input.getFloatOr("experience", 0);
        steelTicks = input.getIntOr("steel_ticks", NO_STEEL);
        steelParts = input.read("steel_parts", ItemStack.CODEC.listOf()).orElse(List.of());
        input.read("batches", Batch.CODEC.listOf(INPUTS, INPUTS)).ifPresent(saved -> {
            for (int slot = 0; slot < INPUTS; slot++) batches[slot] = saved.get(slot);
        });
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putFloat("warmth", heat.warmth());
        output.putInt("air", heat.airTicks());
        output.putFloat("fuel", fuel);
        output.putFloat("fuel_of_piece", fuelOfPiece);
        output.putFloat("experience", experience);
        if (isSmeltingSteel()) {
            output.putInt("steel_ticks", steelTicks);
            output.store("steel_parts", ItemStack.CODEC.listOf(), steelParts);
        }
        output.store("batches", Batch.CODEC.listOf(INPUTS, INPUTS), List.of(batches));
    }

    @Override
    protected CompoundTag visible() {
        var tag = new CompoundTag();
        tag.putFloat("warmth", heat.warmth());
        tag.putInt("air", heat.airTicks());
        return tag;
    }
}

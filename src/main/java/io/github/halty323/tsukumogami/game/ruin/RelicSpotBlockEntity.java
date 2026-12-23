package io.github.halty323.tsukumogami.game.ruin;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Sweeping;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItem;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** One relic whose spirit is already there, and has been for a long time. */
public final class RelicSpotBlockEntity extends BlockEntity {
    static final String KIND = "kind";
    static final String HOUSE = "house";
    private static final String RELIC = "relic";
    private static final String HABITS = "habits";
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    /** The spirits of a warm house were treated well. */
    private static final int HAPPY = 100;
    private static final int ALL_WISHES = 3;

    private Optional<SpiritKind> kind = Optional.empty();
    private Optional<House> house = Optional.empty();
    private ItemStack relic = ItemStack.EMPTY;
    private ItemStack sleeping = ItemStack.EMPTY;
    private RelicHabits habits = new RelicHabits();
    private final Sweeping sweeping = new Sweeping();
    /** Where it looks on this computer, in degrees. Not a number until it has turned. */
    private float gaze = Float.NaN;

    RelicSpotBlockEntity(BlockPos pos, BlockState state) {
        super(RuinBlocks.RELIC_SPOT_ENTITY.get(), pos, state);
    }

    public ItemStack relic() {
        return relic;
    }

    /** The same with closed eyes and no flame, for drawing. It wants to look like any old thing. */
    public ItemStack sleepingRelic() {
        if (sleeping.isEmpty() && !relic.isEmpty()) {
            sleeping = relic.copy();
            sleeping.set(ModComponents.ASLEEP.get(), Unit.INSTANCE);
            sleeping.set(ModComponents.WENT_OUT.get(), Unit.INSTANCE);
        }
        return sleeping;
    }

    /** The house whose lights go out when somebody takes this. */
    Optional<House> house() {
        return house;
    }

    /** What the player at this computer sees of a broom. */
    public Sweeping sweeping() {
        return sweeping;
    }

    /** Which way it faces for the player at this computer. */
    public float gaze() {
        return Float.isNaN(gaze) ? getBlockState().getValue(RelicSpot.FACING).toYRot() : gaze;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, RelicSpotBlockEntity spot) {
        if (spot.relic.isEmpty()) spot.wake(level);
        if (level.getGameTime() % RelicHabits.TICKS_BETWEEN == 0) spot.habits.live((ServerLevel) level, pos, state, spot);
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, RelicSpotBlockEntity spot) {
        var viewer = level.players().stream().filter(Player::isLocalPlayer).findFirst();
        if (viewer.isEmpty() || !(spot.relic.getItem() instanceof SpiritItem item)) return;
        boolean isSeen = Watching.sees(viewer.get(), pos);
        if (item.kind() != SpiritKind.SANDALS && !isSeen) spot.turnTo(viewer.get());
        if (item.kind() != SpiritKind.BROOM) return;
        boolean strokes = spot.sweeping.tick(level.isDarkOutside(), isSeen);
        if (strokes) level.playLocalSound(pos, SoundEvents.BRUSH_GENERIC, SoundSource.BLOCKS, 0.6F, 0.7F + 0.2F * RNG.nextFloat(), false);
    }

    /** Nobody ever sees it turn. But whenever they look, it faces them. */
    private void turnTo(Player player) {
        var way = player.position().subtract(Vec3.atBottomCenterOf(worldPosition));
        gaze = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
    }

    private void wake(Level level) {
        var item = ModItems.of(kind.orElseGet(() -> SpiritKind.relics().get(RNG.nextInt(SpiritKind.relics().size())))).get();
        relic = new ItemStack(item);
        SpiritItems.awaken(relic, item, level.getGameTime(), RNG);
        if (house.isPresent()) SpiritItems.update(relic, spirit -> spirit.withMood(HAPPY).withWishesKnown(ALL_WISHES));
        changed();
    }

    /** Whoever comes second finds nothing. */
    void giveTo(ServerPlayer player) {
        if (level == null || relic.isEmpty()) return;
        var taken = relic;
        clear();
        SpiritItems.update(taken, spirit -> spirit.withLastCarried(level.getGameTime()));
        SpiritItems.update(taken, spirit -> spirit.remember(Memories.memoryOf(MemoryType.ABANDONED, level, worldPosition)));
        // The inventory empties the stack that it takes in.
        var spirit = SpiritItems.spiritOf(taken);
        if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, taken);
        else player.getInventory().placeItemBackInInventory(taken, Prediction.SERVER_ONLY);
        level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5F, 0.8F);
        spirit.ifPresent(found -> Speech.sayLine(player, found, LineUse.FOUND, RNG));
        house.ifPresent(home -> WarmHouse.goDark(player, home));
    }

    /** Takes the relic out of the world, together with its place. */
    void clear() {
        relic = ItemStack.EMPTY;
        if (level != null) level.removeBlock(worldPosition, false);
    }

    /** The relic hops to a place nearby. */
    void moveTo(BlockPos to) {
        if (level == null) return;
        var state = getBlockState();
        var moved = relic;
        clear();
        level.setBlock(to, state, Block.UPDATE_ALL);
        if (!(level.getBlockEntity(to) instanceof RelicSpotBlockEntity spot)) return;
        spot.kind = kind;
        spot.house = house;
        spot.relic = moved;
        spot.habits = habits;
        spot.changed();
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        kind = input.read(KIND, Codecs.KIND);
        house = input.read(HOUSE, House.CODEC);
        relic = input.read(RELIC, ItemStack.CODEC).orElse(ItemStack.EMPTY);
        sleeping = ItemStack.EMPTY;
        habits = input.read(HABITS, RelicHabits.CODEC).orElseGet(RelicHabits::new);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable(KIND, Codecs.KIND, kind.orElse(null));
        output.storeNullable(HOUSE, House.CODEC, house.orElse(null));
        if (!relic.isEmpty()) output.store(RELIC, ItemStack.CODEC, relic);
        output.store(HABITS, RelicHabits.CODEC, habits);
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

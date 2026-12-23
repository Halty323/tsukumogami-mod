package io.github.halty323.tsukumogami.game.machine;

import com.mojang.serialization.Codec;
import io.github.halty323.tsukumogami.core.Bonds;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.copy.BehindGlass;
import io.github.halty323.tsukumogami.game.machine.copy.ReflectionDuel;
import io.github.halty323.tsukumogami.game.shrine.SeatBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
    private static final String CARRIED = "carried";
    private static final String MET = "met";
    private static final String RAIN = "rain";
    private static final String TWIN_OF = "twin_of";
    private static final String MIRROR = "mirror";
    private static final String KEPT = "kept";
    private static final Codec<List<String>> NAMES = Codec.STRING.listOf();
    private static final Codec<List<BoundingBox>> BOXES = BoundingBox.CODEC.listOf();
    private static final Codec<List<BlockPos>> POSITIONS = BlockPos.CODEC.listOf();
    private static final Codec<Map<String, List<BlockPos>>> HOMES_CODEC = Codec.unboundedMap(Codec.STRING, POSITIONS);
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final int TICKS_PER_MINUTE = 1_200;
    private static final int TICKS_UNTIL_COMPLAINT = 30;
    private static final int TICKS_BETWEEN_PARCELS = 10;
    /** What came back falls at the feet of somebody who is this close. */
    private static final double SEES_IT = 8;

    private @Nullable BoundingBox rope;
    private @Nullable UUID owner;
    /** The friends and rivals of its owner's spirits. Remembered here for when the owner is away. */
    private Bonds bonds = Bonds.NONE;
    /** Where the plaques hang, the most important one first. */
    private List<BlockPos> order = List.of();
    /** Which kind of item lives in which chests. */
    private Map<String, List<BlockPos>> homes = Map.of();
    private long carried;
    /** Monsters that its owner has killed or been killed by. Remembered here for when the owner is away. */
    private List<String> met = List.of();
    /** Where an umbrella lets it rain. The client draws it. */
    private List<BoundingBox> rain = List.of();
    /** Only a second sandal stands here. This is the spirit in the first one. */
    private @Nullable UUID twinOf;
    /** What a mirror has got here. It stays when the mirror goes. */
    private MirrorMemory memory = MirrorMemory.NONE;
    /** What somebody fights for right now. It's saved, so that it isn't lost when the world is closed in the middle of it. */
    private ItemStack kept = ItemStack.EMPTY;
    /** Not saved, and only on the server. */
    private @Nullable ReflectionDuel duel;
    /** Whose spirit sat here before. Not saved. */
    private @Nullable UUID last;
    /** Only while a rope hangs, and only on the server. */
    private @Nullable Place place;

    YorishiroBlockEntity(BlockPos pos, BlockState state) {
        super(MachineItems.YORISHIRO_ENTITY.get(), pos, state);
    }

    // The spirit

    void seat(ServerPlayer player, ItemStack stack) {
        owner = player.getUUID();
        rememberFrom(player);
        setItem(stack);
        if (level instanceof ServerLevel here) sandals().ifPresent(first -> Parcels.of(here.getServer()).seatFirst(first, here()));
        SpiritItems.spiritOf(stack).ifPresent(newcomer -> complainAbout(player, newcomer));
        praise();
    }

    private void rememberFrom(ServerPlayer player) {
        bonds = player.getData(ModAttachments.BONDS);
        met = Creatures.metBy(player);
    }

    /** The one that sat here before isn't happy about it. */
    private void complainAbout(ServerPlayer player, Spirit newcomer) {
        SpiritItems.awakeCarriedBy(player).stream().map(one -> SpiritItems.spiritOf(one).orElseThrow())
                .filter(one -> one.id().equals(last) && !one.id().equals(newcomer.id())).findFirst()
                .ifPresent(old -> Speech.linesFor(player, old.kind()).pick(LineUse.REPLACED, old, RNG)
                        .ifPresent(text -> Speech.sayLater(player, old, text.replace("{name}", newcomer.name()), TICKS_UNTIL_COMPLAINT)));
        last = null;
    }

    private void praise() {
        if (rope != null && !item().isEmpty() && level instanceof ServerLevel here) Praise.everybodyAround(here, worldPosition, "yorishiro");
    }

    /** The player who seated the spirit. */
    public Optional<UUID> owner() {
        return Optional.ofNullable(owner);
    }

    /** What its owner's spirits thought about each other when the owner was here last. */
    Bonds bonds() {
        return bonds;
    }

    /** @return the player who seated the spirit, if they are in the same world */
    private Optional<ServerPlayer> ownerHere() {
        return owner == null || level == null || !(level.getPlayerByUUID(owner) instanceof ServerPlayer player) ? Optional.empty() : Optional.of(player);
    }

    /** @return the player who seated the spirit, if they are close enough to hear it */
    Optional<ServerPlayer> ownerNearby() {
        return ownerHere().filter(player -> player.blockPosition().closerThan(worldPosition, MachinePranks.NEAR));
    }

    /** After something about the spirit has changed. */
    public void spiritChanged() {
        saveAndSend();
    }

    public void giveSpiritTo(ServerPlayer player) {
        if (hasTwin()) {
            bringPairTogether(twinOf);
            twinOf = null;
            saveAndSend();
            player.sendOverlayMessage(Component.translatable("tsukumogami.sandals.together"));
        }
        if (item().isEmpty()) return;
        if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, takeItem());
        else player.getInventory().placeItemBackInInventory(takeItem(), Prediction.SERVER_ONLY);
    }

    /** Sitting here is never neglect, not even when nobody came by for a long time. */
    @Override
    protected ItemStack takeItem() {
        if (level != null) SpiritItems.update(item(), spirit -> spirit.withLastCarried(level.getGameTime()));
        last = SpiritItems.spiritOf(item()).map(Spirit::id).orElse(null);
        sandals().ifPresent(this::bringPairTogether);
        return super.takeItem();
    }

    // The pair of sandals

    /** Whether nothing stands here. */
    boolean isFree() {
        return item().isEmpty() && twinOf == null;
    }

    /** Works on both sides. */
    public boolean hasTwin() {
        return twinOf != null;
    }

    GlobalPos here() {
        return GlobalPos.of(level.dimension(), worldPosition);
    }

    /** @return the spirit of the pair that has one of its sandals here */
    private Optional<UUID> sandals() {
        return twinOf != null ? Optional.of(twinOf)
                : SpiritItems.spiritOf(item()).filter(spirit -> spirit.kind() == SpiritKind.SANDALS).map(Spirit::id);
    }

    Optional<Parcels.Pair> pair() {
        if (!(level instanceof ServerLevel here)) return Optional.empty();
        return sandals().flatMap(spirit -> Parcels.of(here.getServer()).pair(spirit))
                .filter(pair -> here().equals(pair.second()) || pair.first().filter(here()::equals).isPresent());
    }

    public void leaveSecond(UUID spirit) {
        if (!(level instanceof ServerLevel here)) return;
        Parcels.of(here.getServer()).leaveSecond(spirit, here());
        twinOf = spirit;
        saveAndSend();
        sparkle();
    }

    private void bringPairTogether(UUID spirit) {
        if (level instanceof ServerLevel here) drop(Parcels.of(here.getServer()).bringTogether(spirit, here()));
    }

    private void drop(List<ItemStack> stacks) {
        for (var stack : stacks) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), stack);
    }

    void sparkle() {
        if (!(level instanceof ServerLevel here)) return;
        here.sendParticles(ParticleTypes.REVERSE_PORTAL, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, 12, 0.2, 0.2, 0.2, 0.02);
        here.playSound(null, worldPosition, SoundEvents.CHICKEN_EGG, SoundSource.BLOCKS, 0.3F, 1.7F);
    }

    /** One stack at a time, into the chests of this place. */
    private void unpack(ServerLevel here) {
        var spirit = sandals();
        var parcels = Parcels.of(here.getServer());
        var at = here();
        if (twinOf != null && parcels.pair(twinOf).filter(pair -> pair.second().equals(at)).isEmpty()) {
            // Somebody has taken the other one.
            twinOf = null;
            saveAndSend();
        } else if (twinOf == null) {
            spirit.ifPresent(first -> parcels.seatFirst(first, at));
        }
        var waiting = parcels.waitingAt(at, spirit.orElse(null));
        if (waiting.isEmpty()) return;
        var stores = around().map(Place::stores).orElse(null);
        for (int i = 0; stores != null && i < waiting.size(); i++) {
            var stack = waiting.get(i);
            var rest = stores.put(stack);
            if (rest.getCount() == stack.getCount()) continue;
            if (rest.isEmpty()) waiting.remove(i);
            else waiting.set(i, rest);
            parcels.changed();
            sparkle();
            return;
        }
        if (!parcels.hasComeBack(at) || !here.hasNearbyAlivePlayer(at.pos().getX() + 0.5, at.pos().getY(), at.pos().getZ() + 0.5, SEES_IT)) return;
        drop(List.of(waiting.removeFirst()));
        parcels.changed();
        sparkle();
    }

    /** Once per minute, so that nothing has to be sent all the time. Work makes as happy as being carried. */
    private void spendTime(ServerLevel level) {
        var spirit = SpiritItems.spiritOf(item());
        long now = level.getGameTime();
        if (spirit.isEmpty() || now >= spirit.get().lastCarried() && now - spirit.get().lastCarried() < TICKS_PER_MINUTE) return;
        ownerHere().ifPresent(this::rememberFrom);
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
        praise();
    }

    void takeRopeDown() {
        if (place != null) place.stop();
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

    List<String> met() {
        return met;
    }

    /** Works on both sides. */
    public List<BoundingBox> rain() {
        return rain;
    }

    void rainOn(List<BoundingBox> areas) {
        if (rain.equals(areas)) return;
        rain = areas;
        saveAndSend();
    }

    public MirrorMemory memory() {
        return memory;
    }

    public void remember(MirrorMemory newMemory) {
        memory = newMemory;
        setChanged();
    }

    // The duel

    boolean isInDuel() {
        return duel != null;
    }

    public Optional<ReflectionDuel> duel() {
        return Optional.ofNullable(duel);
    }

    public void setDuel(@Nullable ReflectionDuel newDuel) {
        duel = newDuel;
    }

    /** Works on both sides. */
    public ItemStack kept() {
        return kept;
    }

    public void keep(ItemStack thing) {
        kept = thing;
        saveAndSend();
    }

    public ItemStack giveBackKept() {
        var thing = kept;
        kept = ItemStack.EMPTY;
        if (!isRemoved()) saveAndSend();
        return thing;
    }

    /** Everything that waits in this mirror is free. */
    public List<ItemStack> emptyGlass() {
        var things = BehindGlass.empty(item());
        saveAndSend();
        return things;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (duel != null) duel.end(ReflectionDuel.Result.GONE);
    }

    /** How many things the cranes here have carried so far. */
    long carried() {
        return carried;
    }

    void setCarried(long items) {
        carried = items;
        setChanged();
    }

    void tick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        spendTime(serverLevel);
        if (duel != null) duel.tick();
        else if (!kept.isEmpty()) drop(List.of(giveBackKept()));
        if (level.getGameTime() % TICKS_BETWEEN_PARCELS == 0) unpack(serverLevel);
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
        if (duel != null) duel.end(ReflectionDuel.Result.GONE);
        if (!kept.isEmpty() && level != null) drop(List.of(giveBackKept()));
        super.preRemoveSideEffects(pos, state);
        if (twinOf != null) bringPairTogether(twinOf);
        twinOf = null;
        if (level instanceof ServerLevel here) drop(Parcels.of(here.getServer()).takeAllLeft(here()));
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
        carried = input.getLongOr(CARRIED, 0);
        met = input.read(MET, NAMES).orElse(List.of());
        rain = input.read(RAIN, BOXES).orElse(List.of());
        twinOf = input.read(TWIN_OF, UUIDUtil.CODEC).orElse(null);
        memory = input.read(MIRROR, MirrorMemory.CODEC).orElse(MirrorMemory.NONE);
        kept = input.read(KEPT, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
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
        output.putLong(CARRIED, carried);
        output.store(MET, NAMES, met);
        output.store(RAIN, BOXES, rain);
        output.storeNullable(TWIN_OF, UUIDUtil.CODEC, twinOf);
        output.store(MIRROR, MirrorMemory.CODEC, memory);
        output.store(KEPT, ItemStack.OPTIONAL_CODEC, kept);
    }

    /** The client only needs to know what it draws. */
    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        var tag = super.getUpdateTag(registries);
        for (var secret : List.of(BONDS, ORDER, HOMES, CARRIED, MET, MIRROR)) tag.remove(secret);
        return tag;
    }
}

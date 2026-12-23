package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.BondStage;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Action;
import io.github.halty323.tsukumogami.core.machine.Carrying;
import io.github.halty323.tsukumogami.core.machine.Condition.Moment;
import io.github.halty323.tsukumogami.core.machine.Conflicts;
import io.github.halty323.tsukumogami.core.machine.Hanging;
import io.github.halty323.tsukumogami.core.machine.Homes;
import io.github.halty323.tsukumogami.core.machine.Plaque;
import io.github.halty323.tsukumogami.core.machine.Problem;
import io.github.halty323.tsukumogami.core.machine.Sentence;
import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.core.machine.Target;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jspecify.annotations.Nullable;

/** Everything inside one rope. It looks at the blocks only once per second, and only at those that can hold something. */
public final class Place {
    public static final int HIGHEST = 24;
    static final int MOST_CONTAINERS = 128;
    static final int MOST_PLAQUES = 32;
    static final int MOST_SPIRITS = 3;
    private static final int TICKS_BETWEEN_LOOKS = 20;
    /** Land can change hands, but not every second. */
    private static final int TICKS_BETWEEN_QUESTIONS = 600;
    /** How far the work of a single plaque reaches. */
    private static final int NEAR_A_PLAQUE = 8;
    /** A chest is only touched when these blocks around it are loaded, because its other half or a plaque may be there. */
    private static final int AROUND = 2;

    /** Chests that belong to a place just because they are in it. */
    private static final TagKey<Block> SORTED = TagKey.create(Registries.BLOCK, Tsukumogami.id("sorted"));

    /** What a number belongs to. */
    private record Key(BlockPos pos, @Nullable Direction side) {}

    /**
     * A plaque with something on it.
     *
     * @param storage what it hangs on, or {@link Plaque#ON_THE_STAND}, or {@link #NOTHING}
     */
    public record Hung(EmaBlockEntity plaque, Hanging where, int storage) {}

    /** Two that work here together. */
    record Pair(YorishiroBlockEntity one, YorishiroBlockEntity other) {}

    static final int NOTHING = -2;

    private final ServerLevel level;
    private final YorishiroBlockEntity stand;
    private final BoundingBox box;
    private final Map<Key, Integer> ids = new HashMap<>();
    private final Cranes cranes;
    private final MachinePranks pranks;
    private final WorkTalk talk;
    private final Stores stores;
    private final MirrorWork mirror;
    private final List<Work> works;
    private final Hands hands;
    /** Whether the owner may open what stands there. */
    private final Map<BlockPos, Boolean> mayOpen = new HashMap<>();
    private @Nullable UUID askedFor;
    private int ticksUntilQuestions;
    private Homes homes;
    private int nextId;
    private int ticksUntilLook;
    private List<Storage> containers = List.of();
    private Map<Integer, Storage> byId = Map.of();
    private List<YorishiroBlockEntity> stands = List.of();
    private List<Hung> plaques = List.of();
    /** Those that nobody reads, because there are too many. */
    private List<EmaBlockEntity> unread = List.of();
    private List<BlockPos> machines = List.of();
    private boolean hasTooMany;
    private boolean hasTooManySpirits;

    Place(ServerLevel level, YorishiroBlockEntity stand, BoundingBox box) {
        this.level = level;
        this.stand = stand;
        this.box = box;
        homes = remembered(stand.homes());
        hands = new Hands(level);
        cranes = new Cranes(level, this);
        pranks = new MachinePranks(level, this);
        talk = new WorkTalk(this);
        stores = new Stores(level, this);
        var garden = new Garden(level, this);
        mirror = new MirrorWork(level, this);
        works = List.of(new PaperPeople(level, this, garden), new LanternWork(level, this), new UmbrellaWork(level, this, garden),
                new LuteWork(level, this), new SandalsWork(level, this), mirror);
    }

    public static boolean isSmallEnough(BoundingBox box) {
        int widest = ServerConfig.widestPlace();
        return box.getXSpan() <= widest && box.getYSpan() <= HIGHEST && box.getZSpan() <= widest;
    }

    /** Those of this player's spirits that sit and work close to their owner. */
    public static List<YorishiroBlockEntity> seatsOf(ServerPlayer player) {
        var level = player.level();
        return Places.of(level).standsNear(player.blockPosition(), MachinePranks.NEAR).stream().filter(level::isLoaded)
                .flatMap(stand -> level.getBlockEntity(stand) instanceof YorishiroBlockEntity one ? one.place().stream() : Stream.empty())
                .flatMap(place -> place.workers().stream()).filter(seat -> seat.owner().filter(player.getUUID()::equals).isPresent()).toList();
    }

    /** @return the place that a block belongs to, if its stand is loaded */
    static Optional<Place> at(ServerLevel level, BlockPos pos) {
        return Places.of(level).standAround(pos).filter(stand -> level.isLoaded(stand))
                .flatMap(stand -> level.getBlockEntity(stand) instanceof YorishiroBlockEntity one ? one.place() : Optional.empty());
    }

    /** Puts something into the chests of the place around here. @return what is left */
    public static ItemStack bring(ServerLevel level, BlockPos pos, ItemStack stack) {
        return at(level, pos).map(place -> place.stores.put(stack)).orElse(stack);
    }

    /** What a plaque on this side of a block would be for. Works on both sides. */
    static Hanging whereIs(Level level, BlockPos pos, Direction side) {
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof Yorishiro) return Hanging.STAND;
        boolean hasSlots = level.getCapability(Capabilities.Item.BLOCK, pos, state.is(SORTED) ? null : side) != null;
        if (!hasSlots) return Hanging.BLOCK;
        return state.is(SORTED) ? Hanging.CHEST : Hanging.MACHINE;
    }

    void tick() {
        ticksUntilQuestions--;
        if (--ticksUntilLook <= 0) lookAgain();
        // Everybody holds their breath.
        if (isInDuel()) return;
        cranes.tick(level.getGameTime());
        pranks.tick(level.getGameTime());
        talk.tick(level.getGameTime());
        for (var work : works) work.tick(level.getGameTime());
    }

    /** The rope is gone. */
    void stop() {
        works.forEach(Work::stop);
    }

    /** Whether somebody fights their reflection here. */
    public boolean isInDuel() {
        return stand.isInDuel() || stands.stream().anyMatch(YorishiroBlockEntity::isInDuel);
    }

    public BoundingBox box() {
        return box;
    }

    YorishiroBlockEntity stand() {
        return stand;
    }

    public Cranes cranes() {
        return cranes;
    }

    Stores stores() {
        return stores;
    }

    MachinePranks pranks() {
        return pranks;
    }

    public WorkTalk talk() {
        return talk;
    }

    MirrorWork mirrorWork() {
        return mirror;
    }

    Homes homes() {
        return homes;
    }

    public List<Storage> containers() {
        return containers;
    }

    Optional<Storage> container(int id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** The one with the rope comes first. Spirits sit only on the first three, all others are empty. */
    public List<YorishiroBlockEntity> stands() {
        return stands;
    }

    /** The first one counts most. */
    public List<Hung> plaques() {
        return plaques;
    }

    /** Whether there are more containers than one place can look after. */
    public boolean hasTooMany() {
        return hasTooMany;
    }

    /** Whether somebody sits here who is one too many, and only watches. */
    public boolean hasTooManySpirits() {
        return hasTooManySpirits;
    }

    /** Those that sit here and are awake. */
    List<YorishiroBlockEntity> workers() {
        return stands.stream().filter(one -> SpiritItems.spiritOf(one.item()).isPresent() && !SpiritItems.isAsleep(one.item())).toList();
    }

    Set<SpiritKind> kinds() {
        var kinds = EnumSet.noneOf(SpiritKind.class);
        for (var worker : workers()) kinds.add(SpiritItems.spiritOf(worker.item()).orElseThrow().kind());
        // Others can send things back through a second sandal.
        if (!kinds.isEmpty() && stands.stream().anyMatch(YorishiroBlockEntity::hasTwin)) kinds.add(SpiritKind.SANDALS);
        return kinds;
    }

    /** The first stand here with one sandal of a pair. */
    Optional<YorishiroBlockEntity> sandal() {
        return stands.stream().filter(stand -> stand.pair().isPresent()).findFirst();
    }

    /** All that keep the beat of a lute. */
    List<BlockPos> machines() {
        return machines;
    }

    /** From 1 to 5 for the happiest one of this kind, or 0 if there is none. */
    int mood(SpiritKind kind) {
        return workers().stream().map(one -> SpiritItems.spiritOf(one.item()).orElseThrow()).filter(spirit -> spirit.kind() == kind)
                .mapToInt(spirit -> MoodLevel.of(spirit.mood()).ordinal() + 1).max().orElse(0);
    }

    /** Whoever has seated the first spirit. Everything here is done in their name. */
    @Nullable UUID owner() {
        return workers().stream().flatMap(worker -> worker.owner().stream()).findFirst().orElse(null);
    }

    /** The monsters that the owners of the lanterns here have met. */
    List<String> met() {
        return workers().stream().filter(one -> SpiritItems.spiritOf(one.item()).orElseThrow().kind() == SpiritKind.LANTERN)
                .flatMap(one -> one.met().stream()).distinct().toList();
    }

    boolean hasFriendsOrRivals() {
        return pair(BondStage::isFriendly).isPresent() || rivals().isPresent();
    }

    Optional<Pair> rivals() {
        return pair(stage -> stage == BondStage.RIVALS);
    }

    /** The first two here who get along like that. */
    Optional<Pair> pair(Predicate<BondStage> how) {
        var workers = workers();
        for (int i = 0; i < workers.size(); i++) {
            for (int j = i + 1; j < workers.size(); j++) {
                if (how.test(stageOf(workers.get(i), workers.get(j)))) return Optional.of(new Pair(workers.get(i), workers.get(j)));
            }
        }
        return Optional.empty();
    }

    /** How well two of them get along. Spirits of two players don't know each other. */
    static BondStage stageOf(YorishiroBlockEntity one, YorishiroBlockEntity other) {
        if (!one.owner().equals(other.owner())) return BondStage.STRANGERS;
        return one.bonds().stage(SpiritItems.spiritOf(one.item()).orElseThrow().id(), SpiritItems.spiritOf(other.item()).orElseThrow().id());
    }

    // Looking

    /** Something has just changed. */
    void lookSoon() {
        ticksUntilLook = 0;
        cranes.thinkSoon();
    }

    /** Finds everything that is in this place now. */
    public void lookAgain() {
        ticksUntilLook = TICKS_BETWEEN_LOOKS;
        var found = new ArrayList<BlockEntity>();
        var around = box.inflatedBy(1);
        for (int x = around.minX() >> 4; x <= around.maxX() >> 4; x++) {
            for (int z = around.minZ() >> 4; z <= around.maxZ() >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    if (around.isInside(entity.getBlockPos())) found.add(entity);
                }
            }
        }
        found.sort(Comparator.comparingDouble(entity -> entity.getBlockPos().distSqr(stand.getBlockPos())));
        var allStands = found.stream().filter(one -> one instanceof YorishiroBlockEntity && box.isInside(one.getBlockPos()))
                .map(YorishiroBlockEntity.class::cast).toList();
        var spirits = allStands.stream().filter(one -> !one.item().isEmpty()).limit(MOST_SPIRITS).toList();
        stands = allStands.stream().filter(one -> one.item().isEmpty() || spirits.contains(one)).toList();
        hasTooManySpirits = stands.size() < allStands.size();
        askAgainForOthers();
        machines = found.stream().filter(one -> one.getBlockState().is(Rows.KEEPS_THE_BEAT) && box.isInside(one.getBlockPos())).map(BlockEntity::getBlockPos).toList();
        // A plaque in front of the last chest hangs outside of the rope.
        var written = found.stream().filter(one -> one instanceof EmaBlockEntity plaque && box.isInside(plaque.hangsOn()) && plaque.sentence().isPresent())
                .map(EmaBlockEntity.class::cast).toList();
        var all = inOrder(written);
        var inOrder = all.stream().limit(MOST_PLAQUES).toList();
        unread = all.stream().skip(MOST_PLAQUES).toList();
        containers = containersIn(found.stream().filter(one -> box.isInside(one.getBlockPos())).toList(), inOrder);
        var known = new HashMap<Integer, Storage>();
        for (var container : containers) known.put(container.id(), container);
        byId = known;
        plaques = inOrder.stream().map(plaque -> new Hung(plaque, plaque.where(), storageOf(plaque))).toList();
    }

    /** As the player has arranged them. New ones come last. */
    private List<EmaBlockEntity> inOrder(List<EmaBlockEntity> written) {
        var order = new ArrayList<>(stand.order());
        order.removeIf(pos -> isReachable(pos) && written.stream().noneMatch(plaque -> plaque.getBlockPos().equals(pos)));
        for (var plaque : written) {
            if (!order.contains(plaque.getBlockPos())) order.add(plaque.getBlockPos());
        }
        stand.arrange(order);
        return written.stream().sorted(Comparator.comparingInt(plaque -> order.indexOf(plaque.getBlockPos()))).toList();
    }

    private int storageOf(EmaBlockEntity plaque) {
        var pos = plaque.hangsOn();
        return switch (plaque.where()) {
            case STAND -> Plaque.ON_THE_STAND;
            case CHEST -> containers.stream().filter(one -> !one.isMachine() && one.isAt(pos)).findFirst().map(Storage::id).orElse(NOTHING);
            case MACHINE -> containers.stream().filter(one -> one.isMachine() && one.isAt(pos) && one.side() == plaque.side())
                    .findFirst().map(Storage::id).orElse(NOTHING);
            case BLOCK -> NOTHING;
        };
    }

    private List<Storage> containersIn(List<BlockEntity> found, List<EmaBlockEntity> written) {
        var all = new ArrayList<Storage>();
        var used = new HashSet<Integer>();
        // Whatever isn't loaded right now is still there.
        Stream.concat(containers.stream(), homes.all().values().stream().flatMap(List::stream).map(byId::get)).distinct()
                .filter(known -> known != null && !isReachable(known.pos()) && used.add(known.id()))
                .forEach(known -> all.add(new Storage(known.id(), known.pos(), known.otherHalf(), known.side(), known.isMachine(), true)));
        var done = new HashSet<BlockPos>();
        for (var entity : found) {
            var pos = entity.getBlockPos();
            if (!entity.getBlockState().is(SORTED) || !isReachable(pos) || !done.add(pos)) continue;
            var other = otherHalf(pos, entity.getBlockState());
            if (other != null) done.add(other);
            if (!mayTouch(pos) || other != null && (!mayTouch(other) || belongsToSomebodyElse(pos, other))) continue;
            if (level.getCapability(Capabilities.Item.BLOCK, pos, null) == null) continue;
            all.add(new Storage(idOf(new Key(pos, null), other == null ? null : new Key(other, null), used), pos, other, null, false, false));
        }
        for (var plaque : written) {
            var pos = plaque.hangsOn();
            var side = plaque.side();
            if (plaque.where() != Hanging.MACHINE || !isReachable(pos) || !mayTouch(pos)) continue;
            all.add(new Storage(idOf(new Key(pos, side), null, used), pos, null, side, true, false));
        }
        // Those that were here first stay when there are too many.
        hasTooMany = all.size() > MOST_CONTAINERS;
        return all.stream().sorted(Comparator.comparingInt(Storage::id)).limit(MOST_CONTAINERS).toList();
    }

    /** Large chests keep their number, whichever half is found first, and also when only one half is left. */
    private int idOf(Key key, @Nullable Key other, Set<Integer> used) {
        var known = ids.get(key);
        if ((known == null || used.contains(known)) && other != null) known = ids.get(other);
        int id = known == null || used.contains(known) ? nextId++ : known;
        used.add(id);
        ids.put(key, id);
        if (other != null) ids.put(other, id);
        return id;
    }

    /** Whether everything around it is loaded, too. */
    private boolean isReachable(BlockPos pos) {
        for (int x = pos.getX() - AROUND >> 4; x <= pos.getX() + AROUND >> 4; x++) {
            for (int z = pos.getZ() - AROUND >> 4; z <= pos.getZ() + AROUND >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
            }
        }
        return true;
    }

    /** Whether it isn't loaded right now. That can have changed since the last look. */
    boolean isFar(Storage storage) {
        return storage.isFar() || !isReachable(storage.pos());
    }

    private @Nullable BlockPos otherHalf(BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof ChestBlock) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return null;
        var other = ChestBlock.getConnectedBlockPos(pos, state);
        var there = level.getBlockState(other);
        boolean fits = there.is(state.getBlock()) && there.getValue(ChestBlock.TYPE) == state.getValue(ChestBlock.TYPE).getOpposite()
                && there.getValue(ChestBlock.FACING) == state.getValue(ChestBlock.FACING);
        return fits ? other : null;
    }

    /** A chest across a border belongs to the place that has its first half. */
    private boolean belongsToSomebodyElse(BlockPos pos, BlockPos other) {
        return !box.isInside(other) && other.compareTo(pos) < 0 && Places.of(level).overlaps(new BoundingBox(other), stand.getBlockPos());
    }

    /** Never a chest whose treasure nobody has seen yet, never a locked one, and never one on the land of somebody else. */
    private boolean mayTouch(BlockPos pos) {
        var entity = level.getBlockEntity(pos);
        if (entity instanceof RandomizableContainer treasure && treasure.getLootTable() != null) return false;
        if (entity instanceof BaseContainerBlockEntity container && container.isLocked()) return false;
        var known = mayOpen.get(pos);
        if (known != null) return known;
        boolean mayOpenIt = hands.mayOpen(askedFor, pos);
        mayOpen.put(pos.immutable(), mayOpenIt);
        return mayOpenIt;
    }

    private void askAgainForOthers() {
        var owner = owner();
        if (ticksUntilQuestions > 0 && Objects.equals(owner, askedFor)) return;
        ticksUntilQuestions = TICKS_BETWEEN_QUESTIONS;
        askedFor = owner;
        mayOpen.clear();
    }

    /** Whether it's still there, and may be touched. Things can change between two looks. */
    boolean isStillThere(Storage storage) {
        if (isFar(storage) || !mayTouch(storage.pos())) return false;
        var state = level.getBlockState(storage.pos());
        if (storage.isMachine() == state.is(SORTED)) return false;
        var other = storage.isMachine() ? null : otherHalf(storage.pos(), state);
        return other == null ? storage.otherHalf() == null : other.equals(storage.otherHalf()) && mayTouch(other);
    }

    // Plaques

    /** What the cranes read. Those that can't mean anything here are left out. */
    List<Plaque> sentences() {
        var kinds = kinds();
        var written = new ArrayList<Plaque>();
        for (int i = 0; i < plaques.size(); i++) {
            var hung = plaques.get(i);
            var sentence = hung.plaque().sentence();
            if (hung.storage() == NOTHING || sentence.isEmpty() || !(sentence.get().action() instanceof Carrying)) continue;
            if (sentence.get().action().needs().filter(kind -> !kinds.contains(kind)).isPresent()) continue;
            written.add(new Plaque(i, sentence.get(), hung.storage(), touching(hung), moment(hung.plaque())));
        }
        return written;
    }

    /** A plaque with a sentence that somebody can work on right now, no matter how many things are here. */
    record Task(EmaBlockEntity plaque, int storage, Sentence sentence) {
        BlockPos pos() {
            return plaque.getBlockPos();
        }

        Target target() {
            return sentence.target();
        }

        boolean isCounting() {
            return sentence.fewerThan() < Integer.MAX_VALUE || sentence.moreThan() >= 0;
        }
    }

    /** The first one counts most. */
    List<Task> tasks(Predicate<Action> wanted) {
        var kinds = kinds();
        var tasks = new ArrayList<Task>();
        if (kinds.isEmpty() || !ServerConfig.isPlaceEnabled()) return tasks;
        for (var hung : plaques) {
            var plaque = hung.plaque();
            var sentence = plaque.sentence().orElse(null);
            if (sentence == null || !wanted.test(sentence.action()) || plaque.isRemoved() || plaque.isBeingWritten()) continue;
            if (!sentence.fits(hung.where()) || hung.storage() == NOTHING && hung.where() != Hanging.BLOCK) continue;
            if (sentence.problem().isPresent() || !ServerConfig.canWork(sentence.action().id()) || sentence.action().needs().filter(kind -> !kinds.contains(kind)).isPresent()) continue;
            if (sentence.holds(moment(plaque))) tasks.add(new Task(plaque, hung.storage(), sentence));
        }
        return tasks;
    }

    /** A plaque on the stand is for the whole place, others only for what is around them. */
    BoundingBox areaOf(Task task) {
        if (task.storage() == Plaque.ON_THE_STAND) return box;
        var pos = task.pos();
        return new BoundingBox(Math.max(box.minX(), pos.getX() - NEAR_A_PLAQUE), Math.max(box.minY(), pos.getY() - NEAR_A_PLAQUE),
                Math.max(box.minZ(), pos.getZ() - NEAR_A_PLAQUE), Math.min(box.maxX(), pos.getX() + NEAR_A_PLAQUE),
                Math.min(box.maxY(), pos.getY() + NEAR_A_PLAQUE), Math.min(box.maxZ(), pos.getZ() + NEAR_A_PLAQUE));
    }

    private Moment moment(EmaBlockEntity plaque) {
        return new Moment(!level.isDarkOutside(), level.isRaining(), level.hasNeighborSignal(plaque.getBlockPos()));
    }

    /** Whether a block belongs to the machine itself: a stand, a plaque, what it hangs on, or a chest that is looked after. */
    boolean isPartOfIt(BlockPos pos) {
        var block = level.getBlockState(pos).getBlock();
        return block instanceof Yorishiro || block instanceof Ema || block instanceof BookMachineBlock
                || containers.stream().anyMatch(storage -> storage.isAt(pos)) || plaques.stream().anyMatch(hung -> hung.plaque().hangsOn().equals(pos));
    }

    /** The chest itself, and all that stand beside, above or below it. */
    private Set<Integer> touching(Hung hung) {
        var chest = container(hung.storage());
        if (hung.where() != Hanging.CHEST || chest.isEmpty()) return Set.of();
        var touching = new HashSet<Integer>();
        touching.add(hung.storage());
        for (var half : chest.get().halves()) {
            for (var direction : Direction.values()) {
                var beside = half.relative(direction);
                containers.stream().filter(one -> !one.isMachine() && one.isAt(beside)).forEach(one -> touching.add(one.id()));
            }
        }
        return touching;
    }

    /** Why this plaque doesn't do what it says. */
    Optional<Problem> problem(EmaBlockEntity plaque) {
        if (ticksUntilLook <= 0 || plaques.stream().noneMatch(hung -> hung.plaque() == plaque) && !unread.contains(plaque)) lookAgain();
        if (unread.contains(plaque)) return Optional.of(Problem.ONE_TOO_MANY);
        for (int i = 0; i < plaques.size(); i++) {
            var hung = plaques.get(i);
            if (hung.plaque() != plaque) continue;
            var sentence = plaque.sentence().orElseThrow();
            if (hung.storage() == NOTHING && hung.where() != Hanging.BLOCK) return Optional.of(sentence.fits(hung.where()) ? Problem.OFF_LIMITS : Problem.WRONG_PLACE);
            if (!ServerConfig.canWork(sentence.action().id())) return Optional.of(Problem.SWITCHED_OFF);
            if (workers().isEmpty()) return Optional.of(Problem.NO_SPIRIT);
            var moment = new Moment(true, false, false);
            var all = new ArrayList<Plaque>();
            for (int j = 0; j < plaques.size(); j++) {
                var other = plaques.get(j);
                if (other.storage() != NOTHING) all.add(new Plaque(j, other.plaque().sentence().orElseThrow(), other.storage(), Set.of(), moment));
            }
            var problem = Conflicts.of(new Plaque(i, sentence, hung.storage(), Set.of(), moment), hung.where(), all, kinds(), ItemGroups::of);
            boolean needsMonsters = sentence.action() == SpiritWork.LURE && sentence.target() instanceof Target.All;
            if (problem.isEmpty() && needsMonsters && met().isEmpty()) return Optional.of(Problem.NOBODY_MET);
            boolean needsPair = sentence.action() == SpiritWork.SEND;
            if (problem.isEmpty() && needsPair && sandal().flatMap(YorishiroBlockEntity::pair).filter(Parcels.Pair::isComplete).isEmpty()) {
                return Optional.of(Problem.NO_OTHER_SANDAL);
            }
            return problem;
        }
        return Optional.empty();
    }

    /** What else the screen of this plaque shows. */
    public List<Component> news(EmaBlockEntity plaque) {
        var action = plaque.sentence().map(Sentence::action).orElse(null);
        if (action == SpiritWork.COPY || action == SpiritWork.OFFER) return mirror.describe(plaque);
        return action == SpiritWork.SEND ? sandal().flatMap(SandalsWork::describe).stream().toList() : List.of();
    }

    /** One step up or down in the list. */
    void move(BlockPos plaque, boolean up) {
        var order = new ArrayList<>(plaques.stream().map(hung -> hung.plaque().getBlockPos()).toList());
        int from = order.indexOf(plaque);
        int to = up ? from - 1 : from + 1;
        if (from < 0 || to < 0 || to >= order.size()) return;
        order.set(from, order.get(to));
        order.set(to, plaque);
        stand.arrange(order);
        lookSoon();
    }

    /** While somebody writes on a plaque, nothing happens there. */
    boolean isBeingWritten(int storage) {
        return plaques.stream().anyMatch(hung -> hung.storage() == storage && hung.plaque().isBeingWritten());
    }

    // Homes

    /** Everything gets a new chest. */
    void tidyUpFromScratch() {
        homes.forget();
        rememberHomes();
        lookSoon();
    }

    /** The numbers of chests aren't saved, only where they are. */
    void rememberHomes() {
        var places = new TreeMap<String, List<BlockPos>>();
        homes.all().forEach((item, chests) -> {
            var there = chests.stream().map(byId::get).filter(chest -> chest != null).map(Storage::pos).toList();
            if (!there.isEmpty()) places.put(item, there);
        });
        stand.rememberHomes(places);
    }

    private Homes remembered(Map<String, List<BlockPos>> places) {
        var numbers = new TreeMap<String, List<Integer>>();
        var known = new HashMap<Integer, Storage>();
        places.forEach((item, chests) -> numbers.put(item, chests.stream().map(pos -> {
            int id = ids.computeIfAbsent(new Key(pos, null), key -> nextId++);
            known.put(id, new Storage(id, pos, null, null, false, true));
            return id;
        }).toList()));
        byId = known;
        return new Homes(numbers);
    }
}

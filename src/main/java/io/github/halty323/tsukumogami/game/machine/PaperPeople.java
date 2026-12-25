package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.machine.PaperWork;
import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.core.machine.Target;
import io.github.halty323.tsukumogami.game.machine.Place.Task;
import io.github.halty323.tsukumogami.game.net.PaperStep;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Little people out of paper. They break, place and use blocks in front of a plaque, each of them one per second. */
final class PaperPeople implements Work {
    private static final int LEAST = 2;
    private static final int TICKS_TO_WALK = 12;
    private static final int TICKS_AFTER_WORK = 8;
    /** When there was nothing to do anywhere. */
    private static final int TICKS_BETWEEN_LOOKS = 20;
    /** When something hasn't worked at one place. */
    private static final int TICKS_BEFORE_TRYING_AGAIN = 100;

    private record Job(Task task, BlockPos pos, ItemStack inHand) {}

    /** What hasn't worked. With something else in the hand it may still work there. */
    private record Attempt(BlockPos pos, Item inHand) {}

    /** One of them. */
    private static final class Person {
        private @Nullable Job job;
        private long isThereAt;
        private long isFreeAt;
    }

    private final ServerLevel level;
    private final Place place;
    private final Hands hands;
    private final Garden garden;
    private final List<Person> people = new ArrayList<>();
    /** Where it has worked last, for each plaque. */
    private final Map<BlockPos, Integer> lastSpot = new HashMap<>();
    private final Map<Attempt, Long> failedAt = new HashMap<>();
    /** What comes out of a block, so that it can be counted. */
    private final Map<Block, Set<Item>> results = new HashMap<>();
    private int nextTask;
    private long looksAt;

    PaperPeople(ServerLevel level, Place place, Garden garden) {
        this.garden = garden;
        this.level = level;
        this.place = place;
        hands = new Hands(level);
    }

    int count() {
        int cranes = place.cranes().count();
        return cranes == 0 ? 0 : Math.max(LEAST, cranes / 2);
    }

    @Override
    public void tick(long now) {
        garden.tick(now);
        int count = count();
        while (people.size() < count) people.add(new Person());
        for (int i = 0; i < people.size(); i++) {
            var person = people.get(i);
            // The clock can run backwards.
            if (person.isFreeAt - now > TICKS_TO_WALK + TICKS_AFTER_WORK) person.isFreeAt = now;
            if (person.job != null && (now >= person.isThereAt || person.isThereAt - now > TICKS_TO_WALK)) {
                if (!work(person.job)) failedAt.put(new Attempt(person.job.pos(), person.job.inHand().getItem()), now);
                person.job = null;
            }
            if (i >= count || person.job != null || now < person.isFreeAt) continue;
            if (now < looksAt && looksAt - now <= TICKS_BETWEEN_LOOKS) continue;
            person.job = findJob(now);
            if (person.job == null) {
                looksAt = now + TICKS_BETWEEN_LOOKS;
                continue;
            }
            person.isThereAt = now + TICKS_TO_WALK;
            person.isFreeAt = person.isThereAt + TICKS_AFTER_WORK;
            show(i, person.job);
        }
        if (now % 200 == 0) failedAt.values().removeIf(at -> now < at || now - at > TICKS_BEFORE_TRYING_AGAIN);
    }

    private void show(int number, Job job) {
        var spot = Vec3.atCenterOf(job.pos());
        var towards = Vec3.atCenterOf(job.task().pos()).subtract(spot);
        var beside = towards.lengthSqr() < 0.01 ? new Vec3(0, 1, 0) : towards.normalize();
        PaperStep.show(level, new PaperStep(place.stand().getBlockPos(), number, PaperStep.Kind.PERSON, spot.add(beside.scale(0.75)).add(0, -0.45, 0), spot,
                job.inHand(), TICKS_TO_WALK));
    }

    // Looking for something to do

    private @Nullable Job findJob(long now) {
        var tasks = place.tasks(action -> action instanceof PaperWork || action == SpiritWork.HARVEST);
        for (int i = 0; i < tasks.size(); i++) {
            var task = tasks.get(Math.floorMod(nextTask + i, tasks.size()));
            var job = findJob(task, now);
            if (job == null) continue;
            nextTask = Math.floorMod(nextTask + i, tasks.size()) + 1;
            return job;
        }
        return null;
    }

    private @Nullable Job findJob(Task task, long now) {
        return task.sentence().action() == SpiritWork.HARVEST ? findRipe(task, now) : findSpot(task, now);
    }

    private @Nullable Job findRipe(Task task, long now) {
        if (!countHolds(task, item -> garden.isCounted(task.target(), item), 1)) return null;
        var hoe = new ItemStack(Items.IRON_HOE);
        return garden.findRipe(task, pos -> !isSomebodyAt(pos) && !isRestingAt(new Attempt(pos, hoe.getItem()), now))
                .map(pos -> new Job(task, pos, hoe)).orElse(null);
    }

    /** @param change what those who are on their way will change */
    private boolean countHolds(Task task, Predicate<Item> isCounted, int change) {
        if (!task.isCounting()) return true;
        long onTheirWay = people.stream().filter(person -> person.job != null && person.job.task().plaque() == task.plaque()).count();
        return task.sentence().countHolds(place.stores().count(isCounted) + change * (int) onTheirWay);
    }

    private boolean isSomebodyAt(BlockPos pos) {
        return people.stream().anyMatch(person -> person.job != null && person.job.pos().equals(pos));
    }

    private @Nullable Job findSpot(Task task, long now) {
        var work = (PaperWork) task.sentence().action();
        if (!countHolds(task, item -> isCounted(task, item), work.task() == PaperWork.Task.BREAK ? 1 : -1)) return null;
        var tools = work.task() == PaperWork.Task.BREAK ? List.<ItemStack>of() : tools(task, work);
        if (tools.isEmpty() && work.task() != PaperWork.Task.BREAK) return null;
        var spots = spots(task, work);
        int last = lastSpot.getOrDefault(task.pos(), -1);
        for (int i = 1; i <= spots.size(); i++) {
            int index = Math.floorMod(last + i, spots.size());
            var pos = spots.get(index);
            if (isSomebodyAt(pos) || !isWorthIt(task, work.task(), pos)) continue;
            var here = work.task() == PaperWork.Task.BREAK ? List.of(Hands.toolFor(level.getBlockState(pos))) : tools;
            for (var tool : here) {
                if (isRestingAt(new Attempt(pos, tool.getItem()), now)) continue;
                lastSpot.put(task.pos(), index);
                return new Job(task, pos, tool);
            }
        }
        return null;
    }

    /** What the chests have for this task, in the order that stands on the plaque. */
    private List<ItemStack> tools(Task task, PaperWork work) {
        if (isEmptyHand(task)) return List.of(ItemStack.EMPTY);
        if (work.task() == PaperWork.Task.PLACE) {
            return place.stores().find(item -> fits(task, item.getItem())).map(found -> found.item().toStack()).stream().toList();
        }
        return task.target().named().stream().map(named -> BuiltInRegistries.ITEM.getValue(Identifier.parse(named)))
                .flatMap(item -> place.stores().find(stored -> stored.is(item)).stream()).map(found -> found.item().toStack()).toList();
    }

    private boolean isRestingAt(Attempt attempt, long now) {
        var failed = failedAt.get(attempt);
        return failed != null && now >= failed && now - failed < TICKS_BEFORE_TRYING_AGAIN;
    }

    private static boolean isEmptyHand(Task task) {
        return task.target() instanceof Target.All;
    }

    private static boolean fits(Task task, Item item) {
        return task.target().matches(Rows.key(item)) && (((PaperWork) task.sentence().action()).task() == PaperWork.Task.USE || item instanceof BlockItem);
    }

    /** The block in front of the plaque, or a square around it. A plaque that lies on the ground means what is beside it. */
    private List<BlockPos> spots(Task task, PaperWork work) {
        var side = task.plaque().side();
        int around = work.blocksAround();
        var middle = around > 0 && side == Direction.UP ? task.pos() : task.pos().relative(side);
        var axes = Direction.Plane.HORIZONTAL.test(side) ? new Direction[] {side.getClockWise(), Direction.UP} : new Direction[] {Direction.EAST, Direction.SOUTH};
        var spots = new ArrayList<BlockPos>();
        for (int a = -around; a <= around; a++) {
            for (int b = -around; b <= around; b++) {
                var pos = middle.relative(axes[0], a).relative(axes[1], b);
                if (!pos.equals(task.pos()) && place.box().isInside(pos) && level.isLoaded(pos)) spots.add(pos);
            }
        }
        return spots;
    }

    /** Only what can be seen at a glance. */
    private boolean isWorthIt(Task task, PaperWork.Task what, BlockPos pos) {
        var state = level.getBlockState(pos);
        return switch (what) {
            case BREAK -> canBreak(task, pos, state);
            case PLACE -> state.canBeReplaced() && !place.isPartOfIt(pos);
            case USE -> !state.isAir() || !isEmptyHand(task) && !level.getBlockState(pos.below()).canBeReplaced()
                    || !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty();
        };
    }

    private boolean canBreak(Task task, BlockPos pos, BlockState state) {
        return !state.isAir() && !state.liquid() && state.getDestroySpeed(level, pos) >= 0 && Rows.matches(task.target(), state) && !place.isPartOfIt(pos);
    }

    // Counting

    /** For blocks that turn into something else, both count. */
    private boolean isCounted(Task task, Item item) {
        if (isEmptyHand(task) || task.target().matches(Rows.key(item))) return true;
        if (((PaperWork) task.sentence().action()).task() != PaperWork.Task.BREAK) return false;
        for (var named : task.target().named()) {
            var block = Block.byItem(BuiltInRegistries.ITEM.getValue(Identifier.parse(named)));
            if (results.computeIfAbsent(block, this::resultsOf).contains(item)) return true;
        }
        return false;
    }

    private Set<Item> resultsOf(Block block) {
        var state = block.defaultBlockState();
        var items = new HashSet<Item>();
        for (var drop : Block.getDrops(state, level, place.stand().getBlockPos(), null, null, Hands.toolFor(state))) items.add(drop.getItem());
        return items;
    }

    // Working

    private boolean work(Job job) {
        var task = job.task();
        var pos = job.pos();
        // A lot can change while somebody walks.
        if (task.plaque().isRemoved() || !task.plaque().sentence().equals(Optional.of(task.sentence())) || !level.isLoaded(pos)) return true;
        if (task.sentence().action() == SpiritWork.HARVEST) {
            var result = garden.harvest(hands, task, pos);
            result.leftover().forEach(drop -> putAway(drop, pos));
            return result.isGood();
        }
        var looks = task.plaque().side();
        var what = ((PaperWork) task.sentence().action()).task();
        if (what == PaperWork.Task.BREAK) {
            if (!canBreak(task, pos, level.getBlockState(pos))) return true;
            var result = hands.breakBlock(place.owner(), pos, looks);
            result.leftover().forEach(drop -> putAway(drop, pos));
            return result.isGood();
        }
        if (place.isPartOfIt(pos)) return false;
        var found = isEmptyHand(task) ? null : place.stores().find(item -> item.equals(ItemResource.of(job.inHand()))).orElse(null);
        if (found == null && !isEmptyHand(task)) return true;
        var held = found == null ? ItemStack.EMPTY : place.stores().take(found, 1);
        if (found != null && held.isEmpty()) return true;
        var result = what == PaperWork.Task.PLACE ? hands.placeBlock(place.owner(), pos, looks, held)
                : hands.use(place.owner(), pos, looks, held, place::isPartOfIt);
        for (var left : result.leftover()) putAway(found == null ? left : place.stores().putBack(found, left), pos);
        return result.isGood();
    }

    /** What no chest has room for falls down where it was. */
    private void putAway(ItemStack stack, BlockPos pos) {
        Block.popResource(level, pos, place.stores().put(stack));
    }
}

package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.core.machine.Target;
import io.github.halty323.tsukumogami.game.machine.Place.Task;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.GrowingPlantBodyBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** What grows in a place: what is ripe, what stays when it's harvested, and what comes out of it. */
final class Garden {
    /** Even the largest place is known after 6 seconds. */
    private static final int BLOCKS_PER_TICK = 512;
    private static final int TICKS_BETWEEN_TASKS = 10;
    private static final String AGE = "age";
    /** A bush that has just been picked. It doesn't have to be planted again. */
    private static final int PICKED_BUSH = 1;

    /** What was ripe when somebody walked along the rows for this plaque. */
    private static final class Walk {
        private final BoundingBox area;
        private final Set<BlockPos> ripe = new LinkedHashSet<>();
        private int next;

        Walk(BoundingBox area) {
            this.area = area;
        }
    }

    private final ServerLevel level;
    private final Place place;
    private final Map<BlockPos, Walk> walks = new HashMap<>();
    private final Map<Block, Set<Item>> results = new HashMap<>();
    private List<Task> tasks = List.of();
    private Set<Item> allResults = Set.of();

    Garden(ServerLevel level, Place place) {
        this.level = level;
        this.place = place;
    }

    // Looking for ripe plants, a few blocks at a time

    void tick(long now) {
        if (now % TICKS_BETWEEN_TASKS == 0) {
            tasks = place.tasks(SpiritWork.HARVEST::equals);
            walks.keySet().retainAll(tasks.stream().map(Task::pos).collect(Collectors.toSet()));
        }
        for (var task : tasks) walkOn(task, BLOCKS_PER_TICK / tasks.size());
    }

    private void walkOn(Task task, int blocks) {
        var area = place.areaOf(task);
        var walk = walks.get(task.pos());
        if (walk == null || !walk.area.equals(area)) walks.put(task.pos(), walk = new Walk(area));
        int all = area.getXSpan() * area.getYSpan() * area.getZSpan();
        for (int i = 0; i < Math.min(blocks, all); i++) {
            int number = walk.next;
            walk.next = (number + 1) % all;
            int layer = area.getXSpan() * area.getZSpan();
            var pos = new BlockPos(area.minX() + number % layer % area.getXSpan(), area.minY() + number / layer, area.minZ() + number % layer / area.getXSpan());
            if (level.isLoaded(pos) && isRipe(task.target(), pos)) walk.ripe.add(pos);
        }
    }

    /** @param isFree whether nobody else is there already */
    Optional<BlockPos> findRipe(Task task, Predicate<BlockPos> isFree) {
        var walk = walks.get(task.pos());
        if (walk == null) return Optional.empty();
        walk.ripe.removeIf(pos -> !level.isLoaded(pos) || !isRipe(task.target(), pos));
        return walk.ripe.stream().filter(isFree).filter(this::hasRoomFor).findFirst();
    }

    boolean isRipe(Target target, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.is(Rows.HARVESTED) && matches(target, pos, state) && afterHarvest(pos, state).isPresent();
    }

    /** By what it's planted from. Some plants are two different blocks. */
    boolean matches(Target target, BlockPos pos, BlockState state) {
        return target instanceof Target.All || target.matches(Rows.key(seed(pos, state)));
    }

    private Item seed(BlockPos pos, BlockState state) {
        return state.getCloneItemStack(level, pos, false).getItem();
    }

    /** With a chest here, nothing is harvested that would have to lie around. */
    private boolean hasRoomFor(BlockPos pos) {
        return place.containers().stream().allMatch(Storage::isMachine)
                || results(level.getBlockState(pos).getBlock()).stream().allMatch(item -> place.stores().hasRoomFor(new ItemStack(item)));
    }

    // Harvesting

    /** @return what stays there, or nothing if it isn't ripe */
    Optional<BlockState> afterHarvest(BlockPos pos, BlockState state) {
        var block = state.getBlock();
        var nothing = state.getFluidState().createLegacyBlock();
        if (state.hasProperty(BlockStateProperties.BERRIES)) {
            return state.getValue(BlockStateProperties.BERRIES) ? Optional.of(state.setValue(BlockStateProperties.BERRIES, false)) : Optional.empty();
        }
        // The lowest one stays, and grows again.
        if (isTall(block)) return isSame(block, pos.below()) && !isSame(block, pos.above()) ? Optional.of(nothing) : Optional.empty();
        if (block instanceof CropBlock crop) return crop.isMaxAge(state) ? Optional.of(crop.getStateForAge(0)) : Optional.empty();
        var age = age(state);
        if (age.isEmpty()) return hangsOnAStem(pos) ? Optional.of(nothing) : Optional.empty();
        var ages = age.get().getPossibleValues();
        if (!state.getValue(age.get()).equals(Collections.max(ages))) return Optional.empty();
        return Optional.of(state.setValue(age.get(), block instanceof SweetBerryBushBlock ? PICKED_BUSH : Collections.min(ages)));
    }

    private static boolean isTall(Block block) {
        return block instanceof SugarCaneBlock || block instanceof CactusBlock || block instanceof BambooStalkBlock || block instanceof GrowingPlantHeadBlock;
    }

    private boolean isSame(Block block, BlockPos pos) {
        var other = level.getBlockState(pos).getBlock();
        return other == block || block instanceof GrowingPlantHeadBlock && other instanceof GrowingPlantBodyBlock;
    }

    private static Optional<IntegerProperty> age(BlockState state) {
        return state.getProperties().stream().filter(property -> property instanceof IntegerProperty && property.getName().equals(AGE))
                .map(IntegerProperty.class::cast).findFirst();
    }

    /** Pumpkins and melons. */
    private boolean hangsOnAStem(BlockPos pos) {
        return Direction.Plane.HORIZONTAL.stream().anyMatch(side -> {
            var beside = level.getBlockState(pos.relative(side));
            return beside.getBlock() instanceof AttachedStemBlock && beside.getValue(AttachedStemBlock.FACING) == side.getOpposite();
        });
    }

    /** @return what comes out of it. One seed of it is already in the ground again */
    Hands.Result harvest(Hands hands, Task task, BlockPos pos) {
        if (!isRipe(task.target(), pos)) return new Hands.Result(true, List.of());
        var state = level.getBlockState(pos);
        var after = afterHarvest(pos, state).orElseThrow();
        var seed = seed(pos, state);
        var result = hands.replaceBlock(place.owner(), pos, after);
        if (result.isGood() && isPlantedAgain(state)) {
            result.leftover().stream().filter(stack -> stack.is(seed)).findFirst().ifPresent(stack -> stack.shrink(1));
        }
        return result;
    }

    private static boolean isPlantedAgain(BlockState state) {
        var block = state.getBlock();
        return block instanceof CropBlock || !isTall(block) && !(block instanceof SweetBerryBushBlock) && !state.hasProperty(BlockStateProperties.BERRIES)
                && age(state).isPresent();
    }

    // Counting

    /** Whether it comes out of what the plaque is about. Seeds only count when there is nothing better. */
    boolean isCounted(Target target, Item item) {
        if (target instanceof Target.All) {
            if (allResults.isEmpty()) {
                allResults = BuiltInRegistries.BLOCK.stream().filter(block -> block.defaultBlockState().is(Rows.HARVESTED)).flatMap(block -> best(block).stream())
                        .collect(Collectors.toSet());
            }
            return allResults.contains(item);
        }
        return target.named().stream().map(named -> Block.byItem(BuiltInRegistries.ITEM.getValue(Identifier.parse(named))))
                .anyMatch(block -> best(block).contains(item));
    }

    private Set<Item> best(Block block) {
        var all = results(block);
        var withoutSeed = all.stream().filter(item -> item != block.asItem()).collect(Collectors.toSet());
        return withoutSeed.isEmpty() ? all : withoutSeed;
    }

    private Set<Item> results(Block block) {
        return results.computeIfAbsent(block, one -> {
            var items = new HashSet<Item>();
            // What comes out is partly luck.
            Stream.generate(() -> Block.getDrops(ripest(one), level, place.stand().getBlockPos(), null, null, ItemStack.EMPTY)).limit(8)
                    .flatMap(List::stream).forEach(stack -> items.add(stack.getItem()));
            return items;
        });
    }

    private static BlockState ripest(Block block) {
        var state = block.defaultBlockState();
        if (block instanceof CropBlock crop) return crop.getStateForAge(crop.getMaxAge());
        if (state.hasProperty(BlockStateProperties.BERRIES)) return state.setValue(BlockStateProperties.BERRIES, true);
        var age = isTall(block) ? Optional.<IntegerProperty>empty() : age(state);
        return age.map(one -> state.setValue(one, Collections.max(one.getPossibleValues()))).orElse(state);
    }
}

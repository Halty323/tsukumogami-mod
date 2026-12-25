package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.game.machine.Place.Task;
import io.github.halty323.tsukumogami.game.net.PaperStep;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Machines work to a lute's beat, and animals come when it plays. */
final class LuteWork implements Work {
    /** How many ticks more machines get for each of their own. */
    private static final float[] EXTRA_TICKS = {0.5F, 0.5F, 1, 1.5F, 2};
    private static final int TICKS_BETWEEN_LOOKS = 20;
    private static final int TICKS_BETWEEN_NOTES = 40;
    private static final int TICKS_BETWEEN_MEALS = 60;
    /** For plaques without a number. */
    static final int ENOUGH_ANIMALS = 12;
    /** Paper people who carry food don't get mixed up with the others. */
    private static final int FEEDER = 100;

    private final ServerLevel level;
    private final Place place;
    private Set<BlockPos> machines = Set.of();
    private float extra;
    private float owed;

    LuteWork(ServerLevel level, Place place) {
        this.level = level;
        this.place = place;
    }

    @Override
    public void tick(long now) {
        if (now % TICKS_BETWEEN_LOOKS == 0) {
            int mood = place.mood(SpiritKind.LUTE);
            extra = mood == 0 ? 0 : EXTRA_TICKS[mood - 1];
            machines = machines();
        }
        if (!machines.isEmpty()) beat();
        if (now % TICKS_BETWEEN_NOTES == 0) machines.forEach(this::sing);
        if (now % TICKS_BETWEEN_MEALS == 0) feed();
    }

    // The beat

    /** Each machine only once, no matter how many plaques and lutes there are. */
    private Set<BlockPos> machines() {
        var found = new LinkedHashSet<BlockPos>();
        for (var task : place.tasks(SpiritWork.BEAT::equals)) {
            var here = machinesFor(task);
            if (!task.isCounting() || task.sentence().countHolds(number(task, here))) found.addAll(here);
        }
        return found;
    }

    private List<BlockPos> machinesFor(Task task) {
        var storage = place.container(task.storage());
        if (storage.isPresent()) return place.machines().stream().filter(storage.get()::isAt).filter(pos -> isMeant(task, pos)).toList();
        var area = place.areaOf(task);
        return place.machines().stream().filter(area::isInside).filter(pos -> isMeant(task, pos)).toList();
    }

    private boolean isMeant(Task task, BlockPos pos) {
        return level.isLoaded(pos) && Rows.matches(task.target(), level.getBlockState(pos));
    }

    /** What is in the machine, or how many machines there are. */
    private int number(Task task, List<BlockPos> machines) {
        return place.container(task.storage()).map(machine -> place.stores().count(machine, item -> true)).orElse(machines.size());
    }

    private void beat() {
        owed += extra;
        for (; owed >= 1; owed--) {
            for (var pos : machines) {
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof BlockEntity machine) tick(machine);
            }
        }
    }

    /** As if Minecraft had one more tick for it, so it needs just as much fuel as always. */
    @SuppressWarnings("unchecked")
    private <T extends BlockEntity> void tick(T machine) {
        var state = machine.getBlockState();
        if (machine.isRemoved() || !state.is(Rows.KEEPS_THE_BEAT) || !(state.getBlock() instanceof EntityBlock block)) return;
        BlockEntityTicker<T> ticker = block.getTicker(level, state, (BlockEntityType<T>) machine.getType());
        if (ticker != null) ticker.tick(level, machine.getBlockPos(), state, machine);
    }

    private void sing(BlockPos pos) {
        var state = level.getBlockState(pos);
        if (extra == 0 || state.hasProperty(BlockStateProperties.LIT) && !state.getValue(BlockStateProperties.LIT)) return;
        // Minecraft takes the color of a note from here.
        level.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.25, pos.getZ() + 0.5, 0, level.getRandom().nextInt(25) / 24.0, 0, 0, 1);
    }

    // Animals

    private void feed() {
        for (var task : place.tasks(SpiritWork.RAISE::equals)) {
            var animals = level.getEntitiesOfClass(Animal.class, AABB.of(place.areaOf(task)),
                    animal -> animal.isAlive() && Creatures.matches(task.target(), animal));
            int inLove = (int) animals.stream().filter(Animal::isInLove).count();
            int expected = animals.size() + (inLove + 1) / 2;
            int most = Math.min(task.sentence().fewerThan(), task.sentence().fewerThan() == Integer.MAX_VALUE ? ENOUGH_ANIMALS : Integer.MAX_VALUE);
            if (expected >= most || animals.size() <= task.sentence().moreThan()) continue;
            var hungry = new ArrayList<>(animals.stream().filter(animal -> animal.canFallInLove() && !animal.isInLove() && animal.getAge() == 0).toList());
            // One that waits for somebody already needs only one more.
            int needed = inLove % 2 == 1 ? 1 : 2;
            if (hungry.size() < needed || !hasFoodFor(hungry.getFirst(), needed)) continue;
            for (int i = 0; i < needed; i++) feed(hungry.get(i), i);
            return;
        }
    }

    private boolean hasFoodFor(Animal animal, int meals) {
        var food = place.stores().find(item -> animal.isFood(item.toStack()));
        return food.isPresent() && (food.get().count() >= meals || place.stores().count(item -> animal.isFood(new ItemStack(item))) >= meals);
    }

    private void feed(Animal animal, int number) {
        var food = place.stores().find(item -> animal.isFood(item.toStack())).orElse(null);
        if (food == null || place.stores().take(food, 1).isEmpty()) return;
        animal.setInLove(null);
        var side = Vec3.atCenterOf(place.stand().getBlockPos()).subtract(animal.position()).multiply(1, 0, 1).normalize();
        PaperStep.show(level, new PaperStep(place.stand().getBlockPos(), FEEDER + number, PaperStep.Kind.PERSON,
                animal.position().add(side.scale(animal.getBbWidth() / 2 + 0.4)), animal.getEyePosition(), food.item().toStack(), 10));
    }
}

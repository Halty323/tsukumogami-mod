package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.core.machine.Target;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** It rains, but only here. What happens outside the umbrella stays outside. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class UmbrellaWork implements Work {
    /** How many times as fast plants grow. */
    private static final int[] TIMES_AS_FAST = {3, 3, 4, 5, 6};
    private static final int TICKS_BETWEEN_LOOKS = 20;
    /** Minecraft picks its random blocks for each of these cubes. */
    private static final int BLOCKS_PER_SECTION = 4_096;

    private record Rain(BoundingBox area, Target target) {
        boolean falls(BlockPos pos) {
            return area.isInside(pos);
        }
    }

    private final ServerLevel level;
    private final Place place;
    private final Garden garden;
    private List<Rain> rains = List.of();
    private int extra;

    UmbrellaWork(ServerLevel level, Place place, Garden garden) {
        this.level = level;
        this.place = place;
        this.garden = garden;
    }

    @Override
    public void tick(long now) {
        if (now % TICKS_BETWEEN_LOOKS == 0) look();
        if (rains.isEmpty()) return;
        int speed = level.getGameRules().get(GameRules.RANDOM_TICK_SPEED);
        for (int i = 0; i < rains.size(); i++) {
            var area = rains.get(i).area();
            // As many as Minecraft picks for each block, but a few times more often.
            float drops = (float) area.getXSpan() * area.getYSpan() * area.getZSpan() * speed * extra / BLOCKS_PER_SECTION;
            int whole = Mth.floor(drops) + (level.getRandom().nextFloat() < Mth.frac(drops) ? 1 : 0);
            for (int j = 0; j < whole; j++) fall(i, randomIn(area));
        }
    }

    @Override
    public void stop() {
        rains = List.of();
        place.stand().rainOn(List.of());
    }

    private void look() {
        int mood = place.mood(SpiritKind.UMBRELLA);
        extra = mood == 0 ? 0 : TIMES_AS_FAST[mood - 1] - 1;
        rains = place.tasks(SpiritWork.RAIN::equals).stream()
                .filter(task -> !task.isCounting() || task.sentence().countHolds(place.stores().count(item -> garden.isCounted(task.target(), item))))
                .map(task -> new Rain(place.areaOf(task), task.target())).toList();
        place.stand().rainOn(rains.stream().map(Rain::area).distinct().toList());
        for (var rain : rains) refresh(rain);
    }

    private BlockPos randomIn(BoundingBox area) {
        var random = level.getRandom();
        return new BlockPos(Mth.nextInt(random, area.minX(), area.maxX()), Mth.nextInt(random, area.minY(), area.maxY()),
                Mth.nextInt(random, area.minZ(), area.maxZ()));
    }

    // One drop

    private void fall(int number, BlockPos pos) {
        if (!level.isLoaded(pos)) return;
        var state = level.getBlockState(pos);
        if (state.isAir() || isWetAlready(number, pos, state)) return;
        if (state.getBlock() instanceof FarmlandBlock) {
            int wet = FarmlandBlock.MAX_MOISTURE;
            if (state.getValue(FarmlandBlock.MOISTURE) < wet) level.setBlock(pos, state.setValue(FarmlandBlock.MOISTURE, wet), 2);
        } else if (state.is(Rows.LIKES_RAIN)) {
            if (state.isRandomlyTicking() && garden.matches(rains.get(number).target(), pos, state)) state.randomTick(level, pos, level.getRandom());
        } else if (state.is(Blocks.FIRE)) {
            level.levelEvent(LevelEvent.SOUND_EXTINGUISH_FIRE, pos, 0);
            level.removeBlock(pos, false);
        } else if (state.is(Blocks.SNOW) && level.isRaining() && level.getBiome(pos).value().coldEnoughToSnow(pos, level.getSeaLevel())) {
            int layers = state.getValue(SnowLayerBlock.LAYERS);
            level.setBlockAndUpdate(pos, layers == 1 ? Blocks.AIR.defaultBlockState() : state.setValue(SnowLayerBlock.LAYERS, layers - 1));
        } else {
            state.getBlock().handlePrecipitation(state, level, pos, Biome.Precipitation.RAIN);
        }
    }

    /** Two plaques for the same plant don't make it grow twice as fast again. */
    private boolean isWetAlready(int number, BlockPos pos, BlockState state) {
        for (int i = 0; i < number; i++) {
            if (rains.get(i).falls(pos) && garden.matches(rains.get(i).target(), pos, state)) return true;
        }
        return false;
    }

    /** Once per second: nobody burns in the rain, and with rain for every plant the young ones grow, too. */
    private void refresh(Rain rain) {
        for (var creature : level.getEntitiesOfClass(LivingEntity.class, AABB.of(rain.area()), LivingEntity::isAlive)) {
            if (creature.isOnFire()) creature.extinguishFire();
            if (rain.target() instanceof Target.All && creature instanceof Animal animal && animal.isBaby() && !animal.isAgeLocked()) {
                animal.setAge(Math.min(0, animal.getAge() + extra * TICKS_BETWEEN_LOOKS));
            }
        }
    }

    // Weather

    /** Lightning that somebody has called on purpose still comes. */
    @SubscribeEvent
    static void onLightning(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof LightningBolt bolt) || !(event.getLevel() instanceof ServerLevel level) || bolt.getCause() != null) return;
        var pos = bolt.blockPosition();
        boolean isKeptOut = Places.of(level).standsBelow(pos).stream().filter(level::isLoaded)
                .anyMatch(stand -> level.getBlockEntity(stand) instanceof YorishiroBlockEntity one && one.rain().stream().anyMatch(area ->
                        area.minY() <= pos.getY() && pos.getX() >= area.minX() && pos.getX() <= area.maxX() && pos.getZ() >= area.minZ() && pos.getZ() <= area.maxZ()));
        if (isKeptOut) event.setCanceled(true);
    }
}

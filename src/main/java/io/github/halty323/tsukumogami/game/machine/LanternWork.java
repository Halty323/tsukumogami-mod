package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.core.machine.Target;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.machine.Place.Task;
import io.github.halty323.tsukumogami.game.net.PaperStep;
import io.github.halty323.tsukumogami.game.power.SpiritDamage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import org.jspecify.annotations.Nullable;

/** Monsters step out of a lantern's smoke, and its paper fox hunts them. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class LanternWork implements Work {
    private static final int[] TICKS_PER_MONSTER = {160, 160, 120, 80, 40};
    static final int MOST_ALIVE = 16;
    private static final int STILL_CLOSE = 32;
    private static final double PLAYER_NEAR = 64;
    /** Nobody appears right in front of a player. */
    private static final double TOO_CLOSE = 3;
    private static final int COLUMNS_TO_TRY = 8;
    private static final int TICKS_BETWEEN_BITES = 20;
    private static final int TICKS_TO_JUMP = 10;
    private static final float BITE = 4;

    private final ServerLevel level;
    private final Place place;
    private long luredAt;
    private long huntedAt;
    private int nextTask;
    private @Nullable LivingEntity prey;
    private Vec3 fox;

    LanternWork(ServerLevel level, Place place) {
        this.level = level;
        this.place = place;
        fox = Vec3.atBottomCenterOf(place.stand().getBlockPos());
    }

    @Override
    public void tick(long now) {
        // The clock can run backwards.
        if (now < luredAt) luredAt = now;
        if (now < huntedAt) huntedAt = now;
        if (prey != null && now - huntedAt >= TICKS_TO_JUMP) bite();
        if (now - huntedAt >= TICKS_BETWEEN_BITES) {
            huntedAt = now;
            hunt();
        }
        int mood = place.mood(SpiritKind.LANTERN);
        if (mood == 0 || now - luredAt < TICKS_PER_MONSTER[mood - 1]) return;
        luredAt = now;
        lure();
    }

    // Luring

    private void lure() {
        var tasks = place.tasks(SpiritWork.LURE::equals);
        var stand = Vec3.atCenterOf(place.stand().getBlockPos());
        if (tasks.isEmpty() || level.getDifficulty() == Difficulty.PEACEFUL || !level.hasNearbyAlivePlayer(stand.x, stand.y, stand.z, PLAYER_NEAR)
                || isCrowded()) return;
        for (int i = 0; i < tasks.size(); i++) {
            var task = tasks.get(Math.floorMod(nextTask++, tasks.size()));
            var area = place.areaOf(task);
            if (task.isCounting() && !task.sentence().countHolds(monsters(area, monster -> Creatures.matches(task.target(), monster)).size())) continue;
            var kinds = kinds(task.target());
            if (!kinds.isEmpty() && appear(kinds.get(level.getRandom().nextInt(kinds.size())), area)) return;
        }
    }

    /** Also counts those that it has called and that have walked away. If it didn't, more and more of them would come. */
    private boolean isCrowded() {
        var box = place.box();
        return monsters(box.inflatedBy(STILL_CLOSE), monster -> box.isInside(monster.blockPosition())
                || monster.hasData(ModAttachments.IS_LURED) && Places.of(level).standAround(monster.blockPosition()).isEmpty()).size() >= MOST_ALIVE;
    }

    private List<EntityType<?>> kinds(Target target) {
        var met = target instanceof Target.Creature one ? List.of(one.kind()) : place.met();
        return met.stream().map(Identifier::tryParse).filter(id -> id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id))
                .<EntityType<?>>map(BuiltInRegistries.ENTITY_TYPE::getValue).filter(Creatures::canBeLured).toList();
    }

    private boolean appear(EntityType<?> kind, BoundingBox area) {
        for (int i = 0; i < COLUMNS_TO_TRY; i++) {
            var pos = randomSpot(kind, area);
            if (pos != null && appear(kind, pos)) return true;
        }
        return false;
    }

    /** Somewhere in a random column. */
    private @Nullable BlockPos randomSpot(EntityType<?> kind, BoundingBox area) {
        var random = level.getRandom();
        int x = Mth.nextInt(random, area.minX(), area.maxX());
        int z = Mth.nextInt(random, area.minZ(), area.maxZ());
        if (!level.isLoaded(new BlockPos(x, area.minY(), z))) return null;
        var spots = IntStream.rangeClosed(area.minY(), area.maxY()).mapToObj(y -> new BlockPos(x, y, z))
                .filter(pos -> SpawnPlacements.isSpawnPositionOk(kind, level, pos)).toList();
        return spots.isEmpty() ? null : spots.get(random.nextInt(spots.size()));
    }

    /** As with a spawner, other mods can say no. It comes alone and brings nothing that could be multiplied. */
    private boolean appear(EntityType<?> kind, BlockPos pos) {
        var at = Vec3.atBottomCenterOf(pos);
        if (level.hasNearbyAlivePlayer(at.x, at.y, at.z, TOO_CLOSE) || !level.noCollision(kind.getSpawnAABB(at.x, at.y, at.z))) return false;
        if (!(kind.create(level, EntitySpawnReason.MOB_SUMMONED) instanceof Mob monster)) return false;
        monster.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360, 0);
        EventHooks.finalizeMobSpawn(monster, level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.MOB_SUMMONED, null);
        for (var rider : List.copyOf(monster.getPassengers())) rider.discard();
        var carrier = monster.getVehicle();
        if (carrier != null) {
            monster.stopRiding();
            carrier.discard();
        }
        for (var slot : EquipmentSlot.values()) monster.setItemSlot(slot, ItemStack.EMPTY);
        monster.setCanPickUpLoot(false);
        monster.setData(ModAttachments.IS_LURED, true);
        if (monster.isSpawnCancelled() || !level.tryAddFreshEntityWithPassengers(monster)) {
            monster.discard();
            return false;
        }
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.3, at.z, 6, 0.25, 0.3, 0.25, 0.01);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.5, at.z, 8, 0.3, 0.5, 0.3, 0.02);
        level.playSound(null, pos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.7F, 0.7F);
        return true;
    }

    /** A creeper in a place full of chests would be no fun. */
    @SubscribeEvent
    static void onGriefing(EntityMobGriefingEvent event) {
        if (event.getEntity().hasData(ModAttachments.IS_LURED)) event.setCanGrief(false);
    }

    // Biting

    private void hunt() {
        prey = null;
        for (var task : place.tasks(SpiritWork.BITE::equals)) {
            var found = monsters(place.areaOf(task), monster -> Creatures.matches(task.target(), monster));
            if (found.isEmpty() || task.isCounting() && !task.sentence().countHolds(found.size())) continue;
            prey = found.stream().min(Comparator.comparingDouble(monster -> monster.distanceToSqr(fox))).orElseThrow();
            var away = fox.subtract(prey.position()).multiply(1, 0, 1);
            var side = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
            fox = prey.position().add(side.scale(prey.getBbWidth() / 2 + 0.45));
            PaperStep.show(level, new PaperStep(place.stand().getBlockPos(), 0, PaperStep.Kind.FOX, fox, prey.getEyePosition(), ItemStack.EMPTY, TICKS_TO_JUMP));
            return;
        }
    }

    /** There are drops as if it had burned, but no experience. */
    private void bite() {
        var bitten = prey;
        prey = null;
        if (bitten == null || !isPrey(bitten) || !place.box().inflatedBy(1).isInside(bitten.blockPosition())) return;
        bitten.hurtServer(level, level.damageSources().source(SpiritDamage.BLOW), BITE);
        level.playSound(null, bitten.blockPosition(), SoundEvents.FOX_BITE, SoundSource.BLOCKS, 0.6F, 1.2F);
    }

    // Who is here

    private List<LivingEntity> monsters(BoundingBox area, Predicate<Entity> wanted) {
        return new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, AABB.of(area), monster -> isPrey(monster) && wanted.test(monster)));
    }

    private static boolean isPrey(LivingEntity creature) {
        return creature.isAlive() && creature.getType().getCategory() == MobCategory.MONSTER && !Creatures.isDear(creature);
    }
}

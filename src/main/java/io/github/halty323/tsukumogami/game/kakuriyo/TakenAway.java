package io.github.halty323.tsukumogami.game.kakuriyo;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModEntities;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.book.Steps;
import io.github.halty323.tsukumogami.game.kakuriyo.Visits.State;
import io.github.halty323.tsukumogami.game.power.SafePlace;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * One morning, a player doesn't wake up in their bed, but in a room with paper walls, and somebody sits there. Soon after, they do wake up in their
 * bed. Nobody ever mentions it, neither the spirits nor the book.
 */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class TakenAway {
    private static final int SECOND = 20;
    private static final int TICKS = 8 * SECOND;
    private static final double TOO_CLOSE = 2;
    /** If the bed is gone, somewhere around it. */
    private static final int NEAR_BED = 6;
    private static final double PILLOW = 0.6;
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    /**
     * Where everything in the room is.
     *
     * @param player   where they stand. In the structure file, that's a light block of level 1
     * @param somebody who sits there: a light block of level 0
     */
    private record Room(BoundingBox box, BlockPos player, BlockPos somebody) {
        static Optional<Room> find(ServerLevel level) {
            return City.finishRoom(level).flatMap(box -> marker(level, box, 1).flatMap(player -> marker(level, box, 0).map(somebody -> new Room(box, player, somebody))));
        }

        private static Optional<BlockPos> marker(ServerLevel level, BoundingBox box, int light) {
            var wanted = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, light);
            return BlockPos.betweenClosedStream(box).filter(pos -> level.getBlockState(pos) == wanted).findFirst().map(BlockPos::immutable);
        }
    }

    private final ServerPlayer player;
    private final Room room;
    /** The one they fell asleep in. It doesn't have to be the one where they'd wake up after dying. */
    private final Optional<GlobalPos> bed;
    private Optional<HoodedOne> somebody = Optional.empty();
    private int ticks;
    private boolean isOver;

    private TakenAway(ServerPlayer player, Room room) {
        this.player = player;
        this.room = room;
        bed = player.getSleepingPos().map(pos -> GlobalPos.of(player.level().dimension(), pos));
    }

    private static Optional<TakenAway> of(Entity entity) {
        return entity instanceof ServerPlayer ? entity.getExistingData(ModAttachments.TAKEN_AWAY).flatMap(taken -> taken) : Optional.empty();
    }

    /** Whether the player is in the room, or on their way to it. */
    public static boolean isRunning(Entity entity) {
        return of(entity).filter(taken -> !taken.isOver).isPresent();
    }

    // The night

    @SubscribeEvent
    static void onNightIsOver(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || ServerConfig.nightsUntilTaken() == 0 || !ServerConfig.isKakuriyoEnabled()) return;
        var sleepers = new ArrayList<>(level.players().stream().filter(TakenAway::couldBeTaken).toList());
        Collections.shuffle(sleepers);
        // Never two of them in the same night.
        sleepers.stream().filter(player -> RNG.nextInt(ServerConfig.nightsUntilTaken()) == 0).findFirst().ifPresent(TakenAway::take);
    }

    /** Only somebody who has seen a farm knows enough to be scared, and only somebody who hasn't seen the city. The first night belongs to the book. */
    private static boolean couldBeTaken(ServerPlayer player) {
        var visits = player.getData(ModAttachments.KAKURIYO);
        return player.isSleepingLongEnough() && !visits.wasTaken() && !visits.hasBeenThere() && player.hasData(ModAttachments.BOOK)
                && !player.getData(ModAttachments.NIGHTS).hasDreamt() && Steps.hasDone(player, Step.FARM);
    }

    /** @return false when it can't happen right now */
    public static boolean take(ServerPlayer player) {
        var level = Kakuriyo.level(player);
        // There's only one room.
        if (!Kakuriyo.canGo(player) || level.getServer().getPlayerList().getPlayers().stream().anyMatch(other -> of(other).isPresent())) return false;
        return Room.find(level).map(room -> {
            var taken = new TakenAway(player, room);
            Kakuriyo.letGo(player);
            player.setData(ModAttachments.TAKEN_AWAY, Optional.of(taken));
            Falling.start(player, Falling.Kind.SUDDEN, taken::arrive, () -> {});
            return true;
        }).orElse(false);
    }

    // The room

    /** It's already dark. */
    private TeleportTransition arrive() {
        var level = Kakuriyo.level(player);
        player.setData(ModAttachments.KAKURIYO, player.getData(ModAttachments.KAKURIYO).taken());
        var place = Kakuriyo.lookingAt(level, Vec3.atBottomCenterOf(room.player), Vec3.atBottomCenterOf(room.somebody));
        var hooded = new HoodedOne(ModEntities.HOODED_ONE.get(), level);
        // With their back to the player
        hooded.snapTo(Vec3.atBottomCenterOf(room.somebody), place.yRot(), 0);
        level.addFreshEntity(hooded);
        somebody = Optional.of(hooded);
        return place;
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!Falling.isRunning(event.getEntity())) of(event.getEntity()).ifPresent(TakenAway::tick);
    }

    private void tick() {
        // Somebody may have helped them out.
        if (!Kakuriyo.isIn(player)) clear();
        else if (++ticks >= TICKS || isTooClose() || !room.box.isInside(player.blockPosition())) wakeUp(player);
    }

    private boolean isTooClose() {
        return player.position().closerThan(Vec3.atBottomCenterOf(room.somebody), TOO_CLOSE);
    }

    private void clear() {
        somebody.ifPresent(Entity::discard);
        player.setData(ModAttachments.TAKEN_AWAY, Optional.empty());
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        of(event.getEntity()).ifPresent(TakenAway::clear);
    }

    // The morning

    /** Suddenly, it's dark, and then they are in their bed. It also works for those who left the game in the room. */
    static void wakeUp(ServerPlayer player) {
        var taken = of(player);
        taken.ifPresent(one -> one.isOver = true);
        Kakuriyo.letGo(player);
        Falling.start(player, Falling.Kind.SUDDEN, () -> {
            taken.ifPresent(TakenAway::clear);
            var bed = taken.flatMap(one -> one.bed);
            var home = bed.flatMap(one -> besideBed(player, one)).orElseGet(() -> Kakuriyo.besideBed(player));
            // Both at once, so that nobody gets it twice, or not at all.
            Kakuriyo.set(player, State.ELSEWHERE);
            leaveCoin(player, home, bed.or(() -> Optional.ofNullable(player.getRespawnConfig()).map(one -> one.respawnData().globalPos())));
            return home;
        }, () -> {});
    }

    private static Optional<TeleportTransition> besideBed(ServerPlayer player, GlobalPos bed) {
        var level = player.level().getServer().getLevel(bed.dimension());
        if (level == null) return Optional.empty();
        var state = level.getBlockState(bed.pos());
        var place = state.getBlock() instanceof AbstractBedBlock
                ? AbstractBedBlock.findStandUpPosition(EntityTypes.PLAYER, level, bed.pos(), state.getValue(AbstractBedBlock.FACING), player.getYRot())
                : Optional.<Vec3>empty();
        return place.or(() -> SafePlace.near(level, bed.pos(), NEAR_BED).map(Vec3::atBottomCenterOf))
                .map(feet -> Kakuriyo.lookingAt(level, feet, Vec3.atBottomCenterOf(bed.pos())));
    }

    /** The only thing that's left of it. */
    private static void leaveCoin(ServerPlayer player, TeleportTransition home, Optional<GlobalPos> bed) {
        var coin = new ItemStack(ModItems.MON.get());
        var inventory = player.getInventory();
        if (inventory.getFreeSlot() != Inventory.NOT_FOUND_INDEX || inventory.getSlotWithRemainingSpace(coin) != Inventory.NOT_FOUND_INDEX) {
            inventory.add(coin);
            return;
        }
        var level = home.newLevel();
        var pillow = bed.filter(one -> one.dimension().equals(level.dimension()) && level.getBlockState(one.pos()).getBlock() instanceof AbstractBedBlock)
                .map(one -> Vec3.atBottomCenterOf(one.pos()).add(0, PILLOW, 0)).orElse(home.position());
        var lying = new ItemEntity(level, pillow.x, pillow.y, pillow.z, coin, 0, 0, 0);
        lying.setUnlimitedLifetime();
        level.addFreshEntity(lying);
    }
}

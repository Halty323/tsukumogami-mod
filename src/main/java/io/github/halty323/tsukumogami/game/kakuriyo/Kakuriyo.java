package io.github.halty323.tsukumogami.game.kakuriyo;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.kakuriyo.Visits.State;
import io.github.halty323.tsukumogami.game.machine.Praise;
import io.github.halty323.tsukumogami.game.machine.copy.ReflectionDuel;
import io.github.halty323.tsukumogami.game.power.SafePlace;
import io.github.halty323.tsukumogami.game.power.call.Calls;
import io.github.halty323.tsukumogami.game.terror.FollowerScene;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The city below, and who is there. Nobody is ever trapped in it, and nobody loses anything on the way. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Kakuriyo {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, Tsukumogami.id("kakuriyo"));
    /** On the square, looking at the great gate. */
    public static final BlockPos LANDING = new BlockPos(0, 64, 0);
    private static final float TO_THE_GATE = 180;
    private static final List<Integer> STEPS_ASIDE = List.of(0, 2, -2, 4, -4);
    /** The shaft is two blocks wide, and its rim one more on each side. */
    private static final int RIM = 2;
    private static final int BESIDE_WELL = 6;
    private static final int STEPS_UP_AND_DOWN = 3;
    private static final int NEAR_LOST_WELL = 12;
    private static final int SECOND = 20;

    private Kakuriyo() {}

    static ServerLevel level(ServerPlayer player) {
        return player.level().getServer().getLevel(LEVEL);
    }

    public static boolean isIn(Entity entity) {
        return entity.level().dimension().equals(LEVEL);
    }

    static void set(ServerPlayer player, State state) {
        var visits = player.getData(ModAttachments.KAKURIYO);
        if (visits.state() != state) player.setData(ModAttachments.KAKURIYO, visits.with(state));
    }

    /**
     * Down the well.
     *
     * @param well where to come out again later. Empty when it wasn't a well
     * @return false when the player can't go right now
     */
    public static boolean enter(ServerPlayer player, Optional<GlobalPos> well) {
        if (!canGo(player)) return false;
        letGo(player);
        var visits = player.getData(ModAttachments.KAKURIYO).through(well);
        player.setData(ModAttachments.KAKURIYO, visits);
        City.prepare(level(player));
        Falling.down(player, visits.hasBeenThere() ? Falling.Kind.LATER : Falling.Kind.FIRST, () -> land(player));
        return true;
    }

    static boolean canGo(ServerPlayer player) {
        // Data packs can take the dimension away.
        return player.isAlive() && !player.isSpectator() && !isIn(player) && !Falling.isRunning(player) && ReflectionDuel.of(player).isEmpty()
                && level(player) != null;
    }

    /** The next way down is the first one again. */
    public static void forget(ServerPlayer player) {
        player.setData(ModAttachments.KAKURIYO, player.getData(ModAttachments.KAKURIYO).forgotten());
    }

    /** They go alone. Animals stay where they are, and their leads come along. */
    static void letGo(ServerPlayer player) {
        FollowerScene.stop(player);
        player.getData(ModAttachments.SPEECH).clear();
        Calls.end(player, running -> true);
        player.closeContainer();
        player.stopUsingItem();
        player.stopFallFlying();
        player.unRide();
        for (var animal : Leashable.leashableLeashedTo(player)) {
            animal.removeLeash();
            player.getInventory().placeItemBackInInventory(new ItemStack(Items.LEAD), Prediction.SERVER_ONLY);
        }
    }

    /** Suddenly, they stand there. */
    private static void land(ServerPlayer player) {
        var square = onTheSquare(player);
        player.teleportTo(square.newLevel(), square.position().x, square.position().y, square.position().z, Set.of(), square.yRot(), 0, false);
        player.resetFallDistance();
        player.setData(ModAttachments.KAKURIYO, player.getData(ModAttachments.KAKURIYO).arrived());
        CityTalk.arrive(player);
        Praise.give(player, "kakuriyo");
    }

    private static TeleportTransition onTheSquare(ServerPlayer player) {
        var level = level(player);
        City.finish(level);
        // Somebody may have replaced the square, and forgotten the ground.
        if (level.getBlockState(LANDING.below()).getCollisionShape(level, LANDING.below()).isEmpty()) {
            level.setBlock(LANDING.below(), Blocks.POLISHED_ANDESITE.defaultBlockState(), 2);
        }
        return new TeleportTransition(level, Vec3.atBottomCenterOf(LANDING.offset(freeStep(level, player), 0, 0)), Vec3.ZERO, TO_THE_GATE, 0, TeleportTransition.DO_NOTHING);
    }

    /** Friends stand next to each other, and not inside each other. */
    private static int freeStep(ServerLevel level, ServerPlayer player) {
        return STEPS_ASIDE.stream().filter(step -> level.players().stream().noneMatch(other -> other != player
                && other.position().closerThan(Vec3.atBottomCenterOf(LANDING.offset(step, 0, 0)), 1))).findFirst().orElse(0);
    }

    /** Whoever climbs over the houses finds out that there is nothing behind them, and stands where they came from. */
    static void backToTheSquare(ServerPlayer player) {
        letGo(player);
        Falling.start(player, Falling.Kind.BLACK, () -> onTheSquare(player), () -> {});
    }

    /**
     * Up the well on the square, and out of the one they came down.
     *
     * @return false when the player isn't there
     */
    public static boolean goHome(ServerPlayer player) {
        if (!isIn(player) || Falling.isRunning(player)) return false;
        if (isTaken(player)) {
            TakenAway.wakeUp(player);
            return true;
        }
        letGo(player);
        Falling.start(player, Falling.Kind.HOME, () -> besideWell(player).orElseGet(() -> besideBed(player)), () -> CityTalk.comeBack(player));
        return true;
    }

    /** Whatever has happened there, they wake up at home. */
    public static void wakeInBed(ServerPlayer player) {
        if (isTaken(player)) {
            TakenAway.wakeUp(player);
            return;
        }
        letGo(player);
        Falling.start(player, Falling.Kind.BLACK, () -> besideBed(player), () -> CityTalk.comeBack(player));
    }

    private static boolean isTaken(ServerPlayer player) {
        return player.getData(ModAttachments.KAKURIYO).state() == State.TAKEN;
    }

    private static Optional<TeleportTransition> besideWell(ServerPlayer player) {
        return player.getData(ModAttachments.KAKURIYO).well().flatMap(well -> {
            var level = player.level().getServer().getLevel(well.dimension());
            if (level == null) return Optional.empty();
            var middle = well.pos();
            ChunkPos.rangeClosed(ChunkPos.containing(middle), 1).forEach(chunk -> level.getChunk(chunk.x(), chunk.z()));
            var around = BlockPos.betweenClosedStream(middle.offset(-BESIDE_WELL, -STEPS_UP_AND_DOWN, -BESIDE_WELL), middle.offset(BESIDE_WELL, STEPS_UP_AND_DOWN, BESIDE_WELL))
                    .filter(pos -> !isInShaft(middle, pos)).map(BlockPos::immutable).sorted(Comparator.comparingDouble(middle::distSqr));
            return around.filter(pos -> SafePlace.isSafe(level, pos)).findFirst().or(() -> SafePlace.near(level, middle, NEAR_LOST_WELL))
                    .map(feet -> lookingAt(level, Vec3.atBottomCenterOf(feet), Vec3.atLowerCornerOf(middle)));
        });
    }

    static TeleportTransition lookingAt(ServerLevel level, Vec3 place, Vec3 there) {
        var way = there.subtract(place);
        float turn = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        return new TeleportTransition(level, place, Vec3.ZERO, turn, 0, TeleportTransition.DO_NOTHING);
    }

    /** @param middle the corner where the four columns of the shaft meet */
    private static boolean isInShaft(BlockPos middle, BlockPos pos) {
        int x = pos.getX() - middle.getX();
        int z = pos.getZ() - middle.getZ();
        return x >= -RIM && x < RIM && z >= -RIM && z < RIM;
    }

    /** Or where new players appear, if there is no bed. */
    static TeleportTransition besideBed(ServerPlayer player) {
        var bed = player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
        return bed.newLevel().dimension().equals(LEVEL) ? TeleportTransition.createDefault(player, TeleportTransition.DO_NOTHING) : bed;
    }

    /** Before anything else can happen, such as a spirit that rescues them, or somebody who counts it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Falling.stop(player);
        if (!isIn(player)) return;
        event.setCanceled(true);
        rescue(player);
    }

    /** A totem isn't needed here. Without one that works, NeoForge neither saves nor kills them, so it has to happen here. */
    @SubscribeEvent
    static void onTotem(LivingUseTotemEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isIn(player)) return;
        event.setCanceled(true);
        rescue(player);
    }

    /** They wake up in their bed, as healthy as ever. */
    private static void rescue(ServerPlayer player) {
        player.setHealth(player.getMaxHealth());
        player.clearFire();
        player.setAirSupply(player.getMaxAirSupply());
        player.setTicksFrozen(0);
        player.getActiveEffects().stream().map(MobEffectInstance::getEffect).filter(effect -> effect.value().getCategory() == MobEffectCategory.HARMFUL)
                .toList().forEach(player::removeEffect);
        wakeInBed(player);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) findOut(player);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || Falling.isRunning(player)) return;
        if (player.tickCount % SECOND == 0) findOut(player);
        if (isIn(player) && player.getData(ModAttachments.KAKURIYO).state() == State.THERE && player.isAlive()) City.watch(player);
    }

    /** The game may have stopped in the middle of the way, and somebody may have come or gone in another way. */
    private static void findOut(ServerPlayer player) {
        var state = player.getData(ModAttachments.KAKURIYO).state();
        if (!isIn(player)) set(player, State.ELSEWHERE);
        else if (state == State.FALLING) land(player);
        else if (state == State.ELSEWHERE) set(player, State.THERE);
        else if (state == State.TAKEN && !TakenAway.isRunning(player)) TakenAway.wakeUp(player);
    }
}

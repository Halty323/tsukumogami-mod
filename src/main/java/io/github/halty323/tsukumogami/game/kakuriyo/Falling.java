package io.github.halty323.tsukumogami.game.kakuriyo;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.fall.FallTimeline;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.net.FallNews;
import io.github.halty323.tsukumogami.game.net.FallStarts;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Prediction;
import net.minecraft.util.TriState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * One player's way through the dark. The player only stands there: on the way down on a single block high above the square, so that everything
 * below is ready when they arrive. What they see and hear is up to their own game. Meanwhile, nothing can happen to them.
 */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Falling {
    public enum Kind {
        /** The long way down. */
        FIRST,
        /** For those who know it. */
        LATER,
        /** Up again. */
        HOME,
        /** It gets dark for a moment, and then they are somewhere else. */
        BLACK,
        /** The same, but it's dark at once. */
        SUDDEN
    }

    private enum Phase {
        /** Still at the old place. */
        GETTING_DARK,
        /** The player's game gets to know the new place. */
        LOADING,
        MOVING
    }

    /** Where the feet are. */
    static final int HEIGHT = 300;
    /** A little longer than the player's game needs, so nobody sees how the place changes. */
    private static final int TICKS_UNTIL_DARK = 12;
    /** After that, the player goes on even if their game hasn't said that it's ready. */
    private static final int LONGEST_WAIT = 200;
    /** So far they are from each other, that nobody ever sees or hears somebody else. */
    private static final int BETWEEN_PLAYERS = 32;
    /** Those next to the middle come first. */
    private static final List<BlockPos> PLACES = IntStream.range(0, 25)
            .mapToObj(i -> new BlockPos((i % 5 - 2) * BETWEEN_PLAYERS, HEIGHT, (i / 5 - 2) * BETWEEN_PLAYERS))
            .sorted(Comparator.comparingInt(pos -> pos.getX() * pos.getX() + pos.getZ() * pos.getZ())).toList();

    private final ServerPlayer player;
    private final Kind kind;
    private final Supplier<TeleportTransition> way;
    private final Runnable atTheEnd;
    private final Optional<FallTimeline> timeline;
    private Phase phase = Phase.GETTING_DARK;
    private int ticks;
    /** How far the player's game is, unless it doesn't know this mod. */
    private boolean isReady;
    private boolean isSeen;
    /** Whether this is what moves the player right now. Nothing else may. */
    private boolean moves;
    private Vec3 place;
    private Optional<BlockPos> block = Optional.empty();

    private Falling(ServerPlayer player, Kind kind, Supplier<TeleportTransition> way, Runnable atTheEnd) {
        this.player = player;
        this.kind = kind;
        this.way = way;
        this.atTheEnd = atTheEnd;
        place = player.position();
        boolean isDown = kind == Kind.FIRST || kind == Kind.LATER;
        var news = new FallStarts(kind, ServerConfig.firstFallSeconds(), player.getRandom().nextLong(), List.copyOf(player.getData(ModAttachments.HEARD)),
                isDown ? FallThings.all(player.level().getServer()) : Map.of());
        timeline = news.timeline();
        isReady = isSeen = !player.connection.hasChannel(news);
        ModPayloads.send(player, news);
    }

    /** @param way where they go as soon as it's dark */
    static void start(ServerPlayer player, Kind kind, Supplier<TeleportTransition> way, Runnable atTheEnd) {
        stop(player);
        player.setData(ModAttachments.FALLING, Optional.of(new Falling(player, kind, way, atTheEnd)));
    }

    /** Down to the square. */
    static void down(ServerPlayer player, Kind kind, Runnable atTheEnd) {
        start(player, kind, () -> {
            var falling = of(player).orElseThrow();
            var level = Kakuriyo.level(player);
            var feet = freePlace(player);
            level.setBlock(feet.below(), Blocks.BARRIER.defaultBlockState(), 2);
            falling.block = Optional.of(feet.below());
            player.setData(ModAttachments.KAKURIYO, player.getData(ModAttachments.KAKURIYO).with(Visits.State.FALLING));
            return new TeleportTransition(level, Vec3.atBottomCenterOf(feet), Vec3.ZERO, player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING);
        }, atTheEnd);
    }

    private static BlockPos freePlace(ServerPlayer player) {
        var taken = player.level().getServer().getPlayerList().getPlayers().stream().flatMap(other -> of(other).stream())
                .flatMap(falling -> falling.block.stream()).map(BlockPos::above).toList();
        return PLACES.stream().filter(pos -> !taken.contains(pos)).findFirst().orElse(PLACES.getFirst());
    }

    private static Optional<Falling> of(Entity entity) {
        return entity instanceof ServerPlayer ? entity.getExistingData(ModAttachments.FALLING).flatMap(falling -> falling) : Optional.empty();
    }

    /** Whether the player is on their way through the dark, in either direction. */
    public static boolean isRunning(Entity entity) {
        return of(entity).isPresent();
    }

    /** Whether they are on their way, or in the room where some wake up. Nothing can happen to them, and they can't do anything but walk and look. */
    public static boolean isHelpless(Entity entity) {
        return isRunning(entity) || TakenAway.isRunning(entity);
    }

    /** What the player's game has to say. On their first way down, nobody can get out sooner. */
    public static void hear(ServerPlayer player, FallNews news) {
        of(player).ifPresent(falling -> {
            if (falling.phase == Phase.GETTING_DARK) return;
            falling.isReady = true;
            if (news.what() != FallNews.What.SEEN) return;
            // When there's nothing to see, both arrive at once.
            falling.isSeen = true;
            // Those who know it can skip it.
            if (falling.kind == Kind.LATER && falling.phase == Phase.MOVING) falling.ticks = Math.max(falling.ticks, falling.length());
        });
    }

    /** Leaves the player where they are. */
    static void stop(ServerPlayer player) {
        of(player).ifPresent(falling -> {
            falling.takeBlockAway();
            player.setData(ModAttachments.FALLING, Optional.empty());
        });
    }

    private void takeBlockAway() {
        block.ifPresent(pos -> Kakuriyo.level(player).setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
        block = Optional.empty();
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        of(event.getEntity()).ifPresent(Falling::tick);
    }

    private void tick() {
        ticks++;
        switch (phase) {
            case GETTING_DARK -> {
                if (ticks < TICKS_UNTIL_DARK) return;
                move(way.get());
                next(Phase.LOADING);
            }
            case LOADING -> {
                hold();
                if (isReady || ticks >= LONGEST_WAIT) next(Phase.MOVING);
            }
            case MOVING -> {
                hold();
                timeline.ifPresent(fall -> fall.at(ticks).forEach(this::happens));
                if (ticks < length() || !isSeen && ticks < length() + LONGEST_WAIT) return;
                stop(player);
                atTheEnd.run();
            }
        }
    }

    private int length() {
        return timeline.map(FallTimeline::length).orElse(0);
    }

    /** Everything else only happens in the player's own game. */
    private void happens(FallTimeline.Cue cue) {
        if (!(cue instanceof FallTimeline.Cue.Speaks speaks)) return;
        DryWell.friendliest(player).ifPresent(spirit -> Speech.sayAnyway(player, spirit, speaks.line(), RandomGenerator.getDefault()));
    }

    private void next(Phase phase) {
        this.phase = phase;
        ticks = 0;
    }

    private void move(TeleportTransition transition) {
        moves = true;
        player.teleport(transition);
        moves = false;
        place = transition.position();
        player.resetFallDistance();
    }

    /** Whatever pulls or pushes, they stay where they are. */
    private void hold() {
        player.resetFallDistance();
        if (kind != Kind.HOME && player.position().distanceToSqr(place) > 1) player.connection.teleport(place.x, place.y, place.z, player.getYRot(), player.getXRot());
    }

    // Meanwhile, nothing can happen to them, and they can't do anything

    private static <E extends ICancellableEvent> void prevent(E event, Entity entity) {
        if (isHelpless(entity)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDamage(LivingIncomingDamageEvent event) {
        if (!event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) prevent(event, event.getEntity());
    }

    @SubscribeEvent
    static void onKnockBack(LivingKnockBackEvent event) {
        prevent(event, event.getEntity());
    }

    @SubscribeEvent
    static void onMount(EntityMountEvent event) {
        if (event.isMounting()) prevent(event, event.getEntityMounting());
    }

    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        prevent(event, event.getEntity());
    }

    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        prevent(event, event.getEntity());
    }

    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        prevent(event, event.getEntity());
    }

    @SubscribeEvent
    static void onHitBlock(PlayerInteractEvent.LeftClickBlock event) {
        prevent(event, event.getEntity());
    }

    @SubscribeEvent
    static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        prevent(event, event.getEntity());
    }

    @SubscribeEvent
    static void onStartUsing(LivingEntityUseItemEvent.Start event) {
        prevent(event, event.getEntity());
    }

    /** By then, it has already left their hands. */
    @SubscribeEvent
    static void onToss(ItemTossEvent event) {
        if (!isHelpless(event.getPlayer())) return;
        event.setCanceled(true);
        event.getPlayer().getInventory().placeItemBackInInventory(event.getEntity().getItem(), Prediction.SERVER_ONLY);
    }

    @SubscribeEvent
    static void onPickUp(ItemEntityPickupEvent.Pre event) {
        if (isHelpless(event.getPlayer())) event.setCanPickup(TriState.FALSE);
    }

    /** Such as a pearl that somebody has thrown just before they went down. */
    @SubscribeEvent
    static void onTeleport(EntityTeleportEvent event) {
        prevent(event, event.getEntity());
    }

    @SubscribeEvent
    static void onDimension(EntityTravelToDimensionEvent event) {
        if (of(event.getEntity()).filter(falling -> !falling.moves).isPresent()) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) stop(player);
    }
}

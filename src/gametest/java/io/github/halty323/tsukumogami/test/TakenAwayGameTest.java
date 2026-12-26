package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.KakuriyoGameTest.atDusk;

import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import io.github.halty323.tsukumogami.game.book.Steps;
import io.github.halty323.tsukumogami.game.kakuriyo.HoodedOne;
import io.github.halty323.tsukumogami.game.kakuriyo.Kakuriyo;
import io.github.halty323.tsukumogami.game.kakuriyo.TakenAway;
import io.github.halty323.tsukumogami.game.kakuriyo.Visits;
import io.github.halty323.tsukumogami.test.KakuriyoGameTest.Trip;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Util;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.ClockAdjustment;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;

/** One night, somebody doesn't wake up in their bed. */
final class TakenAwayGameTest {
    private static final int SECOND = 20;
    private static final int UNTIL_ASLEEP = 101;
    /** It's dark for a moment, on both ways. */
    private static final int DARK = SECOND;
    private static final int IN_THE_ROOM = 8 * SECOND;
    private static final double BESIDE_BED = 3;
    /** Milliseconds */
    private static final long LONGEST_LOADING = 10_000;

    private TakenAwayGameTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("kakuriyo_taken_only_once", everyNight(TakenAwayGameTest::onlyOnce));
        tests.put("kakuriyo_taken_never_before_a_farm", everyNight(TakenAwayGameTest::neverBeforeAFarm));
        tests.put("kakuriyo_taken_returns_beside_the_bed", everyNight(TakenAwayGameTest::returnsBesideTheBed));
        tests.put("kakuriyo_taken_logout_is_safe", everyNight(TakenAwayGameTest::logoutIsSafe));
        tests.put("kakuriyo_taken_full_inventory_still_gets_the_coin", everyNight(TakenAwayGameTest::fullInventoryStillGetsTheCoin));
    }

    /** It happens as soon as it can. */
    private static Consumer<GameTestHelper> everyNight(Consumer<Trip> test) {
        return atDusk(trip -> {
            int nights = ServerConfig.nightsUntilTaken();
            ServerConfig.takenAwaySetting().set(1);
            try {
                test.accept(trip);
            } finally {
                ServerConfig.takenAwaySetting().set(nights);
            }
        });
    }

    private static void sleepThroughTheNight(Trip trip) {
        trip.helper.assertTrue(trip.player.startSleeping(trip.bed), "The player can't sleep");
        Consumer<CanContinueSleepingEvent> sleepOn = event -> event.setContinueSleeping(true);
        NeoForge.EVENT_BUS.addListener(CanContinueSleepingEvent.class, sleepOn);
        try {
            trip.tick(UNTIL_ASLEEP);
        } finally {
            NeoForge.EVENT_BUS.unregister(sleepOn);
        }
        NeoForge.EVENT_BUS.post(new SleepFinishedTimeEvent(trip.level, new ClockAdjustment.Marker(ClockTimeMarkers.WAKE_UP_FROM_SLEEP)));
        trip.player.stopSleepInBed(true, false);
        trip.tick(DARK);
    }

    private static void hasBeenToAFarm(Trip trip) {
        LivingBook.arrive(trip.player);
        Steps.did(trip.player, Step.FARM);
    }

    private static int coins(Trip trip) {
        return trip.player.getInventory().countItem(ModItems.MON.get());
    }

    private static void assertInTheRoom(Trip trip) {
        trip.helper.assertTrue(Kakuriyo.isIn(trip.player), "The player isn't in Kakuriyo");
        trip.helper.assertValueEqual(trip.visits().state(), Visits.State.TAKEN, "where they are");
        trip.helper.assertFalse(trip.player.level().getBlockState(trip.player.blockPosition().below()).isAir(), "There's no floor");
        trip.helper.assertValueEqual(hooded(trip), 1, "people in the room");
        trip.helper.assertValueEqual(coins(trip), 0, "coins");
    }

    private static int hooded(Trip trip) {
        return peopleInTheRoom(trip).size();
    }

    /** Nobody can be found in a place that isn't loaded completely, and the tests don't give the server time for that. */
    private static List<HoodedOne> peopleInTheRoom(Trip trip) {
        var room = trip.player.level();
        long latest = Util.getMillis() + LONGEST_LOADING;
        room.getServer().managedBlock(() -> room.isPositionEntityTicking(trip.player.blockPosition()) || Util.getMillis() > latest);
        return room.getEntitiesOfClass(HoodedOne.class, new AABB(trip.player.blockPosition()).inflate(12));
    }

    private static void onlyOnce(Trip trip) {
        hasBeenToAFarm(trip);
        sleepThroughTheNight(trip);
        assertInTheRoom(trip);
        trip.tick(IN_THE_ROOM + 2 * DARK);
        trip.assertHome(trip.bed, BESIDE_BED);
        trip.helper.assertFalse(trip.visits().hasBeenThere(), "The way down isn't the first one anymore");
        sleepThroughTheNight(trip);
        trip.assertHome(trip.bed, BESIDE_BED);
        trip.helper.assertValueEqual(coins(trip), 1, "coins");
    }

    private static void neverBeforeAFarm(Trip trip) {
        sleepThroughTheNight(trip);
        trip.assertHome(trip.bed, BESIDE_BED);
        // Whoever knows the city can't be scared like that anymore.
        hasBeenToAFarm(trip);
        trip.hasBeenThere();
        sleepThroughTheNight(trip);
        trip.assertHome(trip.bed, BESIDE_BED);
        trip.helper.assertValueEqual(coins(trip), 0, "coins");
    }

    private static void returnsBesideTheBed(Trip trip) {
        // Their bed is somewhere else than the one they slept in.
        trip.sleepIn(trip.well);
        hasBeenToAFarm(trip);
        sleepThroughTheNight(trip);
        assertInTheRoom(trip);
        trip.tick(2 * SECOND);
        assertInTheRoom(trip);
        // Two steps closer
        var somebody = peopleInTheRoom(trip).getFirst();
        trip.player.setPos(somebody.position().add(trip.player.position().subtract(somebody.position()).normalize().scale(1.8)));
        trip.tick(1);
        trip.helper.assertFalse(TakenAway.isRunning(trip.player), "It goes on, though the player is too close");
        trip.tick(2 * DARK);
        trip.assertHome(trip.bed, BESIDE_BED);
        trip.helper.assertTrue(somebody.isRemoved(), "Somebody still sits in the room");
        trip.helper.assertValueEqual(coins(trip), 1, "coins");
    }

    private static void logoutIsSafe(Trip trip) {
        trip.sleepIn(trip.bed);
        hasBeenToAFarm(trip);
        sleepThroughTheNight(trip);
        assertInTheRoom(trip);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(trip.player));
        trip.helper.assertValueEqual(hooded(trip), 0, "people in the empty room");
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(trip.player));
        trip.tick(2 * DARK);
        trip.assertHome(trip.bed, BESIDE_BED);
        trip.helper.assertValueEqual(coins(trip), 1, "coins");
    }

    private static void fullInventoryStillGetsTheCoin(Trip trip) {
        hasBeenToAFarm(trip);
        var inventory = trip.player.getInventory();
        for (int slot = 1; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).isEmpty()) inventory.setItem(slot, new ItemStack(Items.WOODEN_SWORD));
        }
        sleepThroughTheNight(trip);
        assertInTheRoom(trip);
        trip.tick(IN_THE_ROOM + 2 * DARK);
        trip.assertHome(trip.bed, BESIDE_BED);
        var onThePillow = trip.level.getEntitiesOfClass(ItemEntity.class, new AABB(trip.bed).inflate(0.5));
        trip.helper.assertValueEqual(onThePillow.stream().filter(one -> one.getItem().is(ModItems.MON.get())).count(), 1L, "coins on the pillow");
    }
}

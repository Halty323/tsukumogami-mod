package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.kakuriyo.DryWell;
import io.github.halty323.tsukumogami.game.kakuriyo.Falling;
import io.github.halty323.tsukumogami.game.kakuriyo.Kakuriyo;
import io.github.halty323.tsukumogami.game.kakuriyo.Visits;
import io.github.halty323.tsukumogami.game.net.FallNews;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The way down, and home again. What it looks like is tested in {@code FallTimelineTest}. Minecraft's test world has no dimensions from data packs,
 * so {@code flat_all_dimensions.json} brings this one along.
 */
final class KakuriyoGameTest {
    private static final int SECOND = 20;
    private static final long NOON = 6_000;
    private static final long DUSK = 13_000;
    /** Longer than any way but the first. */
    private static final int LONG_ENOUGH = 15 * SECOND;

    private KakuriyoGameTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("kakuriyo_well_needs_a_devoted_spirit", atDusk(KakuriyoGameTest::wellNeedsADevotedSpirit));
        tests.put("kakuriyo_sleeping_spirit_does_not_count", atDusk(KakuriyoGameTest::sleepingSpiritDoesNotCount));
        tests.put("kakuriyo_nothing_is_lost", atDusk(KakuriyoGameTest::nothingIsLost));
        tests.put("kakuriyo_death_leads_to_bed", atDusk(KakuriyoGameTest::deathLeadsToBed));
        tests.put("kakuriyo_kill_command_leads_to_bed", atDusk(KakuriyoGameTest::killCommandLeadsToBed));
        tests.put("kakuriyo_home_without_the_well", atDusk(KakuriyoGameTest::homeWithoutTheWell));
        tests.put("kakuriyo_home_without_bed", atDusk(KakuriyoGameTest::homeWithoutBed));
        tests.put("kakuriyo_joining_while_falling_lands", atDusk(KakuriyoGameTest::joiningWhileFallingLands));
        tests.put("kakuriyo_riding_stays_behind", atDusk(KakuriyoGameTest::ridingStaysBehind));
        tests.put("kakuriyo_disabled_is_only_a_hole", atDusk(KakuriyoGameTest::disabledIsOnlyAHole));
        tests.put("kakuriyo_first_fall_is_long_later_ones_short", atDusk(KakuriyoGameTest::firstFallIsLongLaterOnesShort));
        tests.put("kakuriyo_nothing_can_be_used_while_falling", atDusk(KakuriyoGameTest::nothingCanBeUsedWhileFalling));
        tests.put("kakuriyo_skip_only_for_those_who_know", atDusk(KakuriyoGameTest::skipOnlyForThoseWhoKnow));
        tests.put("kakuriyo_two_players_do_not_meet_in_the_dark", atDusk(KakuriyoGameTest::twoPlayersDoNotMeetInTheDark));
        tests.put("kakuriyo_friends_stand_next_to_each_other", atDusk(KakuriyoGameTest::friendsStandNextToEachOther));
    }

    /** A player at a well far above the ground, with a pickaxe that trusts them. */
    static final class Trip {
        final GameTestHelper helper;
        final ServerPlayer player;
        final ServerLevel level;
        /** The ground around the well, and its middle. */
        final BlockPos well;
        final BlockPos bed;
        private final ItemStack pickaxe = Stage.talented(BodyType.PICKAXE, SpiritKind.LANTERN, Stage.HAPPY);

        Trip(GameTestHelper helper, ServerPlayer player) {
            this.helper = helper;
            this.player = player;
            level = helper.getLevel();
            well = helper.absolutePos(new BlockPos(0, 60, 0));
            bed = well.offset(0, 20, 0);
            Stage.loadAround(level, well);
            build();
            player.setPos(Vec3.atBottomCenterOf(well).add(3, 0, 0));
            player.getInventory().setItem(0, pickaxe);
            player.setData(ModAttachments.MISCHIEF, new MischiefState(90_000, 90_000, 90_000, 90_000));
        }

        private void build() {
            for (var pos : BlockPos.betweenClosed(well.offset(-6, -1, -6), well.offset(6, -1, 6))) set(pos, Blocks.STONE);
            for (var pos : BlockPos.betweenClosed(well.offset(-1, -1, -1), well.offset(0, -1, 0))) set(pos, Blocks.AIR);
            for (var pos : BlockPos.betweenClosed(bed.offset(-3, -1, -3), bed.offset(3, -1, 3))) set(pos, Blocks.STONE);
            set(bed, Blocks.BED.red());
        }

        void set(BlockPos pos, Block block) {
            level.setBlock(pos, block.defaultBlockState(), 2 | 16 | 32);
        }

        void clear() {
            for (var pos : BlockPos.betweenClosed(well.offset(-8, -3, -8), bed.offset(8, 6, 8))) set(pos, Blocks.AIR);
            level.getEntitiesOfClass(Entity.class, new AABB(well).inflate(30), one -> one != player).forEach(Entity::discard);
        }

        void time(long time) {
            level.clockManager().setTotalTicks(level.dimensionType().defaultClock().orElseThrow(), time);
            level.environmentAttributes().invalidateTickCache();
        }

        void mood(int mood) {
            SpiritItems.update(pickaxe, spirit -> spirit.withMood(mood));
        }

        void sleepIn(BlockPos bed) {
            player.setRespawnPosition(new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(level.dimension(), bed, 0, 0), false), false);
        }

        void hasBeenThere() {
            player.setData(ModAttachments.KAKURIYO, new Visits(1, Optional.empty(), false, Visits.State.ELSEWHERE));
        }

        Visits visits() {
            return player.getData(ModAttachments.KAKURIYO);
        }

        boolean goDown() {
            return DryWell.goDown(player, well);
        }

        void tick(int ticks) {
            for (int i = 0; i < ticks; i++) {
                ((ServerLevelData) level.getLevelData()).setGameTime(level.getGameTime() + 1);
                player.doTick();
                // Otherwise the answer of the player's game is missing, and nothing can hurt them.
                player.hasChangedDimension();
            }
        }

        /** On the square, without seeing the way. */
        void stand() {
            hasBeenThere();
            helper.assertTrue(goDown(), "The well is only a hole");
            tick(LONG_ENOUGH);
            helper.assertValueEqual(visits().state(), Visits.State.THERE, "where they are after the way down");
            helper.assertTrue(Kakuriyo.isIn(player), "The player isn't in Kakuriyo");
        }

        void assertHome(BlockPos place, double distance) {
            helper.assertFalse(Falling.isRunning(player), "The way never ends");
            helper.assertValueEqual(player.level().dimension(), Level.OVERWORLD, "dimension");
            helper.assertValueEqual(visits().state(), Visits.State.ELSEWHERE, "where they are at home");
            double away = player.position().distanceTo(Vec3.atBottomCenterOf(place));
            helper.assertTrue(away <= distance, "The player is " + away + " blocks away");
        }
    }

    static Consumer<GameTestHelper> atDusk(Consumer<Trip> test) {
        return withPlayer((helper, player) -> {
            var level = helper.getLevel();
            long gameTime = level.getGameTime();
            long before = level.getDefaultClockTime();
            player.connection.markClientLoaded();
            player.setInvulnerableTime(0);
            var trip = new Trip(helper, player);
            try {
                trip.time(DUSK);
                test.accept(trip);
            } finally {
                trip.clear();
                trip.time(before);
                ((ServerLevelData) level.getLevelData()).setGameTime(gameTime);
            }
        });
    }

    private static void wellNeedsADevotedSpirit(Trip trip) {
        trip.mood(60);
        trip.helper.assertFalse(trip.goDown(), "A happy spirit is enough");
        trip.mood(61);
        trip.time(NOON);
        trip.helper.assertFalse(trip.goDown(), "It works at noon");
        trip.time(DUSK);
        trip.helper.assertTrue(trip.goDown(), "It's still a hole with a devoted spirit");
        trip.helper.assertTrue(Falling.isRunning(trip.player), "The player doesn't fall");
        trip.player.getInventory().clearContent();
        trip.tick(1);
        trip.helper.assertTrue(Falling.isRunning(trip.player), "Losing the spirit on the way stops the fall");
    }

    private static void sleepingSpiritDoesNotCount(Trip trip) {
        trip.pickaxe.set(ModComponents.ASLEEP.get(), Unit.INSTANCE);
        trip.helper.assertFalse(trip.goDown(), "A sleeping spirit opens the door");
    }

    private static void nothingIsLost(Trip trip) {
        var player = trip.player;
        player.getInventory().setItem(5, new ItemStack(Items.DIAMOND, 7));
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        player.giveExperienceLevels(12);
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, 10_000));
        var before = things(player);
        trip.stand();
        trip.helper.assertTrue(Kakuriyo.goHome(player), "There's no way home");
        trip.tick(LONG_ENOUGH);
        trip.assertHome(trip.well, 5);
        trip.helper.assertTrue(ItemStack.listMatches(before, things(player)), "Things are lost: " + things(player));
        trip.helper.assertValueEqual(player.experienceLevel, 12, "levels");
        trip.helper.assertTrue(player.hasEffect(MobEffects.SPEED), "The effect is gone");
        trip.helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health");
        trip.helper.assertValueEqual(trip.visits().count(), 2, "visits");
    }

    private static List<ItemStack> things(ServerPlayer player) {
        return player.getInventory().getNonEquipmentItems().stream().skip(1).map(ItemStack::copy).toList();
    }

    private static void deathLeadsToBed(Trip trip) {
        trip.sleepIn(trip.bed);
        trip.stand();
        var player = trip.player;
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 10_000));
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, 10_000));
        player.hurtServer(player.level(), player.damageSources().fall(), 1_000);
        trip.tick(LONG_ENOUGH);
        trip.assertHome(trip.bed, 3);
        trip.helper.assertTrue(player.isAlive(), "The player is dead");
        trip.helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health");
        trip.helper.assertTrue(player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), "The totem is used up");
        trip.helper.assertFalse(player.hasEffect(MobEffects.POISON), "The poison is still there");
        trip.helper.assertTrue(player.hasEffect(MobEffects.SPEED), "The good effect is gone");
        trip.helper.assertFalse(player.getInventory().getItem(0).isEmpty(), "The pickaxe is gone");
    }

    private static void killCommandLeadsToBed(Trip trip) {
        trip.sleepIn(trip.bed);
        trip.stand();
        trip.player.kill(trip.player.level());
        trip.tick(LONG_ENOUGH);
        trip.assertHome(trip.bed, 3);
        trip.helper.assertTrue(trip.player.isAlive(), "The player is dead");
        // In the middle of the way down, too.
        trip.goDown();
        trip.tick(3 * SECOND);
        trip.helper.assertValueEqual(trip.visits().state(), Visits.State.FALLING, "where they are on the way");
        trip.player.kill(trip.player.level());
        trip.tick(LONG_ENOUGH);
        trip.assertHome(trip.bed, 3);
    }

    private static void homeWithoutTheWell(Trip trip) {
        trip.stand();
        for (var pos : BlockPos.betweenClosed(trip.well.offset(-6, -1, -6), trip.well.offset(6, -1, 6))) trip.set(pos, Blocks.AIR);
        trip.set(trip.well.offset(9, -2, 0), Blocks.STONE);
        Kakuriyo.goHome(trip.player);
        trip.tick(LONG_ENOUGH);
        trip.assertHome(trip.well.offset(9, -1, 0), 1);
        trip.set(trip.well.offset(9, -2, 0), Blocks.AIR);
        // Nothing is left there at all.
        trip.sleepIn(trip.bed);
        trip.stand();
        Kakuriyo.goHome(trip.player);
        trip.tick(LONG_ENOUGH);
        trip.assertHome(trip.bed, 3);
    }

    private static void homeWithoutBed(Trip trip) {
        trip.hasBeenThere();
        Kakuriyo.enter(trip.player, Optional.empty());
        trip.tick(LONG_ENOUGH);
        trip.helper.assertTrue(Kakuriyo.isIn(trip.player), "The player isn't in Kakuriyo");
        Kakuriyo.goHome(trip.player);
        trip.tick(LONG_ENOUGH);
        trip.assertHome(trip.level.getRespawnData().pos(), 40);
    }

    private static void joiningWhileFallingLands(Trip trip) {
        trip.goDown();
        trip.tick(5 * SECOND);
        trip.helper.assertValueEqual(trip.visits().state(), Visits.State.FALLING, "where they are on the way");
        var block = trip.player.blockPosition().below();
        var kakuriyo = trip.player.level();
        trip.helper.assertTrue(kakuriyo.getBlockState(block).is(Blocks.BARRIER), "The player stands on nothing");
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(trip.player));
        trip.helper.assertTrue(kakuriyo.getBlockState(block).isAir(), "Something is left in the sky");
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(trip.player));
        trip.helper.assertFalse(Falling.isRunning(trip.player), "The player still falls");
        trip.helper.assertValueEqual(trip.visits().state(), Visits.State.THERE, "where they are after joining");
        trip.helper.assertTrue(trip.player.getY() < 70, "The player is still up in the sky");
        trip.helper.assertFalse(kakuriyo.getBlockState(trip.player.blockPosition().below()).isAir(), "There's no ground");
    }

    private static void ridingStaysBehind(Trip trip) {
        var horse = EntityTypes.HORSE.spawn(trip.level, trip.well.offset(3, 0, 0), EntitySpawnReason.COMMAND);
        trip.helper.assertTrue(trip.player.startRiding(horse, true, false), "The player can't ride");
        var cow = EntityTypes.COW.spawn(trip.level, trip.well.offset(3, 0, 1), EntitySpawnReason.COMMAND);
        cow.setLeashedTo(trip.player, true);
        trip.stand();
        trip.helper.assertFalse(trip.player.isPassenger(), "The player still rides");
        trip.helper.assertTrue(horse.isAlive() && horse.level() == trip.level, "The horse is gone");
        trip.helper.assertTrue(cow.isAlive() && !cow.isLeashed(), "The cow is gone or still on the lead");
        trip.helper.assertValueEqual(trip.player.getInventory().countItem(Items.LEAD), 1, "leads");
    }

    private static void disabledIsOnlyAHole(Trip trip) {
        ServerConfig.kakuriyoSwitch().set(false);
        try {
            trip.helper.assertFalse(trip.goDown(), "It's more than a hole");
        } finally {
            ServerConfig.kakuriyoSwitch().set(true);
        }
        // Those who are there already still come home.
        trip.stand();
        ServerConfig.kakuriyoSwitch().set(false);
        try {
            trip.helper.assertTrue(Kakuriyo.goHome(trip.player), "Nobody gets out anymore");
        } finally {
            ServerConfig.kakuriyoSwitch().set(true);
        }
    }

    private static void firstFallIsLongLaterOnesShort(Trip trip) {
        int first = ServerConfig.firstFallSeconds() * SECOND;
        trip.goDown();
        trip.tick(first);
        trip.helper.assertTrue(Falling.isRunning(trip.player), "The first way down is too short");
        trip.tick(SECOND);
        trip.helper.assertValueEqual(trip.visits().state(), Visits.State.THERE, "where they are after the first way down");
        Kakuriyo.goHome(trip.player);
        trip.tick(LONG_ENOUGH);
        trip.helper.assertTrue(trip.goDown(), "Those who have been there can't go again");
        trip.tick(10 * SECOND);
        trip.helper.assertTrue(Falling.isRunning(trip.player), "The later way down is too short");
        trip.tick(SECOND);
        trip.helper.assertFalse(Falling.isRunning(trip.player), "The later way down is too long");
    }

    private static void nothingCanBeUsedWhileFalling(Trip trip) {
        var player = trip.player;
        trip.goDown();
        trip.tick(3 * SECOND);
        var place = player.position();
        var pearls = new ItemStack(Items.ENDER_PEARL, 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, pearls);
        player.gameMode.useItem(player, player.level(), pearls, InteractionHand.MAIN_HAND);
        player.drop(true);
        trip.helper.assertValueEqual(player.getInventory().countItem(Items.ENDER_PEARL), 4, "pearls");
        var wood = player.blockPosition().below();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS));
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(wood), Direction.EAST, wood, false));
        trip.helper.assertTrue(player.level().getBlockState(wood.east()).isAir(), "The player builds in the dark");
        var jump = new EntityTeleportEvent.ItemConsumption(player, new ItemStack(Items.CHORUS_FRUIT), place.x + 4, place.y, place.z);
        trip.helper.assertTrue(NeoForge.EVENT_BUS.post(jump).isCanceled(), "A fruit from before ends the fall");
        player.hurtServer(player.level(), player.damageSources().generic(), 5);
        player.push(3, 1, 3);
        trip.tick(SECOND);
        trip.helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health");
        trip.helper.assertTrue(player.position().distanceTo(place) < 1.1, "The player is somewhere else: " + player.position());
        trip.helper.assertTrue(Falling.isRunning(player), "Something has stopped the fall");
    }

    private static void skipOnlyForThoseWhoKnow(Trip trip) {
        var seen = new FallNews(FallNews.What.SEEN);
        trip.goDown();
        trip.tick(3 * SECOND);
        Falling.hear(trip.player, seen);
        trip.tick(SECOND);
        trip.helper.assertTrue(Falling.isRunning(trip.player), "The first way down can be skipped");
        Falling.hear(trip.player, seen);
        trip.tick(ServerConfig.firstFallSeconds() * SECOND);
        Kakuriyo.goHome(trip.player);
        trip.tick(LONG_ENOUGH);
        trip.goDown();
        trip.tick(3 * SECOND);
        Falling.hear(trip.player, seen);
        trip.tick(2);
        trip.helper.assertValueEqual(trip.visits().state(), Visits.State.THERE, "where they are after skipping it");
    }

    @SuppressWarnings("removal")
    private static void friendsStandNextToEachOther(Trip trip) {
        var friend = trip.helper.makeMockServerPlayerInLevel();
        try {
            var kakuriyo = trip.level.getServer().getLevel(Kakuriyo.LEVEL);
            var there = Vec3.atBottomCenterOf(Kakuriyo.LANDING);
            friend.teleportTo(kakuriyo, there.x, there.y, there.z, Set.of(), 0, 0, false);
            trip.stand();
            double apart = trip.player.position().distanceTo(friend.position());
            trip.helper.assertTrue(apart > 1 && apart < 5, "They stand " + apart + " blocks apart");
        } finally {
            trip.level.getServer().getPlayerList().remove(friend);
        }
    }

    private static void twoPlayersDoNotMeetInTheDark(Trip trip) {
        var other = trip.helper.makeMockServerPlayerInLevel();
        try {
            trip.goDown();
            Kakuriyo.enter(other, Optional.empty());
            trip.tick(3 * SECOND);
            for (int i = 0; i < 3 * SECOND; i++) other.doTick();
            trip.helper.assertTrue(Falling.isRunning(trip.player) && Falling.isRunning(other), "Not both of them fall");
            double apart = trip.player.position().distanceTo(other.position());
            trip.helper.assertTrue(apart > 30, "They are " + apart + " blocks apart");
            trip.tick(ServerConfig.firstFallSeconds() * SECOND);
            trip.helper.assertValueEqual(trip.visits().state(), Visits.State.THERE, "where the first one is");
            trip.helper.assertTrue(Falling.isRunning(other), "One of them ends the other one's fall");
        } finally {
            trip.level.getServer().getPlayerList().remove(other);
        }
    }
}

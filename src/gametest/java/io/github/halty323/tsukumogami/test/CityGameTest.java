package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.KakuriyoGameTest.atDusk;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Streets;
import io.github.halty323.tsukumogami.game.kakuriyo.City;
import io.github.halty323.tsukumogami.game.kakuriyo.CityBlocks;
import io.github.halty323.tsukumogami.game.kakuriyo.CityMap;
import io.github.halty323.tsukumogami.game.kakuriyo.CitySeat;
import io.github.halty323.tsukumogami.game.kakuriyo.Dish;
import io.github.halty323.tsukumogami.game.kakuriyo.Falling;
import io.github.halty323.tsukumogami.game.kakuriyo.Kakuriyo;
import io.github.halty323.tsukumogami.test.KakuriyoGameTest.Trip;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** The square in Kakuriyo, the food on it and the streets around it. */
final class CityGameTest {
    private static final int SECOND = 20;
    private static final int GROUND = 63;
    /** The square, without the houses around it. */
    private static final BoundingBox SQUARE = new BoundingBox(-43, GROUND + 1, -28, 43, GROUND + 1, 53);
    private static final int MOST_BLOCKS_PER_SIDE = 48;
    /** They see at most as far into the fog when they change places. */
    private static final int FOG = 9;

    private CityGameTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("kakuriyo_every_part_loads", inTheCity(CityGameTest::everyPartLoads));
        tests.put("kakuriyo_return_well_is_in_sight", inTheCity(CityGameTest::returnWellIsInSight));
        tests.put("kakuriyo_return_well_leads_home", atDusk(CityGameTest::returnWellLeadsHome));
        tests.put("kakuriyo_nothing_spawns", CityGameTest::nothingSpawns);
        tests.put("kakuriyo_blocks_stay", atDusk(CityGameTest::blocksStay));
        tests.put("kakuriyo_streets_look_alike", inTheCity(CityGameTest::streetsLookAlike));
        tests.put("kakuriyo_streets_lead_back", atDusk(CityGameTest::streetsLeadBack));
        tests.put("kakuriyo_nobody_gets_behind_the_houses", atDusk(CityGameTest::nobodyGetsBehindTheHouses));
        tests.put("kakuriyo_food_comes_back", atDusk(CityGameTest::foodComesBack));
        tests.put("kakuriyo_benches_are_for_sitting", atDusk(CityGameTest::benchesAreForSitting));
        tests.put("kakuriyo_city_is_built_once", inTheCity(CityGameTest::cityIsBuiltOnce));
    }

    private interface CityTest {
        void run(GameTestHelper helper, ServerLevel city);
    }

    private static Consumer<GameTestHelper> inTheCity(CityTest test) {
        return helper -> {
            test.run(helper, builtCity(helper));
            helper.succeed();
        };
    }

    private static ServerLevel builtCity(GameTestHelper helper) {
        var city = helper.getLevel().getServer().getLevel(Kakuriyo.LEVEL);
        City.finish(city);
        return city;
    }

    private static void everyPartLoads(GameTestHelper helper, ServerLevel city) {
        var parts = City.map(city).parts();
        var names = parts.stream().map(part -> part.part().getPath()).collect(Collectors.toSet());
        var expected = Stream.of(Stream.of("gate", "wall", "roofs", "square", "return_well", "taken_room"), IntStream.rangeClosed(1, 6).mapToObj(i -> "stall_" + i),
                IntStream.rangeClosed(1, 3).mapToObj(i -> "street_houses_" + i)).flatMap(one -> one).map(name -> "city/" + name).toList();
        helper.assertTrue(names.containsAll(expected), "Some parts aren't in the city: " + names);
        var rooms = IntStream.rangeClosed(1, 4).mapToObj(i -> Tsukumogami.id("city/room_" + i));
        Stream.concat(parts.stream().map(CityMap.Part::part), rooms).distinct().forEach(name -> {
            var template = city.getServer().getStructureTemplateManager().get(name);
            helper.assertTrue(template.isPresent(), "There is no structure file for " + name);
            var size = template.orElseThrow().getSize();
            helper.assertTrue(Math.max(size.getY(), Math.max(size.getX(), size.getZ())) <= MOST_BLOCKS_PER_SIDE, name + " is too large for a structure block: " + size);
        });
        helper.assertTrue(City.map(city).version() > 0, "The city has no version");
    }

    /** Players who have just landed see its lanterns without looking around. */
    private static void returnWellIsInSight(GameTestHelper helper, ServerLevel city) {
        var eyes = Vec3.atBottomCenterOf(Kakuriyo.LANDING).add(0, 1.62, 0);
        var shaft = City.map(city).wayHome().orElseThrow();
        var well = new Vec3(shaft.getCenter().getX(), GROUND + 1, shaft.getCenter().getZ());
        double away = well.distanceTo(eyes);
        helper.assertTrue(away > 20 && away < 35, "The well is " + away + " blocks away");
        var toGate = new Vec3(0, 0, -1);
        helper.assertTrue(Math.toDegrees(Math.acos(well.subtract(eyes).multiply(1, 0, 1).normalize().dot(toGate))) < 45, "The well is beside the picture");
        var lanterns = BlockPos.betweenClosedStream(shaft.inflatedBy(4).moved(0, GROUND + 2 - shaft.minY(), 0)).map(BlockPos::immutable)
                .filter(pos -> city.getBlockState(pos).is(CityBlocks.PAPER_LANTERN.get())).toList();
        helper.assertTrue(lanterns.size() >= 2, "The well has " + lanterns.size() + " lanterns");
        for (var lantern : lanterns) {
            var hit = city.clip(new ClipContext(eyes, Vec3.atCenterOf(lantern), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
            helper.assertTrue(hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(lantern), "Something hides the lantern: " + city.getBlockState(hit.getBlockPos()));
        }
    }

    private static void returnWellLeadsHome(Trip trip) {
        trip.stand();
        var shaft = City.map((ServerLevel) trip.player.level()).wayHome().orElseThrow();
        trip.player.teleportTo(shaft.getCenter().getX(), shaft.maxY() + 0.5, shaft.getCenter().getZ());
        trip.tick(20 * SECOND);
        trip.assertHome(trip.well, 5);
    }

    /** The light needs a few ticks after building. */
    private static void nothingSpawns(GameTestHelper helper) {
        var city = builtCity(helper);
        helper.succeedWhen(() -> {
            var monsters = city.environmentAttributes().getValue(EnvironmentAttributes.NATURAL_MOB_SPAWNS, Kakuriyo.LANDING).getMobsToSpawn(MobCategory.MONSTER);
            helper.assertTrue(monsters.isEmpty(), "Monsters live in Kakuriyo");
            var dark = BlockPos.betweenClosedStream(SQUARE).filter(pos -> city.getBlockState(pos).isAir() && city.getBrightness(LightLayer.BLOCK, pos) == 0)
                    .map(BlockPos::immutable).toList();
            helper.assertTrue(dark.isEmpty(), dark.size() + " places on the square have no light, such as " + dark.stream().limit(5).toList());
        });
    }

    private static void blocksStay(Trip trip) {
        trip.stand();
        var city = (ServerLevel) trip.player.level();
        var ground = Kakuriyo.LANDING.below();
        var before = city.getBlockState(ground);
        trip.player.gameMode.destroyBlock(ground);
        trip.helper.assertValueEqual(city.getBlockState(ground), before, "ground after breaking it");
        trip.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 8));
        use(trip, ground, Direction.UP);
        trip.helper.assertTrue(city.getBlockState(ground.above()).isAir(), "A block can be placed");
        city.explode(null, 0, GROUND + 1, 0, 4, Level.ExplosionInteraction.TNT);
        trip.helper.assertValueEqual(city.getBlockState(ground), before, "ground after an explosion");
    }

    private static void use(Trip trip, BlockPos pos, Direction side) {
        var hand = InteractionHand.MAIN_HAND;
        trip.player.gameMode.useItemOn(trip.player, trip.player.level(), trip.player.getItemInHand(hand), hand, new BlockHitResult(Vec3.atCenterOf(pos), side, pos, false));
    }

    /** What is around somebody before and after they change places. */
    private static void streetsLookAlike(GameTestHelper helper, ServerLevel city) {
        for (var end : List.of(new Vec3(76.01, 65, 10.5), new Vec3(-75.01, 65, 10.5), new Vec3(0.5, 65, 102.01))) {
            var step = Streets.at(end.x, end.z).orElseThrow(() -> helper.assertionException("Nothing happens at " + end));
            var different = new ArrayList<BlockPos>();
            for (var pos : BlockPos.betweenClosed(BlockPos.containing(end).offset(-FOG, -3, -FOG), BlockPos.containing(end).offset(FOG, 12, FOG))) {
                var middle = Vec3.atCenterOf(pos).subtract(end);
                var there = end.add(step.x(), 0, step.z()).add(step.turns() ? -middle.x : middle.x, middle.y, step.turns() ? -middle.z : middle.z);
                var state = city.getBlockState(pos);
                var other = city.getBlockState(BlockPos.containing(there));
                if (!other.equals(step.turns() ? state.rotate(Rotation.CLOCKWISE_180) : state)) different.add(pos.immutable());
            }
            helper.assertTrue(different.isEmpty(), different.size() + " blocks are different at " + end + ", such as " + different.stream().limit(3).toList());
        }
    }

    private static void streetsLeadBack(Trip trip) {
        trip.stand();
        for (var direction : List.of(Direction.EAST, Direction.WEST, Direction.SOUTH)) {
            var forward = Vec3.atLowerCornerOf(direction.getUnitVec3i());
            var player = trip.player;
            player.teleportTo(player.level(), 0.5 + 40 * forward.x, GROUND + 1, 10.5 + 40 * forward.z, Set.of(), direction.toYRot(), 0, false);
            double walked = 0;
            boolean changed = false;
            float yaw = player.getYRot();
            while (walked++ < 130) {
                var before = player.position();
                player.setPos(before.add(Vec3.directionFromRotation(0, player.getYRot())));
                trip.tick(1);
                changed |= player.position().distanceTo(before) > 3 || Math.abs(Mth.wrapDegrees(player.getYRot() - yaw)) > 90;
                trip.helper.assertFalse(Falling.isRunning(player), "They fell out of the city at " + player.position());
                if (Math.hypot(player.getX() - 0.5, player.getZ() - 10.5) < 38) break;
            }
            trip.helper.assertTrue(changed, "The street to the " + direction + " goes on forever");
            trip.helper.assertTrue(walked < 130, "Walking to the " + direction + " never leads back to the square, but to " + player.position());
            var expected = direction == Direction.SOUTH ? direction.getOpposite() : direction;
            trip.helper.assertValueEqual(player.getDirection(), expected, "direction after the street to the " + direction);
        }
    }

    private static void nobodyGetsBehindTheHouses(Trip trip) {
        trip.stand();
        trip.player.setPos(30, 20, -60);
        trip.tick(5 * SECOND);
        trip.helper.assertTrue(trip.player.blockPosition().equals(Kakuriyo.LANDING), "They are at " + trip.player.position());
        trip.helper.assertValueEqual(trip.visits().count(), 2, "visits");
    }

    private static void foodComesBack(Trip trip) {
        trip.stand();
        var city = (ServerLevel) trip.player.level();
        var pos = BlockPos.betweenClosedStream(SQUARE.inflatedBy(1)).filter(at -> city.getBlockState(at).is(CityBlocks.DISH.get())).map(BlockPos::immutable).findFirst()
                .orElseThrow(() -> trip.helper.assertionException("There is no food"));
        trip.player.getFoodData().setFoodLevel(5);
        trip.player.setPos(Vec3.atBottomCenterOf(pos).add(0, 0, 2));
        trip.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(pos));
        use(trip, pos, Direction.UP);
        trip.helper.assertTrue(trip.player.getFoodData().getFoodLevel() > 5, "The food doesn't feed them");
        trip.helper.assertTrue(city.getBlockState(pos).getValue(Dish.FULL_IN) > 0, "The dish is still full");
        int fed = trip.player.getFoodData().getFoodLevel();
        use(trip, pos, Direction.UP);
        trip.helper.assertValueEqual(trip.player.getFoodData().getFoodLevel(), fed, "food level after an empty dish");
        secondsPass(city, pos, 12);
        trip.helper.assertTrue(city.getBlockState(pos).getValue(Dish.FULL_IN) > 0, "It fills while they look at it");
        trip.player.setYRot(trip.player.getYRot() + 180);
        secondsPass(city, pos, 4);
        trip.helper.assertTrue(city.getBlockState(pos).getValue(Dish.FULL_IN) > 0, "It fills too fast");
        secondsPass(city, pos, 1);
        trip.helper.assertValueEqual(city.getBlockState(pos).getValue(Dish.FULL_IN), 0, "seconds until it's full");
    }

    private static void secondsPass(ServerLevel city, BlockPos pos, int seconds) {
        for (int i = 0; i < seconds; i++) city.getBlockState(pos).tick(city, pos, RandomSource.create(i));
    }

    private static void benchesAreForSitting(Trip trip) {
        trip.stand();
        var pos = Kakuriyo.LANDING.offset(2, 0, 0);
        var city = trip.player.level();
        city.setBlock(pos, Blocks.DARK_OAK_STAIRS.defaultBlockState(), 2);
        try {
            use(trip, pos, Direction.UP);
            trip.helper.assertTrue(trip.player.getVehicle() instanceof CitySeat, "They don't sit");
            var seat = trip.player.getVehicle();
            trip.player.stopRiding();
            seat.tick();
            trip.helper.assertTrue(seat.isRemoved(), "The seat stays");
            trip.helper.assertTrue(trip.player.position().distanceTo(Vec3.atBottomCenterOf(Kakuriyo.LANDING)) < 1, "They don't stand where they stood before");
        } finally {
            city.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private static void cityIsBuiltOnce(GameTestHelper helper, ServerLevel city) {
        var changed = Kakuriyo.LANDING.offset(0, -1, 3);
        city.setBlock(changed, Blocks.GOLD_BLOCK.defaultBlockState(), 2);
        City.prepare(city);
        for (int i = 0; i < 100; i++) City.tick(city);
        helper.assertTrue(city.getBlockState(changed).is(Blocks.GOLD_BLOCK), "What somebody has changed is gone");
        City.buildAgain(city);
        helper.assertFalse(City.isBuilt(city), "A new city isn't built");
        for (int i = 0; i < 2 * City.map(city).parts().size() + 1; i++) City.tick(city);
        helper.assertTrue(City.isBuilt(city), "The city isn't finished in time");
        helper.assertFalse(city.getBlockState(changed).is(Blocks.GOLD_BLOCK), "Something of the old city is still there");
    }
}

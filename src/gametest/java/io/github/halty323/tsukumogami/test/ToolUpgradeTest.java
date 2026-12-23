package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.BenchTest.spiritGear;
import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.power.LanternPower;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** What the upgrades in tools do. */
final class ToolUpgradeTest {
    private ToolUpgradeTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        add(tests, "hammer_breaks_more_with_each_level", Scene::hammerBreaksMoreWithEachLevel);
        add(tests, "hammer_digs_down_too", Scene::hammerDigsDownToo);
        add(tests, "hammer_respects_protection", Scene::hammerRespectsProtection);
        add(tests, "hammer_leaves_harder_blocks", Scene::hammerLeavesHarderBlocks);
        add(tests, "hammer_wears_out_like_mining", Scene::hammerWearsOutLikeMining);
        add(tests, "broom_collects_what_the_hammer_breaks", Scene::broomCollectsWhatTheHammerBreaks);
        add(tests, "sneaking_breaks_one_block", Scene::sneakingBreaksOneBlock);
        add(tests, "saw_fells_trees", Scene::sawFellsTrees);
        add(tests, "saw_knows_every_tree", Scene::sawKnowsEveryTree);
        add(tests, "saw_leaves_houses_alone", Scene::sawLeavesHousesAlone);
        add(tests, "drill_digs_on", Scene::drillDigsOn);
        add(tests, "drill_stops_at_stone", Scene::drillStopsAtStone);
        add(tests, "coil_jumps_to_the_nearest_monsters", Scene::coilJumpsToTheNearestMonsters);
        add(tests, "coil_never_hits_pets", Scene::coilNeverHitsPets);
        add(tests, "lens_makes_the_spirit_stronger", Scene::lensMakesTheSpiritStronger);
        add(tests, "oil_saves_wear", Scene::oilSavesWear);
        add(tests, "arm_reaches_further", Scene::armReachesFurther);
        add(tests, "flywheel_speeds_up_during_work", Scene::flywheelSpeedsUpDuringWork);
        add(tests, "upgrades_rest_without_a_spirit", Scene::upgradesRestWithoutASpirit);
        add(tests, "switched_off_upgrades_do_nothing", Scene::switchedOffUpgradesDoNothing);
    }

    private static void add(Map<String, Consumer<GameTestHelper>> tests, String name, Consumer<Scene> test) {
        tests.put(name, withPlayer((helper, player) -> {
            var scene = new Scene(helper, player, helper.absolutePos(new BlockPos(0, 30, 0)));
            scene.clear();
            try {
                test.accept(scene);
            } finally {
                scene.clear();
            }
        }));
    }

    static ItemStack upgraded(BodyType body, Upgrade upgrade, int level) {
        var gear = spiritGear(body, SpiritKind.LANTERN, 1);
        gear.set(ModComponents.UPGRADES.get(), new Installed(Collections.nCopies(level, upgrade)));
        return gear;
    }

    /** The player stands north of {@code center}, high up in the air, and looks at it. */
    private record Scene(GameTestHelper helper, ServerPlayer player, BlockPos center) {
        private static final int SIZE = 7;
        private static final int HEIGHT = 24;

        void clear() {
            for (var pos : BlockPos.betweenClosed(center.offset(-SIZE, -4, -SIZE), center.offset(SIZE, HEIGHT, SIZE))) {
                helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
            }
            helper.getLevel().getEntitiesOfClass(Entity.class, new AABB(center).inflate(16), entity -> !(entity instanceof Player))
                    .forEach(Entity::discard);
            player.setShiftKeyDown(false);
            lookFrom(new Vec3(0, 0, -2.5));
        }

        /** Looks at the middle of the center block. */
        void lookFrom(Vec3 offset) {
            player.setPos(Vec3.atCenterOf(center).add(offset).subtract(0, player.getEyeHeight(), 0));
            player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(center));
        }

        void set(int x, int y, int z, Block block) {
            helper.getLevel().setBlock(center.offset(x, y, z), block.defaultBlockState(), 2 | 16);
        }

        Block get(int x, int y, int z) {
            return helper.getLevel().getBlockState(center.offset(x, y, z)).getBlock();
        }

        static Set<BlockPos> box(int x, int y, int z, int toX, int toY, int toZ) {
            var box = new HashSet<BlockPos>();
            BlockPos.betweenClosed(x, y, z, toX, toY, toZ).forEach(pos -> box.add(pos.immutable()));
            return box;
        }

        void fill(Set<BlockPos> box, Block block) {
            box.forEach(pos -> set(pos.getX(), pos.getY(), pos.getZ(), block));
        }

        /** Which blocks of the box are gone. */
        Set<BlockPos> gone(Set<BlockPos> box) {
            var gone = new HashSet<>(box);
            gone.removeIf(pos -> get(pos.getX(), pos.getY(), pos.getZ()) != Blocks.AIR);
            return gone;
        }

        void hold(ItemStack stack) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        }

        void breakCenter() {
            player.gameMode.destroyBlock(center);
        }

        /** Breaks the center block in the front of a wall, and returns what else is gone. */
        Set<BlockPos> breakWall(Block block) {
            var wall = box(-3, -3, 0, 3, 3, 3);
            fill(wall, block);
            breakCenter();
            return gone(wall);
        }

        // Spring hammer

        void hammerBreaksMoreWithEachLevel() {
            hold(spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 1));
            helper.assertValueEqual(breakWall(Blocks.STONE), box(0, 0, 0, 0, 0, 0), "broken without a hammer");
            var expected = List.of(box(0, -1, 0, 0, 1, 0), box(-1, -1, 0, 1, 1, 0), box(-1, -1, 0, 1, 1, 1));
            for (int level = 1; level <= 3; level++) {
                hold(upgraded(BodyType.PICKAXE, Upgrade.SPRING_HAMMER, level));
                helper.assertValueEqual(breakWall(Blocks.STONE), expected.get(level - 1), "broken with level " + level);
                helper.assertValueEqual(expected.get(level - 1).size(), Upgrade.SPRING_HAMMER.amount(level), "number of blocks");
            }
            lookFrom(new Vec3(2.5, 0, 0));
            var side = box(-3, -3, -3, 0, 3, 3);
            fill(side, Blocks.STONE);
            breakCenter();
            helper.assertValueEqual(gone(side), box(-1, -1, -1, 0, 1, 1), "broken from the side");
        }

        void hammerDigsDownToo() {
            lookFrom(new Vec3(0, 2.5, -0.5));
            var ground = box(-3, -3, -3, 3, 0, 3);
            var expected = List.of(box(0, 0, -1, 0, 0, 1), box(-1, 0, -1, 1, 0, 1), box(-1, -1, -1, 1, 0, 1));
            for (int level = 1; level <= 3; level++) {
                hold(upgraded(BodyType.PICKAXE, Upgrade.SPRING_HAMMER, level));
                fill(ground, Blocks.STONE);
                breakCenter();
                helper.assertValueEqual(gone(ground), expected.get(level - 1), "broken with level " + level);
            }
        }

        void hammerRespectsProtection() {
            hold(upgraded(BodyType.PICKAXE, Upgrade.SPRING_HAMMER, 2));
            Consumer<BreakBlockEvent> claim = event -> {
                if (event.getPos().equals(center.above())) event.setCanceled(true);
            };
            NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
            var border = helper.getLevel().getWorldBorder();
            double x = border.getCenterX();
            double z = border.getCenterZ();
            double size = border.getSize();
            Set<BlockPos> gone;
            try {
                // The same check as for the protected area around the world's spawn: nothing at x = 1.
                border.setCenter(center.getX() + 0.5 - 100, center.getZ() + 0.5);
                border.setSize(201);
                gone = breakWall(Blocks.STONE);
            } finally {
                NeoForge.EVENT_BUS.unregister(claim);
                border.setCenter(x, z);
                border.setSize(size);
            }
            var expected = box(-1, -1, 0, 0, 1, 0);
            expected.remove(new BlockPos(0, 1, 0));
            helper.assertValueEqual(gone, expected, "broken");
        }

        void hammerLeavesHarderBlocks() {
            hold(upgraded(BodyType.PICKAXE, Upgrade.SPRING_HAMMER, 2));
            var wall = box(-1, -1, 0, 1, 1, 0);
            fill(wall, Blocks.STONE);
            var staying = Map.of(new BlockPos(0, 1, 0), Blocks.OBSIDIAN, new BlockPos(1, 0, 0), Blocks.IRON_ORE,
                    new BlockPos(-1, -1, 0), Blocks.BEDROCK, new BlockPos(0, -1, 0), Blocks.DIRT);
            staying.forEach((pos, block) -> set(pos.getX(), pos.getY(), pos.getZ(), block));
            breakCenter();
            var expected = new HashSet<>(wall);
            expected.removeAll(staying.keySet());
            helper.assertValueEqual(gone(wall), expected, "broken");

            fill(wall, Blocks.STONE);
            set(0, 0, 0, Blocks.OAK_PLANKS);
            breakCenter();
            helper.assertValueEqual(gone(wall), box(0, 0, 0, 0, 0, 0), "broken after planks, which it isn't made for");
        }

        void hammerWearsOutLikeMining() {
            var pickaxe = upgraded(BodyType.PICKAXE, Upgrade.SPRING_HAMMER, 2);
            hold(pickaxe);
            breakWall(Blocks.STONE);
            helper.assertValueEqual(pickaxe.getDamageValue(), 9, "wear");
            pickaxe.setDamageValue(pickaxe.getMaxDamage() - 4);
            helper.assertValueEqual(breakWall(Blocks.STONE).size(), 4, "blocks broken with 3 points left");
        }

        void broomCollectsWhatTheHammerBreaks() {
            var pickaxe = spiritGear(BodyType.PICKAXE, SpiritKind.BROOM, 1);
            pickaxe.set(ModComponents.UPGRADES.get(), new Installed(List.of(Upgrade.SPRING_HAMMER, Upgrade.SPRING_HAMMER)));
            hold(pickaxe);
            breakWall(Blocks.STONE);
            helper.assertValueEqual(player.getInventory().countItem(Items.COBBLESTONE), 9, "collected");
        }

        void sneakingBreaksOneBlock() {
            player.setShiftKeyDown(true);
            hold(upgraded(BodyType.PICKAXE, Upgrade.SPRING_HAMMER, 3));
            helper.assertValueEqual(breakWall(Blocks.STONE), box(0, 0, 0, 0, 0, 0), "broken by the hammer");
            hold(upgraded(BodyType.SHOVEL, Upgrade.DRILL, 3));
            helper.assertValueEqual(breakWall(Blocks.DIRT), box(0, 0, 0, 0, 0, 0), "dug by the drill");
            hold(upgraded(BodyType.AXE, Upgrade.CLOCKWORK_SAW, 3));
            helper.assertValueEqual(fell(plantTree(1, 5)), 1, "felled by the saw");
        }

        // Clockwork saw

        /** A trunk, and natural leaves around its top. */
        Set<BlockPos> plantTree(int width, int height) {
            var trunk = box(0, 0, 0, width - 1, height - 1, width - 1);
            fill(box(-2, height - 2, -2, width + 1, height, width + 1), Blocks.OAK_LEAVES);
            fill(trunk, Blocks.OAK_LOG);
            return trunk;
        }

        int fell(Set<BlockPos> logs) {
            breakCenter();
            return gone(logs).size();
        }

        void sawFellsTrees() {
            for (int level = 1; level <= 3; level++) {
                hold(upgraded(BodyType.AXE, Upgrade.CLOCKWORK_SAW, level));
                helper.assertValueEqual(fell(plantTree(1, 6)), 6, "small tree with level " + level);
                clear();
                helper.assertValueEqual(fell(plantTree(2, 20)), new int[] {16, 48, 80}[level - 1], "big tree with level " + level);
                clear();
            }
            var logs = plantTree(1, 7);
            var branch = Set.of(new BlockPos(1, 5, 0), new BlockPos(2, 6, 1), new BlockPos(3, 6, 2));
            fill(branch, Blocks.OAK_LOG);
            breakCenter();
            helper.assertValueEqual(gone(logs).size() + gone(branch).size(), 10, "logs with a crooked branch");
        }

        void sawLeavesHousesAlone() {
            hold(upgraded(BodyType.AXE, Upgrade.CLOCKWORK_SAW, 3));
            var wall = box(-2, 0, 0, 2, 3, 0);
            fill(wall, Blocks.OAK_LOG);
            helper.assertValueEqual(fell(wall), 1, "logs of a wall");

            for (var leaves : List.of(box(3, 1, -3, 5, 5, 3), box(-3, 4, -3, 3, 6, 3))) {
                clear();
                fill(leaves, Blocks.OAK_LEAVES);
                fill(wall, Blocks.OAK_LOG);
                helper.assertValueEqual(fell(wall), 1, "logs of a wall beside or under a tree");
            }

            clear();
            var hedge = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            box(-3, 2, -2, 3, 5, 2).forEach(pos -> helper.getLevel().setBlock(center.offset(pos), hedge, 2 | 16));
            fill(wall, Blocks.OAK_LOG);
            helper.assertValueEqual(fell(wall), 1, "logs between leaves that a player has placed");

            clear();
            fill(box(-3, 2, -2, 3, 5, 2), Blocks.OAK_LEAVES);
            fill(wall, Blocks.OAK_LOG);
            fill(box(-2, 1, 1, 2, 1, 3), Blocks.OAK_PLANKS);
            helper.assertValueEqual(fell(wall), 1, "logs of a house in the middle of leaves");

            clear();
            var tree = plantTree(1, 8);
            set(1, 4, 0, Blocks.OAK_PLANKS);
            helper.assertValueEqual(fell(tree), 1, "logs of a tree with a tree house");
        }

        private static final int TREE_SIZE = 12;
        private static final int TREE_HEIGHT = 50;

        /** What grows around the center. Looking is much faster than clearing everything. */
        Map<BlockPos, BlockState> grown() {
            var grown = new HashMap<BlockPos, BlockState>();
            for (var pos : BlockPos.betweenClosed(center.offset(-TREE_SIZE, -2, -TREE_SIZE), center.offset(TREE_SIZE, TREE_HEIGHT, TREE_SIZE))) {
                var state = helper.getLevel().getBlockState(pos);
                if (!state.isAir()) grown.put(pos.immutable(), state);
            }
            return grown;
        }

        /** Real trees, just like the ones that grow in a new world. */
        void sawKnowsEveryTree() {
            var level = helper.getLevel();
            var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
            for (var kind : List.of(TreeFeatures.OAK, TreeFeatures.FANCY_OAK, TreeFeatures.SWAMP_OAK, TreeFeatures.BIRCH, TreeFeatures.SUPER_BIRCH_BEES,
                    TreeFeatures.SPRUCE, TreeFeatures.PINE, TreeFeatures.MEGA_SPRUCE, TreeFeatures.MEGA_PINE, TreeFeatures.JUNGLE_TREE,
                    TreeFeatures.MEGA_JUNGLE_TREE, TreeFeatures.ACACIA, TreeFeatures.DARK_OAK, TreeFeatures.PALE_OAK, TreeFeatures.CHERRY,
                    TreeFeatures.MANGROVE, TreeFeatures.TALL_MANGROVE, TreeFeatures.AZALEA_TREE, TreeFeatures.RED_POPLAR)) {
                var result = new ArrayList<String>();
                for (int seed = 0; seed < 10; seed++) {
                    hold(upgraded(BodyType.AXE, Upgrade.CLOCKWORK_SAW, 3));
                    fill(box(-3, -1, -3, 3, -1, 3), Blocks.GRASS_BLOCK);
                    features.getOrThrow(kind).value().place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), center);
                    var before = grown();
                    var logs = before.keySet().stream().filter(pos -> before.get(pos).is(BlockTags.LOGS))
                            .sorted(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingDouble(pos -> pos.distSqr(center))).toList();
                    if (!logs.isEmpty()) {
                        player.gameMode.destroyBlock(logs.getFirst());
                        long left = logs.stream().filter(pos -> level.getBlockState(pos).is(BlockTags.LOGS)).count();
                        if (left > Math.max(0, logs.size() - 128)) result.add("seed " + seed + ": " + left + " of " + logs.size() + " logs stay");
                    }
                    grown().keySet().forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16 | 32));
                }
                helper.assertValueEqual(result, List.of(), kind.identifier().toString());
            }
        }

        // Drill

        void drillDigsOn() {
            for (int level = 1; level <= 3; level++) {
                var row = box(0, 0, 0, 0, 0, 7);
                fill(row, Blocks.DIRT);
                hold(upgraded(BodyType.SHOVEL, Upgrade.DRILL, level));
                breakCenter();
                helper.assertValueEqual(gone(row), box(0, 0, 0, 0, 0, new int[] {2, 4, 7}[level - 1]), "dug with level " + level);
            }
        }

        void drillStopsAtStone() {
            var row = box(0, 0, 0, 0, 0, 7);
            fill(row, Blocks.DIRT);
            set(0, 0, 3, Blocks.STONE);
            hold(upgraded(BodyType.SHOVEL, Upgrade.DRILL, 3));
            breakCenter();
            helper.assertValueEqual(gone(row), box(0, 0, 0, 0, 0, 2), "dug");
        }

        // Lightning coil

        <T extends LivingEntity> T spawn(EntityType<T> type, double x, double z) {
            fill(box(-SIZE, -1, -SIZE, SIZE, -1, SIZE), Blocks.SMOOTH_STONE);
            var entity = helper.spawn(type, new BlockPos(0, 30, 0));
            entity.setPos(Vec3.atBottomCenterOf(center).add(x, 0, z));
            if (entity instanceof Mob mob) mob.setNoAi(true);
            return entity;
        }

        /** The first hit of a new swing. */
        void swing(LivingEntity target) {
            player.doTick();
            hit(target);
        }

        void hit(LivingEntity target) {
            target.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 10);
        }

        static float lost(LivingEntity entity) {
            return entity.getMaxHealth() - entity.getHealth();
        }

        void assertLost(LivingEntity entity, float health, String who) {
            helper.assertTrue(Math.abs(lost(entity) - health) < 0.01F, who + " lost " + lost(entity) + " instead of " + health);
        }

        void coilJumpsToTheNearestMonsters() {
            for (int level = 1; level <= 3; level++) {
                hold(upgraded(BodyType.SWORD, Upgrade.LIGHTNING_COIL, level));
                var first = spawn(EntityTypes.SPIDER, 0, 0);
                var others = List.of(spawn(EntityTypes.SPIDER, 2, 0), spawn(EntityTypes.SPIDER, -3, 0), spawn(EntityTypes.SPIDER, 0, 4));
                var farAway = spawn(EntityTypes.SPIDER, 0, 6);
                swing(first);
                assertLost(first, 10, "the first one");
                for (int i = 0; i < others.size(); i++) {
                    float share = new float[] {3, 4, 5}[level - 1];
                    assertLost(others.get(i), i < level ? share : 0, "number " + (i + 2) + " at level " + level);
                }
                assertLost(farAway, 0, "the one 6 blocks away");
                clear();
            }
            hold(upgraded(BodyType.SWORD, Upgrade.LIGHTNING_COIL, 1));
            var sweptTogether = List.of(spawn(EntityTypes.SPIDER, 0, 0), spawn(EntityTypes.SPIDER, 2, 0));
            var last = spawn(EntityTypes.SPIDER, 3.5, 0);
            var next = spawn(EntityTypes.SPIDER, 5, 0);
            swing(sweptTogether.get(0));
            hit(sweptTogether.get(1));
            assertLost(sweptTogether.get(1), 10, "the second one that the same swing hit");
            assertLost(last, 0, "one beside the second one");
            swing(next);
            assertLost(last, 3, "one beside the target of the next swing");
            clear();

            hold(upgraded(BodyType.SWORD, Upgrade.LIGHTNING_COIL, 3));
            var first = spawn(EntityTypes.SPIDER, 0, 0);
            var behindAWall = spawn(EntityTypes.SPIDER, 0, 3);
            fill(box(-3, 0, 1, 3, 3, 1), Blocks.STONE);
            swing(first);
            assertLost(behindAWall, 0, "the one behind a wall");
            clear();

            var target = spawn(EntityTypes.SPIDER, 0, 0);
            var beside = spawn(EntityTypes.SPIDER, 2, 0);
            var arrow = new Arrow(EntityTypes.ARROW, helper.getLevel());
            player.doTick();
            target.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 5);
            assertLost(target, 5, "the one hit by an arrow");
            assertLost(beside, 0, "the one beside it");
        }

        void coilNeverHitsPets() {
            hold(upgraded(BodyType.SWORD, Upgrade.LIGHTNING_COIL, 3));
            var target = spawn(EntityTypes.SPIDER, 0, 0);
            var named = spawn(EntityTypes.SPIDER, 1, 1);
            named.setCustomName(Component.literal("Fluffy"));
            var peaceful = List.of(spawn(EntityTypes.WOLF, 1, 0), spawn(EntityTypes.VILLAGER, -1, 0), spawn(EntityTypes.IRON_GOLEM, 0, 2),
                    spawn(EntityTypes.COW, 2, 0), spawn(EntityTypes.ZOMBIFIED_PIGLIN, -1, 1), named);
            @SuppressWarnings("removal")
            var friend = helper.makeMockServerPlayerInLevel();
            try {
                friend.setPos(Vec3.atBottomCenterOf(center.north()));
                friend.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                friend.connection.markClientLoaded();
                swing(target);
                assertLost(target, 10, "the target");
                assertLost(friend, 0, "the other player");
            } finally {
                helper.getLevel().getServer().getPlayerList().remove(friend);
            }
            for (var one : peaceful) assertLost(one, 0, one.getType().toString());
        }

        // For every tool

        void lensMakesTheSpiritStronger() {
            int[] calm = {5, 7, 9};
            int[] devoted = {7, 9, 11};
            for (int lenses = 0; lenses <= 2; lenses++) {
                var pickaxe = upgraded(BodyType.PICKAXE, Upgrade.SPIRIT_LENS, lenses);
                hold(pickaxe);
                helper.assertValueEqual(LanternPower.oreRadius(player), calm[lenses], "ore radius with lenses: " + lenses);
                SpiritItems.update(pickaxe, spirit -> spirit.withMood(100));
                helper.assertValueEqual(LanternPower.oreRadius(player), devoted[lenses], "radius of a devoted spirit with lenses: " + lenses);
            }
            var empty = upgraded(BodyType.PICKAXE, Upgrade.SPIRIT_LENS, 2);
            empty.remove(ModComponents.SPIRIT.get());
            hold(empty);
            helper.assertValueEqual(LanternPower.oreRadius(player), 0, "ore radius without a spirit");
        }

        private static final int USES = 10_000;

        void oilSavesWear() {
            for (int level = 0; level <= 3; level++) {
                var shovel = upgraded(BodyType.SHOVEL, Upgrade.OIL_CAN, level);
                int wear = 0;
                for (int i = 0; i < USES; i++) {
                    shovel.setDamageValue(0);
                    shovel.hurtAndBreak(1, helper.getLevel(), player, broken -> {});
                    wear += shovel.getDamageValue();
                }
                double saved = 1 - (double) wear / USES;
                double expected = new double[] {0, 0.25, 0.45, 0.6}[level];
                // Five times what chance alone does.
                helper.assertTrue(Math.abs(saved - expected) < 0.025, "saved " + saved + " instead of " + expected);
            }
        }

        double value(Holder<Attribute> attribute) {
            return player.getAttributeValue(attribute);
        }

        void assertReach(double blocks, double hits, String when) {
            player.doTick();
            helper.assertValueEqual(player.blockInteractionRange(), blocks, "reach " + when);
            helper.assertValueEqual(player.entityInteractionRange(), hits, "reach of hits " + when);
        }

        void armReachesFurther() {
            assertReach(4.5, 3, "with an empty hand");
            for (int level = 1; level <= 3; level++) {
                hold(upgraded(BodyType.AXE, Upgrade.EXTENDING_ARM, level));
                assertReach(4.5 + level, 3 + 0.5 * level, "with level " + level);
            }
            hold(new ItemStack(Items.STICK));
            assertReach(4.5, 3, "with a stick");

            hold(upgraded(BodyType.AXE, Upgrade.EXTENDING_ARM, 2));
            player.doTick();
            ServerConfig.switchFor(Upgrade.EXTENDING_ARM).set(false);
            try {
                hold(ItemStack.EMPTY);
                assertReach(4.5, 3, "after it was switched off");
            } finally {
                ServerConfig.switchFor(Upgrade.EXTENDING_ARM).set(true);
            }
        }

        void mine(int ticks) {
            for (int i = 0; i < ticks; i++) {
                Blocks.OBSIDIAN.defaultBlockState().getDestroyProgress(player, helper.getLevel(), center);
                player.doTick();
            }
        }

        void rest(int ticks) {
            for (int i = 0; i < ticks; i++) player.doTick();
        }

        void assertFaster(double percent, String when) {
            helper.assertTrue(Math.abs(value(Attributes.BLOCK_BREAK_SPEED) - (1 + percent / 100)) < 0.0001,
                    "speed " + value(Attributes.BLOCK_BREAK_SPEED) + " " + when);
        }

        void flywheelSpeedsUpDuringWork() {
            for (int level = 1; level <= 3; level++) {
                hold(upgraded(BodyType.PICKAXE, Upgrade.FLYWHEEL, level));
                player.doTick();
                double hits = value(Attributes.ATTACK_SPEED);
                assertFaster(0, "before work");
                mine(100);
                double halfway = value(Attributes.BLOCK_BREAK_SPEED);
                helper.assertTrue(halfway > 1.02 && halfway < 1 + 0.12 * level, "speed " + halfway + " after 5 seconds");
                mine(100);
                assertFaster(15 * level, "after 10 seconds");
                helper.assertTrue(Math.abs(value(Attributes.ATTACK_SPEED) - hits * (1 + 0.15 * level)) < 0.0001, "hits aren't faster");
                rest(20);
                mine(1);
                assertFaster(15 * level, "after a short pause");
                rest(200);
                assertFaster(0, "after a long pause");
            }
            mine(200);
            hold(new ItemStack(Items.STICK));
            player.doTick();
            assertFaster(0, "with a stick");
        }

        // For every upgrade

        void upgradesRestWithoutASpirit() {
            var pickaxe = upgraded(BodyType.PICKAXE, Upgrade.SPRING_HAMMER, 2);
            var spirit = SpiritItems.spiritOf(pickaxe).orElseThrow();
            hold(pickaxe);
            helper.assertValueEqual(UpgradeItems.activeLevel(pickaxe, Upgrade.SPRING_HAMMER), 2, "level");
            pickaxe.remove(ModComponents.SPIRIT.get());
            helper.assertValueEqual(breakWall(Blocks.STONE).size(), 1, "blocks without a spirit");
            helper.assertValueEqual(UpgradeItems.installedIn(pickaxe).sockets().size(), 2, "upgrades without a spirit");

            SpiritItems.setSpirit(pickaxe, spirit);
            pickaxe.set(ModComponents.ASLEEP.get(), Unit.INSTANCE);
            helper.assertValueEqual(breakWall(Blocks.STONE).size(), 1, "blocks while it's worn out");
            pickaxe.remove(ModComponents.ASLEEP.get());
            helper.assertValueEqual(breakWall(Blocks.STONE).size(), 9, "blocks with a new spirit");
        }

        void switchedOffUpgradesDoNothing() {
            for (var upgrade : Upgrade.values()) ServerConfig.switchFor(upgrade).set(false);
            try {
                hold(upgraded(BodyType.PICKAXE, Upgrade.SPRING_HAMMER, 3));
                helper.assertValueEqual(breakWall(Blocks.STONE).size(), 1, "blocks");
                hold(upgraded(BodyType.SHOVEL, Upgrade.DRILL, 3));
                helper.assertValueEqual(breakWall(Blocks.DIRT).size(), 1, "dug");
                clear();
                hold(upgraded(BodyType.AXE, Upgrade.CLOCKWORK_SAW, 3));
                helper.assertValueEqual(fell(plantTree(1, 5)), 1, "logs");
                clear();
                hold(upgraded(BodyType.SWORD, Upgrade.LIGHTNING_COIL, 3));
                var first = spawn(EntityTypes.SPIDER, 0, 0);
                var second = spawn(EntityTypes.SPIDER, 2, 0);
                swing(first);
                assertLost(second, 0, "the second one");
                ServerConfig.switchFor(Upgrade.LIGHTNING_COIL).set(true);
                for (var upgrade : Upgrade.values()) {
                    int expected = upgrade == Upgrade.LIGHTNING_COIL ? 1 : 0;
                    helper.assertValueEqual(UpgradeItems.activeLevel(upgraded(BodyType.SWORD, upgrade, 1), upgrade), expected, "level of " + upgrade);
                }
            } finally {
                for (var upgrade : Upgrade.values()) ServerConfig.switchFor(upgrade).set(true);
            }
        }
    }
}

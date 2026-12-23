package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.PowerContextTest.surely;
import static io.github.halty323.tsukumogami.test.Stage.UPSET;
import static io.github.halty323.tsukumogami.test.Stage.HAPPY;
import static io.github.halty323.tsukumogami.test.Stage.box;
import static io.github.halty323.tsukumogami.test.Stage.talented;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.power.Apparition;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** What spirits do in pickaxes, axes and shovels. */
final class ToolTalentTest {
    private ToolTalentTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("lantern_smelts", Stage.on(ToolTalentTest::lanternSmelts));
        tests.put("hammered_ores_are_smelted_too", Stage.on(ToolTalentTest::hammeredOresAreSmeltedToo));
        tests.put("vein_stops_at_its_size", Stage.on(ToolTalentTest::veinStopsAtItsSize));
        tests.put("vein_takes_only_the_same_ore", Stage.on(ToolTalentTest::veinTakesOnlyTheSameOre));
        tests.put("vein_respects_protection", Stage.on(ToolTalentTest::veinRespectsProtection));
        tests.put("hammer_and_vein_share_one_limit", Stage.on(ToolTalentTest::hammerAndVeinShareOneLimit));
        tests.put("umbrella_holds_lava", helper -> umbrellaHolds(helper, 120, Blocks.LAVA, new BlockPos(1, 0, 0)));
        tests.put("umbrella_holds_gravel", helper -> umbrellaHolds(helper, 160, Blocks.GRAVEL, new BlockPos(0, 1, 0)));
        tests.put("mirror_copies_fortune_drops_too", Stage.on(ToolTalentTest::mirrorCopiesFortuneDropsToo));
        tests.put("lute_gives_more_experience", Stage.on(ToolTalentTest::luteGivesMoreExperience));
        tests.put("sandals_come_back", Stage.on(ToolTalentTest::sandalsComeBack));
        tests.put("sandals_stop_at_harder_blocks", Stage.on(ToolTalentTest::sandalsStopAtHarderBlocks));
        tests.put("sandals_let_axes_strip_logs", Stage.on(ToolTalentTest::sandalsLetAxesStripLogs));
    }

    private static ItemStack with(ItemStack tool, Upgrade upgrade) {
        tool.set(ModComponents.UPGRADES.get(), new Installed(List.of(upgrade)));
        return tool;
    }

    private static void mine(Stage stage, ItemStack tool, Block block) {
        stage.set(0, 0, 0, block);
        stage.hold(tool);
        stage.breakCenter();
    }

    // Lantern

    private static void lanternSmelts(Stage stage) {
        var helper = stage.helper;
        mine(stage, surely(BodyType.PICKAXE, SpiritKind.LANTERN), Blocks.DEEPSLATE_IRON_ORE);
        helper.assertValueEqual(stage.dropped(Items.RAW_IRON), 0, "raw iron");
        helper.assertValueEqual(stage.dropped(Items.IRON_INGOT), 2, "ingots at level 1");
        stage.pickUp();
        int experience = 0;
        for (int i = 0; i < 40; i++) {
            mine(stage, talented(BodyType.PICKAXE, SpiritKind.LANTERN, HAPPY), Blocks.IRON_ORE);
            int ingots = stage.dropped(Items.IRON_INGOT);
            helper.assertTrue(ingots == 2 || ingots == 3, ingots + " ingots at level 3");
            experience += stage.experience();
            stage.pickUp();
        }
        helper.assertTrue(experience > 10 && experience < 45, "40 ingots gave experience: " + experience);

        mine(stage, surely(BodyType.PICKAXE, SpiritKind.LANTERN), Blocks.STONE);
        helper.assertValueEqual(stage.dropped(Items.COBBLESTONE), 1, "cobblestone that stays cobblestone");
        mine(stage, surely(BodyType.PICKAXE, SpiritKind.LANTERN), Blocks.DIAMOND_ORE);
        helper.assertValueEqual(stage.dropped(Items.DIAMOND), 1, "diamonds, which need no fire");
    }

    private static void hammeredOresAreSmeltedToo(Stage stage) {
        stage.hold(with(surely(BodyType.PICKAXE, SpiritKind.LANTERN), Upgrade.SPRING_HAMMER));
        stage.breakWall(Blocks.IRON_ORE);
        stage.helper.assertValueEqual(stage.dropped(Items.RAW_IRON), 0, "raw iron");
        int ingots = stage.dropped(Items.IRON_INGOT);
        // The first one rested, so it's sure to give two. So are the others that broke in the same moment.
        stage.helper.assertTrue(ingots >= 10 && ingots <= 18, ingots + " ingots from 9 ores");
    }

    // Broom

    private static void veinStopsAtItsSize(Stage stage) {
        for (int mood : new int[] {UPSET, HAPPY}) {
            var pickaxe = talented(BodyType.PICKAXE, SpiritKind.BROOM, mood);
            stage.hold(pickaxe);
            int most = TalentNumbers.veinBlocks(mood == UPSET ? 1 : 3);
            stage.helper.assertValueEqual(stage.breakWall(Blocks.IRON_ORE).size(), most, "ores of a big vein");
            stage.helper.assertValueEqual(pickaxe.getDamageValue(), most, "wear");
            stage.helper.assertValueEqual(stage.player.getInventory().countItem(Items.RAW_IRON), most, "collected");
            stage.player.getInventory().clearContent();
            stage.live(1);
        }
    }

    private static void veinTakesOnlyTheSameOre(Stage stage) {
        stage.hold(talented(BodyType.PICKAXE, SpiritKind.BROOM, HAPPY));
        var wall = box(-3, -3, 0, 3, 3, 3);
        stage.fill(wall, Blocks.STONE);
        stage.set(0, 0, 0, Blocks.IRON_ORE);
        stage.set(1, 1, 1, Blocks.DEEPSLATE_IRON_ORE); // Only the corners touch.
        stage.set(2, 1, 1, Blocks.IRON_ORE);
        stage.set(1, 0, 0, Blocks.GOLD_ORE);
        stage.set(-2, 0, 0, Blocks.IRON_ORE); // Too far away.
        stage.breakCenter();
        stage.helper.assertValueEqual(stage.gone(wall), Set.of(new BlockPos(0, 0, 0), new BlockPos(1, 1, 1), new BlockPos(2, 1, 1)), "gone");

        stage.live(1);
        stage.player.setShiftKeyDown(true);
        stage.helper.assertValueEqual(stage.breakWall(Blocks.IRON_ORE).size(), 1, "ores while sneaking");
        stage.player.setShiftKeyDown(false);
        stage.live(1);
        stage.helper.assertValueEqual(stage.breakWall(Blocks.STONE).size(), 1, "stones, which are no vein");
    }

    private static void veinRespectsProtection(Stage stage) {
        stage.hold(talented(BodyType.PICKAXE, SpiritKind.BROOM, HAPPY));
        Consumer<BreakBlockEvent> claim = event -> {
            if (event.getPos().getX() > stage.center.getX()) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            var all = box(-2, 0, 0, 2, 0, 0);
            stage.fill(all, Blocks.IRON_ORE);
            stage.breakCenter();
            stage.helper.assertValueEqual(stage.gone(all), box(-2, 0, 0, 0, 0, 0), "gone");
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
    }

    private static void hammerAndVeinShareOneLimit(Stage stage) {
        stage.hold(with(talented(BodyType.PICKAXE, SpiritKind.BROOM, UPSET), Upgrade.SPRING_HAMMER));
        // Stone between the ores, so that the hammer finds veins which the first ore doesn't reach.
        var ores = new HashSet<BlockPos>();
        var wall = box(-3, -3, 0, 3, 3, 3);
        for (var pos : wall) if (pos.getY() % 2 != 0) ores.add(pos);
        stage.fill(wall, Blocks.STONE);
        stage.fill(ores, Blocks.IRON_ORE);
        stage.breakCenter();
        int swept = stage.gone(ores).size();
        // 6 of them are part of the hammer's own square.
        stage.helper.assertTrue(swept >= 16 && swept <= 16 + 6, swept + " ores are gone");
        stage.helper.assertValueEqual(stage.gone(wall).size() - swept, 3, "stones. A vein never starts another hammer");
    }

    // Umbrella

    /** Two holes: one with a usual pickaxe, and one with an umbrella. This needs the real time of the world. */
    private static void umbrellaHolds(GameTestHelper helper, int height, Block block, BlockPos beside) {
        @SuppressWarnings("removal")
        var player = helper.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        player.setGameMode(GameType.SURVIVAL);
        var stage = new Stage(helper, player, height);
        stage.clear();
        var usual = new BlockPos(-5, 0, 0);
        var held = new BlockPos(3, 0, 0);
        for (var hole : List.of(usual, held)) {
            stage.fill(box(hole.getX() - 2, -2, -2, hole.getX() + 2, 2, 2), Blocks.STONE);
            var source = hole.offset(beside);
            stage.set(source.getX(), source.getY(), source.getZ(), block);
        }
        stage.hold(BenchTest.gear(BodyType.PICKAXE, "iron", "wood", "string"));
        player.gameMode.destroyBlock(stage.center.offset(usual));
        stage.hold(talented(BodyType.PICKAXE, SpiritKind.UMBRELLA, UPSET));
        player.gameMode.destroyBlock(stage.center.offset(held));
        int seconds = TalentNumbers.HOLD_BACK_SECONDS * Stage.SECOND;
        Runnable check = () -> {
            helper.assertValueEqual(helper.getLevel().getBlockState(stage.center.offset(usual)).getBlock(), block, "in the usual hole");
            helper.assertValueEqual(helper.getLevel().getBlockState(stage.center.offset(held)).getBlock(), Blocks.AIR, "in the umbrella's hole");
        };
        helper.startSequence()
                .thenExecuteAfter(60, check)
                .thenExecuteAfter(seconds, check)
                .thenExecute(() -> {
                    var below = stage.center.offset(held).offset(beside).below();
                    helper.getLevel().setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    helper.getLevel().setBlock(below, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                })
                .thenExecuteAfter(60, () -> {
                    boolean flows = !stage.gone(Set.of(held.offset(beside), held)).equals(Set.of(held));
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    stage.clear();
                    helper.assertTrue(flows, block + " doesn't move after a block beside it has changed");
                })
                .thenSucceed();
    }

    // Mirror

    private static void mirrorCopiesFortuneDropsToo(Stage stage) {
        var pickaxe = talented(BodyType.PICKAXE, SpiritKind.MIRROR, HAPPY);
        var fortune = stage.helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);
        pickaxe.enchant(fortune, 3);
        int copied = 0;
        int most = 0;
        for (int i = 0; i < 200; i++) {
            mine(stage, pickaxe, Blocks.DIAMOND_ORE);
            var drops = stage.helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(stage.center).inflate(3));
            if (drops.size() == 2) {
                copied++;
                int count = drops.getFirst().getItem().getCount();
                stage.helper.assertValueEqual(drops.getLast().getItem().getCount(), count, "diamonds in the copy");
                most = Math.max(most, count);
            }
            stage.pickUp();
        }
        stage.helper.assertTrue(copied > 130 && copied < 185, "copied " + copied + " of 200 ores");
        stage.helper.assertTrue(most > 1, "only copied single diamonds");
    }

    // Lute

    private static void luteGivesMoreExperience(Stage stage) {
        mine(stage, talented(BodyType.PICKAXE, SpiritKind.LUTE, UPSET), Blocks.IRON_ORE);
        stage.helper.assertValueEqual(stage.experience(), 3, "experience from iron ore at level 1");
        stage.pickUp();
        mine(stage, talented(BodyType.PICKAXE, SpiritKind.LUTE, HAPPY), Blocks.IRON_ORE);
        stage.helper.assertValueEqual(stage.experience(), 7, "experience from iron ore at level 3");
        stage.pickUp();
        stage.hold(talented(BodyType.AXE, SpiritKind.LUTE, HAPPY));
        var husk = stage.spawn(EntityTypes.HUSK, 0, 0);
        stage.strike(husk, 1000);
        // Husks give 5 points, and more when they wear something.
        int experience = stage.experience();
        stage.helper.assertTrue(experience >= 5 * 7 && experience % 7 == 0, "experience from a husk: " + experience);
    }

    // Sandals

    private static boolean isFlying(Stage stage) {
        return !stage.helper.getLevel().getEntitiesOfClass(Apparition.class, new AABB(stage.center).inflate(64)).isEmpty();
    }

    /** Sneaks and uses the tool while looking along a row of blocks. */
    private static void throwTool(Stage stage) {
        stage.player.setShiftKeyDown(true);
        stage.player.gameMode.useItem(stage.player, stage.player.level(), stage.player.getMainHandItem(), InteractionHand.MAIN_HAND);
        stage.player.setShiftKeyDown(false);
    }

    private static void sandalsComeBack(Stage stage) {
        var pickaxe = talented(BodyType.PICKAXE, SpiritKind.SANDALS, UPSET);
        stage.hold(pickaxe);
        var row = box(0, 0, 0, 0, 0, 20);
        stage.fill(row, Blocks.STONE);
        throwTool(stage);
        stage.helper.assertTrue(isFlying(stage), "nothing flies");
        stage.helper.assertTrue(stage.player.getMainHandItem() == pickaxe, "the hand is empty");
        stage.live(2 * Stage.SECOND);
        stage.helper.assertValueEqual(stage.gone(row), box(0, 0, 0, 0, 0, 9), "broken");
        stage.helper.assertValueEqual(pickaxe.getDamageValue(), 10, "wear");
        stage.helper.assertFalse(isFlying(stage), "still not back");
        throwTool(stage);
        stage.helper.assertFalse(isFlying(stage), "flew again after 2 seconds");
        stage.live(Stage.SECOND);
        throwTool(stage);
        stage.helper.assertTrue(isFlying(stage), "doesn't fly after 3 seconds");
        stage.live(3);
        stage.hold(ItemStack.EMPTY);
        stage.live(2 * Stage.SECOND);
        stage.helper.assertFalse(isFlying(stage), "never came back to an empty hand");
        stage.fill(row, Blocks.AIR);
    }

    private static void sandalsStopAtHarderBlocks(Stage stage) {
        var row = box(0, 0, 0, 0, 0, 7);
        for (var stop : List.of(Blocks.OBSIDIAN, Blocks.BEDROCK, Blocks.CHEST, Blocks.DIRT)) {
            stage.hold(talented(BodyType.PICKAXE, SpiritKind.SANDALS, HAPPY));
            stage.fill(row, Blocks.STONE);
            stage.set(0, 0, 3, stop);
            throwTool(stage);
            stage.live(4 * Stage.SECOND);
            stage.helper.assertValueEqual(stage.gone(row), box(0, 0, 0, 0, 0, 2), "broken before " + stop);
        }
    }

    private static void sandalsLetAxesStripLogs(Stage stage) {
        stage.hold(talented(BodyType.AXE, SpiritKind.SANDALS, HAPPY));
        stage.set(0, 0, 0, Blocks.OAK_LOG);
        stage.live(1);
        stage.player.setShiftKeyDown(true);
        var hit = (BlockHitResult) stage.player.pick(5, 1, false);
        stage.player.gameMode.useItemOn(stage.player, stage.player.level(), stage.player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        stage.helper.assertValueEqual(stage.get(0, 0, 0), Blocks.STRIPPED_OAK_LOG, "log");
        stage.helper.assertFalse(isFlying(stage), "flew although there was a log to strip");
    }
}

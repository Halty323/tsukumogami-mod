package io.github.halty323.tsukumogami.test;

import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.ruin.RelicSpotBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** The house where the fire burns and nobody is at home. */
final class WarmHouseTest {
    private static final String HOUSE = "warm_house";

    private WarmHouseTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("only_one_can_be_taken", inWarmHouse(WarmHouseTest::onlyOneCanBeTaken));
        tests.put("lights_go_out_at_once", inWarmHouse(WarmHouseTest::lightsGoOutAtOnce));
        tests.put("player_blocks_stay", inWarmHouse(WarmHouseTest::playerBlocksStay));
        tests.put("lucky_spirit_is_happy", inWarmHouse(WarmHouseTest::luckySpiritIsHappy));
        tests.put("empty_farmhouse_keeps_its_second_relic", Stage.on(WarmHouseTest::emptyFarmhouseKeepsItsSecondRelic));
    }

    private record Visit(Stage stage, BlockPos origin, List<RelicSpotBlockEntity> relics) {
        void take(int number) {
            RelicSpotTest.use(stage.player, relics.get(number).getBlockPos());
        }

        long count(Predicate<BlockState> wanted) {
            long count = 0;
            for (var pos : RuinTest.blocks(stage.helper, HOUSE, origin)) if (wanted.test(stage.helper.getLevel().getBlockState(pos))) count++;
            return count;
        }
    }

    private static Consumer<GameTestHelper> inWarmHouse(Consumer<Visit> test) {
        return Stage.on(stage -> {
            var origin = RuinTest.place(stage.helper, HOUSE, RuinTest.withProcessors(stage.helper, HOUSE));
            try {
                var relics = RuinTest.relics(stage.helper, HOUSE, origin);
                stage.helper.assertValueEqual(relics.size(), 2, "relics in the warm house");
                stage.player.setPos(Vec3.atCenterOf(relics.getFirst().getBlockPos()));
                test.accept(new Visit(stage, origin, relics));
            } finally {
                RuinTest.clear(stage.helper, HOUSE, origin);
            }
        });
    }

    private static boolean isLit(BlockState state) {
        return state.getOptionalValue(BlockStateProperties.LIT).orElse(false) || state.is(Blocks.LANTERN);
    }

    private static void onlyOneCanBeTaken(Visit visit) {
        var helper = visit.stage().helper;
        var first = visit.relics().getFirst().getBlockPos();
        var second = visit.relics().getLast().getBlockPos();
        helper.assertTrue(first.distManhattan(second) == 1, "They don't lie side by side");
        visit.take(1);
        visit.take(0);
        helper.assertValueEqual(SpiritItems.carriedBy(visit.stage().player).size(), 1, "spirits from the warm house");
        helper.assertTrue(helper.getLevel().getBlockState(first).isAir(), "The other one is still there");
    }

    private static void lightsGoOutAtOnce(Visit visit) {
        var helper = visit.stage().helper;
        helper.assertTrue(visit.count(WarmHouseTest::isLit) > 4, "It isn't a warm house");
        helper.assertTrue(visit.count(state -> state.is(Blocks.CAKE)) > 0, "There's no food");
        visit.take(0);
        helper.assertValueEqual(visit.count(WarmHouseTest::isLit), 0L, "lights");
        helper.assertValueEqual(visit.count(state -> state.is(Blocks.CAKE)), 0L, "food");
        helper.assertTrue(visit.count(state -> state.is(Blocks.CAMPFIRE)) > 0, "The hearth is gone");
    }

    private static void playerBlocksStay(Visit visit) {
        var helper = visit.stage().helper;
        var level = helper.getLevel();
        BlockPos candle = null;
        BlockPos free = null;
        for (var pos : RuinTest.blocks(helper, HOUSE, visit.origin())) {
            var state = level.getBlockState(pos);
            if (state.is(Blocks.CANDLE)) candle = pos.immutable();
            if (free == null && state.isAir() && level.getBlockState(pos.below()).isAir()) free = pos.immutable();
        }
        // One light of their own, and one that they have changed.
        level.setBlock(free, Blocks.LANTERN.defaultBlockState(), 2 | 16);
        var changed = level.getBlockState(candle).setValue(CandleBlock.CANDLES, 4);
        level.setBlock(candle, changed, 2 | 16);
        visit.take(0);
        helper.assertTrue(level.getBlockState(free).is(Blocks.LANTERN), "The player's lantern is gone");
        helper.assertValueEqual(level.getBlockState(candle), changed, "the candles that the player has added to");
    }

    private static void luckySpiritIsHappy(Visit visit) {
        visit.take(0);
        var spirit = SpiritItems.spiritOf(visit.stage().player.getMainHandItem()).orElseThrow();
        visit.stage().helper.assertValueEqual(spirit.mood(), Stage.HAPPY, "mood");
        visit.stage().helper.assertValueEqual(spirit.wishesKnown(), 3, "wishes that are known");
    }

    private static void emptyFarmhouseKeepsItsSecondRelic(Stage stage) {
        var house = RuinTest.FARMHOUSES.getFirst();
        var origin = RuinTest.place(stage.helper, house, RuinTest.withProcessors(stage.helper, "weathering"));
        try {
            for (var relic : RuinTest.relics(stage.helper, house, origin)) {
                stage.player.setPos(Vec3.atCenterOf(relic.getBlockPos()));
                RelicSpotTest.use(stage.player, relic.getBlockPos());
            }
            stage.helper.assertValueEqual(SpiritItems.carriedBy(stage.player).size(), 2, "spirits from an empty farmhouse");
        } finally {
            RuinTest.clear(stage.helper, house, origin);
        }
    }
}

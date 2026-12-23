package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.BenchTest.spiritGear;
import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Growth;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.core.Place;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.growth.GrowthItems;
import io.github.halty323.tsukumogami.game.growth.WaterfallRitual;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class RitualGameTest {
    private static final long MORNING = 1_000;
    private static final long NIGHT = 18_000;
    private static final int LISTENING = 300;
    private static final int WASHING = 400;

    /** Every test gets its own spirit, because notebooks look for them all around the player. */
    private static int nextSpirit = 1_000;

    private RitualGameTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        add(tests, "tofu_takes_the_parts_in_order", Scene::tofuTakesThePartsInOrder);
        add(tests, "wrong_order_costs_nothing", Scene::wrongOrderCostsNothing);
        add(tests, "broken_tofu_gives_the_parts_back", Scene::brokenTofuGivesThePartsBack);
        add(tests, "waterfall_needs_the_height", Scene::waterfallNeedsTheHeight);
        add(tests, "waterfall_works_in_a_pool_and_on_armor", Scene::waterfallWorksInAPool);
        add(tests, "waterfall_needs_the_time_of_day", Scene::waterfallNeedsTheTime);
        add(tests, "still_water_does_not_count", Scene::stillWaterDoesNotCount);
        add(tests, "leaving_the_waterfall_starts_over", Scene::leavingTheWaterfallStartsOver);
        add(tests, "nobody_drowns_during_the_ritual", Scene::nobodyDrowns);
        add(tests, "remembered_place_ignores_height", Scene::rememberedPlaceIgnoresHeight);
        add(tests, "wrong_place_does_not_count", Scene::wrongPlaceDoesNotCount);
        add(tests, "leaving_the_remembered_place_starts_over", Scene::leavingThePlaceStartsOver);
        add(tests, "friends_may_come_closer_to_the_shrine", Scene::friendsMayComeCloser);
        add(tests, "last_candle_makes_it_legendary", Scene::lastCandleMakesItLegendary);
        add(tests, "friends_share_an_evening_of_tales", Scene::friendsShareAnEvening);
        add(tests, "leaving_the_last_candle_costs_nothing", Scene::leavingTheLastCandleCostsNothing);
        add(tests, "each_candle_tells_one_tale", Scene::eachCandleTellsOneTale);
        add(tests, "too_few_candles_stay_lit", Scene::tooFewCandlesStayLit);
        add(tests, "candles_are_just_candles_by_day", Scene::candlesAreJustCandlesByDay);
        add(tests, "broken_shrine_keeps_the_growth", Scene::brokenShrineKeepsTheGrowth);
        add(tests, "terror_switch_is_respected", Scene::terrorSwitchIsRespected);
        add(tests, "no_ritual_without_a_fortune", Scene::noRitualWithoutAFortune);
        add(tests, "no_ritual_for_an_unhappy_spirit", Scene::noRitualForAnUnhappySpirit);
    }

    private static void add(Map<String, Consumer<GameTestHelper>> tests, String name, Consumer<Scene> test) {
        tests.put(name, withPlayer((helper, player) -> {
            var scene = new Scene(helper, player, helper.absolutePos(new BlockPos(0, 30, 0)));
            scene.clear();
            long before = helper.getLevel().getDefaultClockTime();
            try {
                test.accept(scene);
            } finally {
                scene.setTime(before);
                scene.clear();
            }
        }));
    }

    /** Gear that has been used enough and is happy, with this ritual chosen. */
    static ItemStack ready(BodyType type, Rarity rarity, Ritual ritual) {
        var stack = used(type, rarity);
        stack.set(ModComponents.GROWTH.get(), GrowthTracker.growthOf(stack).withRitual(ritual));
        return stack;
    }

    static ItemStack used(BodyType type, Rarity rarity) {
        var stack = spiritGear(type, SpiritKind.LANTERN, nextSpirit++);
        SpiritItems.update(stack, spirit -> spirit.withMood(50));
        stack.set(ModComponents.GROWTH.get(), new Growth(rarity, rarity.usedTicksNeeded()));
        return stack;
    }

    static Growth growth(ItemStack stack) {
        return GrowthTracker.growthOf(stack);
    }

    /** The shrine is at {@code center}, high up in the air. */
    record Scene(GameTestHelper helper, ServerPlayer player, BlockPos center) {
        void clear() {
            for (var pos : BlockPos.betweenClosed(center.offset(-6, -2, -6), center.offset(6, 12, 6))) {
                if (helper.getLevel().getBlockEntity(pos) instanceof SmallShrineBlockEntity shrine) shrine.setItem(ItemStack.EMPTY);
                if (!helper.getLevel().getBlockState(pos).isAir()) {
                    helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
                }
            }
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(8)).forEach(ItemEntity::discard);
        }

        void setTime(long time) {
            var level = helper.getLevel();
            level.clockManager().setTotalTicks(level.dimensionType().defaultClock().orElseThrow(), time);
        }

        void put(BlockPos pos, BlockState state) {
            // Without telling the neighbours, so water stays where it is.
            helper.getLevel().setBlock(pos, state, 2 | 16);
        }

        SmallShrineBlockEntity shrine(ItemStack item) {
            var shrine = ShrineTest.shrine(helper, center);
            shrine.setItem(item);
            stand(center.south(2));
            return shrine;
        }

        void stand(BlockPos feet) {
            player.setPos(Vec3.atBottomCenterOf(feet));
        }

        void check(ItemStack stack, Rarity expected, String when) {
            helper.assertValueEqual(growth(stack).rarity(), expected, "rarity " + when);
        }

        // Thanks

        /** Made of iron, wood and string. */
        private static final Ritual THANKS = new Ritual.Thanks(List.of(PartSlot.BINDING, PartSlot.MAIN, PartSlot.SECOND));

        BlockPos tofu() {
            var pos = center.east();
            helper.getLevel().setBlockAndUpdate(pos, GrowthItems.TOFU.get().defaultBlockState());
            return pos;
        }

        /** @return how many are left in the hand of the two that were there */
        int lay(BlockPos tofu, Item item) {
            var held = new ItemStack(item, 2);
            ShrineTest.use(player, tofu, held);
            return held.getCount();
        }

        void tofuTakesThePartsInOrder() {
            var shrine = shrine(ready(BodyType.PICKAXE, Rarity.COMMON, THANKS));
            var tofu = tofu();
            helper.assertValueEqual(lay(tofu, Items.STRING), 1, "string left");
            helper.assertValueEqual(lay(tofu, Items.IRON_INGOT), 1, "iron left");
            check(shrine.item(), Rarity.COMMON, "before the last part");
            helper.assertValueEqual(lay(tofu, Items.BIRCH_PLANKS), 1, "planks left");
            check(shrine.item(), Rarity.UNCOMMON, "after the last part");
            helper.assertValueEqual(growth(shrine.item()), new Growth(Rarity.UNCOMMON, 0), "growth");
            var spirit = SpiritItems.spiritOf(shrine.item()).orElseThrow();
            helper.assertValueEqual(spirit.mood(), 60, "mood");
            helper.assertValueEqual(spirit.memories().getLast().type(), MemoryType.GREW, "memory");
            helper.assertTrue(spirit.memories().getLast().place().isPresent(), "the memory has no place");
            helper.assertTrue(helper.getLevel().getBlockState(tofu).isAir(), "the tofu is still there");
            helper.assertTrue(itemsOnTheGround().isEmpty(), "something came back");
        }

        List<Item> itemsOnTheGround() {
            var found = new ArrayList<Item>();
            for (var entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(8))) {
                for (int i = 0; i < entity.getItem().getCount(); i++) found.add(entity.getItem().getItem());
            }
            return found;
        }

        void wrongOrderCostsNothing() {
            var shrine = shrine(ready(BodyType.PICKAXE, Rarity.COMMON, THANKS));
            var tofu = tofu();
            helper.assertValueEqual(lay(tofu, Items.IRON_INGOT), 2, "iron left, although string comes first");
            helper.assertValueEqual(lay(tofu, Items.STRING), 1, "string left");
            helper.assertValueEqual(lay(tofu, Items.STRING), 2, "string left the second time");
            helper.assertValueEqual(lay(tofu, Items.GOLD_INGOT), 2, "gold left");
            helper.assertValueEqual(lay(tofu, Items.IRON_INGOT), 1, "iron left");
            lay(tofu, Items.OAK_PLANKS);
            check(shrine.item(), Rarity.UNCOMMON, "in the end");
        }

        void brokenTofuGivesThePartsBack() {
            shrine(ready(BodyType.PICKAXE, Rarity.COMMON, THANKS));
            var tofu = tofu();
            lay(tofu, Items.STRING);
            lay(tofu, Items.IRON_INGOT);
            helper.getLevel().destroyBlock(tofu, false);
            var back = itemsOnTheGround();
            helper.assertTrue(back.size() == 2 && back.contains(Items.STRING) && back.contains(Items.IRON_INGOT), "came back: " + back);

            tofu = tofu();
            lay(tofu, Items.STRING);
            ShrineTest.use(player, tofu, ItemStack.EMPTY);
            helper.assertTrue(player.getInventory().contains(stack -> stack.is(Items.STRING)), "can't take it back by hand");
        }

        // Waterfall

        private static final Ritual WATERFALL = new Ritual.Waterfall(Ritual.TimeOfDay.MORNING, 6);

        /** A column of falling water, starting at the feet of a player who stands at {@code center}. */
        void waterfall(int height) {
            for (int y = 0; y < height; y++) put(center.above(y), falling());
            put(center.above(height), Blocks.WATER.defaultBlockState());
            stand(center);
        }

        static BlockState falling() {
            return Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);
        }

        void wash(int ticks) {
            for (int i = 0; i < ticks; i++) WaterfallRitual.tick(player);
        }

        ItemStack hold(ItemStack stack) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            return stack;
        }

        void waterfallNeedsTheHeight() {
            setTime(MORNING);
            var sword = hold(ready(BodyType.SWORD, Rarity.UNCOMMON, WATERFALL));
            waterfall(5);
            wash(2 * WASHING);
            check(sword, Rarity.UNCOMMON, "under five blocks of water");
            waterfall(6);
            wash(WASHING - 1);
            check(sword, Rarity.UNCOMMON, "too early");
            wash(1);
            check(sword, Rarity.RARE, "after 20 seconds");
        }

        /** Most waterfalls end in water that doesn't fall. */
        void waterfallWorksInAPool() {
            setTime(MORNING);
            var boots = ready(BodyType.BOOTS, Rarity.UNCOMMON, WATERFALL);
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, boots);
            waterfall(7);
            put(center, Blocks.WATER.defaultBlockState());
            wash(WASHING);
            check(boots, Rarity.RARE, "with the feet in a pool");
        }

        void waterfallNeedsTheTime() {
            var sword = hold(ready(BodyType.SWORD, Rarity.UNCOMMON, WATERFALL));
            waterfall(6);
            for (long time : List.of(6_000L, 12_000L, NIGHT)) {
                setTime(time);
                wash(2 * WASHING);
                check(sword, Rarity.UNCOMMON, "at " + time);
            }
        }

        void stillWaterDoesNotCount() {
            setTime(MORNING);
            var sword = hold(ready(BodyType.SWORD, Rarity.UNCOMMON, WATERFALL));
            for (int y = 0; y < 10; y++) put(center.above(y), Blocks.WATER.defaultBlockState());
            stand(center);
            wash(2 * WASHING);
            check(sword, Rarity.UNCOMMON, "in deep water");
        }

        void leavingTheWaterfallStartsOver() {
            setTime(MORNING);
            var sword = hold(ready(BodyType.SWORD, Rarity.UNCOMMON, WATERFALL));
            waterfall(6);
            wash(WASHING - 1);
            stand(center.south(3));
            wash(100);
            stand(center);
            wash(WASHING - 1);
            check(sword, Rarity.UNCOMMON, "after leaving");
            helper.assertTrue(growth(sword).isUsedEnough(), "growth was lost");
            wash(1);
            check(sword, Rarity.RARE, "after the second try");
        }

        void nobodyDrowns() {
            setTime(MORNING);
            hold(ready(BodyType.SWORD, Rarity.UNCOMMON, WATERFALL));
            waterfall(6);
            player.setAirSupply(5);
            wash(1);
            helper.assertValueEqual(player.getAirSupply(), player.getMaxAirSupply(), "air");
        }

        // Remembered place

        Ritual remembered(BlockPos pos) {
            return new Ritual.Remembered(Memories.placeOf(helper.getLevel(), pos), Optional.empty());
        }

        static void listen(SmallShrineBlockEntity shrine, int ticks) {
            for (int i = 0; i < ticks; i++) shrine.tick();
        }

        void rememberedPlaceIgnoresHeight() {
            var shrine = shrine(ready(BodyType.AXE, Rarity.RARE, remembered(center.offset(10, -200, 10))));
            listen(shrine, LISTENING - 1);
            check(shrine.item(), Rarity.RARE, "too early");
            listen(shrine, 1);
            check(shrine.item(), Rarity.EPIC, "after 15 seconds");
        }

        void wrongPlaceDoesNotCount() {
            var elsewhere = new Place("minecraft:the_nether", center.getX(), center.getY(), center.getZ());
            for (var ritual : List.of(remembered(center.east(17)), new Ritual.Remembered(elsewhere, Optional.empty()))) {
                var shrine = shrine(ready(BodyType.AXE, Rarity.RARE, ritual));
                listen(shrine, 2 * LISTENING);
                check(shrine.item(), Rarity.RARE, "somewhere else");
            }
        }

        void leavingThePlaceStartsOver() {
            var shrine = shrine(ready(BodyType.AXE, Rarity.RARE, remembered(center)));
            listen(shrine, LISTENING - 1);
            stand(center.south(40));
            listen(shrine, 1);
            stand(center.south(2));
            listen(shrine, LISTENING - 1);
            check(shrine.item(), Rarity.RARE, "after leaving");
            listen(shrine, 1);
            check(shrine.item(), Rarity.EPIC, "after the second try");
        }

        /** Runs a test with a second player, who stands right beside the shrine. */
        void withFriend(Consumer<ServerPlayer> test) {
            @SuppressWarnings("removal")
            var friend = helper.makeMockServerPlayerInLevel();
            try {
                friend.setGameMode(GameType.SURVIVAL);
                friend.getInventory().clearContent();
                friend.setPos(Vec3.atBottomCenterOf(center.north()));
                test.accept(friend);
            } finally {
                helper.getLevel().getServer().getPlayerList().remove(friend);
            }
        }

        void friendsMayComeCloser() {
            var shrine = shrine(ready(BodyType.AXE, Rarity.RARE, remembered(center)));
            listen(shrine, LISTENING / 2);
            withFriend(friend -> {
                listen(shrine, LISTENING / 4);
                // The friend goes on listening when the first one leaves.
                stand(center.south(40));
                listen(shrine, LISTENING - LISTENING / 2 - LISTENING / 4 - 1);
                check(shrine.item(), Rarity.RARE, "too early");
                listen(shrine, 1);
                check(shrine.item(), Rarity.EPIC, "after 15 seconds");
            });
        }

        // Tales

        private static final int CANDLES = 7;
        private static final Ritual TALES = new Ritual.Tales(CANDLES);

        BlockPos candle(int number) {
            return center.offset(number % 5 - 2, 0, 3 + number / 5);
        }

        void light(int count) {
            for (int i = 0; i < count; i++) {
                put(candle(i), Blocks.CANDLE.defaultBlockState().setValue(AbstractCandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 1 + i % 4));
            }
        }

        boolean isLit(int number) {
            return AbstractCandleBlock.isLit(helper.getLevel().getBlockState(candle(number)));
        }

        void tell(int number) {
            ShrineTest.use(player, candle(number), ItemStack.EMPTY);
        }

        SmallShrineBlockEntity evening(int candles) {
            setTime(NIGHT);
            light(candles);
            return shrine(ready(BodyType.HELMET, Rarity.EPIC, TALES));
        }

        void lastCandleMakesItLegendary() {
            var shrine = evening(CANDLES + 1);
            for (int i = 0; i < CANDLES - 1; i++) {
                tell(i);
                helper.assertFalse(isLit(i), "candle " + i + " still burns");
            }
            check(shrine.item(), Rarity.EPIC, "before the last tale");
            tell(CANDLES - 1);
            check(shrine.item(), Rarity.LEGENDARY, "after the last tale");
            helper.assertFalse(isLit(CANDLES), "another candle still burns");
            helper.assertTrue(shrine.item().has(ModComponents.EXPRESSION.get()), "it doesn't stare");
        }

        void friendsShareAnEvening() {
            var shrine = evening(CANDLES);
            withFriend(friend -> {
                for (int i = 0; i < CANDLES; i++) {
                    // The first one leaves early, and the friend stays until the end.
                    if (i == CANDLES - 2) stand(center.south(40));
                    shrine.tick();
                    if (i < CANDLES - 2 && i % 2 == 0) tell(i);
                    else ShrineTest.use(friend, candle(i), ItemStack.EMPTY);
                    helper.assertFalse(isLit(i), "candle " + i + " still burns");
                }
                check(shrine.item(), Rarity.LEGENDARY, "after the last tale");
            });
        }

        void leavingTheLastCandleCostsNothing() {
            var shrine = evening(CANDLES);
            for (int i = 0; i < CANDLES - 1; i++) tell(i);
            var before = growth(shrine.item());
            stand(center.south(40));
            shrine.tick();
            helper.assertValueEqual(growth(shrine.item()), before, "growth");
            helper.assertTrue(isLit(CANDLES - 1), "the last candle went out");
            // The evening is over, so the last candle alone is not enough any more.
            stand(center.south(2));
            tell(CANDLES - 1);
            check(shrine.item(), Rarity.EPIC, "after coming back");
            light(CANDLES);
            for (int i = 0; i < CANDLES; i++) tell(i);
            check(shrine.item(), Rarity.LEGENDARY, "after another evening");
        }

        void eachCandleTellsOneTale() {
            var shrine = evening(CANDLES);
            for (int i = 0; i < 2 * CANDLES; i++) {
                light(CANDLES);
                tell(0);
            }
            check(shrine.item(), Rarity.EPIC, "after telling everything to one candle");
        }

        void tooFewCandlesStayLit() {
            evening(CANDLES - 1);
            tell(0);
            helper.assertTrue(isLit(0), "it went out although there are too few");
        }

        void candlesAreJustCandlesByDay() {
            var shrine = evening(CANDLES);
            setTime(MORNING);
            tell(0);
            helper.assertFalse(isLit(0), "can't be put out by day");
            for (int i = 1; i < CANDLES; i++) tell(i);
            check(shrine.item(), Rarity.EPIC, "by day");
        }

        void brokenShrineKeepsTheGrowth() {
            var shrine = evening(CANDLES);
            var before = shrine.item().copy();
            tell(0);
            helper.getLevel().destroyBlock(center, false);
            var dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(3));
            helper.assertValueEqual(dropped.size(), 1, "dropped items");
            helper.assertTrue(ItemStack.matches(dropped.getFirst().getItem(), before), "it changed");
        }

        void terrorSwitchIsRespected() {
            var terror = ServerConfig.terrorSwitch();
            terror.set(false);
            try {
                var shrine = evening(CANDLES);
                for (int i = 0; i < CANDLES; i++) tell(i);
                check(shrine.item(), Rarity.LEGENDARY, "without terror");
                helper.assertFalse(shrine.item().has(ModComponents.EXPRESSION.get()), "it stares");
            } finally {
                terror.set(true);
            }
        }

        // For all of them

        void noRitualWithoutAFortune() {
            var sword = hold(used(BodyType.SWORD, Rarity.UNCOMMON));
            setTime(MORNING);
            waterfall(8);
            wash(2 * WASHING);
            check(sword, Rarity.UNCOMMON, "without a fortune");
        }

        void noRitualForAnUnhappySpirit() {
            var axe = ready(BodyType.AXE, Rarity.RARE, remembered(center));
            SpiritItems.update(axe, spirit -> spirit.withMood(0));
            var shrine = shrine(axe);
            listen(shrine, 2 * LISTENING);
            check(shrine.item(), Rarity.RARE, "with a calm spirit");
        }
    }
}

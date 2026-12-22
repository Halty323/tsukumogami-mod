package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Wishes;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.CraftsmansBenchMenu;
import io.github.halty323.tsukumogami.game.shrine.Shrines;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class ShrineTest {
    private ShrineTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("shrine_holds_one_item", withPlayer(ShrineTest::shrineHoldsOneItem));
        tests.put("shrine_refuses_other_items", withPlayer(ShrineTest::shrineRefusesOtherItems));
        tests.put("three_offerings_teach_three_wishes", withPlayer(ShrineTest::threeOfferingsTeachThreeWishes));
        tests.put("offering_is_not_eaten_without_a_spirit", withPlayer(ShrineTest::offeringIsNotEatenWithoutASpirit));
        tests.put("offering_is_not_eaten_by_a_sleeping_spirit", withPlayer(ShrineTest::offeringIsNotEatenBySleepers));
        tests.put("fourth_offering_cheers_up_once_a_day", withPlayer(ShrineTest::fourthOfferingCheersUpOnceADay));
        tests.put("offering_gives_the_bowl_back", withPlayer(ShrineTest::offeringGivesTheBowlBack));
        tests.put("breaking_the_shrine_drops_the_item", withPlayer(ShrineTest::breakingTheShrineDropsTheItem));
        tests.put("shrine_survives_saving", withPlayer(ShrineTest::shrineSurvivesSaving));
        tests.put("hated_metal_upsets_the_spirit", withPlayer(ShrineTest::hatedMetalUpsetsTheSpirit));
        tests.put("loved_metal_cheers_the_spirit_up", withPlayer(ShrineTest::lovedMetalCheersTheSpiritUp));
    }

    static SmallShrineBlockEntity shrine(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().setBlockAndUpdate(pos, Shrines.SMALL_SHRINE.get().defaultBlockState());
        return (SmallShrineBlockEntity) helper.getLevel().getBlockEntity(pos);
    }

    private static SmallShrineBlockEntity shrine(GameTestHelper helper) {
        return shrine(helper, helper.absolutePos(BlockPos.ZERO));
    }

    /** Uses the block the way a real player does. */
    static void use(ServerPlayer player, BlockPos pos, ItemStack held) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, player.level(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static void offer(ServerPlayer player, SmallShrineBlockEntity shrine, Item food) {
        use(player, shrine.getBlockPos(), new ItemStack(food));
    }

    private static ItemStack sword() {
        return BenchTest.spiritGear(BodyType.SWORD, SpiritKind.LANTERN, 1);
    }

    private static void shrineHoldsOneItem(GameTestHelper helper, ServerPlayer player) {
        var shrine = shrine(helper);
        var sword = sword();
        use(player, shrine.getBlockPos(), sword.copy());
        helper.assertTrue(ItemStack.matches(shrine.item(), sword), "not on the shrine");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "still in the hand");

        var second = sword();
        use(player, shrine.getBlockPos(), second);
        helper.assertTrue(player.getMainHandItem() == second, "second item is gone");
        helper.assertTrue(ItemStack.matches(shrine.item(), sword), "first item is gone");

        use(player, shrine.getBlockPos(), ItemStack.EMPTY);
        helper.assertTrue(ItemStack.matches(player.getMainHandItem(), sword), "didn't get it back");
        helper.assertTrue(shrine.item().isEmpty(), "still on the shrine");
    }

    private static void shrineRefusesOtherItems(GameTestHelper helper, ServerPlayer player) {
        var shrine = shrine(helper);
        offer(player, shrine, Items.STICK);
        helper.assertTrue(shrine.item().isEmpty() && player.getMainHandItem().is(Items.STICK), "took a stick");
    }

    private static void threeOfferingsTeachThreeWishes(GameTestHelper helper, ServerPlayer player) {
        var shrine = shrine(helper);
        use(player, shrine.getBlockPos(), sword());
        for (int known = 1; known <= 3; known++) {
            offer(player, shrine, Items.BREAD);
            helper.assertTrue(player.getMainHandItem().isEmpty(), "bread wasn't eaten");
            helper.assertValueEqual(SpiritItems.spiritOf(shrine.item()).orElseThrow().wishesKnown(), known, "wishes known");
        }
    }

    private static void offeringIsNotEatenWithoutASpirit(GameTestHelper helper, ServerPlayer player) {
        var shrine = shrine(helper);
        offer(player, shrine, Items.BREAD);
        helper.assertTrue(player.getMainHandItem().is(Items.BREAD), "eaten by an empty shrine");
        use(player, shrine.getBlockPos(), BenchTest.gear(BodyType.SWORD, "iron", "wood", "string"));
        offer(player, shrine, Items.BREAD);
        helper.assertTrue(player.getMainHandItem().is(Items.BREAD), "eaten by an empty sword");
    }

    private static void offeringIsNotEatenBySleepers(GameTestHelper helper, ServerPlayer player) {
        var shrine = shrine(helper);
        var sword = sword();
        player.getInventory().setItem(5, sword);
        SleepTest.wearOut(player, sword);
        use(player, shrine.getBlockPos(), player.getInventory().removeItemNoUpdate(5));
        offer(player, shrine, Items.BREAD);
        helper.assertTrue(player.getMainHandItem().is(Items.BREAD), "eaten asleep");
    }

    private static void fourthOfferingCheersUpOnceADay(GameTestHelper helper, ServerPlayer player) {
        var shrine = shrine(helper);
        var sword = sword();
        SpiritItems.update(sword, spirit -> spirit.withWishesKnown(3));
        use(player, shrine.getBlockPos(), sword);
        offer(player, shrine, Items.BREAD);
        helper.assertValueEqual(SpiritItems.spiritOf(shrine.item()).orElseThrow().mood(), 5, "mood");
        offer(player, shrine, Items.BREAD);
        helper.assertValueEqual(SpiritItems.spiritOf(shrine.item()).orElseThrow().mood(), 5, "mood after the second one");
        helper.assertTrue(player.getMainHandItem().is(Items.BREAD), "second one was eaten");
    }

    private static void offeringGivesTheBowlBack(GameTestHelper helper, ServerPlayer player) {
        var shrine = shrine(helper);
        use(player, shrine.getBlockPos(), sword());
        offer(player, shrine, Items.MUSHROOM_STEW);
        helper.assertTrue(player.getInventory().contains(stack -> stack.is(Items.BOWL)), "no bowl");
    }

    private static void breakingTheShrineDropsTheItem(GameTestHelper helper, ServerPlayer player) {
        var shrine = shrine(helper);
        var pos = shrine.getBlockPos();
        use(player, pos, sword());
        helper.getLevel().destroyBlock(pos, true);
        var dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream()
                .filter(entity -> SpiritItems.spiritOf(entity.getItem()).isPresent()).count();
        helper.assertValueEqual(dropped, 1L, "dropped spirits");
    }

    private static void shrineSurvivesSaving(GameTestHelper helper, ServerPlayer player) {
        var shrine = shrine(helper);
        var sword = sword();
        use(player, shrine.getBlockPos(), sword.copy());
        var saved = shrine.saveWithFullMetadata(helper.getLevel().registryAccess());
        var loaded = (SmallShrineBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
                shrine.getBlockPos(), shrine.getBlockState(), saved, helper.getLevel().registryAccess());
        helper.assertTrue(ItemStack.matches(loaded.item(), sword), "changed by saving");
    }

    private static ItemStack withNewHead(ServerPlayer player, boolean loved) {
        var pickaxe = BenchTest.gear(BodyType.PICKAXE, "diamond", "wood", "string");
        SpiritItems.setSpirit(pickaxe, SpiritItems.spiritOf(sword()).orElseThrow());
        var wishes = Wishes.of(SpiritItems.spiritOf(pickaxe).orElseThrow().id());
        var metal = switch (loved ? wishes.loves() : wishes.hates()) {
            case COPPER -> Items.COPPER_INGOT;
            case IRON -> Items.IRON_INGOT;
            case GOLD -> Items.GOLD_INGOT;
        };
        var bench = new CraftsmansBenchMenu(1, player.getInventory(), ContainerLevelAccess.create(player.level(), player.blockPosition()));
        bench.getSlot(CraftsmansBenchMenu.GEAR).set(pickaxe);
        bench.getSlot(CraftsmansBenchMenu.MAIN).set(new ItemStack(metal, PartSlot.MAIN.amount(BodyType.PICKAXE)));
        return bench.getSlot(CraftsmansBenchMenu.RESULT).getItem();
    }

    private static void hatedMetalUpsetsTheSpirit(GameTestHelper helper, ServerPlayer player) {
        var spirit = SpiritItems.spiritOf(withNewHead(player, false)).orElseThrow();
        helper.assertValueEqual(spirit.mood(), -15, "mood");
        helper.assertValueEqual(spirit.memories().getLast().type(), MemoryType.PART_SWAPPED, "memory");
    }

    private static void lovedMetalCheersTheSpiritUp(GameTestHelper helper, ServerPlayer player) {
        var spirit = SpiritItems.spiritOf(withNewHead(player, true)).orElseThrow();
        helper.assertValueEqual(spirit.mood(), 10, "mood");
        helper.assertTrue(spirit.memories().isEmpty(), "it has nothing to complain about");
    }
}

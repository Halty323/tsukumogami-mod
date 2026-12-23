package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.BenchTest.gear;
import static io.github.halty323.tsukumogami.test.BenchTest.spiritGear;
import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.power.LanternPower;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

final class PowerTest {
    private static final Map<EquipmentSlot, BodyType> SUIT = Map.of(EquipmentSlot.HEAD, BodyType.HELMET,
            EquipmentSlot.CHEST, BodyType.CHESTPLATE, EquipmentSlot.LEGS, BodyType.LEGGINGS, EquipmentSlot.FEET, BodyType.BOOTS);

    private PowerTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("broom_puts_drops_in_the_inventory", withPlayer(PowerTest::broomPutsDropsInTheInventory));
        tests.put("broom_sword_collects_what_monsters_drop", withPlayer(PowerTest::broomSwordCollects));
        tests.put("full_inventory_drops_the_rest", withPlayer(PowerTest::fullInventoryDropsTheRest));
        tests.put("no_spirit_no_power", withPlayer(PowerTest::noSpiritNoPower));
        tests.put("sleeping_gear_has_no_power", withPlayer(PowerTest::sleepingGearHasNoPower));
        tests.put("arrows_are_swept_about_as_often_as_planned", withPlayer(PowerTest::arrowsAreSwept));
        tests.put("a_swept_arrow_does_not_come_back", withPlayer(PowerTest::aSweptArrowDoesNotComeBack));
        tests.put("other_projectiles_hit_as_usual", withPlayer(PowerTest::otherProjectilesHit));
        tests.put("lantern_power_grows_with_mood_and_pieces", withPlayer(PowerTest::lanternPowerGrows));
        tests.put("switched_off_means_off", withPlayer(PowerTest::switchedOffMeansOff));
    }

    static void wearSuit(ServerPlayer player, SpiritKind kind) {
        SUIT.forEach((slot, type) -> player.setItemSlot(slot, spiritGear(type, kind, type.ordinal())));
    }

    private static void hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    /** As if the player had just broken a block of diamond ore. */
    private static void mineOre(GameTestHelper helper, ServerPlayer player) {
        Block.dropResources(Blocks.DIAMOND_ORE.defaultBlockState(), helper.getLevel(), helper.absolutePos(BlockPos.ZERO.above()),
                null, player, player.getMainHandItem());
    }

    private static List<ItemEntity> itemsOnTheGround(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO.above())).inflate(2));
    }

    private static int diamondsOnTheGround(GameTestHelper helper) {
        var found = itemsOnTheGround(helper);
        found.forEach(ItemEntity::discard);
        return found.stream().map(ItemEntity::getItem).filter(stack -> stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
    }

    private static void check(GameTestHelper helper, ServerPlayer player, int carried, int onTheGround, String when) {
        helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), carried, "carried diamonds " + when);
        helper.assertValueEqual(diamondsOnTheGround(helper), onTheGround, "diamonds on the ground " + when);
    }

    private static void broomPutsDropsInTheInventory(GameTestHelper helper, ServerPlayer player) {
        hold(player, spiritGear(BodyType.PICKAXE, SpiritKind.BROOM, 1));
        mineOre(helper, player);
        check(helper, player, 1, 0, "with a broom spirit");
    }

    private static void broomSwordCollects(GameTestHelper helper, ServerPlayer player) {
        hold(player, spiritGear(BodyType.SWORD, SpiritKind.BROOM, 1));
        var cow = helper.spawn(EntityTypes.COW, BlockPos.ZERO.above());
        cow.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 100);
        helper.assertTrue(player.getInventory().countItem(Items.BEEF) > 0, "no beef in the inventory");
        helper.assertTrue(itemsOnTheGround(helper).isEmpty(), "something fell to the ground");
        helper.killAllEntities();
    }

    private static void fullInventoryDropsTheRest(GameTestHelper helper, ServerPlayer player) {
        for (int slot = 0; slot < 36; slot++) player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        hold(player, spiritGear(BodyType.PICKAXE, SpiritKind.BROOM, 1));
        mineOre(helper, player);
        check(helper, player, 0, 1, "with a full inventory");
        player.getInventory().setItem(5, new ItemStack(Items.DIAMOND, 63));
        mineOre(helper, player);
        check(helper, player, 64, 0, "with room for one");
        mineOre(helper, player);
        check(helper, player, 64, 1, "when that is full too");
    }

    private static void noSpiritNoPower(GameTestHelper helper, ServerPlayer player) {
        hold(player, gear(BodyType.PICKAXE, "iron", "wood", "string"));
        mineOre(helper, player);
        check(helper, player, 0, 1, "without a spirit");
        helper.assertValueEqual(LanternPower.oreRadius(player), 0, "ore radius");
        helper.assertValueEqual(LanternPower.monsterRadius(player), 0, "monster radius");
        helper.assertValueEqual(LanternPower.markTicks(player), 0, "mark");
        hold(player, spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 1));
        mineOre(helper, player);
        check(helper, player, 0, 1, "with a lantern spirit");
    }

    private static void sleepingGearHasNoPower(GameTestHelper helper, ServerPlayer player) {
        var broom = spiritGear(BodyType.PICKAXE, SpiritKind.BROOM, 1);
        SleepTest.wearOut(player, broom);
        hold(player, broom);
        Block.dropResources(Blocks.DIAMOND_ORE.defaultBlockState(), helper.getLevel(), helper.absolutePos(BlockPos.ZERO.above()),
                null, player, new ItemStack(Items.IRON_PICKAXE));
        check(helper, player, 0, 1, "while asleep");
        hold(player, SleepTest.asleep(player, BodyType.PICKAXE, 1));
        player.setItemSlot(EquipmentSlot.HEAD, SleepTest.asleep(player, BodyType.HELMET, 1));
        helper.assertValueEqual(LanternPower.oreRadius(player), 0, "ore radius");
        helper.assertValueEqual(LanternPower.monsterRadius(player), 0, "monster radius");
    }

    private static Arrow arrow(GameTestHelper helper) {
        var arrow = new Arrow(EntityTypes.ARROW, helper.getLevel());
        arrow.setDeltaMovement(new Vec3(1, 0, 0));
        return arrow;
    }

    private static boolean isSwept(ServerPlayer player, Projectile projectile) {
        return EventHooks.onProjectileImpact(projectile, new EntityHitResult(player));
    }

    private static final int ARROWS = 10_000;

    private static int swept(GameTestHelper helper, ServerPlayer player) {
        int swept = 0;
        for (int i = 0; i < ARROWS; i++) if (isSwept(player, arrow(helper))) swept++;
        return swept;
    }

    private static void arrowsAreSwept(GameTestHelper helper, ServerPlayer player) {
        helper.assertValueEqual(swept(helper, player), 0, "swept without armor");
        wearSuit(player, SpiritKind.LANTERN);
        helper.assertValueEqual(swept(helper, player), 0, "swept by lanterns");
        wearSuit(player, SpiritKind.BROOM);
        // Four calm brooms sweep 28%. With so many arrows, chance alone never gets near these limits.
        double swept = (double) swept(helper, player) / ARROWS;
        helper.assertTrue(swept > 0.25 && swept < 0.31, "swept " + swept);
    }

    private static void aSweptArrowDoesNotComeBack(GameTestHelper helper, ServerPlayer player) {
        wearSuit(player, SpiritKind.BROOM);
        var arrow = arrow(helper);
        while (!isSwept(player, arrow)) arrow = arrow(helper);
        helper.assertTrue(Math.abs(arrow.getDeltaMovement().x) < 0.01 && Math.abs(arrow.getDeltaMovement().z) > 0.1,
                "not turned aside: " + arrow.getDeltaMovement());
        for (int i = 0; i < 50; i++) helper.assertTrue(isSwept(player, arrow), "hit after all");
    }

    private static void otherProjectilesHit(GameTestHelper helper, ServerPlayer player) {
        wearSuit(player, SpiritKind.BROOM);
        for (int i = 0; i < 200; i++) {
            helper.assertFalse(isSwept(player, new Snowball(EntityTypes.SNOWBALL, helper.getLevel())), "swept a snowball");
        }
    }

    private static ItemStack lantern(BodyType type, int mood) {
        var stack = spiritGear(type, SpiritKind.LANTERN, 1);
        SpiritItems.setSpirit(stack, SpiritItems.spiritOf(stack).orElseThrow().withMood(mood));
        return stack;
    }

    private static void lanternPowerGrows(GameTestHelper helper, ServerPlayer player) {
        int[] moods = {-100, 0, 100};
        for (int i = 0; i < moods.length; i++) {
            hold(player, lantern(BodyType.SHOVEL, moods[i]));
            helper.assertValueEqual(LanternPower.oreRadius(player), new int[] {3, 5, 7}[i], "ore radius");
            helper.assertValueEqual(LanternPower.markTicks(player), 0, "mark with a shovel");
            hold(player, lantern(BodyType.SWORD, moods[i]));
            helper.assertValueEqual(LanternPower.oreRadius(player), 0, "ore radius of a sword");
            helper.assertValueEqual(LanternPower.markTicks(player), new int[] {100, 200, 300}[i], "mark");
            player.setItemSlot(EquipmentSlot.HEAD, lantern(BodyType.HELMET, moods[i]));
            helper.assertValueEqual(LanternPower.monsterRadius(player), new int[] {8, 12, 16}[i], "monster radius");
        }
        player.setItemSlot(EquipmentSlot.FEET, lantern(BodyType.BOOTS, -100));
        player.setItemSlot(EquipmentSlot.LEGS, spiritGear(BodyType.LEGGINGS, SpiritKind.BROOM, 1));
        helper.assertValueEqual(LanternPower.monsterRadius(player), 18, "radius of the happiest, and 2 for the other");
    }

    private static void switchedOffMeansOff(GameTestHelper helper, ServerPlayer player) {
        for (var power : ServerConfig.Power.values()) ServerConfig.switchFor(power).set(false);
        try {
            wearSuit(player, SpiritKind.BROOM);
            helper.assertValueEqual(swept(helper, player), 0, "swept arrows");
            hold(player, spiritGear(BodyType.PICKAXE, SpiritKind.BROOM, 1));
            mineOre(helper, player);
            check(helper, player, 0, 1, "when switched off");
            wearSuit(player, SpiritKind.LANTERN);
            hold(player, spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 1));
            helper.assertValueEqual(LanternPower.oreRadius(player), 0, "ore radius");
            helper.assertValueEqual(LanternPower.monsterRadius(player), 0, "monster radius");
            hold(player, spiritGear(BodyType.SWORD, SpiritKind.LANTERN, 1));
            helper.assertValueEqual(LanternPower.markTicks(player), 0, "mark");
        } finally {
            for (var power : ServerConfig.Power.values()) ServerConfig.switchFor(power).set(true);
        }
    }
}

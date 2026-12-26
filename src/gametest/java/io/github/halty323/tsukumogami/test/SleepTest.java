package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.BenchTest.gear;
import static io.github.halty323.tsukumogami.test.BenchTest.spiritGear;
import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Memory;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.Mischief;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.gear.GearRepair;
import io.github.halty323.tsukumogami.game.terror.Terror;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;

final class SleepTest {
    private SleepTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("gear_is_never_destroyed", withPlayer(SleepTest::gearIsNeverDestroyed));
        tests.put("falling_asleep_is_remembered_once", withPlayer(SleepTest::fallingAsleepIsRememberedOnce));
        tests.put("sleeping_pickaxe_mines_like_a_hand", withPlayer(SleepTest::sleepingPickaxeMinesLikeAHand));
        tests.put("sleeping_armor_protects_from_nothing", withPlayer(SleepTest::sleepingArmorProtectsFromNothing));
        tests.put("wakes_at_ten_percent", withPlayer(SleepTest::wakesAtTenPercent));
        tests.put("vine_binding_repairs_slowly", withPlayer(SleepTest::vineBindingRepairsSlowly));
        tests.put("anvil_repair_makes_happier", withPlayer(SleepTest::anvilRepairMakesHappier));
        tests.put("anvil_refuses_two_spirits", withPlayer(SleepTest::anvilRefusesTwoSpirits));
        tests.put("grindstone_refuses_two_spirits", withPlayer(SleepTest::grindstoneRefusesTwoSpirits));
        tests.put("unbreaking_still_works", withPlayer(SleepTest::unbreakingStillWorks));
        tests.put("sleeping_spirits_stay_out_of_mischief", withPlayer(SleepTest::sleepingSpiritsStayOutOfMischief));
    }

    /** Worn out in one hit, and one tick later. */
    static ItemStack asleep(ServerPlayer player, BodyType type, int seed) {
        var stack = spiritGear(type, SpiritKind.LANTERN, seed);
        wearOut(player, stack);
        return stack;
    }

    static void wearOut(ServerPlayer player, ItemStack stack) {
        stack.hurtAndBreak(10_000, player, EquipmentSlot.MAINHAND);
        tick(player, stack);
    }

    static void tick(ServerPlayer player, ItemStack stack) {
        stack.getItem().inventoryTick(stack, player.level(), player, null);
    }

    private static boolean isAsleep(ItemStack stack) {
        return stack.has(ModComponents.ASLEEP.get());
    }

    private static void gearIsNeverDestroyed(GameTestHelper helper, ServerPlayer player) {
        for (var stack : List.of(spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 1), gear(BodyType.BOOTS, "gold", "wool", "string"))) {
            stack.hurtAndBreak(10_000, player, EquipmentSlot.MAINHAND);
            helper.assertValueEqual(stack.getCount(), 1, "count");
            helper.assertValueEqual(stack.getDamageValue(), stack.getMaxDamage() - 1, "damage");
            tick(player, stack);
            helper.assertTrue(isAsleep(stack), "awake");
            stack.hurtAndBreak(10_000, player, EquipmentSlot.MAINHAND);
            stack.setDamageValue(99_999);
            helper.assertValueEqual(stack.getCount(), 1, "count after another hit");
            helper.assertFalse(stack.isBroken(), "broken");
        }
    }

    private static void fallingAsleepIsRememberedOnce(GameTestHelper helper, ServerPlayer player) {
        var stack = asleep(player, BodyType.PICKAXE, 1);
        tick(player, stack);
        stack.hurtAndBreak(5, player, EquipmentSlot.MAINHAND);
        tick(player, stack);
        var spirit = SpiritItems.spiritOf(stack).orElseThrow();
        helper.assertValueEqual(spirit.mood(), -15, "mood");
        helper.assertValueEqual(spirit.memories().stream().map(Memory::type).toList(), List.of(MemoryType.WORN_OUT), "memories");
    }

    private static void sleepingPickaxeMinesLikeAHand(GameTestHelper helper, ServerPlayer player) {
        var stack = asleep(player, BodyType.PICKAXE, 1);
        var stone = Blocks.STONE.defaultBlockState();
        helper.assertValueEqual(stack.getDestroySpeed(stone), 1F, "speed");
        helper.assertFalse(stack.isCorrectToolForDrops(stone), "still drops stone");
        helper.assertValueEqual(BenchTest.sum(stack, Attributes.ATTACK_DAMAGE), 0.0, "damage");
    }

    private static void sleepingArmorProtectsFromNothing(GameTestHelper helper, ServerPlayer player) {
        var stack = spiritGear(BodyType.CHESTPLATE, SpiritKind.LANTERN, 1);
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        stack.enchant(enchantments.getOrThrow(Enchantments.PROTECTION), 4);
        stack.enchant(enchantments.getOrThrow(Enchantments.MENDING), 1);
        wearOut(player, stack);
        helper.assertValueEqual(BenchTest.sum(stack, Attributes.ARMOR), 0.0, "armor");
        helper.assertValueEqual(stack.getEnchantmentLevel(enchantments.getOrThrow(Enchantments.PROTECTION)), 0, "protection");
        helper.assertValueEqual(stack.getEnchantmentLevel(enchantments.getOrThrow(Enchantments.MENDING)), 1, "mending");
        var active = stack.getAllEnchantments(enchantments);
        helper.assertValueEqual(active.size(), 1, "working enchantments");
        stack.setDamageValue(0);
        tick(player, stack);
        helper.assertValueEqual(BenchTest.sum(stack, Attributes.ARMOR), 6.0, "armor when awake again");
        helper.assertValueEqual(stack.getEnchantmentLevel(enchantments.getOrThrow(Enchantments.PROTECTION)), 4, "protection when awake");
    }

    private static void wakesAtTenPercent(GameTestHelper helper, ServerPlayer player) {
        var stack = asleep(player, BodyType.PICKAXE, 1);
        stack.setDamageValue(226);
        tick(player, stack);
        helper.assertTrue(isAsleep(stack), "awake with 24 of 250 left");
        stack.setDamageValue(225);
        tick(player, stack);
        helper.assertFalse(isAsleep(stack), "asleep with 25 of 250 left");
        helper.assertValueEqual(stack.getDestroySpeed(Blocks.STONE.defaultBlockState()), 6F, "speed");
        stack.setDamageValue(248);
        tick(player, stack);
        helper.assertFalse(isAsleep(stack), "asleep before it was worn out");
    }

    private static void vineBindingRepairsSlowly(GameTestHelper helper, ServerPlayer player) {
        var vine = gear(BodyType.PICKAXE, "iron", "wood", "vine");
        var string = gear(BodyType.PICKAXE, "iron", "wood", "string");
        long now = player.level().getGameTime();
        for (var stack : List.of(vine, string)) {
            stack.setDamageValue(100);
            for (int i = 0; i < 4_000; i++) GearRepair.repairItself(stack, now + i);
        }
        helper.assertValueEqual(vine.getDamageValue(), 90, "damage after 200 seconds");
        helper.assertValueEqual(string.getDamageValue(), 100, "damage without a vine");
    }

    private static AnvilMenu anvil(ServerPlayer player, ItemStack left, ItemStack right) {
        var anvil = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.create(player.level(), player.blockPosition()));
        player.giveExperienceLevels(50);
        anvil.getSlot(0).set(left);
        anvil.getSlot(1).set(right);
        return anvil;
    }

    private static void anvilRepairMakesHappier(GameTestHelper helper, ServerPlayer player) {
        var stack = spiritGear(BodyType.PICKAXE, SpiritKind.BROOM, 1);
        stack.setDamageValue(200);
        var anvil = anvil(player, stack, new ItemStack(Items.IRON_INGOT, 4));
        anvil.clicked(2, 0, ContainerInput.PICKUP, player);
        var repaired = anvil.getCarried();
        helper.assertTrue(repaired.is(GearItems.of(BodyType.PICKAXE)), "nothing came out");
        helper.assertValueEqual(repaired.getDamageValue(), 0, "damage");
        helper.assertValueEqual(SpiritItems.spiritOf(repaired).orElseThrow().mood(), 5, "mood");
    }

    private static void anvilRefusesTwoSpirits(GameTestHelper helper, ServerPlayer player) {
        var first = spiritGear(BodyType.PICKAXE, SpiritKind.BROOM, 1);
        var second = spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 2);
        first.setDamageValue(200);
        second.setDamageValue(200);
        var anvil = anvil(player, first, second);
        helper.assertTrue(anvil.getSlot(2).getItem().isEmpty(), "merged two spirits");
    }

    private static void grindstoneRefusesTwoSpirits(GameTestHelper helper, ServerPlayer player) {
        var grindstone = new GrindstoneMenu(1, player.getInventory(), ContainerLevelAccess.create(player.level(), player.blockPosition()));
        for (int slot = 0; slot < 2; slot++) {
            var stack = spiritGear(BodyType.PICKAXE, SpiritKind.BROOM, slot);
            stack.setDamageValue(200);
            grindstone.getSlot(slot).set(stack);
        }
        helper.assertTrue(grindstone.getSlot(2).getItem().isEmpty(), "merged two spirits");
    }

    private static void unbreakingStillWorks(GameTestHelper helper, ServerPlayer player) {
        var stack = gear(BodyType.PICKAXE, "diamond", "wood", "string");
        stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 3);
        for (int i = 0; i < 1_000; i++) stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        int damage = stack.getDamageValue();
        helper.assertTrue(damage > 170 && damage < 330, "damage after 1000 hits: " + damage);
    }

    private static void sleepingSpiritsStayOutOfMischief(GameTestHelper helper, ServerPlayer player) {
        var sleeping = asleep(player, BodyType.PICKAXE, 1);
        player.getInventory().setItem(0, sleeping);
        for (var kind : MischiefKind.values()) helper.assertFalse(Mischief.run(player, kind, new Random(1)), kind + " while asleep");
        var timers = new MischiefState(100, 100, 100, 100);
        player.setData(ModAttachments.MISCHIEF, timers);
        Mischief.tick(player);
        helper.assertValueEqual(player.getData(ModAttachments.MISCHIEF), timers, "timers");

        player.getInventory().setItem(1, SpiritItemTest.lantern());
        helper.assertFalse(Terror.stare(player, new Random(1)), "stared with one awake spirit");
        helper.assertTrue(Mischief.run(player, MischiefKind.CRYPTIC, new Random(1)), "the awake one can't talk");
        helper.assertFalse(sleeping.has(ModComponents.EXPRESSION.get()), "scared while asleep");
    }
}

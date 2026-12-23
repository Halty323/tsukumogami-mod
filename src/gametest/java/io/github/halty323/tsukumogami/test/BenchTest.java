package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.GearParts;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.SpiritFactory;
import io.github.halty323.tsukumogami.game.SpiritNamesFile;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.CraftsmansBenchMenu;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;

final class BenchTest {
    private BenchTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("bench_builds_an_iron_pickaxe", withPlayer(BenchTest::benchBuildsAnIronPickaxe));
        tests.put("bench_takes_the_right_amounts", withPlayer(BenchTest::benchTakesTheRightAmounts));
        tests.put("bench_needs_enough_material", withPlayer(BenchTest::benchNeedsEnoughMaterial));
        tests.put("shift_click_builds_only_one", withPlayer(BenchTest::shiftClickBuildsOnlyOne));
        tests.put("swap_keeps_spirit_name_and_enchantments", withPlayer(BenchTest::swapKeepsSpiritNameAndEnchantments));
        tests.put("swap_gives_the_old_material_back", withPlayer(BenchTest::swapGivesTheOldMaterialBack));
        tests.put("swap_keeps_the_damage_percentage", withPlayer(BenchTest::swapKeepsTheDamagePercentage));
        tests.put("swap_for_the_same_material_does_nothing", withPlayer(BenchTest::swapForTheSameMaterialDoesNothing));
        tests.put("closing_the_bench_returns_everything", withPlayer(BenchTest::closingTheBenchReturnsEverything));
        tests.put("gear_mines_like_minecrafts_own", BenchTest::gearMinesLikeMinecraftsOwn);
        tests.put("gear_protects_and_hits_like_minecrafts_own", BenchTest::gearProtectsLikeMinecraftsOwn);
        tests.put("gear_survives_saving", BenchTest::gearSurvivesSaving);
        tests.put("gear_can_be_enchanted", BenchTest::gearCanBeEnchanted);
    }

    static ItemStack gear(BodyType type, String main, String second, String binding) {
        return GearItems.create(type, new GearParts(main, second, binding), new Random(1));
    }

    /** An iron pickaxe, or an iron piece of armor, with a calm spirit. */
    static ItemStack spiritGear(BodyType type, SpiritKind kind, int seed) {
        var stack = gear(type, "iron", type.isTool() ? "wood" : "wool", "string");
        SpiritItems.setSpirit(stack, SpiritFactory.create(kind, SpiritNamesFile.names(), 0, new Random(seed)));
        return stack;
    }

    private static CraftsmansBenchMenu bench(ServerPlayer player) {
        return new CraftsmansBenchMenu(1, player.getInventory(),
                ContainerLevelAccess.create(player.level(), player.blockPosition()));
    }

    private static void put(CraftsmansBenchMenu bench, int slot, Item item, int count) {
        put(bench, slot, new ItemStack(item, count));
    }

    private static void put(CraftsmansBenchMenu bench, int slot, ItemStack stack) {
        bench.getSlot(slot).set(stack);
    }

    private static ItemStack result(CraftsmansBenchMenu bench) {
        return bench.getSlot(CraftsmansBenchMenu.RESULT).getItem();
    }

    private static ItemStack take(CraftsmansBenchMenu bench, ServerPlayer player) {
        bench.clicked(CraftsmansBenchMenu.RESULT, 0, ContainerInput.PICKUP, player);
        var taken = bench.getCarried();
        bench.setCarried(ItemStack.EMPTY);
        return taken;
    }

    private static void putIronPickaxeMaterials(CraftsmansBenchMenu bench, int more) {
        put(bench, CraftsmansBenchMenu.MAIN, Items.IRON_INGOT, 3 + more);
        put(bench, CraftsmansBenchMenu.SECOND, Items.BIRCH_PLANKS, 2 + more);
        put(bench, CraftsmansBenchMenu.BINDING, Items.STRING, 2 + more);
    }

    private static void benchBuildsAnIronPickaxe(GameTestHelper helper, ServerPlayer player) {
        var bench = bench(player);
        bench.clickMenuButton(player, 0);
        putIronPickaxeMaterials(bench, 0);
        var pickaxe = take(bench, player);
        helper.assertTrue(pickaxe.is(GearItems.of(BodyType.PICKAXE)), "not a pickaxe: " + pickaxe);
        helper.assertValueEqual(GearItems.partsOf(pickaxe), new GearParts("iron", "wood", "string"), "parts");
        helper.assertValueEqual(pickaxe.getMaxDamage(), 250, "durability");
        helper.assertTrue(pickaxe.get(ModComponents.BODY_LOOK.get()).parts().containsKey(LookLayer.PATTERN), "no look");
        helper.assertTrue(SpiritItems.spiritOf(pickaxe).isEmpty(), "new gear has no spirit");
    }

    private static void benchTakesTheRightAmounts(GameTestHelper helper, ServerPlayer player) {
        var bench = bench(player);
        var types = CraftsmansBenchMenu.TYPES;
        int[] main = {3, 3, 1, 2, 5, 8, 7, 4};
        for (int i = 0; i < types.size(); i++) {
            bench.clickMenuButton(player, i);
            put(bench, CraftsmansBenchMenu.MAIN, Items.GOLD_INGOT, 10);
            put(bench, CraftsmansBenchMenu.SECOND, Items.BAMBOO, 10);
            put(bench, CraftsmansBenchMenu.BINDING, Items.LEATHER, 10);
            helper.assertTrue(take(bench, player).is(GearItems.of(types.get(i))), "no " + types.get(i));
            helper.assertValueEqual(bench.getSlot(CraftsmansBenchMenu.MAIN).getItem().getCount(), 10 - main[i], types.get(i) + " main left");
            helper.assertValueEqual(bench.getSlot(CraftsmansBenchMenu.SECOND).getItem().getCount(), 8, "second left");
            helper.assertValueEqual(bench.getSlot(CraftsmansBenchMenu.BINDING).getItem().getCount(), 8, "binding left");
        }
    }

    private static void benchNeedsEnoughMaterial(GameTestHelper helper, ServerPlayer player) {
        var bench = bench(player);
        bench.clickMenuButton(player, 0);
        putIronPickaxeMaterials(bench, 0);
        put(bench, CraftsmansBenchMenu.MAIN, Items.IRON_INGOT, 2);
        helper.assertTrue(result(bench).isEmpty(), "built from two ingots");
        put(bench, CraftsmansBenchMenu.MAIN, Items.IRON_INGOT, 3);
        put(bench, CraftsmansBenchMenu.SECOND, Items.WOOL.white(), 2);
        helper.assertTrue(result(bench).isEmpty(), "a tool can't have a handle of wool");
    }

    private static void shiftClickBuildsOnlyOne(GameTestHelper helper, ServerPlayer player) {
        var bench = bench(player);
        bench.clickMenuButton(player, 0);
        putIronPickaxeMaterials(bench, 20);
        bench.clicked(CraftsmansBenchMenu.RESULT, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertValueEqual(player.getInventory().countItem(GearItems.of(BodyType.PICKAXE)), 1, "pickaxes");
        helper.assertValueEqual(bench.getSlot(CraftsmansBenchMenu.MAIN).getItem().getCount(), 20, "ingots left");
    }

    private static void swapKeepsSpiritNameAndEnchantments(GameTestHelper helper, ServerPlayer player) {
        var pickaxe = spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 7);
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        pickaxe.enchant(enchantments.getOrThrow(Enchantments.EFFICIENCY), 3);
        pickaxe.set(DataComponents.CUSTOM_NAME, Component.literal("Digger"));
        var bench = bench(player);
        put(bench, CraftsmansBenchMenu.GEAR, pickaxe.copy());
        put(bench, CraftsmansBenchMenu.MAIN, Items.DIAMOND, 3);
        var swapped = take(bench, player);
        helper.assertValueEqual(GearItems.partsOf(swapped), new GearParts("diamond", "wood", "string"), "parts");
        helper.assertValueEqual(swapped.getMaxDamage(), 1561, "durability");
        helper.assertValueEqual(SpiritItems.spiritOf(swapped), SpiritItems.spiritOf(pickaxe), "spirit");
        helper.assertValueEqual(swapped.getEnchantments(), pickaxe.getEnchantments(), "enchantments");
        helper.assertValueEqual(swapped.getCustomName(), pickaxe.getCustomName(), "name");
        helper.assertTrue(bench.getSlot(CraftsmansBenchMenu.GEAR).getItem().isEmpty(), "the old pickaxe is still there");
        var before = pickaxe.get(ModComponents.BODY_LOOK.get()).parts();
        var after = swapped.get(ModComponents.BODY_LOOK.get()).parts();
        helper.assertValueEqual(after.get(LookLayer.BODY), before.get(LookLayer.BODY), "look of the handle");
        helper.assertFalse(after.get(LookLayer.PATTERN).equals(before.get(LookLayer.PATTERN)), "the head looks the same");
    }

    private static void swapGivesTheOldMaterialBack(GameTestHelper helper, ServerPlayer player) {
        var bench = bench(player);
        put(bench, CraftsmansBenchMenu.GEAR, gear(BodyType.CHESTPLATE, "iron", "wool", "string"));
        put(bench, CraftsmansBenchMenu.MAIN, Items.COPPER_INGOT, 9);
        put(bench, CraftsmansBenchMenu.SECOND, Items.LEATHER, 2);
        var swapped = take(bench, player);
        helper.assertValueEqual(GearItems.partsOf(swapped), new GearParts("copper", "leather", "string"), "parts");
        helper.assertValueEqual(player.getInventory().countItem(Items.IRON_INGOT), 8, "iron back");
        helper.assertValueEqual(player.getInventory().countItem(Items.WOOL.white()), 2, "wool back");
        helper.assertValueEqual(player.getInventory().countItem(Items.STRING), 0, "string back");
        helper.assertValueEqual(bench.getSlot(CraftsmansBenchMenu.MAIN).getItem().getCount(), 1, "copper left");
    }

    private static void swapKeepsTheDamagePercentage(GameTestHelper helper, ServerPlayer player) {
        var sword = gear(BodyType.SWORD, "iron", "wood", "string");
        sword.setDamageValue(125);
        var bench = bench(player);
        put(bench, CraftsmansBenchMenu.GEAR, sword);
        put(bench, CraftsmansBenchMenu.MAIN, Items.GOLD_INGOT, 2);
        helper.assertValueEqual(result(bench).getDamageValue(), 16, "half of 32");
    }

    private static void swapForTheSameMaterialDoesNothing(GameTestHelper helper, ServerPlayer player) {
        var bench = bench(player);
        put(bench, CraftsmansBenchMenu.GEAR, gear(BodyType.SWORD, "iron", "wood", "string"));
        put(bench, CraftsmansBenchMenu.MAIN, Items.IRON_INGOT, 2);
        helper.assertTrue(result(bench).isEmpty(), "swapped iron for iron");
    }

    private static void closingTheBenchReturnsEverything(GameTestHelper helper, ServerPlayer player) {
        helper.setBlock(1, 1, 1, GearItems.BENCH.get());
        var bench = bench(player);
        put(bench, CraftsmansBenchMenu.GEAR, spiritGear(BodyType.AXE, SpiritKind.BROOM, 3));
        put(bench, CraftsmansBenchMenu.MAIN, Items.DIAMOND, 5);
        put(bench, CraftsmansBenchMenu.SECOND, Items.BONE, 6);
        put(bench, CraftsmansBenchMenu.BINDING, Items.VINE, 7);
        bench.removed(player);
        var inventory = player.getInventory();
        helper.assertValueEqual(inventory.countItem(GearItems.of(BodyType.AXE)), 1, "axes");
        helper.assertValueEqual(SpiritItems.carriedBy(player).size(), 1, "spirits");
        helper.assertValueEqual(inventory.countItem(Items.DIAMOND), 5, "diamonds");
        helper.assertValueEqual(inventory.countItem(Items.BONE), 6, "bones");
        helper.assertValueEqual(inventory.countItem(Items.VINE), 7, "vines");
    }

    private static void gearMinesLikeMinecraftsOwn(GameTestHelper helper) {
        record Pair(BodyType type, String metal, Item minecrafts) {}
        var pairs = new Pair[] {
                new Pair(BodyType.PICKAXE, "copper", Items.COPPER_PICKAXE), new Pair(BodyType.PICKAXE, "iron", Items.IRON_PICKAXE),
                new Pair(BodyType.PICKAXE, "gold", Items.GOLDEN_PICKAXE), new Pair(BodyType.PICKAXE, "diamond", Items.DIAMOND_PICKAXE),
                new Pair(BodyType.AXE, "copper", Items.COPPER_AXE), new Pair(BodyType.AXE, "diamond", Items.DIAMOND_AXE),
                new Pair(BodyType.SHOVEL, "iron", Items.IRON_SHOVEL), new Pair(BodyType.SWORD, "gold", Items.GOLDEN_SWORD)};
        var blocks = new net.minecraft.world.level.block.Block[] {Blocks.STONE, Blocks.OBSIDIAN, Blocks.DIAMOND_ORE, Blocks.GOLD_ORE,
                Blocks.OAK_LOG, Blocks.DIRT, Blocks.COBWEB, Blocks.BAMBOO, Blocks.OAK_LEAVES};
        for (var pair : pairs) {
            var ours = gear(pair.type(), pair.metal(), "wood", "string");
            var minecrafts = new ItemStack(pair.minecrafts());
            for (var block : blocks) {
                var state = block.defaultBlockState();
                helper.assertValueEqual(ours.getDestroySpeed(state), minecrafts.getDestroySpeed(state), pair + " speed on " + block);
                helper.assertValueEqual(ours.isCorrectToolForDrops(state), minecrafts.isCorrectToolForDrops(state), pair + " drops of " + block);
            }
        }
        helper.succeed();
    }

    private static void gearProtectsLikeMinecraftsOwn(GameTestHelper helper) {
        var pairs = Map.of(
                gear(BodyType.AXE, "copper", "wood", "string"), Items.COPPER_AXE,
                gear(BodyType.AXE, "iron", "wood", "string"), Items.IRON_AXE,
                gear(BodyType.AXE, "gold", "wood", "string"), Items.GOLDEN_AXE,
                gear(BodyType.AXE, "diamond", "wood", "string"), Items.DIAMOND_AXE,
                gear(BodyType.SWORD, "iron", "wood", "string"), Items.IRON_SWORD,
                gear(BodyType.SHOVEL, "diamond", "wood", "string"), Items.DIAMOND_SHOVEL,
                gear(BodyType.PICKAXE, "gold", "wood", "string"), Items.GOLDEN_PICKAXE,
                gear(BodyType.HELMET, "diamond", "wool", "string"), Items.DIAMOND_HELMET,
                gear(BodyType.BOOTS, "gold", "wool", "string"), Items.GOLDEN_BOOTS);
        pairs.forEach((ours, item) -> {
            var minecrafts = new ItemStack(item);
            for (var attribute : java.util.List.of(Attributes.ATTACK_DAMAGE, Attributes.ATTACK_SPEED, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS)) {
                helper.assertValueEqual(sum(ours, attribute), sum(minecrafts, attribute), item + " " + attribute.getRegisteredName());
            }
            helper.assertValueEqual(ours.getMaxDamage(), minecrafts.getMaxDamage(), item + " durability");
        });
        helper.succeed();
    }

    static double sum(ItemStack stack, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        var total = new double[1];
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            stack.forEachModifier(slot, (found, modifier) -> {
                if (found.equals(attribute)) total[0] += modifier.amount();
            });
        }
        return total[0];
    }

    private static void gearSurvivesSaving(GameTestHelper helper) {
        var ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
        for (var type : CraftsmansBenchMenu.TYPES) {
            var stack = spiritGear(type, SpiritKind.BROOM, 5);
            var saved = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
            helper.assertTrue(ItemStack.matches(ItemStack.CODEC.parse(ops, saved).getOrThrow(), stack), type + " changed");
        }
        helper.succeed();
    }

    private static void gearCanBeEnchanted(GameTestHelper helper) {
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        helper.assertTrue(gear(BodyType.PICKAXE, "iron", "wood", "string").supportsEnchantment(enchantments.getOrThrow(Enchantments.FORTUNE)), "fortune");
        helper.assertTrue(gear(BodyType.SWORD, "iron", "wood", "string").supportsEnchantment(enchantments.getOrThrow(Enchantments.SHARPNESS)), "sharpness");
        helper.assertTrue(gear(BodyType.BOOTS, "iron", "wool", "string").supportsEnchantment(enchantments.getOrThrow(Enchantments.FEATHER_FALLING)), "feather falling");
        helper.succeed();
    }
}

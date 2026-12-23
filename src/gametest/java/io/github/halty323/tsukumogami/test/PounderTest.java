package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.MachineStage.inputs;
import static io.github.halty323.tsukumogami.test.MachineStage.put;
import static io.github.halty323.tsukumogami.test.MachineStage.results;
import static io.github.halty323.tsukumogami.test.MachineStage.tick;

import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.MachineStatus;
import io.github.halty323.tsukumogami.game.machine.MortarBlockEntity;
import io.github.halty323.tsukumogami.game.machine.Pounding;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;

/** The water hammer, and what comes out of it. */
final class PounderTest {
    private static final int BLOW = MortarBlockEntity.TICKS_PER_BLOW;
    /** The hollow end of the beam, seen from the core. */
    private static final int TROUGH_Z = 4;

    private PounderTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        add(tests, "raw_iron_becomes_two_dust", PounderTest::rawIronBecomesTwoDust);
        add(tests, "needs_water", PounderTest::needsWater);
        add(tests, "full_results_stop_the_hammer", PounderTest::fullResultsStopTheHammer);
        add(tests, "every_dust_smelts", PounderTest::everyDustSmelts);
        add(tests, "the_table_is_right", PounderTest::theTableIsRight);
        add(tests, "unknown_metal_works", PounderTest::unknownMetalWorks);
        add(tests, "only_one_kind_of_dust_comes_out", PounderTest::onlyOneKindOfDustComesOut);
        add(tests, "preferred_mod_is_used", PounderTest::preferredModIsUsed);
        add(tests, "own_recipe_wins", PounderTest::ownRecipeWins);
        add(tests, "gravel_gives_flint_now_and_then", PounderTest::gravelGivesFlint);
        add(tests, "nothing_grows_in_a_circle", PounderTest::nothingGrowsInACircle);
    }

    private static void add(Map<String, Consumer<GameTestHelper>> tests, String name, Consumer<MachineStage> test) {
        tests.put("pounder." + name, MachineStage.with(test));
    }

    private static MortarBlockEntity dry(MachineStage stage) {
        return stage.complete(MortarBlockEntity.class, MachineItems.MORTAR.get());
    }

    private static MortarBlockEntity running(MachineStage stage) {
        var mortar = dry(stage);
        stage.set(0, 2, TROUGH_Z, Blocks.WATER);
        return mortar;
    }

    private static String pounded(MachineStage stage, Item item) {
        return Pounding.of(stage.helper.getLevel(), new ItemStack(item)).map(result -> result.each().create())
                .map(stack -> stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem())).orElse("nothing");
    }

    private static void rawIronBecomesTwoDust(MachineStage stage) {
        var mortar = running(stage);
        put(mortar, 2, Items.RAW_IRON, 10);
        tick(mortar, BLOW - 1);
        stage.equal(results(mortar, MachineItems.IRON_DUST.get()), 0, "dust before the first blow");
        tick(mortar, 1);
        stage.equal(results(mortar, MachineItems.IRON_DUST.get()), 16, "dust after one blow");
        stage.equal(inputs(mortar, Items.RAW_IRON), 2, "raw iron after one blow");
        tick(mortar, BLOW);
        stage.equal(results(mortar, MachineItems.IRON_DUST.get()), 20, "dust after two blows");
        tick(mortar, BLOW);
        stage.equal(results(mortar, MachineItems.IRON_DUST.get()), 20, "dust after three blows");
        stage.equal(mortar.status(), MachineStatus.IDLE, "status");
    }

    private static void needsWater(MachineStage stage) {
        var mortar = dry(stage);
        put(mortar, 0, Items.RAW_IRON, 64);
        tick(mortar, 2 * BLOW);
        stage.equal(results(mortar, MachineItems.IRON_DUST.get()), 0, "dust without water");
        stage.equal(mortar.status(), MachineStatus.NO_WATER, "status");
        int expected = 0;
        // From above, from behind, from the right and from the left. Flowing water does it, too.
        for (var place : List.of(stage.at(0, 2, TROUGH_Z), stage.at(0, 1, TROUGH_Z + 1), stage.at(1, 1, TROUGH_Z), stage.at(-1, 1, TROUGH_Z))) {
            stage.helper.getLevel().setBlock(place, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 3), 2 | 16);
            tick(mortar, BLOW);
            expected += 16;
            stage.equal(results(mortar, MachineItems.IRON_DUST.get()), expected, "dust with water at " + place.subtract(stage.center));
            stage.helper.getLevel().setBlock(place, Blocks.AIR.defaultBlockState(), 2 | 16);
            tick(mortar, 2 * BLOW);
            stage.equal(results(mortar, MachineItems.IRON_DUST.get()), expected, "dust after the water is gone");
        }
    }

    private static void fullResultsStopTheHammer(MachineStage stage) {
        var mortar = running(stage);
        put(mortar, 0, Items.RAW_IRON, 64);
        for (int slot = 9; slot < 18; slot++) put(mortar, slot, Items.DIRT, 64);
        tick(mortar, 3 * BLOW);
        stage.equal(inputs(mortar, Items.RAW_IRON), 64, "raw iron");
        stage.equal(mortar.status(), MachineStatus.FULL, "status");
        // Room for 7 dust is enough for 3 of them.
        put(mortar, 12, MachineItems.IRON_DUST.get(), 57);
        tick(mortar, 3 * BLOW);
        stage.equal(results(mortar, MachineItems.IRON_DUST.get()), 63, "dust");
        stage.equal(inputs(mortar, Items.RAW_IRON), 61, "raw iron later");
        // Something else in the next slot can still be pounded.
        put(mortar, 1, Items.BONE, 1);
        put(mortar, 13, Items.BONE_MEAL, 10);
        tick(mortar, BLOW);
        stage.equal(results(mortar, Items.BONE_MEAL), 16, "bone meal");
    }

    private static void everyDustSmelts(MachineStage stage) {
        var level = stage.helper.getLevel();
        for (var metal : Map.of("iron", Items.IRON_INGOT, "gold", Items.GOLD_INGOT, "copper", Items.COPPER_INGOT).entrySet()) {
            var tag = TagKey.create(Registries.ITEM, Identifier.parse("c:dusts/" + metal.getKey()));
            var dusts = BuiltInRegistries.ITEM.get(tag).orElseThrow();
            for (var dust : dusts) {
                var input = new SingleRecipeInput(new ItemStack(dust));
                for (var type : List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
                    var result = level.recipeAccess().getRecipeFor(type, input, level).orElseThrow().value().assemble(input);
                    stage.helper.assertTrue(result.is(metal.getValue()) && result.getCount() == 1, dust + " becomes " + result);
                }
            }
            if (metal.getKey().equals("iron")) stage.equal(dusts.size(), 4, "kinds of iron dust");
        }
    }

    private static void theTableIsRight(MachineStage stage) {
        var table = new HashMap<Item, String>();
        table.put(Items.RAW_IRON, "2 tsukumogami:iron_dust");
        table.put(Items.RAW_GOLD, "2 tsukumogami:gold_dust");
        table.put(Items.RAW_COPPER, "2 tsukumogami:copper_dust");
        table.put(Items.RAW_IRON_BLOCK, "18 tsukumogami:iron_dust");
        table.put(Items.IRON_ORE, "2 tsukumogami:iron_dust");
        table.put(Items.DEEPSLATE_GOLD_ORE, "2 tsukumogami:gold_dust");
        table.put(Items.COPPER_ORE, "7 tsukumogami:copper_dust");
        table.put(Items.DIAMOND_ORE, "2 minecraft:diamond");
        table.put(Items.REDSTONE_ORE, "9 minecraft:redstone");
        table.put(Items.DEEPSLATE_LAPIS_ORE, "13 minecraft:lapis_lazuli");
        table.put(Items.NETHER_GOLD_ORE, "8 minecraft:gold_nugget");
        table.put(Items.ANCIENT_DEBRIS, "2 minecraft:netherite_scrap");
        table.put(Items.IRON_INGOT, "1 tsukumogami:iron_dust");
        table.put(Items.STONE, "1 minecraft:gravel");
        table.put(Items.COBBLESTONE, "1 minecraft:gravel");
        table.put(Items.GRAVEL, "1 minecraft:sand");
        table.put(Items.SANDSTONE, "4 minecraft:sand");
        table.put(Items.GLOWSTONE, "4 minecraft:glowstone_dust");
        table.put(Items.QUARTZ_BLOCK, "4 minecraft:quartz");
        table.put(Items.BONE, "6 minecraft:bone_meal");
        table.put(Items.BLAZE_ROD, "4 minecraft:blaze_powder");
        table.put(Items.SUGAR_CANE, "2 minecraft:sugar");
        table.put(Items.WHEAT, "1 tsukumogami:wheat_flour");
        table.put(Items.STICK, "nothing");
        table.put(Items.REDSTONE, "nothing");
        table.put(MachineItems.IRON_DUST.get(), "nothing");
        table.forEach((item, wanted) -> stage.equal(pounded(stage, item), wanted, item + " under the hammer"));
        stage.helper.assertTrue(Pounding.all(stage.helper.getLevel()).stream().anyMatch(entry -> entry.items().contains(Items.RAW_IRON)
                && entry.items().contains(Items.IRON_ORE)), "the list doesn't say that raw iron and its ore become the same");
    }

    private static void unknownMetalWorks(MachineStage stage) {
        stage.equal(pounded(stage, OtherMods.item("alpha:raw_unobtainium")), "2 alpha:dust_unobtainium", "raw");
        stage.equal(pounded(stage, OtherMods.item("alpha:unobtainium_ore")), "2 alpha:dust_unobtainium", "ore");
        stage.equal(pounded(stage, OtherMods.item("alpha:raw_unobtainium_block")), "18 alpha:dust_unobtainium", "block");
        stage.equal(pounded(stage, OtherMods.item("alpha:unobtainium_ingot")), "1 alpha:dust_unobtainium", "ingot");
        stage.equal(pounded(stage, OtherMods.item("alpha:raw_lonely")), "nothing", "a metal without dust");
    }

    private static void onlyOneKindOfDustComesOut(MachineStage stage) {
        var mortar = running(stage);
        put(mortar, 0, Items.RAW_IRON, 4);
        put(mortar, 1, Items.IRON_ORE, 4);
        put(mortar, 2, Items.IRON_INGOT, 4);
        tick(mortar, 2 * BLOW);
        stage.equal(results(mortar, MachineItems.IRON_DUST.get()), 20, "dust of ours");
        for (int slot = 10; slot < 18; slot++) stage.helper.assertTrue(MachineStage.inSlot(mortar, slot).isEmpty(), "two kinds of dust");
    }

    private static void preferredModIsUsed(MachineStage stage) {
        var setting = ServerConfig.preferredMods();
        try {
            setting.set(new ArrayList<>(List.of("nobody", "occultism", "zeta", "mekanism")));
            stage.equal(pounded(stage, Items.RAW_IRON), "2 occultism:iron_dust", "iron with occultism preferred");
            stage.equal(pounded(stage, Items.RAW_GOLD), "2 tsukumogami:gold_dust", "gold, which occultism doesn't have");
            stage.equal(pounded(stage, OtherMods.item("alpha:raw_unobtainium")), "2 zeta:unobtainium_dust", "the unknown metal");
        } finally {
            setting.set(new ArrayList<>());
        }
        stage.equal(pounded(stage, Items.RAW_IRON), "2 tsukumogami:iron_dust", "iron again");
    }

    private static void ownRecipeWins(MachineStage stage) {
        stage.equal(pounded(stage, OtherMods.item("alpha:raw_special")), "3 minecraft:diamond", "raw iron with a recipe of its own");
    }

    private static void gravelGivesFlint(MachineStage stage) {
        var mortar = running(stage);
        for (int slot = 0; slot < 4; slot++) put(mortar, slot, Items.GRAVEL, 64);
        tick(mortar, 32 * BLOW);
        stage.equal(inputs(mortar, Items.GRAVEL), 0, "gravel");
        stage.equal(results(mortar, Items.SAND), 256, "sand");
        // 64 on average. The chance to be outside of this is less than 1 in 100,000.
        int flint = results(mortar, Items.FLINT);
        stage.helper.assertTrue(flint > 30 && flint < 100, flint + " flint");
    }

    /** One thing becomes another one, so many times. */
    private record Way(Item to, double rate, String recipe) {}

    private static void nothingGrowsInACircle(MachineStage stage) {
        var level = stage.helper.getLevel();
        var ways = new HashMap<Item, List<Way>>();
        var context = SlotDisplayContext.fromLevel(level);
        for (var holder : level.recipeAccess().recipeMap().values()) {
            var recipe = holder.value();
            if (recipe.getType() == MachineItems.POUNDING.get() || recipe.placementInfo().isImpossibleToPlace() || recipe.display().isEmpty()) continue;
            var result = recipe.display().getFirst().result().resolveForFirstStack(context);
            if (result.isEmpty()) continue;
            var ingredients = recipe.placementInfo().ingredients();
            var items = new HashSet<Item>();
            ingredients.forEach(ingredient -> ingredient.items().forEach(item -> items.add(item.value())));
            for (var item : items) {
                var stack = new ItemStack(item);
                long needed = ingredients.stream().filter(ingredient -> ingredient.test(stack)).count();
                ways.computeIfAbsent(item, i -> new ArrayList<>()).add(
                        new Way(result.getItem(), (double) result.getCount() / needed, holder.id().identifier().toString()));
            }
        }
        for (var entry : Pounding.all(level)) {
            for (var item : entry.items()) {
                var result = entry.result().each().create();
                ways.computeIfAbsent(item, i -> new ArrayList<>()).add(new Way(result.getItem(), result.getCount(), "pounding"));
            }
        }
        for (var entry : Pounding.all(level)) {
            for (var start : entry.items()) {
                var result = entry.result().each().create();
                follow(stage, ways, start, result.getItem(), result.getCount(), 4, start + " > " + result);
            }
        }
    }

    /** All other ingredients count as free, so this is stricter than it has to be. */
    private static void follow(MachineStage stage, Map<Item, List<Way>> ways, Item start, Item now, double amount, int steps, String path) {
        if (now == start) stage.helper.assertTrue(amount <= 1.0001, "it grows: " + path + " = " + amount);
        if (now == start || steps == 0) return;
        for (var way : ways.getOrDefault(now, List.of())) {
            follow(stage, ways, start, way.to(), amount * way.rate(), steps - 1, path + " > " + way.recipe());
        }
    }
}

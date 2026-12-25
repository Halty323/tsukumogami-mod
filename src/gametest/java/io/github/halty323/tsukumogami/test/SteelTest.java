package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.MachineStage.put;
import static io.github.halty323.tsukumogami.test.MachineStage.results;
import static io.github.halty323.tsukumogami.test.MachineStage.tick;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.GearParts;
import io.github.halty323.tsukumogami.core.Heat;
import io.github.halty323.tsukumogami.core.JewelSteel;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.game.Knowledge;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.TataraBlockEntity;
import io.github.halty323.tsukumogami.game.machine.TataraMenu;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** Jewel steel: by luck for everybody, and on purpose for those who know how. */
final class SteelTest {
    private static final int FUEL = TataraBlockEntity.INPUTS;
    private static final Heat HOT = new Heat(Heat.FULL_WARMTH, 0);

    private SteelTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        add(tests, "cold_tatara_makes_none", SteelTest::coldTataraMakesNoSteel);
        add(tests, "luck_fills_the_results", SteelTest::luckFillsTheResults);
        add(tests, "smelt_never_fails", SteelTest::steelSmeltNeverFails);
        add(tests, "smelt_needs_the_knowledge", SteelTest::steelSmeltNeedsTheKnowledge);
        add(tests, "broken_core_gives_everything_back", SteelTest::brokenCoreGivesEverythingBack);
        add(tests, "smelt_survives_a_reload", SteelTest::smeltSurvivesAReload);
        add(tests, "knowledge_survives_death", SteelTest::knowledgeSurvivesDeath);
        add(tests, "menu_hides_what_you_dont_know", SteelTest::theMenuHidesWhatYouDontKnow);
        add(tests, "first_lump_is_remembered", SteelTest::firstLumpIsRemembered);
        add(tests, "gear_is_built_at_the_bench", SteelTest::steelGearIsBuiltAtTheBench);
    }

    private static void add(Map<String, Consumer<GameTestHelper>> tests, String name, Consumer<MachineStage> test) {
        tests.put("steel." + name, MachineStage.with(test));
    }

    private static TataraBlockEntity tatara(MachineStage stage) {
        return stage.complete(TataraBlockEntity.class, MachineItems.TATARA.get());
    }

    private static TataraBlockEntity loaded(MachineStage stage) {
        var tatara = tatara(stage);
        put(tatara, 0, MachineItems.IRON_DUST.get(), 10);
        put(tatara, 4, MachineItems.IRON_DUST.get(), 10);
        put(tatara, FUEL, Items.CHARCOAL, 20);
        return tatara;
    }

    private static TataraMenu menu(MachineStage stage, TataraBlockEntity tatara) {
        return (TataraMenu) tatara.createMenu(1, stage.player.getInventory(), stage.player);
    }

    /** Until the next time that the game looks at what players have learned. */
    private static void live(MachineStage stage) {
        for (int i = 0; i < 21; i++) stage.player.doTick();
    }

    private static void coldTataraMakesNoSteel(MachineStage stage) {
        var tatara = tatara(stage);
        var dust = new ItemStack(MachineItems.IRON_DUST.get());
        tatara.setHeat(new Heat(Heat.FULL_WARMTH - 1, Heat.MOST_AIR));
        stage.equal(tatara.lumpsFrom(dust, 10_000, new Random(1)), 0, "lumps in a warm one");
        tatara.setHeat(HOT);
        stage.helper.assertTrue(tatara.lumpsFrom(dust, 10_000, new Random(1)) > 100, "no lumps in a hot one");
        stage.equal(tatara.lumpsFrom(new ItemStack(Items.RAW_IRON), 10_000, new Random(1)), 0, "lumps from raw iron");
    }

    /** One result for each dust, whatever it becomes. */
    private static void luckFillsTheResults(MachineStage stage) {
        var tatara = tatara(stage);
        tatara.setHeat(HOT);
        for (int slot = 0; slot < 8; slot++) put(tatara, slot, MachineItems.IRON_DUST.get(), 32);
        put(tatara, FUEL, Items.CHARCOAL, 64);
        tick(tatara, 50 * 32 + 10);
        stage.equal(results(tatara, Items.IRON_INGOT) + results(tatara, MachineItems.JEWEL_STEEL_LUMP.get()), 256, "results");
    }

    private static void steelSmeltNeverFails(MachineStage stage) {
        Knowledge.learn(stage.player, Knowledge.JEWEL_STEEL);
        var tatara = loaded(stage);
        var menu = menu(stage, tatara);
        stage.helper.assertTrue(menu.canStartSteel(), "not enough");
        stage.helper.assertTrue(menu.clickMenuButton(stage.player, TataraMenu.STEEL_BUTTON), "it doesn't begin");
        stage.equal(MachineStage.inputs(tatara, MachineItems.IRON_DUST.get()), 4, "dust left");
        stage.equal(MachineStage.count(tatara, Items.CHARCOAL, FUEL, FUEL + 3), 4, "charcoal left");
        stage.helper.assertFalse(menu.clickMenuButton(stage.player, TataraMenu.STEEL_BUTTON), "it began twice");
        tick(tatara, JewelSteel.SMELT_TICKS / 2);
        stage.helper.assertTrue(menu.steel() > 0.49 && menu.steel() < 0.51, "progress " + menu.steel());

        // A hole in the wall only makes it wait.
        stage.set(1, 1, 2, Blocks.AIR);
        tatara.lookAgain();
        tick(tatara, JewelSteel.SMELT_TICKS);
        stage.equal(results(tatara, MachineItems.JEWEL_STEEL_INGOT.get()), 0, "steel from a broken one");
        stage.set(1, 1, 2, Blocks.MUD_BRICKS);
        tatara.lookAgain();
        tick(tatara, JewelSteel.SMELT_TICKS / 2 + 1);
        stage.equal(results(tatara, MachineItems.JEWEL_STEEL_INGOT.get()), 1, "steel");
        // Then it goes on with everything else.
        tick(tatara, 101);
        stage.equal(MachineStage.inputs(tatara, MachineItems.IRON_DUST.get()), 0, "dust after that");
    }

    private static void steelSmeltNeedsTheKnowledge(MachineStage stage) {
        var tatara = loaded(stage);
        stage.helper.assertFalse(menu(stage, tatara).clickMenuButton(stage.player, TataraMenu.STEEL_BUTTON), "everybody can do it");
        Knowledge.learn(stage.player, Knowledge.LUCKY_STEEL);
        stage.helper.assertFalse(menu(stage, tatara).clickMenuButton(stage.player, TataraMenu.STEEL_BUTTON), "luck is enough");
        stage.equal(MachineStage.inputs(tatara, MachineItems.IRON_DUST.get()), 20, "dust");

        Knowledge.learn(stage.player, Knowledge.JEWEL_STEEL);
        put(tatara, FUEL, Items.COAL, 20);
        stage.helper.assertFalse(menu(stage, tatara).clickMenuButton(stage.player, TataraMenu.STEEL_BUTTON), "coal is enough");
    }

    private static void brokenCoreGivesEverythingBack(MachineStage stage) {
        Knowledge.learn(stage.player, Knowledge.JEWEL_STEEL);
        var tatara = loaded(stage);
        menu(stage, tatara).clickMenuButton(stage.player, TataraMenu.STEEL_BUTTON);
        tick(tatara, 100);
        stage.helper.getLevel().destroyBlock(stage.center, false);
        stage.equal(stage.dropped(MachineItems.IRON_DUST.get()), 20, "dust on the ground");
        stage.equal(stage.dropped(Items.CHARCOAL), 20, "charcoal on the ground");
    }

    private static void smeltSurvivesAReload(MachineStage stage) {
        Knowledge.learn(stage.player, Knowledge.JEWEL_STEEL);
        var tatara = loaded(stage);
        menu(stage, tatara).clickMenuButton(stage.player, TataraMenu.STEEL_BUTTON);
        tick(tatara, JewelSteel.SMELT_TICKS - 10);
        var again = stage.reload(TataraBlockEntity.class, tatara);
        tick(again, 11);
        stage.equal(results(again, MachineItems.JEWEL_STEEL_INGOT.get()), 1, "steel");
    }

    private static void knowledgeSurvivesDeath(MachineStage stage) {
        Knowledge.learn(stage.player, Knowledge.JEWEL_STEEL);
        var players = stage.helper.getLevel().getServer().getPlayerList();
        var reborn = players.respawn(stage.player, false, Entity.RemovalReason.KILLED);
        try {
            stage.equal(reborn.getData(ModAttachments.KNOWLEDGE), Set.of(Knowledge.JEWEL_STEEL), "knowledge");
        } finally {
            players.remove(reborn);
        }
    }

    private static void theMenuHidesWhatYouDontKnow(MachineStage stage) {
        var tatara = loaded(stage);
        stage.helper.assertFalse(menu(stage, tatara).showsSteel(stage.player), "a button for everybody");
        Knowledge.learn(stage.player, Knowledge.LUCKY_STEEL);
        stage.helper.assertFalse(menu(stage, tatara).showsSteel(stage.player), "a button for the lucky");
        Knowledge.learn(stage.player, Knowledge.JEWEL_STEEL);
        stage.helper.assertTrue(menu(stage, tatara).showsSteel(stage.player), "no button");
    }

    private static void firstLumpIsRemembered(MachineStage stage) {
        stage.player.getInventory().add(new ItemStack(MachineItems.JEWEL_STEEL_INGOT.get()));
        live(stage);
        stage.helper.assertFalse(Knowledge.has(stage.player, Knowledge.LUCKY_STEEL), "an ingot from a friend isn't luck");
        stage.player.getInventory().add(new ItemStack(MachineItems.JEWEL_STEEL_LUMP.get()));
        live(stage);
        stage.helper.assertTrue(Knowledge.has(stage.player, Knowledge.LUCKY_STEEL), "no page");
    }

    private static void steelGearIsBuiltAtTheBench(MachineStage stage) {
        var bench = BenchTest.bench(stage.player);
        BenchTest.put(bench, 1, MachineItems.JEWEL_STEEL_INGOT.get(), 3);
        BenchTest.put(bench, 2, Items.OAK_PLANKS, 2);
        BenchTest.put(bench, 3, Items.STRING, 2);
        var pickaxe = BenchTest.result(bench);
        stage.equal(GearItems.partsOf(pickaxe).main(), JewelSteel.ID, "metal");
        stage.equal(pickaxe.getMaxDamage(), 1_800, "durability");
        stage.equal(pickaxe.getDestroySpeed(Blocks.STONE.defaultBlockState()), 9F, "speed");
        stage.equal(pickaxe.get(DataComponents.ENCHANTABLE).value(), 18, "enchantability");

        var looks = new HashSet<String>();
        for (int i = 0; i < 200; i++) {
            var sword = GearItems.create(BodyType.SWORD, new GearParts(JewelSteel.ID, "wood", "string"), new Random(i));
            looks.add(sword.get(ModComponents.BODY_LOOK.get()).parts().get(LookLayer.PATTERN).style());
        }
        stage.equal(looks.size(), 18, "different blades");
        stage.helper.assertTrue(looks.stream().allMatch(style -> style.contains("_waves")), "a blade without waves");
    }
}

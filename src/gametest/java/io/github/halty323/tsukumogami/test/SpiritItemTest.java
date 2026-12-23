package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Look;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.Memory;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.Notes;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.core.SpiritFactory;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.LineLoader;
import io.github.halty323.tsukumogami.game.LookFile;
import io.github.halty323.tsukumogami.game.Mischief;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.SpiritBody;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.SpiritNamesFile;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

final class SpiritItemTest {
    private SpiritItemTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("spirit_survives_saving", SpiritItemTest::spiritSurvivesSaving);
        tests.put("copies_change_separately", SpiritItemTest::copiesChangeSeparately);
        tests.put("carried_relic_wakes_once", withPlayer(SpiritItemTest::carriedRelicWakesOnce));
        tests.put("waking_gives_a_body_look_and_a_face", withPlayer(SpiritItemTest::wakingGivesALook));
        tests.put("items_from_older_versions_get_a_look", withPlayer(SpiritItemTest::olderItemsGetALook));
        tests.put("a_save_from_version_0_4_0_still_loads", SpiritItemTest::aSaveFromVersion040StillLoads);
        tests.put("every_spirit_has_lines", SpiritItemTest::everySpiritHasLines);
        tests.put("a_spirit_from_0_6_0_keeps_everything_but_its_placeholder_name", withPlayer(SpiritItemTest::spiritFrom060KeepsEverything));
        tests.put("a_notebook_page_gets_the_new_name_too", withPlayer(SpiritItemTest::notebookPageGetsTheNewName));
    }

    static ItemStack lantern() {
        var stack = new ItemStack(ModItems.OLD_LANTERN.get());
        SpiritItems.setSpirit(stack, SpiritFactory.create(SpiritKind.LANTERN, SpiritNamesFile.names(), 0, new Random(7)));
        return stack;
    }

    private static void spiritSurvivesSaving(GameTestHelper helper) {
        var stack = lantern();
        var spirit = SpiritItems.spiritOf(stack).orElseThrow().withMood(-30)
                .remember(new Memory(MemoryType.PLAYER_DEATH, "Swamp", 5))
                .withFace(LookFile.book().randomFace(new Random(3)));
        SpiritItems.setSpirit(stack, spirit);
        stack.set(ModComponents.BODY_LOOK.get(), LookFile.book().randomBody(BodyType.LANTERN, new Random(3)));

        var ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
        var saved = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
        var loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();

        helper.assertValueEqual(SpiritItems.spiritOf(loaded).orElseThrow(), spirit, "spirit");
        helper.assertTrue(ItemStack.matches(loaded, stack), "the item changed");
        helper.succeed();
    }

    private static void copiesChangeSeparately(GameTestHelper helper) {
        var first = lantern();
        var second = first.copy();
        SpiritItems.setSpirit(first, SpiritItems.spiritOf(first).orElseThrow().withMood(50));

        helper.assertValueEqual(SpiritItems.spiritOf(first).orElseThrow().mood(), 50, "changed mood");
        helper.assertValueEqual(SpiritItems.spiritOf(second).orElseThrow().mood(), 0, "untouched mood");
        helper.succeed();
    }

    private static void carriedRelicWakesOnce(GameTestHelper helper, ServerPlayer player) {
        player.getInventory().setItem(20, new ItemStack(ModItems.OLD_BROOM.get()));
        Mischief.tick(player);
        var spirit = SpiritItems.spiritOf(player.getInventory().getItem(20)).orElseThrow();
        helper.assertValueEqual(spirit.kind(), SpiritKind.BROOM, "kind");

        Mischief.tick(player);
        helper.assertValueEqual(SpiritItems.spiritOf(player.getInventory().getItem(20)).orElseThrow(), spirit, "spirit");
    }

    private static void wakingGivesALook(GameTestHelper helper, ServerPlayer player) {
        var stack = new ItemStack(ModItems.OLD_BROOM.get());
        player.getInventory().setItem(0, stack);
        Mischief.tick(player);
        var face = SpiritItems.spiritOf(stack).orElseThrow().face();
        helper.assertTrue(face.parts().containsKey(LookLayer.EYES), "no eyes");
        helper.assertTrue(stack.get(ModComponents.BODY_LOOK.get()).parts().containsKey(LookLayer.BODY), "no body");
    }

    /** Milestone 1 saved spirits without a look. */
    private static void olderItemsGetALook(GameTestHelper helper, ServerPlayer player) {
        var ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
        var saved = (CompoundTag) ItemStack.CODEC.encodeStart(ops, lantern()).getOrThrow();
        saved.getCompoundOrEmpty("components").getCompoundOrEmpty("tsukumogami:spirit").remove("face");
        var stack = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        var before = SpiritItems.spiritOf(stack).orElseThrow();
        player.getInventory().setItem(0, stack);
        Mischief.tick(player);

        var after = SpiritItems.spiritOf(stack).orElseThrow();
        helper.assertTrue(after.face().parts().containsKey(LookLayer.EYES), "no eyes");
        helper.assertValueEqual(after.name(), before.name(), "name");
        Mischief.tick(player);
        helper.assertValueEqual(SpiritItems.spiritOf(stack).orElseThrow().face(), after.face(), "face on the next tick");
    }

    /** Written out by hand, so a change of our codecs can't change what this test reads. */
    private static final String LANTERN_FROM_0_4_0 = """
            {id:"tsukumogami:old_lantern",count:1,components:{
              "tsukumogami:spirit":{id:[I;1,2,3,4],kind:"lantern",name:"PLACEHOLDER 12",temperament:"vain",quirk:"hates_rain",
                mood:-30,last_carried:500L,memories:[{type:"player_death",detail:"Swamp",game_time:5L}],
                face:{eyes:{style:"two",color:15088178},mouth:{style:"teeth",color:15421540}}},
              "tsukumogami:body_look":{body:{style:"tall",color:15424070},pattern:{style:"spots",color:2639500}},
              "tsukumogami:expression":{type:"scared",since:400L,ticks:140}}}""";

    private static void aSaveFromVersion040StillLoads(GameTestHelper helper) {
        var ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
        ItemStack stack;
        try {
            stack = ItemStack.CODEC.parse(ops, TagParser.parseCompoundFully(LANTERN_FROM_0_4_0)).getOrThrow();
        } catch (CommandSyntaxException e) {
            throw new AssertionError(e);
        }
        var spirit = SpiritItems.spiritOf(stack).orElseThrow();
        helper.assertTrue(stack.is(ModItems.OLD_LANTERN.get()), "wrong item");
        helper.assertTrue(((SpiritBody) stack.getItem()).body() == BodyType.LANTERN, "wrong body");
        helper.assertValueEqual(spirit.kind(), SpiritKind.LANTERN, "kind");
        helper.assertValueEqual(spirit.name(), "PLACEHOLDER 12", "name");
        helper.assertValueEqual(spirit.mood(), -30, "mood");
        helper.assertValueEqual(spirit.memories(), List.of(new Memory(MemoryType.PLAYER_DEATH, "Swamp", 5)), "memories");
        helper.assertValueEqual(spirit.face().parts().get(LookLayer.EYES), new Look.Part("two", 15088178), "eyes");
        helper.assertValueEqual(stack.get(ModComponents.BODY_LOOK.get()).parts().get(LookLayer.BODY),
                new Look.Part("tall", 15424070), "body look");
        helper.succeed();
    }

    private static void everySpiritHasLines(GameTestHelper helper) {
        for (var kind : SpiritKind.relics()) {
            var book = LineLoader.book(kind, Friendship.STRANGER);
            var stranger = SpiritFactory.create(kind, SpiritNamesFile.names(), 0, new Random(1));
            for (var use : LineUse.of(kind)) {
                helper.assertTrue(book.pick(use, stranger, new Random(1)).isPresent(),
                        "a new " + kind + " has nothing to say for " + use);
            }
            helper.assertTrue(Set.copyOf(book.all(LineUse.TALE, stranger)).size() >= Ritual.MOST_CANDLES,
                    "a new " + kind + " would repeat a tale in a long evening");
            helper.assertFalse(book.conversations().isEmpty(), "no conversations");
        }
        helper.succeed();
    }

    /** Written by version 0.6.0 itself. */
    static ItemStack savedIn06(GameTestHelper helper, String name) {
        return GrowthGameTest.saved(helper, "saved_in_0.6.0", name);
    }

    private static void spiritFrom060KeepsEverything(GameTestHelper helper, ServerPlayer player) {
        for (var name : List.of("pickaxe", "boots")) {
            var stack = savedIn06(helper, name);
            var before = SpiritItems.spiritOf(stack).orElseThrow();
            helper.assertValueEqual(before.name(), "PLACEHOLDER 119", "saved name of the " + name);
            var growth = GrowthTracker.growthOf(stack);
            helper.assertValueEqual(growth.rarity(), Rarity.RARE, "rarity of the " + name);
            var upgrades = stack.get(ModComponents.UPGRADES.get());
            helper.assertFalse(upgrades.sockets().isEmpty(), "no upgrades");
            player.getInventory().setItem(0, stack);
            Mischief.tick(player);

            var after = SpiritItems.spiritOf(stack).orElseThrow();
            helper.assertTrue(SpiritNamesFile.names().names().get(before.kind()).contains(after.name()), "still called " + after.name());
            helper.assertValueEqual(after, before.withName(after.name()).withLastCarried(after.lastCarried()).withMood(after.mood()),
                    "everything else about the spirit");
            helper.assertValueEqual(GrowthTracker.growthOf(stack), growth, "growth");
            helper.assertValueEqual(stack.get(ModComponents.UPGRADES.get()), upgrades, "upgrades");
            Mischief.tick(player);
            helper.assertValueEqual(SpiritItems.spiritOf(stack).orElseThrow().name(), after.name(), "name on the next tick");
        }
    }

    private static void notebookPageGetsTheNewName(GameTestHelper helper, ServerPlayer player) {
        var stack = savedIn06(helper, "pickaxe");
        var spirit = SpiritItems.spiritOf(stack).orElseThrow();
        player.setData(ModAttachments.NOTES, Notes.EMPTY.learnMachine(spirit, BodyType.PICKAXE));
        player.getInventory().setItem(0, stack);
        Mischief.tick(player);
        helper.assertValueEqual(player.getData(ModAttachments.NOTES).page(spirit.id()).orElseThrow().spiritName(),
                SpiritItems.spiritOf(stack).orElseThrow().name(), "name in the notebook");
    }
}

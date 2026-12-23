package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.BenchTest.gear;
import static io.github.halty323.tsukumogami.test.BenchTest.spiritGear;
import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Growth;
import io.github.halty323.tsukumogami.core.Memory;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.core.Place;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

final class GrowthGameTest {
    /** Ten seconds, for which a tool grows after each block or hit. */
    private static final int ONE_USE = 200;

    private GrowthGameTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("tool_grows_only_while_used", withPlayer(GrowthGameTest::toolGrowsOnlyWhileUsed));
        tests.put("tool_grows_from_hits", withPlayer(GrowthGameTest::toolGrowsFromHits));
        tests.put("armor_grows_only_while_worn_and_moving", withPlayer(GrowthGameTest::armorGrowsOnlyWhileWornAndMoving));
        tests.put("sleeping_gear_does_not_grow", withPlayer(GrowthGameTest::sleepingGearDoesNotGrow));
        tests.put("empty_gear_does_not_grow", withPlayer(GrowthGameTest::emptyGearDoesNotGrow));
        tests.put("moving_the_spirit_keeps_the_rarity", withPlayer(GrowthGameTest::movingTheSpiritKeepsTheRarity));
        tests.put("gear_from_0_5_is_common", GrowthGameTest::gearFrom05IsCommon);
        tests.put("growth_survives_saving", GrowthGameTest::growthSurvivesSaving);
    }

    static void live(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) GrowthTracker.tick(player);
    }

    static int usedTicks(ItemStack stack) {
        return GrowthTracker.growthOf(stack).usedTicks();
    }

    private static void breakBlock(GameTestHelper helper, ServerPlayer player) {
        var pos = helper.absolutePos(BlockPos.ZERO.above());
        helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        player.gameMode.destroyBlock(pos);
        helper.assertTrue(helper.getLevel().getBlockState(pos).isAir(), "the block is still there");
    }

    private static void toolGrowsOnlyWhileUsed(GameTestHelper helper, ServerPlayer player) {
        var used = spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 1);
        var carried = spiritGear(BodyType.AXE, SpiritKind.LANTERN, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, used);
        player.getInventory().setItem(5, carried);
        live(player, 1_000);
        helper.assertValueEqual(usedTicks(used), 0, "used before the first block");
        breakBlock(helper, player);
        live(player, 1_000);
        helper.assertValueEqual(usedTicks(used), ONE_USE, "used after one block");
        helper.assertValueEqual(usedTicks(carried), 0, "used of the axe in the inventory");
        for (int i = 0; i < 5; i++) {
            breakBlock(helper, player);
            live(player, 100);
        }
        live(player, 1_000);
        helper.assertValueEqual(usedTicks(used), ONE_USE + 4 * 100 + ONE_USE, "used after five blocks in a row");
    }

    private static void toolGrowsFromHits(GameTestHelper helper, ServerPlayer player) {
        var sword = spiritGear(BodyType.SWORD, SpiritKind.LANTERN, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.attack(helper.spawn(EntityTypes.COW, BlockPos.ZERO.above()));
        live(player, 1_000);
        helper.assertValueEqual(usedTicks(sword), ONE_USE, "used after one hit");
    }

    private static void armorGrowsOnlyWhileWornAndMoving(GameTestHelper helper, ServerPlayer player) {
        var worn = spiritGear(BodyType.BOOTS, SpiritKind.LANTERN, 1);
        var carried = spiritGear(BodyType.HELMET, SpiritKind.LANTERN, 2);
        player.setItemSlot(EquipmentSlot.FEET, worn);
        player.getInventory().setItem(5, carried);
        live(player, 1_000);
        int standing = usedTicks(worn);
        live(player, 1_000);
        helper.assertValueEqual(usedTicks(worn), standing, "used while standing still");
        for (int i = 0; i < 10; i++) {
            player.setPos(player.position().add(0.5, 0, 0));
            live(player, 100);
        }
        live(player, 1_000);
        helper.assertValueEqual(usedTicks(worn), standing + 9 * 100 + ONE_USE, "used after walking");
        helper.assertValueEqual(usedTicks(carried), 0, "used of the helmet in the inventory");
    }

    private static void sleepingGearDoesNotGrow(GameTestHelper helper, ServerPlayer player) {
        var pickaxe = SleepTest.asleep(player, BodyType.PICKAXE, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        breakBlock(helper, player);
        live(player, 1_000);
        helper.assertValueEqual(usedTicks(pickaxe), 0, "used while asleep");
    }

    private static void emptyGearDoesNotGrow(GameTestHelper helper, ServerPlayer player) {
        var pickaxe = gear(BodyType.PICKAXE, "iron", "wood", "string");
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        breakBlock(helper, player);
        live(player, 1_000);
        helper.assertFalse(pickaxe.has(ModComponents.GROWTH.get()), "grew without a spirit");
    }

    private static void movingTheSpiritKeepsTheRarity(GameTestHelper helper, ServerPlayer player) {
        var grown = new Growth(Rarity.RARE, 500);
        var full = spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 1);
        full.set(ModComponents.GROWTH.get(), grown.withRitual(new Ritual.Tales(7)));
        var body = gear(BodyType.SWORD, "iron", "wood", "string");
        var after = TransferShrineTest.transfer(helper, player, full, body);
        helper.assertValueEqual(GrowthTracker.growthOf(after.from()), grown, "growth of the old body, without the ritual of its old spirit");
        helper.assertTrue(SpiritItems.spiritOf(after.to()).isPresent(), "the spirit didn't move");
        helper.assertValueEqual(GrowthTracker.growthOf(after.to()), Growth.NEW, "growth of the new body");
    }

    static ItemStack savedIn05(GameTestHelper helper, String name) {
        return saved(helper, "saved_in_0.5.2", name);
    }

    static ItemStack saved(GameTestHelper helper, String version, String name) {
        try (var in = GrowthGameTest.class.getResourceAsStream("/" + version + "/" + name + ".snbt")) {
            var ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
            var tag = TagParser.parseCompoundFully(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            return ItemStack.CODEC.parse(ops, tag).getOrThrow();
        } catch (IOException | com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void gearFrom05IsCommon(GameTestHelper helper) {
        for (var name : List.of("pickaxe", "boots")) {
            var stack = savedIn05(helper, name);
            helper.assertValueEqual(GrowthTracker.growthOf(stack), Growth.NEW, "growth of the " + name);
            var spirit = SpiritItems.spiritOf(stack).orElseThrow();
            helper.assertValueEqual(spirit.mood(), 30, "mood");
            helper.assertValueEqual(spirit.wishesKnown(), 2, "wishes known");
            helper.assertValueEqual(spirit.memories().getFirst().detail(), "Plains", "memory");
            helper.assertValueEqual(stack.getDamageValue(), 40, "damage");
        }
        helper.succeed();
    }

    private static void growthSurvivesSaving(GameTestHelper helper) {
        var ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
        var stack = spiritGear(BodyType.SWORD, SpiritKind.BROOM, 5);
        var place = new Place("minecraft:the_nether", -5, 70, 12);
        var memory = new Memory(MemoryType.PLAYER_DEATH, "Plains", 5, Optional.of(place));
        SpiritItems.update(stack, spirit -> spirit.remember(memory));
        for (var ritual : List.of(new Ritual.Thanks(List.of(PartSlot.BINDING, PartSlot.MAIN, PartSlot.SECOND)),
                new Ritual.Waterfall(Ritual.TimeOfDay.EVENING, 6), new Ritual.Remembered(place, Optional.of(memory)),
                new Ritual.Remembered(place, Optional.empty()), new Ritual.Tales(9))) {
            stack.set(ModComponents.GROWTH.get(), new Growth(Rarity.EPIC, 1_234).withRitual(ritual));
            var saved = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
            helper.assertTrue(ItemStack.matches(ItemStack.CODEC.parse(ops, saved).getOrThrow(), stack), ritual + " changed");
        }
        helper.succeed();
    }
}

package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.EmaTest.chest;
import static io.github.halty323.tsukumogami.test.EmaTest.count;
import static io.github.halty323.tsukumogami.test.EmaTest.hang;
import static io.github.halty323.tsukumogami.test.EmaTest.say;
import static io.github.halty323.tsukumogami.test.EmaTest.work;
import static io.github.halty323.tsukumogami.test.LanternUmbrellaTest.floor;
import static io.github.halty323.tsukumogami.test.LanternUmbrellaTest.mood;
import static io.github.halty323.tsukumogami.test.PlaceTest.workplace;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Condition;
import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.game.Mischief;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.Copying;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import io.github.halty323.tsukumogami.game.machine.copy.BehindGlass;
import io.github.halty323.tsukumogami.game.machine.copy.CopyMark;
import io.github.halty323.tsukumogami.game.machine.copy.CopyVoice;
import io.github.halty323.tsukumogami.game.machine.copy.Runaway;
import io.github.halty323.tsukumogami.game.shrine.Shrines;
import io.github.halty323.tsukumogami.game.shrine.TransferSeats;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What is wrong with dear copies. */
final class CopyTest {
    private CopyTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("copy.runaway_is_never_lost", MachineStage.with(CopyTest::runawayIsNeverLost));
        tests.put("copy.runaway_stays_inside_the_rope", MachineStage.with(CopyTest::runawayStaysInsideTheRope));
        tests.put("copy.diamonds_wait_behind_the_glass", MachineStage.with(CopyTest::diamondsWaitBehindTheGlass));
        tests.put("copy.cursed_sword_works_normally", MachineStage.with(CopyTest::cursedSwordWorksNormally));
        tests.put("copy.echo_counts_towards_the_prank_limit", MachineStage.with(CopyTest::echoCountsTowardsThePrankLimit));
        tests.put("copy.curse_survives_repair_and_enchanting", MachineStage.with(CopyTest::curseSurvivesRepairAndEnchanting));
        tests.put("copy.copies_give_no_experience", MachineStage.with(CopyTest::copiesGiveNoExperience));
        tests.put("copy.moving_the_mirror_keeps_what_waits", MachineStage.with(CopyTest::movingTheMirrorKeepsWhatWaits));
    }

    static ItemStack cursed(MachineStage stage, Item item) {
        var stack = new ItemStack(item);
        stack.set(ModComponents.COPY.get(), new CopyMark(CopyMark.State.CURSED, Optional.of(stage.player.getUUID()), List.of("minecraft:cow"), 0));
        return stack;
    }

    // Runaways

    private static Runaway runaway(MachineStage stage, ItemStack item) {
        var box = BoundingBox.fromCorners(stage.at(-3, 0, -3), stage.at(3, 3, 3));
        return Runaway.jumpOut(stage.helper.getLevel(), Vec3.atCenterOf(stage.at(1, 1, 1)), item, box);
    }

    private static void run(Entity entity, int ticks) {
        for (int i = 0; i < ticks && !entity.isRemoved(); i++) entity.tick();
    }

    private static List<ItemEntity> lying(MachineStage stage) {
        return stage.helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(stage.center).inflate(6));
    }

    private static void runawayIsNeverLost(MachineStage stage) {
        var level = stage.helper.getLevel();
        floor(stage);
        stage.player.setPos(Vec3.atCenterOf(stage.at(0, 12, 0)));
        // Nothing hurts it, not even a command.
        var killed = runaway(stage, new ItemStack(Items.EMERALD));
        killed.hurtServer(level, level.damageSources().lava(), 100);
        stage.equal(killed.isRemoved(), false, "lava took it");
        killed.kill(level);
        stage.equal(lying(stage).size(), 1, "emeralds after /kill without any chest");
        // When it's tired, it goes into a chest of its place.
        var stand = workplace(stage, SpiritKind.MIRROR);
        var chest = chest(stage, 3, 0, 0);
        work(stage, stand, 1);
        run(runaway(stage, new ItemStack(Items.EMERALD)), Runaway.TICKS + 1);
        stage.equal(count(chest, Items.EMERALD), 1, "emeralds in the chest");
        // Whoever touches it has it.
        var caught = runaway(stage, new ItemStack(Items.EMERALD));
        caught.playerTouch(stage.player);
        stage.equal(caught.isRemoved(), false, "caught in the moment when it jumped out");
        run(caught, 30);
        caught.playerTouch(stage.player);
        caught.playerTouch(stage.player);
        stage.equal(stage.player.getInventory().countItem(Items.EMERALD) + "," + caught.isRemoved(), "1,true", "caught");
    }

    private static void runawayStaysInsideTheRope(MachineStage stage) {
        // There's only a floor in one half, and somebody who scares it.
        for (int x = -3; x <= 0; x++) for (int z = -3; z <= 3; z++) stage.set(x, -1, z, Blocks.STONE);
        stage.player.setPos(Vec3.atCenterOf(stage.at(-4, 0, 0)));
        var inside = AABB.of(BoundingBox.fromCorners(stage.at(-3, 0, -3), stage.at(3, 3, 3)));
        for (int i = 0; i < 5; i++) {
            var one = runaway(stage, new ItemStack(Items.EMERALD));
            double far = 0;
            for (int tick = 0; tick < Runaway.TICKS - 1; tick++) {
                var before = one.position();
                one.tick();
                far += before.distanceTo(one.position());
                stage.helper.assertTrue(inside.contains(one.position()), "outside after " + tick + " ticks: " + one.position().subtract(inside.getMinPosition()));
            }
            stage.helper.assertTrue(far > 30, "it only ran " + far + " blocks");
            one.discard();
        }
    }

    // Behind the glass

    private static YorishiroBlockEntity richMirror(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.MIRROR);
        mood(stand, 100);
        stand.remember(stand.memory().with(MirrorTest.rich()));
        return stand;
    }

    private static void diamondsWaitBehindTheGlass(MachineStage stage) {
        var stand = richMirror(stage);
        var chest = chest(stage, 3, 0, 0);
        chest.setItem(0, new ItemStack(Items.DIAMOND));
        hang(stage, 3, 0, 0, Direction.SOUTH, say(SpiritWork.COPY, MirrorTest.oneOf(Items.DIAMOND), new Condition.Fewer(4)));
        for (int i = 0; i < 6; i++) {
            stand.remember(stand.memory().with(MirrorTest.rich()));
            work(stage, stand, 80);
        }
        stage.equal(count(chest, Items.DIAMOND), 1, "diamonds in the chest");
        stage.equal(BehindGlass.count(stand.item()), 3, "diamonds behind the glass, until there are 4");
        stage.helper.assertTrue(BehindGlass.of(stand.item()).orElseThrow().creatures().size() >= 3, "nobody knows who died for them");
        var freed = BehindGlass.empty(stand.item());
        stage.equal(freed.size() + "," + ItemStack.isSameItemSameComponents(freed.getFirst(), new ItemStack(Items.DIAMOND, 3)), "1,true", "they stack with real ones");
        stage.equal(BehindGlass.of(stand.item()).isPresent(), false, "still something behind the glass");
    }

    private static void movingTheMirrorKeepsWhatWaits(MachineStage stage) {
        var stand = richMirror(stage);
        BehindGlass.add(stand.item(), new ItemStack(Items.DIAMOND), List.of("minecraft:cow"), 0);
        stand.giveSpiritTo(stage.player);
        var mirror = stage.player.getMainHandItem();
        stage.equal(BehindGlass.count(mirror), 1, "diamonds in the mirror in a hand");
        // Its spirit can't move out as long as something waits.
        var center = stage.at(0, 0, 3);
        for (int side = -1; side <= 1; side += 2) stage.set(side * 2, 0, 3, Shrines.SMALL_SHRINE.get());
        ShrineTest.use(stage.player, stage.at(-2, 0, 3), mirror);
        ShrineTest.use(stage.player, stage.at(2, 0, 3), BenchTest.gear(BodyType.AXE, "iron", "wood", "string"));
        stage.equal(TransferSeats.around(stage.helper.getLevel(), center).state(), TransferSeats.State.BEHIND_GLASS, "transfer");
    }

    // Cursed things

    private static void cursedSwordWorksNormally(MachineStage stage) {
        var stand = richMirror(stage);
        var chest = chest(stage, 3, 0, 0);
        var original = new ItemStack(Items.DIAMOND_SWORD);
        original.setDamageValue(7);
        chest.setItem(0, original);
        hang(stage, 3, 0, 0, Direction.SOUTH, say(SpiritWork.COPY, MirrorTest.oneOf(Items.DIAMOND_SWORD), new Condition.Fewer(2)));
        work(stage, stand, 200);
        stage.equal(count(chest, Items.DIAMOND_SWORD), 2, "swords");
        var copy = CopyMark.isCursed(chest.getItem(0)) ? chest.getItem(0) : chest.getItem(1);
        stage.equal(CopyMark.of(copy).map(CopyMark::state).orElse(null), CopyMark.State.CURSED, "the copy");
        stage.equal(CopyMark.of(copy).orElseThrow().maker().orElseThrow(), stage.player.getUUID(), "whose copy it is");
        stage.equal(CopyMark.of(copy).orElseThrow().creatures().size(), 3, "who died for it");
        stage.equal(CopyMark.of(original).isPresent(), false, "the original is marked");
        stage.equal(copy.getDamageValue() + "," + copy.getMaxDamage(), 7 + "," + original.getMaxDamage(), "how worn it is");
        stage.equal(copy.getAttributeModifiers(), original.getAttributeModifiers(), "how hard it hits");
        stage.equal(Copying.refusal(copy).isPresent(), true, "no to copies of a cursed copy");
        CopyMark.winBack(copy);
        stage.equal(CopyMark.of(copy).orElseThrow().state(), CopyMark.State.WON_BACK, "after the fight");
        stage.equal(Copying.refusal(copy).isPresent(), false, "no to copies of what was won back");
    }

    private static void echoCountsTowardsThePrankLimit(MachineStage stage) {
        var player = stage.player;
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, cursed(stage, Items.DIAMOND_SWORD));
        // It takes the place of a spirit's prank, there's no second timer.
        stage.helper.assertTrue(Mischief.run(player, MischiefKind.PRANK, new Random(1)), "no prank");
        var sword = player.getMainHandItem();
        stage.helper.assertTrue(sword.has(ModComponents.PRANK_NAME.get()) || sword.has(ModComponents.REFUSES_UNTIL.get()), "nothing has happened");
        // Everything else needs a real spirit.
        for (var kind : List.of(MischiefKind.CHATTER, MischiefKind.CONVERSATION, MischiefKind.CRYPTIC)) {
            stage.equal(Mischief.run(player, kind, new Random(1)), false, "an echo starts " + kind);
        }
        // A real spirit in the same thing makes it quiet.
        SpiritItems.setSpirit(sword,
                SpiritItems.spiritOf(BenchTest.spiritGear(BodyType.AXE, SpiritKind.BROOM, 2)).orElseThrow());
        stage.equal(CopyVoice.carriedBy(player).size(), 0, "echoes beside a real spirit");
        stage.equal(CopyMark.isCursed(sword), true, "still cursed");
    }

    private static void curseSurvivesRepairAndEnchanting(MachineStage stage) {
        var level = stage.helper.getLevel();
        var sword = cursed(stage, Items.DIAMOND_SWORD);
        sword.setDamageValue(500);
        var other = sword.copy();
        // Two in a crafting grid would come out as a clean one. Real ones still can be put together.
        stage.equal(level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(2, 1, List.of(sword, other)), level).isPresent(), false, "two cursed ones");
        var real = new ItemStack(Items.DIAMOND_SWORD);
        real.setDamageValue(500);
        var repaired = CraftingInput.of(2, 1, List.of(real, real.copy()));
        stage.equal(level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, repaired, level).map(recipe -> recipe.value().assemble(repaired).getItem()).orElse(null),
                Items.DIAMOND_SWORD, "two real ones");
        var anvil = new AnvilMenu(1, stage.player.getInventory(), ContainerLevelAccess.create(level, stage.center));
        anvil.getSlot(0).set(sword.copy());
        anvil.getSlot(1).set(new ItemStack(Items.DIAMOND, 2));
        stage.equal(CopyMark.isCursed(anvil.getSlot(2).getItem()) + "," + (anvil.getSlot(2).getItem().getDamageValue() < 500), "true,true", "after an anvil");
        var grindstone = new GrindstoneMenu(1, stage.player.getInventory(), ContainerLevelAccess.create(level, stage.center));
        grindstone.getSlot(0).set(sword.copy());
        grindstone.getSlot(1).set(other);
        stage.equal(CopyMark.isCursed(grindstone.getSlot(2).getItem()), true, "after a grindstone");
        var enchanted = EnchantmentHelper.enchantItem(level.getRandom(), sword, 30, level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .map(one -> (Holder<Enchantment>) one));
        stage.equal(CopyMark.isCursed(enchanted), true, "after an enchanting table");
    }

    private static void copiesGiveNoExperience(MachineStage stage) {
        var level = stage.helper.getLevel();
        var sharpness = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        for (boolean isCopy : new boolean[] {false, true}) {
            var sword = new ItemStack(Items.IRON_SWORD);
            sword.enchant(sharpness, 5);
            if (isCopy) sword.set(ModComponents.COPY.get(), new CopyMark(CopyMark.State.WON_BACK, Optional.empty(), List.of(), 0));
            var grindstone = new GrindstoneMenu(1, stage.player.getInventory(), ContainerLevelAccess.create(level, stage.at(0, 1, 0)));
            grindstone.getSlot(0).set(sword);
            grindstone.getSlot(2).onTake(stage.player, grindstone.getSlot(2).getItem());
            var orbs = level.getEntitiesOfClass(ExperienceOrb.class, new AABB(stage.center).inflate(5));
            stage.equal(orbs.isEmpty(), isCopy, "no experience from a " + (isCopy ? "copy" : "real sword"));
            orbs.forEach(Entity::discard);
        }
    }
}

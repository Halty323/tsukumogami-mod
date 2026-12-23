package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.EmaTest.chest;
import static io.github.halty323.tsukumogami.test.EmaTest.count;
import static io.github.halty323.tsukumogami.test.EmaTest.hang;
import static io.github.halty323.tsukumogami.test.EmaTest.say;
import static io.github.halty323.tsukumogami.test.EmaTest.work;
import static io.github.halty323.tsukumogami.test.LanternUmbrellaTest.mood;
import static io.github.halty323.tsukumogami.test.LanternUmbrellaTest.put;
import static io.github.halty323.tsukumogami.test.PlaceTest.workplace;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Condition;
import io.github.halty323.tsukumogami.core.machine.Field;
import io.github.halty323.tsukumogami.core.machine.MirrorPrice;
import io.github.halty323.tsukumogami.core.machine.Offerings;
import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.core.machine.Target;
import io.github.halty323.tsukumogami.game.machine.Copying;
import io.github.halty323.tsukumogami.game.machine.EmaBlockEntity;
import io.github.halty323.tsukumogami.game.machine.Values;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.entity.PotDecorations;

/** The mirror: what things are worth, what it takes, and what comes out. */
final class MirrorTest {
    private MirrorTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("mirror.every_minecraft_item_has_a_value", MirrorTest::everyMinecraftItemHasAValue);
        tests.put("mirror.no_recipe_earns_anything", MirrorTest::noRecipeEarnsAnything);
        tests.put("mirror.spirits_and_full_boxes_refuse", MachineStage.with(MirrorTest::spiritsAndFullBoxesRefuse));
        tests.put("mirror.water_is_worth_no_more_than_its_bottle", MirrorTest::waterIsWorthNoMoreThanItsBottle);
        tests.put("mirror.pets_never_count", MachineStage.with(MirrorTest::petsNeverCount));
        tests.put("mirror.price_is_taken_only_with_the_copy", MachineStage.with(MirrorTest::priceIsTakenOnlyWithTheCopy));
        tests.put("mirror.takes_only_what_it_needs", MachineStage.with(MirrorTest::takesOnlyWhatItNeeds));
        tests.put("mirror.says_what_it_costs", MachineStage.with(MirrorTest::saysWhatItCosts));
    }

    // Values

    private static void everyMinecraftItemHasAValue(GameTestHelper helper) {
        var worth = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR && isKnown(BuiltInRegistries.ITEM.getKey(item)))
                .collect(Collectors.toMap(Values::id, item -> Values.of(helper.getLevel(), new ItemStack(item))));
        var sorted = worth.entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().thenComparing(Map.Entry.comparingByKey())).toList();
        for (var one : sorted) helper.assertTrue(one.getValue() > 0, one.getKey() + " is worth nothing");
        for (var one : Map.of(Items.COBBLESTONE, 1.0, Items.IRON_INGOT, 128.0, Items.RAW_IRON, 256.0, Items.DIAMOND, 1_024.0, Items.DIAMOND_BLOCK, 9_216.0,
                Items.NETHERITE_INGOT, 12_288.0, Items.ELYTRA, 32_768.0).entrySet()) {
            helper.assertValueEqual(worth.get(Values.id(one.getKey())), one.getValue(), Component.literal(Values.id(one.getKey())));
        }
        helper.succeed();
    }

    private static boolean isKnown(Identifier item) {
        return item.getNamespace().equals("minecraft") || item.getNamespace().equals(Tsukumogami.ID);
    }

    /** Copy everything that a recipe needs, and what comes out is still worth less than what the mirror got for it. */
    private static void noRecipeEarnsAnything(GameTestHelper helper) {
        var level = helper.getLevel();
        var makings = Values.makings(level);
        helper.assertTrue(makings.size() > 1_000, "only " + makings.size() + " recipes");
        for (var making : makings) {
            double paid = making.needs().stream().mapToDouble(all -> all.stream().mapToDouble(item -> MirrorPrice.of(worth(helper, item), 0, 1).items()).min().orElseThrow()).sum();
            double earned = worth(helper, making.result()) * making.count() + making.returns().stream().mapToDouble(item -> worth(helper, item)).sum();
            helper.assertTrue(earned < paid, making + " earns " + earned + " for " + paid);
        }
        helper.succeed();
    }

    private static double worth(GameTestHelper helper, String item) {
        return Values.of(helper.getLevel(), new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(item))));
    }

    // What it refuses

    private static void spiritsAndFullBoxesRefuse(MachineStage stage) {
        var box = new ItemStack(Items.SHULKER_BOX);
        refuses(stage, box, false);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
        refuses(stage, box, true);
        refuses(stage, BenchTest.spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 3), true);
        for (var item : List.of(Items.EXPERIENCE_BOTTLE, Items.COMMAND_BLOCK, Items.SPAWNER, Items.COW_SPAWN_EGG, Items.DRAGON_EGG)) refuses(stage, new ItemStack(item), true);
        for (var item : List.of(Items.BUNDLE, Items.BEEHIVE, Items.CROSSBOW, Items.ELYTRA, Items.ENCHANTED_GOLDEN_APPLE)) refuses(stage, new ItemStack(item), false);
        // Whoever breaks a pot gets back what it's made of.
        refuses(stage, new ItemStack(Items.DECORATED_POT), false);
        refuses(stage, pot(Items.BRICK), false);
        refuses(stage, pot(Items.ANGLER_POTTERY_SHERD), true);
        // What it refuses never comes out, no matter how much it got.
        var stand = workplace(stage, SpiritKind.MIRROR);
        mood(stand, 100);
        chest(stage, 3, 0, 0).setItem(0, box);
        hang(stage, 3, 0, 0, Direction.SOUTH, say(SpiritWork.COPY, oneOf(Items.SHULKER_BOX)));
        stand.remember(stand.memory().with(rich()));
        work(stage, stand, 200);
        stage.equal(count(chest(stage, 3, 0, 0), Items.SHULKER_BOX), 1, "boxes");
    }

    private static ItemStack pot(Item side) {
        var pot = new ItemStack(Items.DECORATED_POT);
        var brick = Optional.of(new ItemStackTemplate(Items.BRICK));
        pot.set(DataComponents.POT_DECORATIONS, new PotDecorations(brick, Optional.of(new ItemStackTemplate(side)), brick, brick));
        return pot;
    }

    /** Everybody can fill as many bottles as they like. */
    private static void waterIsWorthNoMoreThanItsBottle(GameTestHelper helper) {
        var level = helper.getLevel();
        double bottle = Values.of(level, new ItemStack(Items.GLASS_BOTTLE));
        for (var item : List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION)) {
            for (var water : List.of(Potions.WATER, Potions.AWKWARD)) {
                helper.assertValueEqual(Values.offered(level, PotionContents.createItemStack(item, water)), bottle, Component.literal(Values.id(item)));
            }
            helper.assertTrue(Values.offered(level, PotionContents.createItemStack(item, Potions.HEALING)) > 10 * bottle, "healing is worth nothing");
        }
        helper.succeed();
    }

    private static void refuses(MachineStage stage, ItemStack stack, boolean isRefused) {
        stage.equal(Copying.refusal(stack).isPresent(), isRefused, "no to " + stack.getHoverName().getString());
    }

    static Target oneOf(Item item) {
        return new Target.These("one_item", Field.Row.ONE_ITEM, List.of(Values.id(item)));
    }

    static Offerings rich() {
        var offerings = Offerings.NONE.withItem("a", 1e6).withItem("b", 1e6).withItem("c", 1e6);
        for (var kind : List.of("cow", "pig", "sheep", "zombie", "skeleton", "blaze", "ghast", "shulker")) offerings = offerings.withCreature("minecraft:" + kind);
        return offerings;
    }

    // Who dies for it

    private static void die(LivingEntity creature) {
        creature.kill((ServerLevel) creature.level());
    }

    private static void petsNeverCount(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.MIRROR);
        LanternUmbrellaTest.floor(stage);
        work(stage, stand, 1);
        var wolf = put(stage, EntityTypes.WOLF, 1, 0, 1);
        wolf.setTame(true, true);
        var cow = put(stage, EntityTypes.COW, 1, 0, -1);
        cow.setCustomName(Component.literal("Berta"));
        var villager = put(stage, EntityTypes.VILLAGER, -1, 0, 1);
        for (var dear : List.of(wolf, cow, villager)) die(dear);
        stage.equal(stand.memory().offerings().creatures().toString(), "{}", "pets that count");
        for (int i = 0; i < 20; i++) die(put(stage, EntityTypes.PIG, 1, 0, 1));
        die(put(stage, EntityTypes.ZOMBIE, -1, 0, 1));
        // Outside of the rope nobody counts.
        die(put(stage, EntityTypes.SKELETON, 0, 9, 0));
        stage.equal(stand.memory().offerings().creatures().toString(), "{minecraft:pig=16, minecraft:zombie=1}", "creatures that count");
    }

    // The price

    private static void priceIsTakenOnlyWithTheCopy(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.MIRROR);
        mood(stand, 100);
        var chest = chest(stage, 3, 0, 0);
        chest.setItem(0, new ItemStack(Items.COAL, 1));
        hang(stage, 3, 0, 0, Direction.SOUTH, say(SpiritWork.COPY, oneOf(Items.COAL), new Condition.Fewer(3)));
        work(stage, stand, 100);
        stage.equal(count(chest, Items.COAL), 1, "coal for nothing");
        // There's no room for a copy, so nothing is taken.
        for (int slot = 1; slot < 27; slot++) chest.setItem(slot, new ItemStack(Items.DIRT, 64));
        chest.setItem(0, new ItemStack(Items.COAL, 64));
        hang(stage, 3, 0, 0, Direction.SOUTH, say(SpiritWork.COPY, oneOf(Items.COAL)));
        var paid = stand.memory().offerings().withItem("a", 32).withItem("b", 32);
        stand.remember(stand.memory().with(paid));
        work(stage, stand, 100);
        stage.equal(stand.memory().offerings(), paid, "what it got, while the chest is full");
        chest.setItem(0, new ItemStack(Items.COAL, 1));
        work(stage, stand, 200);
        stage.equal(count(chest, Items.COAL), 2, "coal for the price of one copy");
        stage.equal(stand.memory().offerings().items().toString(), "{}", "what is left");
        // The next one on the same day costs 80 instead of 64.
        stand.remember(stand.memory().with(paid));
        work(stage, stand, 200);
        stage.equal(count(chest, Items.COAL), 2, "coal at yesterday's price");
        stand.remember(stand.memory().with(paid.withItem("a", 8).withItem("b", 8)));
        work(stage, stand, 200);
        stage.equal(count(chest, Items.COAL), 3, "coal for 80");
    }

    private static void takesOnlyWhatItNeeds(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.MIRROR);
        mood(stand, 100);
        var wanted = chest(stage, 3, 0, 0);
        wanted.setItem(0, new ItemStack(Items.COAL, 1));
        var gifts = chest(stage, 0, 0, 3);
        gifts.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        gifts.setItem(1, new ItemStack(Items.OAK_LOG, 64));
        gifts.setItem(2, new ItemStack(Items.COAL, 5));
        gifts.setItem(3, BenchTest.spiritGear(BodyType.PICKAXE, SpiritKind.LANTERN, 3));
        hang(stage, 0, 0, 3, Direction.SOUTH, say(SpiritWork.OFFER, EmaTest.EVERYTHING));
        work(stage, stand, 200);
        stage.equal(count(gifts, Items.COBBLESTONE) + count(gifts, Items.OAK_LOG), 128, "gifts while nobody wants a copy");
        hang(stage, 3, 0, 0, Direction.SOUTH, say(SpiritWork.COPY, oneOf(Items.COAL), new Condition.Fewer(2)));
        work(stage, stand, 400);
        stage.equal(count(wanted, Items.COAL), 2, "coal");
        // 64 in all: 4 logs are half of it, 32 cobblestones the other half. Coal is what they want, so it's never a gift.
        stage.equal(count(gifts, Items.COBBLESTONE) + "," + count(gifts, Items.OAK_LOG) + "," + count(gifts, Items.COAL), "32,60,5", "gifts that are left");
        stage.helper.assertTrue(!gifts.getItem(3).isEmpty(), "it took a spirit");
    }

    private static void saysWhatItCosts(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.MIRROR);
        mood(stand, 100);
        var chest = chest(stage, 3, 0, 0);
        var plaque = hang(stage, 3, 0, 0, Direction.SOUTH, say(SpiritWork.COPY, oneOf(Items.DIAMOND)));
        says(stage, stand, plaque, "tsukumogami.mirror.no_original_here");
        chest.setItem(0, new ItemStack(Items.DIAMOND));
        says(stage, stand, plaque, "tsukumogami.mirror.worth", "tsukumogami.mirror.items", "tsukumogami.mirror.half", "tsukumogami.mirror.creatures");
        stand.remember(stand.memory().with(rich()));
        says(stage, stand, plaque, "tsukumogami.mirror.worth", "tsukumogami.mirror.items", "tsukumogami.mirror.half", "tsukumogami.mirror.creatures_so_far",
                "tsukumogami.mirror.ready");
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(stage.helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 5);
        stage.equal(Math.round(Values.of(stage.helper.getLevel(), sword)), 2 * 1_024L + 1 + 5 * 512, "value of a sword with sharpness 5");
    }

    private static void says(MachineStage stage, YorishiroBlockEntity stand,
            EmaBlockEntity plaque, String... keys) {
        work(stage, stand, 1);
        var said = new ArrayList<String>();
        for (var line : PlaceTest.place(stand).news(plaque)) {
            said.add(line.getContents() instanceof TranslatableContents text ? text.getKey() : line.getString());
        }
        stage.equal(said, List.of(keys), "what the plaque says");
    }
}

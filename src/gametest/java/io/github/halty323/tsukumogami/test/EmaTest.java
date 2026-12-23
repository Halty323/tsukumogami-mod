package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.PlaceTest.place;
import static io.github.halty323.tsukumogami.test.PlaceTest.workplace;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Action;
import io.github.halty323.tsukumogami.core.machine.Carrying;
import io.github.halty323.tsukumogami.core.machine.Condition;
import io.github.halty323.tsukumogami.core.machine.PaperWork;
import io.github.halty323.tsukumogami.core.machine.Problem;
import io.github.halty323.tsukumogami.core.machine.Sentence;
import io.github.halty323.tsukumogami.core.machine.Target;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.machine.Ema;
import io.github.halty323.tsukumogami.game.machine.EmaBlockEntity;
import io.github.halty323.tsukumogami.game.machine.EmaMenu;
import io.github.halty323.tsukumogami.game.machine.ItemGroups;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.Place;
import io.github.halty323.tsukumogami.game.machine.Sentences;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import io.github.halty323.tsukumogami.game.machine.YorishiroMenu;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.phys.AABB;

/** Plaques: what stands on them, where they hang, and what the server believes. */
final class EmaTest {
    static final Condition ALWAYS = new Condition.Always();
    static final Target EVERYTHING = Target.EVERYTHING;

    private EmaTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("ema.sentence_survives_picking_up", MachineStage.with(EmaTest::sentenceSurvivesPickingUp));
        tests.put("ema.server_refuses_unknown_parts", MachineStage.with(EmaTest::serverRefusesUnknownParts));
        tests.put("ema.side_decides_the_slot_of_a_furnace", MachineStage.with(EmaTest::sideDecidesTheSlotOfAFurnace));
        tests.put("ema.three_plaques_run_a_furnace", MachineStage.with(EmaTest::threePlaquesRunAFurnace));
        tests.put("ema.order_can_be_changed", MachineStage.with(EmaTest::orderCanBeChanged));
        tests.put("ema.plaque_copies_its_sentence", MachineStage.with(EmaTest::plaqueCopiesItsSentence));
        tests.put("ema.hangs_in_front_when_the_lid_has_no_room", MachineStage.with(EmaTest::hangsInFrontWhenTheLidHasNoRoom));
        tests.put("ema.says_what_is_wrong", MachineStage.with(EmaTest::saysWhatIsWrong));
        tests.put("ema.too_many_say_it", MachineStage.with(EmaTest::tooManySayIt));
        tests.put("ema.every_item_has_a_group", EmaTest::everyItemHasAGroup);
    }

    static Sentence say(Action action, Target target, Condition... conditions) {
        return new Sentence(action, target, conditions.length == 0 ? List.of(ALWAYS) : List.of(conditions));
    }

    static Target these(Item... items) {
        return new Target.These(List.of(items).stream().map(item -> BuiltInRegistries.ITEM.getKey(item).toString()).toList());
    }

    /** Hangs a plaque on one side of the block at this place. */
    static EmaBlockEntity hang(MachineStage stage, int x, int y, int z, Direction side, Sentence sentence) {
        var level = stage.helper.getLevel();
        var pos = stage.at(x, y, z).relative(side);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
        level.setBlock(pos, MachineItems.EMA.get().defaultBlockState().setValue(Ema.FACING, side), 2 | 16);
        var plaque = (EmaBlockEntity) level.getBlockEntity(pos);
        if (sentence != null) plaque.write(sentence);
        return plaque;
    }

    static Container chest(MachineStage stage, int x, int y, int z) {
        stage.set(x, y, z, Blocks.CHEST);
        return (Container) stage.helper.getLevel().getBlockEntity(stage.at(x, y, z));
    }

    /** The clock goes on, and only this stand works. */
    static void work(MachineStage stage, YorishiroBlockEntity stand, int ticks) {
        for (int i = 0; i < ticks; i++) {
            stage.setGameTime(stage.helper.getLevel().getGameTime() + 1);
            MachineStage.tick(stand, 1);
        }
    }

    static int count(Container container, Item item) {
        return IntStream.range(0, container.getContainerSize()).mapToObj(container::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static void sentenceSurvivesPickingUp(MachineStage stage) {
        stage.set(0, 0, 0, Blocks.CHEST);
        var sentence = say(Carrying.BRING, these(Items.IRON_INGOT, Items.GOLD_INGOT), new Condition.Fewer(64), new Condition.When("day", moment -> true));
        var plaque = hang(stage, 0, 0, 0, Direction.NORTH, sentence);
        var level = stage.helper.getLevel();
        level.destroyBlock(plaque.getBlockPos(), true, stage.player);
        var picked = level.getEntitiesOfClass(ItemEntity.class, new AABB(stage.center).inflate(4)).getFirst().getItem();
        stage.helper.assertTrue(picked.is(MachineItems.EMA_ITEM.get()), "no plaque");
        var kept = picked.get(ModComponents.SENTENCE.get());
        stage.equal(kept.target(), sentence.target(), "items");
        stage.equal(kept.conditions().size(), 2, "conditions");
        stage.equal(kept.fewerThan(), 64, "number");
        // Hung up again, and saved with the world.
        stage.hold(picked);
        ShrineTest.use(stage.player, stage.at(0, 0, 0), stage.player.getMainHandItem());
        var again = (EmaBlockEntity) level.getBlockEntity(stage.at(0, 1, 0));
        stage.equal(stage.reload(EmaBlockEntity.class, again).sentence().orElseThrow().target(), sentence.target(), "items after a restart");
        // When the chest is broken, the plaque falls down.
        level.destroyBlock(stage.center, false);
        level.getBlockState(stage.at(0, 1, 0)).updateNeighbourShapes(level, stage.at(0, 1, 0), 3);
        level.neighborChanged(stage.at(0, 1, 0), Blocks.AIR, null);
    }

    private static void serverRefusesUnknownParts(MachineStage stage) {
        for (var bad : List.of(
                "{action:{id:'dance'},target:{id:'everything'},conditions:[{id:'always'}]}",
                "{action:{id:'bring'},target:{id:'nothing'},conditions:[{id:'always'}]}",
                "{action:{id:'bring'},target:{id:'everything'},conditions:[{id:'tomorrow'}]}",
                "{action:{id:'bring'},target:{id:'everything'},conditions:[]}",
                "{action:{id:'bring'},target:{id:'everything'},conditions:[{id:'fewer'}]}",
                "{action:{id:'bring'},target:{id:'everything'},conditions:[{id:'fewer',fields:['many']}]}",
                "{action:{id:'bring'},target:{id:'everything'},conditions:[{id:'fewer',fields:[0]}]}",
                "{action:{id:'bring'},target:{id:'everything'},conditions:[{id:'fewer',fields:[10000]}]}",
                "{action:{id:'bring'},target:{id:'these',fields:[['a','b','c','d','e','f','g','h','i','j']]},conditions:[{id:'always'}]}",
                "{action:{id:'bring'},target:{id:'these',fields:[['Not Valid']]},conditions:[{id:'always'}]}",
                "{action:{id:'bring'},target:{id:'group',fields:['Not Valid']},conditions:[{id:'always'}]}",
                "{action:{id:'bring'},target:{id:'everything'},conditions:[{id:'day'},{id:'rain'},{id:'always'},{id:'night'}]}")) {
            stage.helper.assertTrue(Sentences.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(bad)).isError(), "accepted: " + bad);
        }
        stage.set(0, 0, 0, Blocks.CHEST);
        var plaque = hang(stage, 0, 0, 0, Direction.NORTH, say(Carrying.LEAVE, EVERYTHING));
        var menu = (EmaMenu) plaque.createMenu(1, stage.player.getInventory(), stage.player);
        for (var bad : List.of(say(Carrying.SWEEP, EVERYTHING), say(Carrying.BRING, new Target.Group("dreams")),
                say(Carrying.BRING, new Target.These(List.of("minecraft:dreams"))), say(Carrying.BRING, new Target.These(List.of("Not even an id"))),
                say(Carrying.BRING, EVERYTHING, new Condition.Fewer(-3)))) {
            stage.helper.assertFalse(menu.write(stage.player, bad), "written: " + bad);
        }
        stage.equal(plaque.sentence().orElseThrow().action(), Carrying.LEAVE, "what stands there");
        var good = say(Carrying.BRING, new Target.Group("ores"));
        var here = stage.player.position();
        stage.player.setPos(here.add(20, 0, 0));
        stage.helper.assertFalse(menu.write(stage.player, good), "written from far away");
        stage.player.setPos(here);
        stage.helper.assertTrue(menu.write(stage.player, good), "a good sentence is refused");
        stage.equal(plaque.sentence().orElseThrow(), good, "what stands there");
        menu.removed(stage.player);
    }

    private static void sideDecidesTheSlotOfAFurnace(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.MIRROR);
        var chest = chest(stage, 3, 0, 0);
        chest.setItem(0, new ItemStack(Items.COAL, 20));
        chest.setItem(1, new ItemStack(Items.IRON_SWORD));
        stage.set(-3, 1, 0, Blocks.FURNACE);
        var furnace = (FurnaceBlockEntity) stage.helper.getLevel().getBlockEntity(stage.at(-3, 1, 0));
        hang(stage, -3, 1, 0, Direction.UP, say(Carrying.BRING, these(Items.COAL), new Condition.Fewer(5)));
        hang(stage, -3, 1, 0, Direction.EAST, say(Carrying.BRING, EVERYTHING, new Condition.Fewer(3)));
        work(stage, stand, 400);
        stage.equal(furnace.getItem(0).getCount(), 5, "above");
        stage.equal(furnace.getItem(1).getCount(), 3, "beside");
        stage.helper.assertTrue(furnace.getItem(1).is(Items.COAL), "no coal beside");
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 7));
        hang(stage, -3, 1, 0, Direction.DOWN, say(Carrying.TAKE, EVERYTHING));
        work(stage, stand, 400);
        stage.equal(count(chest, Items.IRON_INGOT), 7, "ingots in the chest");
        stage.equal(count(chest, Items.COAL), 12, "coal in the chest");
        stage.equal(count(chest, Items.IRON_SWORD), 1, "swords in the chest");
    }

    private static void threePlaquesRunAFurnace(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        var chest = chest(stage, 3, 0, 0);
        chest.setItem(0, new ItemStack(Items.RAW_IRON, 12));
        chest.setItem(5, new ItemStack(Items.COAL, 9));
        stage.set(-3, 1, 0, Blocks.FURNACE);
        var level = stage.helper.getLevel();
        var pos = stage.at(-3, 1, 0);
        hang(stage, -3, 1, 0, Direction.UP, say(Carrying.BRING, new Target.Group("ores"), new Condition.Fewer(8)));
        hang(stage, -3, 1, 0, Direction.WEST, say(Carrying.BRING, these(Items.COAL), new Condition.Fewer(2)));
        hang(stage, -3, 1, 0, Direction.DOWN, say(Carrying.TAKE, EVERYTHING));
        var furnace = (FurnaceBlockEntity) level.getBlockEntity(pos);
        for (int i = 0; i < 12 * 200 + 400; i++) {
            work(stage, stand, 1);
            AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
        }
        // Coal is in the same group as ores, so it goes in from above as well. Nobody but the player knows better.
        stage.equal(count(chest, Items.IRON_INGOT) + furnace.getItem(2).getCount(), 12, "ingots");
        stage.equal(count(chest, Items.IRON_INGOT), 12, "ingots in the chest");
        stage.equal(count(chest, Items.RAW_IRON) + count(furnace, Items.RAW_IRON), 0, "raw iron");
    }

    private static void orderCanBeChanged(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.BROOM);
        chest(stage, 3, 0, 0);
        chest(stage, -3, 0, 0);
        var first = hang(stage, 3, 0, 0, Direction.UP, say(Carrying.BRING, these(Items.DIRT)));
        place(stand);
        var second = hang(stage, -3, 0, 0, Direction.UP, say(Carrying.BRING, these(Items.DIRT)));
        stage.equal(order(place(stand)), List.of(first.getBlockPos(), second.getBlockPos()), "order");
        var menu = (YorishiroMenu) stand.createMenu(1, stage.player.getInventory(), stage.player);
        menu.broadcastChanges();
        stage.equal(menu.contents().plaques().size(), 2, "rows");
        menu.clickMenuButton(stage.player, YorishiroMenu.button(1, true));
        stage.equal(order(place(stand)), List.of(second.getBlockPos(), first.getBlockPos()), "order after a click");
        menu.clickMenuButton(stage.player, YorishiroMenu.button(9, true));
        var loaded = stage.reload(YorishiroBlockEntity.class, stand);
        stage.equal(order(place(loaded)), List.of(second.getBlockPos(), first.getBlockPos()), "order after a restart");
        var chest = chest(stage, 0, 0, 3);
        chest.setItem(0, new ItemStack(Items.DIRT, 10));
        work(stage, loaded, 60);
        stage.equal(count((Container) stage.helper.getLevel().getBlockEntity(stage.at(-3, 0, 0)), Items.DIRT), 10, "dirt where the first plaque hangs");
    }

    private static List<BlockPos> order(Place place) {
        return place.plaques().stream().map(hung -> hung.plaque().getBlockPos()).toList();
    }

    private static void plaqueCopiesItsSentence(MachineStage stage) {
        stage.set(0, 0, 0, Blocks.CHEST);
        var plaque = hang(stage, 0, 0, 0, Direction.UP, say(Carrying.LEAVE, EVERYTHING));
        var item = new ItemStack(MachineItems.EMA_ITEM.get());
        item.set(ModComponents.SENTENCE.get(), say(Carrying.TAKE, these(Items.DIRT)));
        ShrineTest.use(stage.player, plaque.getBlockPos(), item);
        stage.equal(plaque.sentence().orElseThrow(), say(Carrying.TAKE, these(Items.DIRT)), "what stands there");
        stage.equal(stage.player.getMainHandItem().getCount(), 1, "plaques in the hand");
    }

    /** Whoever clicks on the lid of a chest that is under another one means the chest. */
    private static void hangsInFrontWhenTheLidHasNoRoom(MachineStage stage) {
        stage.set(0, 0, 0, Blocks.CHEST);
        stage.set(0, 1, 0, Blocks.CHEST);
        stage.player.snapTo(stage.center.getX() + 0.5, stage.center.getY(), stage.center.getZ() - 2, 0, 30);
        var written = new ItemStack(MachineItems.EMA_ITEM.get(), 2);
        written.set(ModComponents.SENTENCE.get(), say(Carrying.LEAVE, EVERYTHING));
        ShrineTest.use(stage.player, stage.center, written);
        var plaque = stage.helper.getLevel().getBlockEntity(stage.at(0, 0, -1));
        stage.helper.assertTrue(plaque instanceof EmaBlockEntity ema && ema.sentence().isPresent(), "no plaque in front: " + stage.get(0, 0, -1));
        ShrineTest.use(stage.player, stage.center, written);
        stage.equal(written.getCount(), 1, "plaques in the hand after there was no room at all");
        stage.helper.assertTrue(stage.player.containerMenu == stage.player.inventoryMenu, "the chest is open");
    }

    private static void saysWhatIsWrong(MachineStage stage) {
        chest(stage, 3, 0, 0);
        var brings = hang(stage, 3, 0, 0, Direction.UP, say(Carrying.BRING, these(Items.DIRT)));
        problem(stage, brings, Problem.NO_ROPE);
        var stand = workplace(stage, SpiritKind.LANTERN);
        problem(stage, brings, null);
        var takes = hang(stage, 3, 0, 0, Direction.NORTH, say(Carrying.TAKE, EVERYTHING));
        problem(stage, brings, Problem.TAKEN_AWAY);
        problem(stage, takes, Problem.BROUGHT_BACK);
        problem(stage, hang(stage, 0, 0, 0, Direction.UP, say(Carrying.SORT, EVERYTHING)), Problem.WRONG_SPIRIT);
        problem(stage, hang(stage, 0, 0, 0, Direction.WEST, say(Carrying.TAKE, EVERYTHING)), Problem.WRONG_PLACE);
        stage.player.setShiftKeyDown(true);
        ShrineTest.use(stage.player, stage.center, ItemStack.EMPTY);
        stage.helper.assertTrue(stand.item().isEmpty(), "the spirit still sits there");
        problem(stage, takes, Problem.NO_SPIRIT);
    }

    /** One place looks after 32 plaques and 3 spirits. Whoever is left out says so. */
    private static void tooManySayIt(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        for (int i = 0; i < 32; i++) {
            stage.set(i % 8 - 4, 0, i / 8 * 2 - 3, Blocks.STONE);
            hang(stage, i % 8 - 4, 0, i / 8 * 2 - 3, Direction.UP, say(PaperPeopleTest.paper(PaperWork.Task.BREAK, 1), new Target.All("every_block")));
        }
        place(stand);
        stage.set(4, 0, 4, Blocks.CHEST);
        var last = hang(stage, 4, 0, 4, Direction.UP, say(Carrying.LEAVE, EVERYTHING));
        problem(stage, last, Problem.ONE_TOO_MANY);
        var menu = (YorishiroMenu) stand.createMenu(1, stage.player.getInventory(), stage.player);
        // An empty stand keeps nobody from working.
        for (int i = 0; i < 3; i++) PlaceTest.stand(stage, i - 1, 3, 0);
        for (int i = 0; i < 3; i++) {
            var other = PlaceTest.stand(stage, i - 1, 4, 4);
            place(stand);
            stage.equal(says(menu).contains("spirits_too_many"), false, "one too many, but there are only " + (i + 1));
            other.setItem(BenchTest.spiritGear(BodyType.PICKAXE, SpiritKind.BROOM, 10 + i));
        }
        place(stand);
        stage.equal(says(menu).contains("spirits_too_many"), true, "four spirits, but nobody says that it's one too many");
        menu.removed(stage.player);
    }

    private static String says(YorishiroMenu menu) {
        for (int i = 0; i < 20; i++) menu.broadcastChanges();
        return menu.contents().toString();
    }

    private static void problem(MachineStage stage, EmaBlockEntity plaque, Problem expected) {
        var menu = (EmaMenu) plaque.createMenu(1, stage.player.getInventory(), stage.player);
        stage.equal(menu.problem(), Optional.ofNullable(expected), "problem of " + plaque.sentence().orElseThrow());
        menu.removed(stage.player);
    }

    private static void everyItemHasAGroup(GameTestHelper helper) {
        helper.assertValueEqual(ItemGroups.of(Items.IRON_ORE), "ores", "iron ore");
        helper.assertValueEqual(ItemGroups.of(Items.REDSTONE), "redstone", "redstone");
        helper.assertValueEqual(ItemGroups.of(Items.DIAMOND_PICKAXE), "tools", "pickaxe");
        helper.assertValueEqual(ItemGroups.of(Items.IRON_INGOT), "metals", "ingot");
        helper.assertValueEqual(ItemGroups.of(Items.OAK_LOG), "wood", "log");
        helper.assertValueEqual(ItemGroups.of(Items.ROTTEN_FLESH), "monster_drops", "rotten flesh");
        var groups = BuiltInRegistries.ITEM.stream().map(ItemGroups::of).collect(Collectors.toSet());
        helper.assertTrue(groups.containsAll(ItemGroups.all()), "empty groups: " + ItemGroups.all() + " but only " + groups);
        helper.succeed();
    }
}

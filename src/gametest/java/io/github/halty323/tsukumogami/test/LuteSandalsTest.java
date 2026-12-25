package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.BenchTest.spiritGear;
import static io.github.halty323.tsukumogami.test.EmaTest.chest;
import static io.github.halty323.tsukumogami.test.EmaTest.count;
import static io.github.halty323.tsukumogami.test.EmaTest.hang;
import static io.github.halty323.tsukumogami.test.EmaTest.say;
import static io.github.halty323.tsukumogami.test.EmaTest.these;
import static io.github.halty323.tsukumogami.test.EmaTest.work;
import static io.github.halty323.tsukumogami.test.LanternUmbrellaTest.mood;
import static io.github.halty323.tsukumogami.test.LanternUmbrellaTest.put;
import static io.github.halty323.tsukumogami.test.PlaceTest.stand;
import static io.github.halty323.tsukumogami.test.PlaceTest.workplace;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Carrying;
import io.github.halty323.tsukumogami.core.machine.Condition;
import io.github.halty323.tsukumogami.core.machine.Problem;
import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.core.machine.Target;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.Parcels;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** What lutes and sandals do in a place. */
final class LuteSandalsTest {
    private static final Target EVERY_MACHINE = new Target.All("every_machine");

    private LuteSandalsTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("spirits.furnace_runs_faster_and_uses_fuel_faithfully", MachineStage.with(LuteSandalsTest::furnaceRunsFasterAndUsesFuelFaithfully));
        tests.put("spirits.two_lutes_dont_add_up", MachineStage.with(LuteSandalsTest::twoLutesDontAddUp));
        tests.put("spirits.raising_stops_at_the_number", MachineStage.with(LuteSandalsTest::raisingStopsAtTheNumber));
        tests.put("spirits.parcel_waits_for_the_other_side", MachineStage.with(LuteSandalsTest::parcelWaitsForTheOtherSide));
        tests.put("spirits.parcel_crosses_dimensions", MachineStage.with(LuteSandalsTest::parcelCrossesDimensions));
        tests.put("spirits.lost_sandal_gives_the_parcel_back", MachineStage.with(LuteSandalsTest::lostSandalGivesTheParcelBack));
        tests.put("spirits.sandals_are_never_doubled", MachineStage.with(LuteSandalsTest::sandalsAreNeverDoubled));
    }

    // Lute

    private static Container furnace(MachineStage stage) {
        stage.set(3, 0, 0, Blocks.AIR);
        stage.set(3, 0, 0, Blocks.FURNACE);
        var furnace = (Container) stage.helper.getLevel().getBlockEntity(stage.at(3, 0, 0));
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 9));
        furnace.setItem(1, new ItemStack(Items.COAL));
        return furnace;
    }

    private static void run(MachineStage stage, YorishiroBlockEntity stand, int ticks) {
        for (int i = 0; i < ticks; i++) {
            work(stage, stand, 1);
            MachineStage.tick(stage.helper.getLevel().getBlockEntity(stage.at(3, 0, 0)), 1);
        }
    }

    private static void furnaceRunsFasterAndUsesFuelFaithfully(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LUTE);
        mood(stand, 100);
        var furnace = furnace(stage);
        run(stage, stand, 201);
        stage.equal(furnace.getItem(2).getCount(), 1, "iron without a beat");
        furnace = furnace(stage);
        hang(stage, 0, 0, 0, Direction.UP, say(SpiritWork.BEAT, EVERY_MACHINE));
        run(stage, stand, 20);
        int before = furnace.getItem(2).getCount();
        run(stage, stand, 200);
        stage.equal(furnace.getItem(2).getCount() - before, 3, "iron in 10 seconds with the best beat");
        run(stage, stand, 600);
        // One coal is enough for 8 of them, no matter how fast.
        stage.equal(furnace.getItem(2).getCount() + "," + furnace.getItem(0).getCount(), "8,1", "iron from one coal");
    }

    private static void twoLutesDontAddUp(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LUTE);
        mood(stand, 100);
        var other = PaperPeopleTest.seat(stage, 0, 0, 3, spiritGear(BodyType.AXE, SpiritKind.LUTE, 9));
        mood(other, 100);
        var furnace = furnace(stage);
        hang(stage, 0, 0, 0, Direction.UP, say(SpiritWork.BEAT, EVERY_MACHINE));
        hang(stage, 0, 0, 3, Direction.UP, say(SpiritWork.BEAT, EVERY_MACHINE));
        hang(stage, 3, 0, 0, Direction.SOUTH, say(SpiritWork.BEAT, EVERY_MACHINE));
        run(stage, stand, 220);
        stage.helper.assertTrue(furnace.getItem(2).getCount() <= 3, "too fast: " + furnace.getItem(2).getCount());
    }

    private static void raisingStopsAtTheNumber(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LUTE);
        LanternUmbrellaTest.floor(stage);
        var chest = chest(stage, 3, 0, 0);
        chest.setItem(4, new ItemStack(Items.WHEAT, 40));
        chest.setItem(5, new ItemStack(Items.CARROT, 40));
        var cows = new ArrayList<Animal>();
        for (int i = 0; i < 8; i++) cows.add(put(stage, EntityTypes.COW, i % 4 - 2, 0, i / 4 + 2));
        put(stage, EntityTypes.PIG, 0, 0, -3);
        var plaque = hang(stage, 0, 0, 0, Direction.UP, say(SpiritWork.RAISE, new Target.Creature(Target.Creature.ANIMALS, "minecraft:cow"),
                new Condition.Fewer(10)));
        work(stage, stand, 1_000);
        stage.equal(cows.stream().filter(Animal::isInLove).count(), 4L, "cows in love, until there are 10");
        stage.equal(count(chest, Items.WHEAT) + "," + count(chest, Items.CARROT), "36,40", "food");
        // Without a number there are 12 in the end.
        plaque.write(say(SpiritWork.RAISE, new Target.Creature(Target.Creature.ANIMALS, "minecraft:cow")));
        work(stage, stand, 1_000);
        stage.equal(cows.stream().filter(Animal::isInLove).count(), 8L, "cows in love, until there are 12");
        for (int i = 0; i < 4; i++) cows.add(put(stage, EntityTypes.COW, i - 2, 0, 1));
        cows.forEach(cow -> cow.setInLoveTime(0));
        work(stage, stand, 1_000);
        stage.equal(cows.stream().filter(Animal::isInLove).count(), 0L, "cows in love when there are enough");
        stage.equal(count(chest, Items.WHEAT), 32, "wheat");
    }

    // Sandals

    private static ItemStack sandals() {
        return spiritGear(BodyType.AXE, SpiritKind.SANDALS, 5);
    }

    /** The second sandal stays on a stand here, and the player still has the first one. */
    private static YorishiroBlockEntity leaveSecond(MachineStage stage, int x, int y, int z, ItemStack sandals) {
        var there = stand(stage, x, y, z);
        stage.player.setShiftKeyDown(true);
        ShrineTest.use(stage.player, stage.at(x, y, z), sandals);
        stage.player.setShiftKeyDown(false);
        stage.helper.assertTrue(there.hasTwin(), "no sandal here");
        stage.helper.assertTrue(there.item().isEmpty() && sandals.getCount() == 1, "the spirit went with the wrong one");
        return there;
    }

    /** A place around the stand in the middle, with its first sandal. */
    private static YorishiroBlockEntity seatFirst(MachineStage stage, ItemStack sandals) {
        var here = stand(stage, 0, 0, 0);
        ShrineTest.use(stage.player, stage.center, sandals);
        here.hangRope(BoundingBox.fromCorners(stage.at(-4, -1, -4), stage.at(4, 4, 4)));
        return here;
    }

    private static Container otherChest(MachineStage stage, YorishiroBlockEntity there) {
        var chest = chest(stage, 6, 0, 7);
        there.hangRope(BoundingBox.fromCorners(stage.at(6, 0, 6), stage.at(7, 2, 7)));
        return chest;
    }

    private static void parcelWaitsForTheOtherSide(MachineStage stage) {
        var sandals = sandals();
        var there = leaveSecond(stage, 6, 0, 6, sandals);
        var here = seatFirst(stage, sandals);
        var chest = chest(stage, 3, 0, 0);
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, 64));
        chest.setItem(1, new ItemStack(Items.IRON_INGOT, 30));
        chest.setItem(2, new ItemStack(Items.DIRT, 64));
        var plaque = hang(stage, 3, 0, 0, Direction.WEST, say(SpiritWork.SEND, these(Items.IRON_INGOT), new Condition.More(10)));
        work(stage, here, 400);
        stage.helper.assertTrue(plaque.problem().isEmpty(), "problem: " + plaque.problem());
        stage.equal(count(chest, Items.IRON_INGOT) + "," + count(chest, Items.DIRT), "10,64", "iron and dirt that stay");

        // It waits in the saved world.
        var level = stage.helper.getLevel();
        var ops = RegistryOps.create(NbtOps.INSTANCE, level.registryAccess());
        var saved = Parcels.CODEC.encodeStart(ops, Parcels.of(level.getServer())).getOrThrow();
        stage.equal(Parcels.CODEC.encodeStart(ops, Parcels.CODEC.parse(ops, saved).getOrThrow()).getOrThrow(), saved, "parcels after a restart");
        stage.helper.assertTrue(saved.toString().contains("iron_ingot"), "no iron in the saved world");

        // Without a chest there, too.
        work(stage, there, 100);
        stage.equal(stage.dropped(Items.IRON_INGOT), 0, "iron on the ground");
        var other = otherChest(stage, there);
        work(stage, there, 100);
        stage.equal(count(other, Items.IRON_INGOT), 84, "iron that has arrived");
        work(stage, here, 200);
        work(stage, there, 100);
        stage.equal(count(other, Items.IRON_INGOT) + count(chest, Items.IRON_INGOT), 94, "all iron");

        // Another spirit can send things back.
        PaperPeopleTest.seat(stage, 7, 0, 6, spiritGear(BodyType.AXE, SpiritKind.LANTERN, 8));
        hang(stage, 6, 0, 7, Direction.UP, say(SpiritWork.SEND, these(Items.IRON_INGOT)));
        plaque.write(say(Carrying.BRING, these(Items.IRON_INGOT)));
        work(stage, there, 200);
        work(stage, here, 200);
        stage.equal(count(chest, Items.IRON_INGOT), 94, "iron that came back");
    }

    private static void parcelCrossesDimensions(MachineStage stage) {
        var elsewhere = stage.helper.getLevel().getServer().getLevel(Level.NETHER);
        stage.helper.assertTrue(elsewhere != null, "this world has no Nether");
        var pos = new BlockPos(8, 100, 8);
        elsewhere.getChunk(pos);
        elsewhere.setBlock(pos, MachineItems.YORISHIRO.get().defaultBlockState(), 2 | 16);
        elsewhere.setBlock(pos.east(), Blocks.BARREL.defaultBlockState(), 2 | 16);
        try {
            var sandals = sandals();
            var there = (YorishiroBlockEntity) elsewhere.getBlockEntity(pos);
            there.leaveSecond(SpiritItems.spiritOf(sandals).orElseThrow().id());
            there.hangRope(new BoundingBox(pos).inflatedBy(1));
            var here = seatFirst(stage, sandals);
            chest(stage, 3, 0, 0).setItem(0, new ItemStack(Items.EMERALD, 7));
            hang(stage, 0, 0, 0, Direction.UP, say(SpiritWork.SEND, these(Items.EMERALD)));
            work(stage, here, 100);
            work(stage, there, 20);
            stage.equal(count((Container) elsewhere.getBlockEntity(pos.east()), Items.EMERALD), 7, "emeralds in the Nether");
        } finally {
            for (var one : List.of(pos, pos.east())) elsewhere.setBlock(one, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
    }

    private static void lostSandalGivesTheParcelBack(MachineStage stage) {
        var sandals = sandals();
        leaveSecond(stage, 6, 0, 6, sandals);
        var here = seatFirst(stage, sandals);
        var chest = chest(stage, 3, 0, 0);
        chest.setItem(0, new ItemStack(Items.GOLD_INGOT, 64));
        var plaque = hang(stage, 3, 0, 0, Direction.WEST, say(SpiritWork.SEND, Target.EVERYTHING));
        work(stage, here, 100);
        stage.equal(count(chest, Items.GOLD_INGOT), 0, "gold that stays");
        // An explosion on the other side.
        stage.helper.getLevel().destroyBlock(stage.at(6, 0, 6), false);
        stage.equal(stage.dropped(Items.GOLD_INGOT), 0, "gold on the other side");
        work(stage, here, 100);
        stage.equal(count(chest, Items.GOLD_INGOT), 64, "gold that came back");
        stage.equal(plaque.problem().orElseThrow(), Problem.NO_OTHER_SANDAL, "what the plaque says");

        // The player takes the first one while something waits.
        here.giveSpiritTo(stage.player);
        var again = held(stage);
        var there = leaveSecond(stage, 6, 0, 6, again);
        ShrineTest.use(stage.player, stage.center, again);
        work(stage, here, 100);
        stage.equal(count(chest, Items.GOLD_INGOT), 0, "gold that stays the second time");
        here.giveSpiritTo(stage.player);
        work(stage, there, 100);
        stage.helper.assertFalse(there.hasTwin(), "the second sandal is still there");
        stage.equal(stage.dropped(Items.GOLD_INGOT), 0, "gold while nobody is there");
        stage.player.setPos(there.getBlockPos().getX(), there.getBlockPos().getY(), there.getBlockPos().getZ());
        work(stage, there, 100);
        stage.equal(stage.dropped(Items.GOLD_INGOT), 64, "gold on the other side");
    }

    private static ItemStack held(MachineStage stage) {
        return SpiritItems.carriedBy(stage.player).stream().findFirst().orElseThrow();
    }

    private static int sandalsAnywhere(MachineStage stage) {
        int carried = SpiritItems.carriedBy(stage.player).size();
        int onTheGround = 0;
        for (Item item : List.of(sandals().getItem(), ModItems.OLD_SANDALS.get())) onTheGround += stage.dropped(item);
        return carried + onTheGround;
    }

    private static void sandalsAreNeverDoubled(MachineStage stage) {
        var sandals = sandals();
        stage.hold(sandals);
        var there = leaveSecond(stage, 6, 0, 6, sandals);
        stage.equal(sandalsAnywhere(stage), 1, "after leaving the second one");
        var elsewhere = leaveSecond(stage, -6, 0, 6, sandals);
        work(stage, there, 20);
        stage.helper.assertFalse(there.hasTwin(), "the second sandal is in two places");
        elsewhere.giveSpiritTo(stage.player);
        stage.equal(sandalsAnywhere(stage), 1, "after taking the second one");
        leaveSecond(stage, 6, 0, 6, sandals);
        stage.helper.getLevel().destroyBlock(stage.at(6, 0, 6), true);
        stage.equal(sandalsAnywhere(stage), 1, "after breaking the stand of the second one");
        // Nothing else can sit where the second one is, and it can't sit where something else is.
        there = leaveSecond(stage, 6, 0, 6, sandals);
        stage.helper.assertTrue(there.item().isEmpty(), "somebody sits on the sandal");
        // As if somebody had copied the stand: the pair has only one place for the second one.
        seatFirst(stage, sandals);
        stage.player.getInventory().clearContent();
        stage.helper.getLevel().destroyBlock(stage.center, true);
        work(stage, there, 20);
        stage.equal(sandalsAnywhere(stage), 1, "after breaking the stand of the first one");
        stage.helper.assertFalse(there.hasTwin(), "a sandal without its pair");
    }
}

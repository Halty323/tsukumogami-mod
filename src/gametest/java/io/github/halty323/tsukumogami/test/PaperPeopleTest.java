package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.BenchTest.spiritGear;
import static io.github.halty323.tsukumogami.test.EmaTest.chest;
import static io.github.halty323.tsukumogami.test.EmaTest.count;
import static io.github.halty323.tsukumogami.test.EmaTest.hang;
import static io.github.halty323.tsukumogami.test.EmaTest.say;
import static io.github.halty323.tsukumogami.test.EmaTest.these;
import static io.github.halty323.tsukumogami.test.EmaTest.work;
import static io.github.halty323.tsukumogami.test.PlaceTest.place;
import static io.github.halty323.tsukumogami.test.PlaceTest.stand;
import static io.github.halty323.tsukumogami.test.PlaceTest.workplace;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Bond;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Carrying;
import io.github.halty323.tsukumogami.core.machine.Condition;
import io.github.halty323.tsukumogami.core.machine.Field;
import io.github.halty323.tsukumogami.core.machine.PaperWork;
import io.github.halty323.tsukumogami.core.machine.PaperWork.Task;
import io.github.halty323.tsukumogami.core.machine.Target;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** Paper people break, place and use blocks, and several spirits share a place. */
final class PaperPeopleTest {
    private PaperPeopleTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("paper.cobblestone_generator", MachineStage.with(PaperPeopleTest::cobblestoneGenerator));
        tests.put("paper.places_from_chests", MachineStage.with(PaperPeopleTest::placesFromChests));
        tests.put("paper.uses_things_on_blocks_and_animals", MachineStage.with(PaperPeopleTest::usesThingsOnBlocksAndAnimals));
        tests.put("paper.protected_blocks_stay", MachineStage.with(PaperPeopleTest::protectedBlocksStay));
        tests.put("paper.never_breaks_its_own_machine", MachineStage.with(PaperPeopleTest::neverBreaksItsOwnMachine));
        tests.put("paper.full_chests_let_things_fall", MachineStage.with(PaperPeopleTest::fullChestsLetThingsFall));
        tests.put("paper.three_spirits_share_a_place", MachineStage.with(PaperPeopleTest::threeSpiritsShareAPlace));
        tests.put("paper.rivals_are_not_slower", MachineStage.with(PaperPeopleTest::rivalsAreNotSlower));
        tests.put("paper.they_talk_at_work", MachineStage.with(PaperPeopleTest::theyTalkAtWork));
        tests.put("paper.ores_from_paper_people_count_as_placed", MachineStage.with(PaperPeopleTest::oresCountAsPlaced));
    }

    static PaperWork paper(Task task, int reach) {
        return new PaperWork(task, String.valueOf(reach));
    }

    static Target blocks(Block... blocks) {
        return new Target.These("these_blocks", Field.Row.BLOCKS,
                Stream.of(blocks).map(block -> BuiltInRegistries.ITEM.getKey(block.asItem()).toString()).toList());
    }

    private static final Target EVERY_BLOCK = new Target.All("every_block");
    private static final Target HAND = new Target.All("hand");

    private static void cobblestoneGenerator(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        var chest = chest(stage, 3, 0, 0);
        stage.set(-3, 0, 0, Blocks.STONE);
        hang(stage, -3, 0, 0, Direction.EAST, say(paper(Task.BREAK, 1), blocks(Blocks.STONE), new Condition.Fewer(5)));
        for (int i = 0; i < 20; i++) {
            if (stage.get(-1, 0, 0) == Blocks.AIR) stage.set(-1, 0, 0, Blocks.STONE);
            work(stage, stand, 20);
        }
        // Stone turns into cobblestone, and that is what counts.
        stage.equal(count(chest, Items.COBBLESTONE), 5, "cobblestone");
        stage.equal(stage.dropped(Items.COBBLESTONE), 0, "cobblestone on the ground");
        stage.helper.assertTrue(stage.get(-1, 0, 0) == Blocks.STONE, "it goes on");
    }

    private static void placesFromChests(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        var chest = chest(stage, 3, 0, 0);
        chest.setItem(0, new ItemStack(Items.STONE, 20));
        chest.setItem(1, new ItemStack(Items.DIRT, 20));
        stage.set(-3, 1, 0, Blocks.STONE);
        hang(stage, -3, 1, 0, Direction.EAST, say(paper(Task.PLACE, 3), blocks(Blocks.STONE), new Condition.More(12)));
        work(stage, stand, 400);
        int placed = 0;
        for (int y = 0; y <= 2; y++) {
            for (int z = -1; z <= 1; z++) placed += stage.get(-1, y, z) == Blocks.STONE ? 1 : 0;
        }
        stage.equal(placed, 8, "stones in the wall");
        stage.equal(count(chest, Items.STONE), 12, "stones in the chest");
        stage.equal(count(chest, Items.DIRT), 20, "dirt in the chest");
    }

    private static void usesThingsOnBlocksAndAnimals(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        var chest = chest(stage, 3, 0, 0);
        chest.setItem(3, new ItemStack(Items.WHEAT_SEEDS, 10));
        chest.setItem(5, new ItemStack(Items.BONE_MEAL, 64));
        chest.setItem(7, new ItemStack(Items.SHEARS));
        chest.setItem(9, new ItemStack(Items.BUCKET));
        // A plaque that lies in the middle of a field: seeds first, then bone meal.
        for (var pos : BlockPos.betweenClosed(-4, -1, -4, -2, -1, -2)) stage.set(pos.getX(), pos.getY(), pos.getZ(), Blocks.FARMLAND);
        hang(stage, -3, -1, -3, Direction.UP, say(paper(Task.USE, 3), these(Items.WHEAT_SEEDS, Items.BONE_MEAL)));
        work(stage, stand, 1_200);
        int grown = 0;
        for (var pos : BlockPos.betweenClosed(stage.at(-4, 0, -4), stage.at(-2, 0, -2))) {
            var state = stage.helper.getLevel().getBlockState(pos);
            if (state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) > 0) grown++;
        }
        stage.helper.assertTrue(grown >= 6, "plants that have grown: " + grown);
        stage.equal(count(chest, Items.WHEAT_SEEDS), 2, "seeds in the chest");

        // Shears and buckets come back into the slot from which they were taken.
        stage.set(4, 0, 3, Blocks.STONE);
        var sheep = EntityTypes.SHEEP.create(stage.helper.getLevel(), EntitySpawnReason.COMMAND);
        sheep.setNoAi(true);
        sheep.setPos(Vec3.atBottomCenterOf(stage.at(2, 0, 3)));
        stage.helper.getLevel().addFreshEntity(sheep);
        hang(stage, 4, 0, 3, Direction.WEST, say(paper(Task.USE, 1), these(Items.SHEARS)));
        work(stage, stand, 100);
        stage.helper.assertTrue(sheep.isSheared(), "the sheep still has its wool");
        stage.helper.assertTrue(chest.getItem(7).is(Items.SHEARS) && chest.getItem(7).getDamageValue() > 0, "where are the shears?");
        sheep.discard();

        stage.set(4, 0, -3, Blocks.STONE);
        stage.set(2, 0, -3, Blocks.WATER);
        hang(stage, 4, 0, -3, Direction.WEST, say(paper(Task.USE, 1), these(Items.BUCKET)));
        work(stage, stand, 100);
        stage.equal(count(chest, Items.WATER_BUCKET) + ":" + count(chest, Items.BUCKET), "1:0", "buckets");

        stage.set(0, 2, 4, Blocks.STONE);
        stage.set(0, 2, 2, Blocks.LEVER);
        hang(stage, 0, 2, 4, Direction.NORTH, say(paper(Task.USE, 1), HAND));
        boolean before = stage.helper.getLevel().getBlockState(stage.at(0, 2, 2)).getValue(LeverBlock.POWERED);
        var seen = new ArrayList<Boolean>(List.of(before));
        for (int i = 0; i < 60; i++) {
            work(stage, stand, 1);
            boolean now = stage.helper.getLevel().getBlockState(stage.at(0, 2, 2)).getValue(LeverBlock.POWERED);
            if (now != seen.getLast()) seen.add(now);
        }
        stage.helper.assertTrue(seen.size() > 1, "nobody pulls the lever");
    }

    private static void protectedBlocksStay(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        stage.set(-3, 0, 0, Blocks.STONE);
        stage.set(-1, 0, 0, Blocks.DIRT);
        hang(stage, -3, 0, 0, Direction.EAST, say(paper(Task.BREAK, 1), EVERY_BLOCK));
        var asked = new ArrayList<UUID>();
        Consumer<BreakBlockEvent> landlord = event -> {
            asked.add(event.getPlayer().getUUID());
            event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(landlord);
        try {
            work(stage, stand, 100);
        } finally {
            NeoForge.EVENT_BUS.unregister(landlord);
        }
        stage.helper.assertTrue(stage.get(-1, 0, 0) == Blocks.DIRT, "somebody else's dirt is gone");
        stage.helper.assertTrue(!asked.isEmpty() && asked.stream().allMatch(stage.player.getUUID()::equals), "asked as " + asked);
        work(stage, stand, 200);
        stage.helper.assertTrue(stage.get(-1, 0, 0) == Blocks.AIR, "allowed again, but the dirt is still there");
    }

    private static void neverBreaksItsOwnMachine(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        var chest = chest(stage, 1, 0, 0);
        stage.set(-1, 0, 0, Blocks.OAK_PLANKS);
        stage.set(-1, 0, 1, Blocks.OAK_LOG);
        stage.set(1, 1, 0, Blocks.GLASS);
        stage.set(0, 0, 2, Blocks.BEDROCK);
        // In a row: the stone with this plaque, the stand, the chest, and two others.
        stage.set(0, 0, -2, Blocks.STONE);
        hang(stage, 0, 0, -2, Direction.SOUTH, null);
        hang(stage, 0, 0, 0, Direction.UP, say(Carrying.LEAVE, these(Items.DIAMOND)));
        stage.set(0, 1, -3, Blocks.STONE);
        hang(stage, 0, 1, -3, Direction.SOUTH, say(paper(Task.BREAK, 5), EVERY_BLOCK));
        stage.set(1, 1, -1, Blocks.STONE);
        stage.set(-1, 2, -1, Blocks.STONE);
        work(stage, stand, 600);
        // The square in front of this plaque is at z = -1.
        stage.helper.assertTrue(stage.get(1, 1, -1) == Blocks.AIR && stage.get(-1, 2, -1) == Blocks.AIR, "stones are still there");
        stage.equal(count(chest, Items.COBBLESTONE), 2, "cobblestone");
        // And now flat on the ground, where everything is that belongs to the machine.
        hang(stage, 1, -1, 2, Direction.UP, null);
        stage.set(-1, -1, -1, Blocks.STONE);
        hang(stage, -1, -1, -1, Direction.UP, say(paper(Task.BREAK, 5), EVERY_BLOCK));
        work(stage, stand, 800);
        stage.helper.assertTrue(stage.get(0, 0, 0) == MachineItems.YORISHIRO.get(), "the stand is gone");
        stage.helper.assertTrue(stage.get(1, 0, 0) == Blocks.CHEST, "the chest is gone");
        stage.helper.assertTrue(stage.get(0, 0, -2) == Blocks.STONE || stage.get(0, 0, -1) == Blocks.AIR, "a plaque lost its wall");
        stage.helper.assertTrue(stage.get(-1, 0, 0) == Blocks.AIR && stage.get(-1, 0, 1) == Blocks.AIR, "wood is still there");
        stage.equal(count(chest, Items.OAK_LOG), 1, "logs");
    }

    private static void fullChestsLetThingsFall(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        var chest = chest(stage, 3, 0, 0);
        for (int slot = 0; slot < 27; slot++) chest.setItem(slot, new ItemStack(Items.STICK, 64));
        stage.set(-3, 0, 0, Blocks.STONE);
        stage.set(-1, 0, 0, Blocks.DIRT);
        hang(stage, -3, 0, 0, Direction.EAST, say(paper(Task.BREAK, 1), EVERY_BLOCK));
        work(stage, stand, 60);
        stage.equal(stage.dropped(Items.DIRT), 1, "dirt on the ground");
    }

    static YorishiroBlockEntity seat(MachineStage stage, int x, int y, int z, ItemStack spirit) {
        var stand = stand(stage, x, y, z);
        ShrineTest.use(stage.player, stage.at(x, y, z), spirit);
        return stand;
    }

    private static void threeSpiritsShareAPlace(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        seat(stage, 2, 0, 0, spiritGear(BodyType.AXE, SpiritKind.BROOM, 2));
        seat(stage, 0, 0, 2, spiritGear(BodyType.AXE, SpiritKind.UMBRELLA, 3));
        seat(stage, 4, 0, 4, spiritGear(BodyType.AXE, SpiritKind.LUTE, 4));
        var place = place(stand);
        stage.equal(place.stands().size(), 3, "stands");
        var plaque = hang(stage, 0, 0, 0, Direction.UP, say(Carrying.SORT, Target.EVERYTHING));
        var chest = chest(stage, 3, 0, 3);
        chest.setItem(0, new ItemStack(Items.DIRT, 5));
        chest.setItem(9, new ItemStack(Items.DIRT, 5));
        work(stage, stand, 200);
        stage.equal(chest.getItem(0).getCount() + chest.getItem(9).getCount(), 10, "dirt");
        stage.helper.assertTrue(chest.getItem(0).isEmpty() || chest.getItem(9).isEmpty(), "the broom doesn't sort, although it's here");
        stage.helper.assertTrue(plaque.sentence().isPresent(), "the plaque is empty");
    }

    private static void rivalsAreNotSlower(MachineStage stage) {
        var one = spiritGear(BodyType.AXE, SpiritKind.BROOM, 2);
        var other = spiritGear(BodyType.AXE, SpiritKind.UMBRELLA, 3);
        var before = stage.player.getData(ModAttachments.BONDS);
        try {
            for (var bond : List.of(true, false)) {
                stage.player.setData(ModAttachments.BONDS, before);
                var alone = seat(stage, 0, 0, 0, one.copy());
                alone.hangRope(BoundingBox.fromCorners(stage.at(-4, -1, -4), stage.at(4, 4, 4)));
                int cranes = place(alone).cranes().count();
                seat(stage, 2, 0, 0, other.copy());
                stage.equal(place(alone).cranes().count(), cranes, "cranes with a stranger");
                stage.player.setData(ModAttachments.BONDS, before.with(new Bond(SpiritItems.spiritOf(one).orElseThrow().id(),
                        SpiritItems.spiritOf(other).orElseThrow().id(), 400, bond)));
                stage.set(0, 0, 0, Blocks.AIR);
                alone = seat(stage, 0, 0, 0, one.copy());
                alone.hangRope(BoundingBox.fromCorners(stage.at(-4, -1, -4), stage.at(4, 4, 4)));
                stage.equal(place(alone).cranes().count(), cranes + 2, bond ? "cranes of rivals" : "cranes of friends");
                stage.set(0, 0, 0, Blocks.AIR);
                stage.set(2, 0, 0, Blocks.AIR);
            }
        } finally {
            stage.player.setData(ModAttachments.BONDS, before);
        }
    }

    private static void theyTalkAtWork(MachineStage stage) {
        var one = spiritGear(BodyType.AXE, SpiritKind.BROOM, 2);
        var other = spiritGear(BodyType.AXE, SpiritKind.UMBRELLA, 3);
        var before = stage.player.getData(ModAttachments.BONDS);
        var answers = stage.player.getData(ModAttachments.SPEECH);
        answers.clear();
        var ids = List.of(SpiritItems.spiritOf(one).orElseThrow().id(), SpiritItems.spiritOf(other).orElseThrow().id());
        stage.player.setPos(Vec3.atCenterOf(stage.at(1, 0, 3)));
        try {
            stage.player.setData(ModAttachments.BONDS, before.with(new Bond(ids.getFirst(), ids.getLast(), 400, true)));
            var stand = seat(stage, 0, 0, 0, one);
            stand.hangRope(BoundingBox.fromCorners(stage.at(-4, -1, -4), stage.at(4, 4, 4)));
            seat(stage, 2, 0, 0, other);
            var talk = place(stand).talk();

            if (!talk.talk() || !answers.isEmpty()) stage.helper.fail("nobody talks at work, or a rival is proud of nothing");
            for (int i = 0; i < 9; i++) talk.carried(21);
            if (!talk.talk()) stage.helper.fail("no rival counts");
            stage.equal(answers.size(), 1, "rivals who want a rematch");
            if (!talk.talk()) stage.helper.fail("they never talk again");
            stage.equal(answers.size(), 1, "rivals who want a rematch, after the counting has started again");

            stage.player.setPos(Vec3.atCenterOf(stage.at(1, 0, 60)));
            if (talk.talk()) stage.helper.fail("they talk while nobody is there");
        } finally {
            stage.player.setData(ModAttachments.BONDS, before);
        }
    }

    private static void oresCountAsPlaced(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.LANTERN);
        var chest = chest(stage, 3, 0, 0);
        chest.setItem(0, new ItemStack(Items.IRON_ORE, 1));
        stage.set(-3, 0, 0, Blocks.STONE);
        hang(stage, -3, 0, 0, Direction.EAST, say(paper(Task.PLACE, 1), blocks(Blocks.IRON_ORE)));
        work(stage, stand, 60);
        stage.helper.assertTrue(stage.get(-1, 0, 0) == Blocks.IRON_ORE, "no ore");
        var placed = stage.helper.getLevel().getChunkAt(stage.at(-1, 0, 0)).getData(ModAttachments.PLACED_ORES);
        stage.helper.assertTrue(placed.contains(stage.at(-1, 0, 0).asLong()), "it counts as if nobody had put it there");
    }
}

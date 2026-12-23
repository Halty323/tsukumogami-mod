package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.BenchTest.spiritGear;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.Place;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.neoforge.capabilities.Capabilities;

/** The stand for a spirit, and the rope around everything it looks after. */
final class PlaceTest {
    private static final int MINUTE = 1_200;

    private PlaceTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("place.box_grows_with_every_click", MachineStage.with(PlaceTest::boxGrowsWithEveryClick));
        tests.put("place.places_never_overlap", MachineStage.with(PlaceTest::placesNeverOverlap));
        tests.put("place.double_chest_is_one_container", MachineStage.with(PlaceTest::doubleChestIsOneContainer));
        tests.put("place.treasure_chest_is_never_touched", MachineStage.with(PlaceTest::treasureChestIsNeverTouched));
        tests.put("place.locked_chest_is_never_touched", MachineStage.with(PlaceTest::lockedChestIsNeverTouched));
        tests.put("place.seated_spirit_is_never_neglected", MachineStage.with(PlaceTest::seatedSpiritIsNeverNeglected));
        tests.put("place.rope_comes_back", MachineStage.with(PlaceTest::ropeComesBack));
        tests.put("place.only_spirits_sit_down", MachineStage.with(PlaceTest::onlySpiritsSitDown));
        tests.put("place.survives_a_restart", MachineStage.with(PlaceTest::survivesARestart));
    }

    static YorishiroBlockEntity stand(MachineStage stage, int x, int y, int z) {
        stage.set(x, y, z, MachineItems.YORISHIRO.get());
        return (YorishiroBlockEntity) stage.helper.getLevel().getBlockEntity(stage.at(x, y, z));
    }

    /** A stand in the center with a broom on it, and a rope that reaches 4 blocks in every direction. */
    static YorishiroBlockEntity workplace(MachineStage stage, SpiritKind kind) {
        var stand = stand(stage, 0, 0, 0);
        ShrineTest.use(stage.player, stage.center, spiritGear(BodyType.PICKAXE, kind, 1));
        stand.hangRope(BoundingBox.fromCorners(stage.at(-4, -1, -4), stage.at(4, 4, 4)));
        return stand;
    }

    static Place place(YorishiroBlockEntity stand) {
        var place = stand.place().orElseThrow();
        place.lookAgain();
        return place;
    }

    private static BoundingBox box(MachineStage stage, int x, int y, int z, int toX, int toY, int toZ) {
        return BoundingBox.fromCorners(stage.at(x, y, z), stage.at(toX, toY, toZ));
    }

    private static void click(MachineStage stage, int x, int y, int z) {
        ShrineTest.use(stage.player, stage.at(x, y, z), stage.player.getMainHandItem());
    }

    private static BoundingBox marked(MachineStage stage) {
        return stage.player.getMainHandItem().get(ModComponents.ROPE_MARKS.get()).box();
    }

    private static void boxGrowsWithEveryClick(MachineStage stage) {
        var stand = stand(stage, 0, 0, 0);
        stage.set(3, 0, 0, Blocks.CHEST);
        stage.set(-2, 1, -3, Blocks.STONE);
        stage.hold(new ItemStack(MachineItems.SHIMENAWA.get()));

        click(stage, 3, 0, 0);
        stage.helper.assertFalse(stage.player.getMainHandItem().has(ModComponents.ROPE_MARKS.get()), "it starts without a stand");
        stage.player.closeContainer();
        click(stage, 0, 0, 0);
        stage.equal(marked(stage), box(stage, 0, 0, 0, 0, 0, 0), "after the stand");
        click(stage, 3, 0, 0);
        stage.equal(marked(stage), box(stage, 0, 0, 0, 3, 0, 0), "after the chest");
        stage.helper.assertTrue(stage.player.containerMenu == stage.player.inventoryMenu, "the chest is open");
        click(stage, -2, 1, -3);
        stage.equal(marked(stage), box(stage, -2, 0, -3, 3, 1, 0), "after the stone");
        click(stage, 3, 0, 0);
        stage.equal(marked(stage), box(stage, -2, 0, -3, 3, 1, 0), "after the chest again");
        click(stage, 0, 24, 0);
        stage.equal(marked(stage), box(stage, -2, 0, -3, 3, 1, 0), "after a block that is too high up");
        click(stage, 0, 23, 0);
        stage.equal(marked(stage), box(stage, -2, 0, -3, 3, 23, 0), "after the highest block");

        stage.helper.assertTrue(stand.rope().isEmpty(), "the rope hangs already");
        click(stage, 0, 0, 0);
        stage.equal(stand.rope().orElseThrow(), box(stage, -2, 0, -3, 3, 23, 0), "the rope");
        stage.helper.assertTrue(stage.player.getMainHandItem().isEmpty(), "the rope is still in the hand");
    }

    private static void placesNeverOverlap(MachineStage stage) {
        var first = stand(stage, 0, 0, 0);
        first.hangRope(box(stage, 0, 0, 0, 3, 1, 3));
        var second = stand(stage, -3, 0, -3);
        var third = stand(stage, 2, 0, 2);

        stage.hold(new ItemStack(MachineItems.SHIMENAWA.get()));
        click(stage, 2, 0, 2);
        stage.helper.assertFalse(stage.player.getMainHandItem().has(ModComponents.ROPE_MARKS.get()), "it starts inside another place");
        click(stage, -3, 0, -3);
        click(stage, 1, 0, 1);
        stage.equal(marked(stage), box(stage, -3, 0, -3, -3, 0, -3), "after a block of the other place");
        click(stage, 0, 0, 0);
        stage.equal(marked(stage), box(stage, -3, 0, -3, -3, 0, -3), "after the other stand");
        click(stage, -1, 2, 3);
        click(stage, -3, 0, -3);
        stage.equal(second.rope().orElseThrow(), box(stage, -3, 0, -3, -1, 2, 3), "the rope beside the other place");
        stage.helper.assertTrue(third.rope().isEmpty(), "a rope on the third stand");

        // Something removes the first stand without telling anybody, such as a command.
        stage.helper.getLevel().setBlock(stage.center, Blocks.AIR.defaultBlockState(), 2 | 16 | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
        stage.hold(new ItemStack(MachineItems.SHIMENAWA.get()));
        click(stage, 2, 0, 2);
        click(stage, 0, 0, 0);
        stage.equal(marked(stage), box(stage, 0, 0, 0, 2, 0, 2), "where the first place was");
    }

    private static void doubleChestIsOneContainer(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.BROOM);
        var chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        var level = stage.helper.getLevel();
        level.setBlock(stage.at(2, 0, 2), chest.setValue(ChestBlock.TYPE, ChestType.LEFT), 2 | 16);
        level.setBlock(ChestBlock.getConnectedBlockPos(stage.at(2, 0, 2), level.getBlockState(stage.at(2, 0, 2))),
                chest.setValue(ChestBlock.TYPE, ChestType.RIGHT), 2 | 16);
        stage.equal(place(stand).containers().size(), 1, "containers");
        stage.set(-2, 0, -2, Blocks.CHEST);
        stage.set(-2, 0, 0, Blocks.BARREL);
        stage.set(-2, 0, 2, Blocks.SHULKER_BOX);
        stage.set(-4, 0, 2, Blocks.TRAPPED_CHEST);
        stage.set(2, 0, -2, Blocks.ENDER_CHEST);
        stage.set(2, 0, 0, Blocks.FURNACE);
        stage.set(5, 0, 0, Blocks.CHEST);
        var containers = place(stand).containers();
        stage.equal(containers.size(), 5, "containers");
        stage.equal(containers.stream().filter(one -> one.slots(level).size() == 54).count(), 1L, "large ones");

        // The same chest is known by the same number, also as a single one.
        int id = containers.stream().filter(one -> one.slots(level).size() == 54).findFirst().orElseThrow().id();
        stage.set(2, 0, 2, Blocks.AIR);
        var half = place(stand).containers().stream().filter(one -> one.id() == id).findFirst();
        stage.helper.assertTrue(half.isPresent() && half.get().slots(level).size() == 27, "half of the chest");
    }

    private static void treasureChestIsNeverTouched(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.BROOM);
        stage.set(2, 0, 0, Blocks.CHEST);
        var chest = (ChestBlockEntity) stage.helper.getLevel().getBlockEntity(stage.at(2, 0, 0));
        chest.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 1);
        stage.equal(place(stand).containers().size(), 0, "containers");
        stage.helper.assertTrue(chest.getLootTable() != null, "somebody has looked into it");
        chest.unpackLootTable(stage.player);
        stage.equal(place(stand).containers().size(), 1, "containers after the player has opened it");
    }

    private static void lockedChestIsNeverTouched(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.BROOM);
        stage.set(2, 0, 0, Blocks.CHEST);
        var level = stage.helper.getLevel();
        var pos = stage.at(2, 0, 0);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(level),
                "data merge block %d %d %d {lock:{items:\"minecraft:stick\"}}".formatted(pos.getX(), pos.getY(), pos.getZ()));
        stage.helper.assertTrue(((ChestBlockEntity) level.getBlockEntity(pos)).isLocked(), "it isn't locked");
        stage.equal(place(stand).containers().size(), 0, "containers");
    }

    private static void seatedSpiritIsNeverNeglected(MachineStage stage) {
        var stand = stand(stage, 0, 0, 0);
        long now = stage.helper.getLevel().getGameTime();
        var broom = spiritGear(BodyType.PICKAXE, SpiritKind.BROOM, 1);
        SpiritItems.update(broom, spirit -> spirit.withMood(58).withLastCarried(now));
        ShrineTest.use(stage.player, stage.center, broom);
        stage.helper.assertTrue(stage.player.getMainHandItem().isEmpty(), "the pickaxe is still in the hand");
        stage.equal(stand.owner().orElseThrow(), stage.player.getUUID(), "owner");
        for (int minute = 1; minute <= 5; minute++) {
            stage.setGameTime(now + minute * MINUTE);
            MachineStage.tick(stand, 1);
            stage.equal(SpiritItems.spiritOf(stand.item()).orElseThrow().mood(), Math.min(60, 58 + minute), "mood after " + minute);
        }
        // Nobody has been near for ten days.
        stage.setGameTime(now + 10 * Mood.TICKS_PER_DAY);
        stage.player.setShiftKeyDown(true);
        ShrineTest.use(stage.player, stage.center, ItemStack.EMPTY);
        var back = SpiritItems.spiritOf(stage.player.getMainHandItem()).orElseThrow();
        stage.live(2);
        var later = SpiritItems.spiritOf(stage.player.getMainHandItem()).orElseThrow();
        stage.equal(later.mood(), back.mood(), "mood at home");
        stage.helper.assertFalse(later.memories().stream().anyMatch(memory -> memory.type() == MemoryType.NEGLECTED), "it feels neglected");
    }

    private static void ropeComesBack(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.BROOM);
        stage.hold(new ItemStack(MachineItems.SHIMENAWA.get()));
        click(stage, 0, 0, 0);
        stage.helper.assertTrue(stand.rope().isPresent() && !stage.player.getMainHandItem().has(ModComponents.ROPE_MARKS.get()), "a second rope");
        stage.player.setShiftKeyDown(true);
        click(stage, 0, 0, 0);
        stage.helper.assertTrue(stand.rope().isEmpty() && stand.place().isEmpty(), "the rope still hangs");
        stage.equal(stage.player.getInventory().countItem(MachineItems.SHIMENAWA.get()), 2, "ropes in the inventory");
        click(stage, 0, 0, 0);
        stage.equal(stage.player.getInventory().countItem(MachineItems.SHIMENAWA.get()), 2, "ropes after once more");

        stand.hangRope(box(stage, 0, 0, 0, 3, 3, 3));
        stage.helper.getLevel().destroyBlock(stage.center, true, stage.player);
        stage.equal(stage.dropped(MachineItems.SHIMENAWA.get()), 1, "ropes on the ground");
        stage.equal(stage.dropped(MachineItems.YORISHIRO.get().asItem()), 1, "stands on the ground");
        stage.equal(stage.dropped(spiritGear(BodyType.PICKAXE, SpiritKind.BROOM, 1).getItem()), 1, "pickaxes on the ground");
        var other = stand(stage, 1, 0, 1);
        other.hangRope(box(stage, 0, 0, 0, 3, 3, 3));
        stage.helper.assertTrue(other.rope().isPresent(), "the old place is still taken");
    }

    private static void onlySpiritsSitDown(MachineStage stage) {
        var stand = stand(stage, 0, 0, 0);
        stage.helper.assertTrue(stage.opensMenuOf(new ItemStack(Items.IRON_PICKAXE)), "no menu");
        stage.helper.assertTrue(stand.item().isEmpty(), "a pickaxe without a spirit sits there");
        ShrineTest.use(stage.player, stage.center, LivingBookTest.book(stage.helper, stage.player));
        stage.helper.assertTrue(stand.item().isEmpty(), "the book sits there");
        var first = spiritGear(BodyType.AXE, SpiritKind.MIRROR, 1);
        ShrineTest.use(stage.player, stage.center, first.copy());
        stage.hold(spiritGear(BodyType.AXE, SpiritKind.LUTE, 2));
        stage.helper.assertTrue(stage.opensMenuOf(stage.player.getMainHandItem()), "no menu");
        stage.equal(SpiritItems.spiritOf(stand.item()).orElseThrow().id(), SpiritItems.spiritOf(first).orElseThrow().id(), "who sits there");
        stage.helper.assertFalse(stage.player.getMainHandItem().isEmpty(), "the second one is gone");
        for (var side : Direction.values()) {
            stage.helper.assertTrue(stage.helper.getLevel().getCapability(Capabilities.Item.BLOCK, stage.center, side) == null, "a hopper can take it");
        }
    }

    private static void survivesARestart(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.BROOM);
        stage.set(2, 0, 0, Blocks.CHEST);
        BlockPos chest = stage.at(2, 0, 0);
        int before = place(stand).containers().size();
        var loaded = stage.reload(YorishiroBlockEntity.class, stand);
        MachineStage.tick(loaded, 1);
        stage.equal(loaded.rope(), stand.rope(), "rope");
        stage.equal(loaded.owner(), stand.owner(), "owner");
        stage.equal(place(loaded).containers().size(), before, "containers");
        stage.equal(place(loaded).containers().getFirst().pos(), chest, "where the chest is");
    }
}

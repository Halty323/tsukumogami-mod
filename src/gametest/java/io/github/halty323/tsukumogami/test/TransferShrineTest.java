package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Surroundings;
import io.github.halty323.tsukumogami.core.Wishes;
import io.github.halty323.tsukumogami.game.Mischief;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.prank.RenameItself;
import io.github.halty323.tsukumogami.game.shrine.Shrines;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import io.github.halty323.tsukumogami.game.shrine.SurroundingsScan;
import io.github.halty323.tsukumogami.game.shrine.TransferShrineBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

final class TransferShrineTest {
    private TransferShrineTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        add(tests, "perfect_transfer_moves_everything", Place::perfectTransfer);
        add(tests, "spirit_is_in_exactly_one_place", Place::spiritIsInExactlyOnePlace);
        add(tests, "breaking_the_core_stops_the_transfer", Place::breakingTheCoreStops);
        add(tests, "taking_an_item_stops_the_transfer", Place::takingAnItemStops);
        add(tests, "saved_and_loaded_halfway", Place::savedAndLoadedHalfway);
        add(tests, "emptied_lantern_stays_empty", Place::emptiedLanternStaysEmpty);
        add(tests, "spirit_moves_back_into_an_empty_lantern", Place::movesBackIntoALantern);
        add(tests, "occupied_body_is_refused", Place::occupiedBodyIsRefused);
        add(tests, "failed_transfer_makes_a_potato", Place::failedTransferMakesAPotato);
        add(tests, "potato_can_try_again", Place::potatoCanTryAgain);
        add(tests, "failing_twice_keeps_the_potato", Place::failingTwiceKeepsThePotato);
        add(tests, "silly_name_stays_with_nobody", Place::sillyNameIsUndone);
        add(tests, "loved_metal_body_softens_the_move", Place::lovedMetalBody);
        add(tests, "surroundings_are_scanned", Place::surroundingsAreScanned);
        add(tests, "crystal_can_be_clicked", Place::crystalCanBeClicked);
        tests.put("potato_is_no_food", TransferShrineTest::potatoIsNoFood);
    }

    private static void add(Map<String, Consumer<GameTestHelper>> tests, String name, Consumer<Place> test) {
        tests.put(name, withPlayer((helper, player) -> {
            var place = new Place(helper, player, helper.absolutePos(new BlockPos(0, 10, 0)));
            place.clear();
            try {
                test.accept(place);
            } finally {
                place.clear();
            }
        }));
    }

    /** What is on the two small shrines after a perfect transfer. */
    record Moved(ItemStack from, ItemStack to) {}

    static Moved transfer(GameTestHelper helper, ServerPlayer player, ItemStack from, ItemStack to) {
        var place = new Place(helper, player, helper.absolutePos(new BlockPos(0, 10, 0)));
        place.clear();
        try {
            place.build(from, to);
            place.tune(SpiritItems.spiritOf(from).orElseThrow(), Wishes.COUNT);
            place.run();
            return new Moved(place.left().item().copy(), place.right().item().copy());
        } finally {
            place.clear();
        }
    }

    private static void potatoIsNoFood(GameTestHelper helper) {
        var potato = new ItemStack(ModItems.POTATO.get());
        helper.assertFalse(potato.has(DataComponents.FOOD) || potato.has(DataComponents.CONSUMABLE), "can be eaten");
        helper.assertValueEqual(potato.getMaxStackSize(), 1, "stack size");
        helper.assertFalse(potato.has(DataComponents.COMPOSTABLE), "can be composted");
        helper.succeed();
    }

    /** A transfer shrine in the air, with a small shrine on both sides. */
    private record Place(GameTestHelper helper, ServerPlayer player, BlockPos core) {
        void clear() {
            for (var pos : BlockPos.betweenClosed(core.offset(-3, -1, -3), core.offset(3, 3, 3))) {
                if (helper.getLevel().getBlockEntity(pos) instanceof SmallShrineBlockEntity shrine) shrine.setItem(ItemStack.EMPTY);
                helper.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        }

        SmallShrineBlockEntity left() {
            return (SmallShrineBlockEntity) helper.getLevel().getBlockEntity(core.west(2));
        }

        SmallShrineBlockEntity right() {
            return (SmallShrineBlockEntity) helper.getLevel().getBlockEntity(core.east(2));
        }

        TransferShrineBlockEntity transfer() {
            return (TransferShrineBlockEntity) helper.getLevel().getBlockEntity(core);
        }

        void build(ItemStack from, ItemStack to) {
            helper.getLevel().setBlockAndUpdate(core, Shrines.TRANSFER_SHRINE.get().defaultBlockState());
            ShrineTest.shrine(helper, core.west(2)).setItem(from);
            ShrineTest.shrine(helper, core.east(2)).setItem(to);
        }

        void put(int x, int y, int z, Block block) {
            helper.getLevel().setBlockAndUpdate(core.offset(x, y, z), block.defaultBlockState());
        }

        /** Fulfils the first wishes of the spirit. */
        void tune(Spirit spirit, int wishes) {
            int x = -1;
            for (var wish : Wishes.of(spirit.id()).inOrder().subList(0, wishes)) {
                put(x++, 1, 2, switch (wish) {
                    case Wishes.Warmth.HOT -> Blocks.CAMPFIRE;
                    case Wishes.Warmth.COLD -> Blocks.PACKED_ICE;
                    case Wishes.Company.WATER -> Blocks.WATER;
                    case Wishes.Company.PLANTS -> Blocks.OAK_LEAVES;
                    case Wishes.Company.BOOKS -> Blocks.BOOKSHELF;
                    case Wishes.Metal.COPPER -> Blocks.COPPER_BLOCK.weathering().unaffected();
                    case Wishes.Metal.IRON -> Blocks.IRON_BLOCK;
                    case Wishes.Metal.GOLD -> Blocks.GOLD_BLOCK;
                });
            }
        }

        void start() {
            ShrineTest.use(player, core, ItemStack.EMPTY);
        }

        void ticks(int count) {
            for (int i = 0; i < count && transfer() != null; i++) transfer().tick();
        }

        void run() {
            start();
            ticks(100);
        }

        static ItemStack lantern() {
            var lantern = new ItemStack(ModItems.OLD_LANTERN.get());
            SpiritItems.setSpirit(lantern, SpiritItems.spiritOf(BenchTest.spiritGear(BodyType.SWORD, SpiritKind.LANTERN, 3)).orElseThrow());
            return lantern;
        }

        static ItemStack pickaxe() {
            return BenchTest.gear(BodyType.PICKAXE, "diamond", "wood", "string");
        }

        static Spirit spirit(ItemStack stack) {
            return SpiritItems.spiritOf(stack).orElseThrow();
        }

        /** Every place where this spirit is right now. */
        int copiesOf(UUID id) {
            var stacks = new ArrayList<ItemStack>();
            player.getInventory().forEach(stacks::add);
            if (left() != null) stacks.add(left().item());
            if (right() != null) stacks.add(right().item());
            return (int) stacks.stream().flatMap(stack -> SpiritItems.spiritOf(stack).stream()).filter(s -> s.id().equals(id)).count();
        }

        /** Players aim at the crystal on top. */
        void crystalCanBeClicked() {
            build(lantern(), pickaxe());
            var level = player.level();
            var middle = Vec3.atCenterOf(core).add(0, 0.4, 0);
            var hit = level.getBlockState(core).getShape(level, core).clip(middle.add(0, 0, -2), middle.add(0, 0, 2), core);
            helper.assertTrue(hit != null, "the crystal can't be clicked");
        }

        void perfectTransfer() {
            build(lantern(), pickaxe());
            var before = spirit(left().item());
            tune(before, 3);
            run();
            var after = spirit(right().item());
            helper.assertTrue(right().item().is(io.github.halty323.tsukumogami.game.gear.GearItems.of(BodyType.PICKAXE)), "other body");
            helper.assertValueEqual(after.id(), before.id(), "spirit");
            helper.assertValueEqual(after.face(), before.face(), "face");
            helper.assertValueEqual(after.mood(), -10, "mood");
            helper.assertValueEqual(after.memories().getLast().type(), MemoryType.MOVED, "memory");
            helper.assertTrue(left().item().is(ModItems.OLD_LANTERN.get()), "the lantern is gone");
            helper.assertTrue(SpiritItems.spiritOf(left().item()).isEmpty(), "spirit is still in the lantern");
        }

        void spiritIsInExactlyOnePlace() {
            build(lantern(), pickaxe());
            var spirit = spirit(left().item());
            tune(spirit, 1);
            start();
            for (int i = 0; i < 120; i++) {
                helper.assertValueEqual(copiesOf(spirit.id()), 1, "copies in tick " + i);
                helper.assertValueEqual(SpiritItems.spiritOf(left().item()).isPresent(), i < 100, "still in the lantern in tick " + i);
                transfer().tick();
            }
        }

        void breakingTheCoreStops() {
            build(lantern(), pickaxe());
            start();
            ticks(50);
            var core = transfer();
            helper.getLevel().destroyBlock(core.getBlockPos(), false);
            helper.assertTrue(SpiritItems.spiritOf(left().item()).isPresent(), "spirit left the lantern");
            helper.assertTrue(SpiritItems.spiritOf(right().item()).isEmpty(), "spirit arrived");
        }

        void takingAnItemStops() {
            for (var side : List.of(core.west(2), core.east(2))) {
                clear();
                player.getInventory().clearContent();
                build(lantern(), pickaxe());
                var spirit = spirit(left().item());
                start();
                ticks(50);
                ShrineTest.use(player, side, ItemStack.EMPTY);
                var taken = player.getMainHandItem().copy();
                ticks(1);
                // Putting it back must not go on where it stopped.
                ShrineTest.use(player, side, taken);
                ticks(100);
                helper.assertValueEqual(copiesOf(spirit.id()), 1, "copies");
                helper.assertTrue(SpiritItems.spiritOf(left().item()).isPresent(), "went on with the transfer");
            }
        }

        void savedAndLoadedHalfway() {
            build(lantern(), pickaxe());
            var spirit = spirit(left().item());
            start();
            ticks(50);
            var registries = helper.getLevel().registryAccess();
            for (var pos : List.of(core, core.west(2), core.east(2))) {
                var old = helper.getLevel().getBlockEntity(pos);
                var saved = old.saveWithFullMetadata(registries);
                helper.getLevel().setBlockEntity(BlockEntity.loadStatic(pos, old.getBlockState(), saved, registries));
            }
            ticks(200);
            helper.assertValueEqual(copiesOf(spirit.id()), 1, "copies");
            helper.assertTrue(SpiritItems.spiritOf(left().item()).isPresent(), "spirit left the lantern");
            helper.assertFalse(transfer().isRunning(), "still running");
        }

        void emptiedLanternStaysEmpty() {
            build(lantern(), pickaxe());
            tune(spirit(left().item()), 3);
            run();
            var lantern = left().item().copy();
            player.getInventory().setItem(3, lantern);
            for (int i = 0; i < 10; i++) Mischief.tick(player);
            helper.assertTrue(SpiritItems.spiritOf(lantern).isEmpty(), "a new spirit woke up");
        }

        void movesBackIntoALantern() {
            emptiedLanternStaysEmpty();
            var lantern = left().item();
            var pickaxe = right().item();
            left().setItem(pickaxe);
            right().setItem(lantern);
            run();
            helper.assertTrue(SpiritItems.spiritOf(right().item()).isPresent(), "not back in the lantern");
            helper.assertFalse(right().item().has(ModComponents.EMPTIED.get()), "still counts as empty");
        }

        void occupiedBodyIsRefused() {
            var occupied = BenchTest.spiritGear(BodyType.AXE, SpiritKind.BROOM, 9);
            build(lantern(), occupied.copy());
            var lantern = left().item().copy();
            run();
            helper.assertTrue(ItemStack.matches(right().item(), occupied), "axe changed");
            helper.assertTrue(ItemStack.matches(left().item(), lantern), "lantern changed");
        }

        ItemStack potato() {
            return player.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(ModItems.POTATO.get())).findFirst().orElse(ItemStack.EMPTY);
        }

        void failedTransferMakesAPotato() {
            build(lantern(), pickaxe());
            var spirit = spirit(left().item());
            run();
            helper.assertValueEqual(spirit(potato()).id(), spirit.id(), "spirit in the potato");
            helper.assertValueEqual(spirit(potato()).mood(), -60, "mood");
            helper.assertValueEqual(copiesOf(spirit.id()), 1, "copies");
            helper.assertTrue(potato().get(ModComponents.BODY_LOOK.get()).parts().containsKey(LookLayer.BODY), "no look");
            helper.assertTrue(ItemStack.isSameItem(right().item(), pickaxe()), "the pickaxe is gone");
        }

        void potatoCanTryAgain() {
            failedTransferMakesAPotato();
            var potato = potato();
            var id = spirit(potato).id();
            tune(spirit(potato), 3);
            left().setItem(potato.split(1));
            run();
            helper.assertValueEqual(spirit(right().item()).id(), id, "spirit in the pickaxe");
            helper.assertTrue(left().item().is(Items.POTATO), "an ordinary potato is left, not " + left().item());
        }

        void failingTwiceKeepsThePotato() {
            failedTransferMakesAPotato();
            var potato = potato();
            var id = spirit(potato).id();
            left().setItem(potato.split(1));
            run();
            helper.assertValueEqual(spirit(left().item()).id(), id, "spirit still in its potato");
            helper.assertValueEqual(copiesOf(id), 1, "copies");
        }

        void sillyNameIsUndone() {
            var lantern = lantern();
            new RenameItself().run(player, lantern, new Random(1));
            build(lantern, pickaxe());
            tune(spirit(lantern), 3);
            run();
            helper.assertFalse(left().item().has(DataComponents.CUSTOM_NAME), "keeps the silly name forever");
        }

        void lovedMetalBody() {
            var lantern = lantern();
            var loved = Wishes.of(spirit(lantern).id()).loves().name().toLowerCase(java.util.Locale.ROOT);
            build(lantern, BenchTest.gear(BodyType.PICKAXE, loved, "wood", "string"));
            tune(spirit(lantern), 3);
            run();
            helper.assertValueEqual(spirit(right().item()).mood(), 0, "mood");
        }

        void surroundingsAreScanned() {
            var nothing = new Surroundings(Set.of(), Set.of(), Set.of());
            helper.assertValueEqual(SurroundingsScan.around(helper.getLevel(), core), nothing, "empty place");
            put(3, 0, 3, Blocks.MAGMA_BLOCK);
            put(-3, -1, -3, Blocks.WATER);
            put(0, 2, 0, Blocks.COPPER_BLOCK.weathering().weathered());
            helper.assertValueEqual(SurroundingsScan.around(helper.getLevel(), core), new Surroundings(
                    Set.of(Wishes.Warmth.HOT), Set.of(Wishes.Company.WATER), Set.of(Wishes.Metal.COPPER)), "full place");
            clear();
            helper.getLevel().setBlockAndUpdate(core.above(3), Blocks.GOLD_BLOCK.defaultBlockState());
            helper.assertValueEqual(SurroundingsScan.around(helper.getLevel(), core), nothing, "too high");
        }
    }
}

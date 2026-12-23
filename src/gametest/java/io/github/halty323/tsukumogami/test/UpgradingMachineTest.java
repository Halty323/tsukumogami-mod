package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;
import static io.github.halty323.tsukumogami.test.RitualGameTest.used;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Growth;
import io.github.halty323.tsukumogami.core.MachineLooks;
import io.github.halty323.tsukumogami.core.Page;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.growth.GrowthItems;
import io.github.halty323.tsukumogami.game.notes.Checklist;
import io.github.halty323.tsukumogami.game.notes.MachineList;
import io.github.halty323.tsukumogami.game.notes.Notebook;
import io.github.halty323.tsukumogami.game.notes.Whereabouts;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import io.github.halty323.tsukumogami.game.upgrade.Dreams;
import io.github.halty323.tsukumogami.game.upgrade.MachineLooksFile;
import io.github.halty323.tsukumogami.game.upgrade.Machines;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import io.github.halty323.tsukumogami.game.upgrade.UpgradingCore;
import io.github.halty323.tsukumogami.game.upgrade.UpgradingCoreBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.DataMapHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** The dream that shows a machine, and the machine around its core. */
final class UpgradingMachineTest {
    private static final long NOON = 6_000;
    private static final long DUSK = 12_500;
    private static final int LONG_ENOUGH = 100;
    /** Holding "use" repeats it after this many ticks. */
    private static final int REPEAT = 4;

    private UpgradingMachineTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        add(tests, "sleeping_beside_the_shrine_teaches_the_machine", Scene::sleepingBesideTheShrine);
        add(tests, "sleeping_alone_teaches_nothing", Scene::sleepingAlone);
        add(tests, "short_nap_teaches_nothing", Scene::shortNap);
        add(tests, "one_dream_per_night", Scene::oneDreamPerNight);
        add(tests, "dream_command_teaches_the_machine", Scene::dreamCommand);
        add(tests, "one_spirit_asks_each_evening", Scene::oneSpiritAsksEachEvening);
        add(tests, "outline_builds_from_the_inventory", Scene::outlineBuildsFromTheInventory);
        add(tests, "only_dreamers_can_build", Scene::onlyDreamersCanBuild);
        add(tests, "protected_ground_stays_free", Scene::protectedGroundStaysFree);
        add(tests, "one_missing_block_stops_the_machine", Scene::oneMissingBlockStopsTheMachine);
        add(tests, "core_can_be_reused", Scene::coreCanBeReused);
        add(tests, "core_remembers_the_machine", Scene::coreRemembersTheMachine);
        add(tests, "holding_use_does_not_take_the_gear", Scene::holdingUseDoesNotTakeTheGear);
        add(tests, "every_machine_can_be_built", Scene::everyMachineCanBeBuilt);
        add(tests, "green_copper_still_counts", Scene::greenCopperStillCounts);
        add(tests, "core_refuses_gear_without_a_spirit", Scene::coreRefusesEmptyGear);
        add(tests, "broken_core_drops_the_gear", Scene::brokenCoreDropsTheGear);
        add(tests, "notebook_finds_gear_on_the_core", Scene::notebookFindsGearOnTheCore);
        add(tests, "notebook_says_how_to_dream", Scene::notebookSaysHowToDream);
        add(tests, "notebook_counts_the_blocks", Scene::notebookCountsTheBlocks);
        tests.put("every_machine_block_exists", UpgradingMachineTest::everyBlockExists);
    }

    private static void add(Map<String, Consumer<GameTestHelper>> tests, String name, Consumer<Scene> test) {
        tests.put(name, inScene(test));
    }

    static Consumer<GameTestHelper> inScene(Consumer<Scene> test) {
        return withPlayer((helper, player) -> {
            var scene = new Scene(helper, player, helper.absolutePos(new BlockPos(0, 30, 0)));
            scene.clear();
            long clock = helper.getLevel().getDefaultClockTime();
            long gameTime = helper.getLevel().getGameTime();
            try {
                test.accept(scene);
            } finally {
                scene.setClock(clock);
                scene.setGameTime(gameTime);
                scene.clear();
            }
        });
    }

    private static void everyBlockExists(GameTestHelper helper) {
        var wanted = MachineLooksFile.looks();
        helper.assertValueEqual(Machines.looks().themes(), wanted.themes(), "themes without misspelled blocks");
        for (var theme : wanted.themes().values()) {
            for (var choices : theme.values()) {
                for (var name : choices) {
                    if (name.equals(MachineLooks.NOTHING)) continue;
                    var state = Machines.parse(name).orElseThrow();
                    helper.assertTrue(state.getBlock().asItem() != Items.AIR, name + " can't be carried");
                }
            }
        }
        helper.succeed();
    }

    private static Spirit spirit(ItemStack gear) {
        return SpiritItems.spiritOf(gear).orElseThrow();
    }

    /** The core, or the head of the bed, is at {@code center}, high up in the air. */
    record Scene(GameTestHelper helper, ServerPlayer player, BlockPos center) {
        void clear() {
            var level = helper.getLevel();
            for (var pos : BlockPos.betweenClosed(center.offset(-7, -1, -7), center.offset(7, 5, 7))) {
                if (level.getBlockEntity(pos) instanceof SmallShrineBlockEntity shrine) shrine.setItem(ItemStack.EMPTY);
                if (level.getBlockEntity(pos) instanceof UpgradingCoreBlockEntity core) core.setItem(ItemStack.EMPTY);
                level.setBlock(pos, (pos.getY() < center.getY() ? Blocks.SMOOTH_STONE : Blocks.AIR).defaultBlockState(), 2 | 16 | 32);
            }
            level.getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(8)).forEach(ItemEntity::discard);
            player.setPos(Vec3.atBottomCenterOf(center.north(4)));
        }

        void setClock(long time) {
            var level = helper.getLevel();
            level.clockManager().setTotalTicks(level.dimensionType().defaultClock().orElseThrow(), time);
        }

        void setGameTime(long time) {
            ((ServerLevelData) helper.getLevel().getLevelData()).setGameTime(time);
        }

        void wait(int ticks) {
            setGameTime(helper.getLevel().getGameTime() + ticks);
        }

        // Dreams

        SmallShrineBlockEntity shrine(BlockPos pos, ItemStack gear) {
            var shrine = ShrineTest.shrine(helper, pos);
            shrine.setItem(gear);
            return shrine;
        }

        void placeBed() {
            var bed = Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
            helper.getLevel().setBlock(center, bed.setValue(BedBlock.PART, BedPart.HEAD), 2 | 16);
            helper.getLevel().setBlock(center.south(), bed.setValue(BedBlock.PART, BedPart.FOOT), 2 | 16);
        }

        void lieDown() {
            placeBed();
            helper.assertTrue(player.startSleeping(center), "can't sleep");
        }

        void sleep(int ticks) {
            // It may be day, because all tests share one world.
            Consumer<CanContinueSleepingEvent> sleepOn = event -> event.setContinueSleeping(true);
            NeoForge.EVENT_BUS.addListener(CanContinueSleepingEvent.class, sleepOn);
            try {
                for (int i = 0; i < ticks; i++) player.doTick();
            } finally {
                NeoForge.EVENT_BUS.unregister(sleepOn);
            }
        }

        boolean knows(ItemStack gear) {
            return player.getData(ModAttachments.NOTES).page(spirit(gear).id()).map(Page::machineKnown).orElse(false);
        }

        void sleepingBesideTheShrine() {
            var pickaxe = used(BodyType.PICKAXE, Rarity.COMMON);
            shrine(center.offset(4, 0, 0), pickaxe);
            lieDown();
            sleep(LONG_ENOUGH);
            helper.assertTrue(knows(pickaxe), "the machine isn't in the notebook");
            helper.assertValueEqual(player.getData(ModAttachments.NOTES).pages().getFirst().body(), BodyType.PICKAXE, "body");
            helper.assertTrue(player.getInventory().contains(stack -> stack.is(GrowthItems.NOTEBOOK.get())), "no notebook");
        }

        void sleepingAlone() {
            lieDown();
            var tooFar = used(BodyType.AXE, Rarity.COMMON);
            shrine(center.offset(0, 0, -5), tooFar);
            shrine(center.offset(2, 0, 0), ItemStack.EMPTY);
            var wornOut = used(BodyType.SWORD, Rarity.COMMON);
            wornOut.set(ModComponents.ASLEEP.get(), Unit.INSTANCE);
            shrine(center.offset(-2, 0, 0), wornOut);
            var carried = used(BodyType.SHOVEL, Rarity.COMMON);
            player.getInventory().add(carried);
            sleep(LONG_ENOUGH + 20);
            helper.assertTrue(player.getData(ModAttachments.NOTES).pages().isEmpty(),
                    "learned " + player.getData(ModAttachments.NOTES).pages());
        }

        void shortNap() {
            var pickaxe = used(BodyType.PICKAXE, Rarity.COMMON);
            shrine(center.offset(1, 0, 0), pickaxe);
            lieDown();
            sleep(LONG_ENOUGH - 1);
            helper.assertFalse(knows(pickaxe), "it was too short");
            player.stopSleepInBed(false, false);
            sleep(LONG_ENOUGH);
            helper.assertFalse(knows(pickaxe), "learned while awake");
        }

        void oneDreamPerNight() {
            var near = used(BodyType.PICKAXE, Rarity.COMMON);
            var far = used(BodyType.HELMET, Rarity.COMMON);
            shrine(center.offset(3, 0, 0), far);
            shrine(center.offset(1, 0, 0), near);
            lieDown();
            sleep(LONG_ENOUGH + 50);
            helper.assertTrue(knows(near), "the near one came first");
            helper.assertFalse(knows(far), "two dreams in one night");
            player.stopSleepInBed(true, false);
            sleep(1);
            lieDown();
            sleep(LONG_ENOUGH);
            helper.assertTrue(knows(far), "nothing new in the second night");
        }

        void dreamCommand() {
            var gear = used(BodyType.PICKAXE, Rarity.COMMON);
            for (var held : List.of(new ItemStack(Items.STICK), gear)) {
                player.setItemInHand(InteractionHand.MAIN_HAND, held);
                helper.getLevel().getServer().getCommands().performPrefixedCommand(
                        player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER), "tsukumogami dream");
            }
            helper.assertTrue(knows(gear), "the machine isn't in the notebook");
        }

        List<UUID> evening(int day, long time) {
            setClock(day * 24_000L + time);
            for (int i = 0; i < 100; i++) Dreams.tick(player);
            return List.copyOf(player.getData(ModAttachments.NIGHTS).asked());
        }

        void oneSpiritAsksEachEvening() {
            var pickaxe = used(BodyType.PICKAXE, Rarity.COMMON);
            var known = used(BodyType.AXE, Rarity.COMMON);
            Notebook.learnMachine(player, spirit(known), BodyType.AXE);
            var unused = used(BodyType.SHOVEL, Rarity.COMMON);
            unused.set(ModComponents.GROWTH.get(), Growth.NEW);
            var helmet = used(BodyType.HELMET, Rarity.COMMON);
            var both = List.of(spirit(pickaxe).id(), spirit(helmet).id());
            List.of(unused, known, pickaxe, helmet).forEach(player.getInventory()::add);

            helper.assertValueEqual(evening(5, NOON), List.of(), "asked at noon");
            var first = evening(5, DUSK);
            helper.assertValueEqual(first, both.subList(0, 1), "asked in the first evening");
            helper.assertValueEqual(evening(5, DUSK + 500), first, "asked later in the same evening");
            helper.assertValueEqual(evening(6, NOON), first, "asked the next day");
            helper.assertValueEqual(evening(6, DUSK), both, "asked after two evenings");
            helper.assertValueEqual(evening(7, DUSK), both, "asked after three evenings");
        }

        List<Boolean> ticksOnTheWayToTheDream(ItemStack gear) {
            var page = new Page(spirit(gear).id(), "Nobody", BodyType.PICKAXE, Optional.empty(), false);
            return Checklist.ofDream(player, page).stream().map(Checklist.Step::done).toList();
        }

        void notebookSaysHowToDream() {
            placeBed();
            var gear = used(BodyType.PICKAXE, Rarity.COMMON);
            helper.assertValueEqual(ticksOnTheWayToTheDream(gear), List.of(false, false), "ticks while the gear is far away");
            // Behind the foot of the bed. Dreams start at the pillow.
            var tooFar = shrine(center.offset(0, 0, 5), gear);
            helper.assertValueEqual(ticksOnTheWayToTheDream(gear), List.of(false, false), "ticks 5 blocks away");
            tooFar.setItem(ItemStack.EMPTY);
            shrine(center.offset(-4, 0, 3), gear);
            helper.assertValueEqual(ticksOnTheWayToTheDream(gear), List.of(true, false), "ticks 4 blocks away");
            gear.set(ModComponents.ASLEEP.get(), Unit.INSTANCE);
            helper.assertValueEqual(ticksOnTheWayToTheDream(gear), List.of(false, true, false), "ticks while it's worn out");
        }

        // The machine

        UpgradingCoreBlockEntity core(Direction facing) {
            var state = UpgradeItems.UPGRADING_CORE.get().defaultBlockState().setValue(UpgradingCore.FACING, facing);
            helper.getLevel().setBlockAndUpdate(center, state);
            return (UpgradingCoreBlockEntity) helper.getLevel().getBlockEntity(center);
        }

        /** Gear whose machine the player has dreamt of, on a new core. */
        UpgradingCoreBlockEntity coreWith(ItemStack gear) {
            Notebook.learnMachine(player, spirit(gear), ((GearItem) gear.getItem()).body());
            var core = core(Direction.NORTH);
            var before = gear.copy();
            use(gear);
            helper.assertTrue(gear.isEmpty() && ItemStack.matches(core.item(), before), "the gear isn't on the core");
            helper.assertFalse(core.machine().isEmpty(), "the core wants no blocks");
            wait(100);
            return core;
        }

        void use(ItemStack held) {
            ShrineTest.use(player, center, held);
        }

        void giveBlocks(UpgradingCoreBlockEntity core) {
            for (var state : core.machine().values()) player.getInventory().add(new ItemStack(state.getBlock()));
        }

        int carriedBlocks() {
            int count = 0;
            for (var stack : player.getInventory()) {
                if (!stack.is(GrowthItems.NOTEBOOK.get()) && !(stack.getItem() instanceof GearItem)) count += stack.getCount();
            }
            return count;
        }

        /** Blocks go into the first slots, so the hand has to hold something else. */
        void hold(int times) {
            player.getInventory().setSelectedSlot(8);
            for (int i = 0; i < times; i++) {
                use(ItemStack.EMPTY);
                wait(REPEAT);
            }
        }

        void build(UpgradingCoreBlockEntity core) {
            core.machine().forEach((pos, state) -> helper.getLevel().setBlock(pos, state, 2 | 16));
        }

        void outlineBuildsFromTheInventory() {
            var core = coreWith(used(BodyType.AXE, Rarity.RARE));
            giveBlocks(core);
            player.getInventory().add(new ItemStack(core.machine().values().iterator().next().getBlock()));
            int blocks = core.machine().size();
            hold(1);
            helper.assertValueEqual(carriedBlocks(), blocks, "blocks left after one use");
            hold(blocks - 1);
            // Walls and fences reach out to their neighbours.
            core.machine().forEach((pos, wanted) -> helper.assertValueEqual(helper.getLevel().getBlockState(pos),
                    Block.updateFromNeighbourShapes(wanted, helper.getLevel(), pos), "block at " + pos));
            helper.assertTrue(core.isComplete(), "not complete");
            helper.assertValueEqual(carriedBlocks(), 1, "blocks left at the end");
        }

        void onlyDreamersCanBuild() {
            var gear = used(BodyType.AXE, Rarity.RARE);
            var core = core(Direction.NORTH);
            use(gear);
            wait(100);
            giveBlocks(core);
            int before = carriedBlocks();
            hold(1);
            helper.assertValueEqual(carriedBlocks(), before, "blocks left");
            helper.assertTrue(core.item().isEmpty() && player.getMainHandItem().getItem() instanceof GearItem, "the gear stays on the core");
        }

        void protectedGroundStaysFree() {
            var core = coreWith(used(BodyType.AXE, Rarity.RARE));
            giveBlocks(core);
            int before = carriedBlocks();
            Consumer<BlockEvent.EntityPlaceEvent> claim = event -> event.setCanceled(event.getEntity() == player);
            NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, claim);
            try {
                hold(3);
            } finally {
                NeoForge.EVENT_BUS.unregister(claim);
            }
            core.machine().keySet().forEach(pos -> helper.assertTrue(helper.getLevel().getBlockState(pos).isAir(), "built at " + pos));
            helper.assertValueEqual(carriedBlocks(), before, "blocks left");

            player.setGameMode(GameType.ADVENTURE);
            hold(3);
            core.machine().keySet().forEach(pos -> helper.assertTrue(helper.getLevel().getBlockState(pos).isAir(), "an adventurer built at " + pos));
            helper.assertValueEqual(carriedBlocks(), before, "blocks left in adventure mode");
        }

        void oneMissingBlockStopsTheMachine() {
            var core = coreWith(used(BodyType.AXE, Rarity.RARE));
            helper.assertFalse(core.isComplete(), "complete without any block");
            build(core);
            helper.assertTrue(core.isComplete(), "not complete");
            core.machine().forEach((pos, wanted) -> {
                for (var wrong : List.of(Blocks.AIR, Blocks.DIRT)) {
                    helper.getLevel().setBlock(pos, wrong.defaultBlockState(), 2 | 16);
                    helper.assertFalse(core.isComplete(), "complete with " + wrong + " at " + pos);
                }
                helper.getLevel().setBlock(pos, wanted, 2 | 16);
            });
            helper.assertTrue(core.isComplete(), "not complete again");
        }

        void coreCanBeReused() {
            var first = used(BodyType.AXE, Rarity.RARE);
            var core = coreWith(first);
            build(core);
            var firstMachine = Map.copyOf(core.machine());
            hold(1);
            helper.assertTrue(core.item().isEmpty(), "the gear is still on the core");

            var second = used(BodyType.SWORD, Rarity.COMMON);
            use(second);
            helper.assertFalse(core.machine().equals(firstMachine), "both machines look the same");
            helper.assertFalse(core.isComplete(), "the old machine counts for the new gear");
            firstMachine.keySet().forEach(pos -> helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16));
            build(core);
            helper.assertTrue(core.isComplete(), "the new machine isn't complete");
        }

        void coreRemembersTheMachine() {
            var gear = used(BodyType.PICKAXE, Rarity.COMMON);
            var core = coreWith(gear);
            hold(1);
            helper.assertTrue(player.getMainHandItem().getItem() instanceof GearItem, "can't take the gear without any blocks");
            var machine = Map.copyOf(core.machine());
            helper.assertFalse(machine.isEmpty(), "it forgot the machine");

            var registries = helper.getLevel().registryAccess();
            var loaded = (UpgradingCoreBlockEntity) BlockEntity.loadStatic(center, core.getBlockState(), core.saveWithFullMetadata(registries), registries);
            loaded.setLevel(helper.getLevel());
            helper.assertValueEqual(Map.copyOf(loaded.machine()), machine, "machine after saving");

            giveBlocks(core);
            hold(1);
            helper.assertValueEqual(carriedBlocks(), machine.size() - 1, "blocks left without the gear on the core");
        }

        void holdingUseDoesNotTakeTheGear() {
            var core = coreWith(used(BodyType.PICKAXE, Rarity.COMMON));
            giveBlocks(core);
            hold(core.machine().size() + 5);
            helper.assertTrue(core.isComplete(), "not complete");
            helper.assertFalse(core.item().isEmpty(), "the gear was taken while the key was still held");
            wait(20);
            hold(1);
            helper.assertTrue(core.item().isEmpty() && player.getMainHandItem().getItem() instanceof GearItem, "can't take the gear");
            // Laying it down and holding the key doesn't pick it up again.
            hold(0);
            use(player.getMainHandItem());
            wait(REPEAT);
            hold(3);
            helper.assertFalse(core.item().isEmpty(), "it jumps back into the hand");
        }

        void notebookFindsGearOnTheCore() {
            var gear = used(BodyType.AXE, Rarity.RARE);
            var id = spirit(gear).id();
            var core = coreWith(gear);
            var found = Whereabouts.find(player, id);
            helper.assertTrue(found.isPresent(), "not found");
            helper.assertTrue(found.get().gear() == core.item(), "found something else");
            helper.assertTrue(found.get().shrine() == null && !found.get().inUse(), "it is on a core, not " + found.get());
        }

        long unticked(UUID spirit) {
            return MachineList.of(player, spirit).stream().filter(entry -> !entry.done()).count();
        }

        void notebookCountsTheBlocks() {
            var gear = used(BodyType.AXE, Rarity.RARE);
            var id = spirit(gear).id();
            var list = MachineList.of(player, id);
            helper.assertValueEqual(unticked(id), (long) list.size(), "missing kinds of blocks without anything");
            helper.assertTrue(list.getFirst().block() == UpgradeItems.UPGRADING_CORE.get(), "the core comes first");

            var core = coreWith(gear);
            helper.assertValueEqual(list.stream().mapToInt(MachineList.Entry::count).sum(), core.machine().size() + 1, "blocks on the list");
            helper.assertValueEqual(unticked(id), list.size() - 1L, "missing kinds of blocks beside a new core");
            giveBlocks(core);
            helper.assertValueEqual(unticked(id), 0L, "missing with everything in the inventory");
            hold(core.machine().size() / 2);
            helper.assertValueEqual(unticked(id), 0L, "missing after half of it was built");
            hold(core.machine().size());
            helper.assertTrue(core.isComplete(), "not complete");
            helper.assertValueEqual(unticked(id), 0L, "missing beside the finished machine");

            helper.getLevel().setBlock(core.machine().keySet().iterator().next(), Blocks.AIR.defaultBlockState(), 2 | 16);
            helper.assertValueEqual(unticked(id), 1L, "missing after one block was broken");
        }

        void everyMachineCanBeBuilt() {
            player.setGameMode(GameType.CREATIVE);
            var rng = new Random(3);
            for (int i = 0; i < 300; i++) {
                var gear = used(BodyType.AXE, Rarity.COMMON);
                var id = new UUID(rng.nextLong(), rng.nextLong());
                SpiritItems.update(gear, old -> new Spirit(id, old.kind(), old.name(), old.temperament(), old.quirk(), old.mood(),
                        old.lastCarried(), old.memories(), old.face(), old.wishesKnown(), old.lastOffering()));
                Notebook.learnMachine(player, spirit(gear), BodyType.AXE);
                var core = core(Direction.from2DDataValue(i));
                core.setItem(ItemStack.EMPTY);
                use(gear);
                hold(core.machine().size());
                core.machine().forEach((pos, wanted) -> {
                    var there = helper.getLevel().getBlockState(pos);
                    helper.assertTrue(Machines.fits(there, wanted), there + " instead of " + wanted + " for " + core.machine().values());
                    if (wanted.hasProperty(LanternBlock.HANGING)) {
                        helper.assertValueEqual(there.getValue(LanternBlock.HANGING), wanted.getValue(LanternBlock.HANGING), "hangs");
                    }
                });
                helper.assertTrue(core.isComplete(), "not complete");
                var built = List.copyOf(core.machine().keySet());
                built.forEach(pos -> helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16 | 32));
            }
        }

        void greenCopperStillCounts() {
            var core = core(Direction.NORTH);
            var copper = Blocks.CUT_COPPER.weathering().pick(WeatheringCopper.WeatherState.UNAFFECTED);
            for (int i = 0; i < 1_000 && core.machine().values().stream().filter(state -> state.is(copper)).count() < 4; i++) {
                core.setItem(ItemStack.EMPTY);
                use(used(BodyType.AXE, Rarity.COMMON));
            }
            build(core);
            helper.assertTrue(core.isComplete(), "not complete");
            for (int age = 0; age < 3; age++) {
                core.machine().keySet().forEach(pos -> change(pos, DataMapHooks::getNextOxidizedStage));
                helper.assertTrue(core.isComplete(), "stops after getting greener " + (age + 1) + " times");
            }
            core.machine().keySet().forEach(pos -> change(pos, DataMapHooks::getBlockWaxed));
            helper.assertTrue(core.isComplete(), "stops with wax");
        }

        private void change(BlockPos pos, java.util.function.UnaryOperator<net.minecraft.world.level.block.Block> to) {
            BlockState there = helper.getLevel().getBlockState(pos);
            var changed = to.apply(there.getBlock());
            if (changed != null) helper.getLevel().setBlock(pos, changed.withPropertiesOf(there), 2 | 16);
        }

        void coreRefusesEmptyGear() {
            var core = core(Direction.NORTH);
            var empty = used(BodyType.AXE, Rarity.COMMON);
            empty.remove(ModComponents.SPIRIT.get());
            use(empty);
            helper.assertTrue(core.item().isEmpty() && !player.getMainHandItem().isEmpty(), "it took gear without a spirit");
        }

        void brokenCoreDropsTheGear() {
            var gear = used(BodyType.AXE, Rarity.RARE);
            var before = gear.copy();
            coreWith(gear);
            helper.getLevel().destroyBlock(center, false);
            var dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(3));
            helper.assertValueEqual(dropped.size(), 1, "dropped items");
            helper.assertTrue(ItemStack.matches(dropped.getFirst().getItem(), before), "it changed");
        }
    }
}

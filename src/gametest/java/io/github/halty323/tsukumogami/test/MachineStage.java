package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.game.machine.BookMachineBlock;
import io.github.halty323.tsukumogami.game.machine.BookMachineBlockEntity;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Machines from the living book on a {@link Stage}. The clock stands still, so a test ticks them itself. */
class MachineStage extends Stage {
    MachineStage(GameTestHelper helper, ServerPlayer player) {
        super(helper, player);
    }

    static Consumer<GameTestHelper> with(Consumer<MachineStage> test) {
        return withPlayer((helper, player) -> {
            var stage = new MachineStage(helper, player);
            long gameTime = helper.getLevel().getGameTime();
            stage.clear();
            try {
                test.accept(stage);
            } finally {
                stage.setGameTime(gameTime);
                stage.clear();
            }
        });
    }

    /** A core without anything around it. */
    <T extends BookMachineBlockEntity> T core(Class<T> type, Block block, Direction facing) {
        helper.getLevel().setBlock(center, Blocks.AIR.defaultBlockState(), 2 | 16);
        helper.getLevel().setBlock(center, block.defaultBlockState().setValue(BookMachineBlock.FACING, facing), 2 | 16);
        return type.cast(helper.getLevel().getBlockEntity(center));
    }

    <T extends BookMachineBlockEntity> T complete(Class<T> type, Block block) {
        var machine = core(type, block, Direction.NORTH);
        machine.machine().forEach((pos, state) -> helper.getLevel().setBlock(pos, state, 2 | 16));
        machine.lookAgain();
        helper.assertTrue(machine.isComplete(), "not complete: " + machine.missingAt());
        return machine;
    }

    /** As if the world had been closed and opened again. */
    <T extends BlockEntity> T reload(Class<T> type, T entity) {
        var level = helper.getLevel();
        var saved = entity.saveWithFullMetadata(level.registryAccess());
        var loaded = type.cast(BlockEntity.loadStatic(entity.getBlockPos(), entity.getBlockState(), saved, level.registryAccess()));
        level.removeBlockEntity(entity.getBlockPos());
        level.setBlockEntity(loaded);
        return loaded;
    }

    @SuppressWarnings("unchecked")
    static void tick(BlockEntity entity, int ticks) {
        var state = entity.getBlockState();
        var ticker = (BlockEntityTicker<BlockEntity>) ((EntityBlock) state.getBlock()).getTicker(entity.getLevel(), state, entity.getType());
        for (int i = 0; i < ticks; i++) ticker.tick(entity.getLevel(), entity.getBlockPos(), entity.getBlockState(), entity);
    }

    static void put(BookMachineBlockEntity machine, int slot, Item item, int count) {
        machine.slots().set(slot, ItemResource.of(item), count);
    }

    static ItemStack inSlot(BookMachineBlockEntity machine, int slot) {
        return machine.slots().getResource(slot).toStack(machine.slots().getAmountAsInt(slot));
    }

    /** How many of it are in these slots. */
    static int count(BookMachineBlockEntity machine, Item item, int from, int to) {
        int count = 0;
        for (int slot = from; slot < to; slot++) {
            if (inSlot(machine, slot).is(item)) count += inSlot(machine, slot).getCount();
        }
        return count;
    }

    static int results(BookMachineBlockEntity machine, Item item) {
        return count(machine, item, machine.slots().results(), machine.slots().size());
    }

    static int inputs(BookMachineBlockEntity machine, Item item) {
        return count(machine, item, 0, machine.slots().inputs());
    }

    int dropped(Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(8)).stream()
                .map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** Uses the core with an empty hand. The player of a test has no screen, so the menu can't really be sent there. */
    boolean opensMenu() {
        return opensMenuOf(ItemStack.EMPTY);
    }

    boolean opensMenuOf(ItemStack held) {
        try {
            ShrineTest.use(player, center, held);
            return false;
        } catch (UnsupportedOperationException e) {
            helper.assertTrue(e.getMessage().contains("open_screen"), e.toString());
            return true;
        }
    }

    /** Parts of a pounder that only the mortar draws. */
    long hiddenParts(BookMachineBlockEntity mortar) {
        return mortar.machine().keySet().stream().map(helper.getLevel()::getBlockState).filter(state ->
                state.getRenderShape() == RenderShape.INVISIBLE && !state.isAir()).count();
    }

    void equal(Object actual, Object expected, String what) {
        helper.assertValueEqual(actual, expected, what);
    }

    BlockPos at(int x, int y, int z) {
        return center.offset(x, y, z);
    }
}

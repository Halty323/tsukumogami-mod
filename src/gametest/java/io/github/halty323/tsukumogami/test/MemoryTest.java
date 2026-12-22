package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.Memory;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class MemoryTest {
    private MemoryTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("death_is_remembered", withPlayer(MemoryTest::deathIsRemembered));
        tests.put("long_trip_is_remembered_once", withPlayer(MemoryTest::longTripIsRememberedOnce));
        tests.put("only_the_first_diamond_is_remembered", withPlayer(MemoryTest::onlyTheFirstDiamond));
    }

    private static List<Memory> memories(ServerPlayer player) {
        return SpiritItems.spiritOf(player.getInventory().getItem(0)).orElseThrow().memories();
    }

    private static void deathIsRemembered(GameTestHelper helper, ServerPlayer player) {
        var stack = SpiritItemTest.lantern();
        player.getInventory().setItem(0, stack);
        player.die(player.damageSources().generic());

        var memories = SpiritItems.spiritOf(stack).orElseThrow().memories();
        helper.assertValueEqual(memories.size(), 1, "memories");
        helper.assertValueEqual(memories.getFirst().type(), MemoryType.PLAYER_DEATH, "type");
        var place = memories.getFirst().detail();
        helper.assertFalse(place.isBlank() || place.contains("."), "place is not a readable biome name: " + place);
    }

    private static void longTripIsRememberedOnce(GameTestHelper helper, ServerPlayer player) {
        player.getInventory().setItem(0, SpiritItemTest.lantern());
        Memories.trackTrips(player);
        player.setPos(player.getX() + 999, player.getY(), player.getZ());
        Memories.trackTrips(player);
        helper.assertValueEqual(memories(player).size(), 0, "memories after 999 blocks");

        player.setPos(player.getX() + 2, player.getY(), player.getZ());
        Memories.trackTrips(player);
        Memories.trackTrips(player);
        helper.assertValueEqual(memories(player).size(), 1, "memories after 1001 blocks");
        helper.assertValueEqual(memories(player).getFirst().type(), MemoryType.LONG_TRIP, "type");
    }

    private static void onlyTheFirstDiamond(GameTestHelper helper, ServerPlayer player) {
        player.getInventory().setItem(0, SpiritItemTest.lantern());
        for (int i = 0; i < 2; i++) {
            BlockPos pos = helper.absolutePos(BlockPos.ZERO.above());
            Block.dropResources(Blocks.DIAMOND_ORE.defaultBlockState(), helper.getLevel(), pos, null, player,
                    new ItemStack(Items.DIAMOND_PICKAXE));
        }
        helper.assertValueEqual(memories(player).size(), 1, "memories");
        helper.assertValueEqual(memories(player).getFirst().type(), MemoryType.FIRST_DIAMOND, "type");
        helper.killAllEntities();
    }
}

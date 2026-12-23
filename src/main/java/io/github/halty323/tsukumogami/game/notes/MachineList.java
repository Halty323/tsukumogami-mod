package io.github.halty323.tsukumogami.game.notes;

import io.github.halty323.tsukumogami.game.BlocksNearby;
import io.github.halty323.tsukumogami.game.machine.BookMachineBlockEntity;
import io.github.halty323.tsukumogami.game.machine.BookMachinesFile;
import io.github.halty323.tsukumogami.game.machine.BuildingSite;
import io.github.halty323.tsukumogami.game.shrine.SeatBlockEntity;
import io.github.halty323.tsukumogami.game.upgrade.Machines;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import io.github.halty323.tsukumogami.game.upgrade.UpgradingCoreBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;

/** The blocks for the machine of a spirit. Works on both sides, so the notebook can tick them itself. */
public final class MachineList {
    /** @param done whether enough of them stand around a core nearby or are in the inventory */
    public record Entry(Block block, int count, boolean done) {}

    private static final int DISTANCE = 16;

    private MachineList() {}

    public static List<Entry> of(Player player, UUID spirit) {
        var core = SeatBlockEntity.near(player, DISTANCE)
                .flatMap(seat -> seat instanceof UpgradingCoreBlockEntity near && near.isFor(spirit) ? Stream.of(near) : Stream.empty()).findFirst();
        return of(player, UpgradeItems.UPGRADING_CORE.get(), core, Machines.blocksFor(spirit));
    }

    /** The blocks for a machine from the living book. One that isn't finished counts first. */
    public static List<Entry> of(Player player, String bookMachine) {
        var machine = BookMachinesFile.machines().machine(bookMachine);
        var core = BlocksNearby.of(BookMachineBlockEntity.class, player.level(), player.blockPosition(), DISTANCE)
                .filter(near -> near.id().equals(bookMachine)).min(Comparator.comparing(BuildingSite::isComplete));
        return of(player, Machines.parse(machine.core()).orElseThrow().getBlock(), core,
                Machines.count(Machines.around(BlockPos.ZERO, Direction.NORTH, machine.plan()).values()));
    }

    private static List<Entry> of(Player player, Block coreBlock, Optional<? extends BuildingSite> core, Map<Block, Integer> needed) {
        var missing = core.map(BuildingSite::missing).orElse(needed);
        var entries = new ArrayList<Entry>();
        entries.add(new Entry(coreBlock, 1, core.isPresent() || carries(player, coreBlock, 1)));
        for (Map.Entry<Block, Integer> block : needed.entrySet()) {
            entries.add(new Entry(block.getKey(), block.getValue(), carries(player, block.getKey(), missing.getOrDefault(block.getKey(), 0))));
        }
        return entries;
    }

    private static boolean carries(Player player, Block block, int count) {
        return player.hasInfiniteMaterials() || player.getInventory().countItem(block.asItem()) >= count;
    }
}

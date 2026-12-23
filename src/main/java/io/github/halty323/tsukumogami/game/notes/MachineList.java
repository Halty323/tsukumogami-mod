package io.github.halty323.tsukumogami.game.notes;

import io.github.halty323.tsukumogami.game.shrine.SeatBlockEntity;
import io.github.halty323.tsukumogami.game.upgrade.Machines;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import io.github.halty323.tsukumogami.game.upgrade.UpgradingCoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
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
        var needed = Machines.blocksFor(spirit);
        var missing = core.map(UpgradingCoreBlockEntity::missing).orElse(needed);
        var entries = new ArrayList<Entry>();
        entries.add(new Entry(UpgradeItems.UPGRADING_CORE.get(), 1, core.isPresent() || carries(player, UpgradeItems.UPGRADING_CORE.get(), 1)));
        for (Map.Entry<Block, Integer> block : needed.entrySet()) {
            entries.add(new Entry(block.getKey(), block.getValue(), carries(player, block.getKey(), missing.getOrDefault(block.getKey(), 0))));
        }
        return entries;
    }

    private static boolean carries(Player player, Block block, int count) {
        return player.hasInfiniteMaterials() || player.getInventory().countItem(block.asItem()) >= count;
    }
}

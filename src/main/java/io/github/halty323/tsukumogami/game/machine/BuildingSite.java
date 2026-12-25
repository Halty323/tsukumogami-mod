package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.game.upgrade.Machines;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A block entity that knows which machine has to stand around it. Players see what is missing, and build it by holding "use". */
public interface BuildingSite {
    /** What belongs around this block, from the ground up. Empty while nobody knows. */
    Map<BlockPos, BlockState> machine();

    /** Whether this player may see and build it. */
    boolean isKnownTo(Player player);

    @Nullable Level getLevel();

    default boolean isComplete() {
        return getLevel() != null && !machine().isEmpty() && missingAt().isEmpty();
    }

    /** How many of which blocks don't stand here yet. */
    default Map<Block, Integer> missing() {
        return Machines.count(missingAt().stream().map(machine()::get).toList());
    }

    default List<BlockPos> missingAt() {
        return machine().entrySet().stream().filter(block -> !Machines.fits(getLevel().getBlockState(block.getKey()), block.getValue()))
                .map(Map.Entry::getKey).toList();
    }

    default MutableComponent whatIsMissing() {
        var list = missing().entrySet().stream()
                .map(block -> (Component) Component.translatable("tsukumogami.machine.blocks", block.getValue(), block.getKey().getName())).toList();
        var text = Component.translatable("tsukumogami.machine.missing", ComponentUtils.formatList(list, Component.literal(", ")));
        boolean inTheWay = missingAt().stream().anyMatch(pos -> !getLevel().getBlockState(pos).canBeReplaced());
        return inTheWay ? text.append(" ").append(Component.translatable("tsukumogami.machine.in_the_way")) : text;
    }
}

package io.github.halty323.tsukumogami.game.upgrade;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import io.github.halty323.tsukumogami.core.MachineLooks;
import io.github.halty323.tsukumogami.core.MachinePlan;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.DataMapHooks;
import org.slf4j.Logger;

/** The machines that spirits dream of, as blocks. */
public final class Machines {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final class Loaded {
        static final MachineLooks LOOKS = MachineLooksFile.looks().withOnly(block -> {
            boolean exists = parse(block).isPresent();
            if (!exists) LOGGER.warn("There is no block {}, but machine_looks.json wants it", block);
            return exists;
        });
    }

    private Machines() {}

    public static MachineLooks looks() {
        return Loaded.LOOKS;
    }

    /** @param block written like in commands, such as {@code minecraft:lantern[hanging=true]} */
    public static Optional<BlockState> parse(String block) {
        try {
            return Optional.of(BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, block, false).blockState());
        } catch (CommandSyntaxException e) {
            return Optional.empty();
        }
    }

    /**
     * What belongs around a core, from the ground up.
     *
     * @param facing where the front of the machine is
     */
    public static Map<BlockPos, BlockState> around(BlockPos core, Direction facing, UUID spirit) {
        return around(core, facing, MachinePlan.of(spirit, looks()));
    }

    public static Map<BlockPos, BlockState> around(BlockPos core, Direction facing, MachinePlan plan) {
        var rotation = switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        var blocks = new LinkedHashMap<BlockPos, BlockState>();
        plan.blocks().forEach((at, block) -> {
            var state = parse(block).orElseThrow();
            if (at.x() < 0) state = state.mirror(Mirror.FRONT_BACK);
            blocks.put(core.offset(new BlockPos(at.x(), at.y(), at.z()).rotate(rotation)), state.rotate(rotation));
        });
        return Collections.unmodifiableMap(blocks);
    }

    /** How many of each block a machine takes, besides its core. */
    public static Map<Block, Integer> blocksFor(UUID spirit) {
        return count(around(BlockPos.ZERO, Direction.NORTH, spirit).values());
    }

    public static Map<Block, Integer> count(Collection<BlockState> blocks) {
        var counts = new LinkedHashMap<Block, Integer>();
        blocks.forEach(state -> counts.merge(state.getBlock(), 1, Integer::sum));
        return counts;
    }

    /** Whether it's the right block. It may be turned the wrong way, and copper may have turned green. */
    public static boolean fits(BlockState there, BlockState wanted) {
        return whenNew(there.getBlock()) == whenNew(wanted.getBlock());
    }

    private static Block whenNew(Block block) {
        var unwaxed = DataMapHooks.getBlockUnwaxed(block);
        return WeatheringCopper.getFirst(unwaxed == null ? block : unwaxed);
    }
}

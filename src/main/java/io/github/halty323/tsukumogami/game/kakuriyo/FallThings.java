package io.github.halty323.tsukumogami.game.kakuriyo;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.fall.FallTimeline;
import io.github.halty323.tsukumogami.game.net.Placed;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * What sticks out of the walls on the way down. They are structure files, so they can be built in the game. Players never have those, so they are
 * sent along.
 */
final class FallThings {
    private static final List<String> FILES = Stream.concat(IntStream.rangeClosed(1, FallTimeline.ROOMS).mapToObj(number -> "room_" + number),
            Stream.of("fall_lantern", "fall_door", "fall_gate")).toList();

    private FallThings() {}

    /** By the name of the file. Those that a data pack has taken away are missing. */
    static Map<String, List<Placed>> all(MinecraftServer server) {
        var things = new HashMap<String, List<Placed>>();
        for (var file : FILES) {
            server.getStructureTemplateManager().get(Tsukumogami.id("city/" + file)).ifPresent(template -> things.put(file, blocksOf(template)));
        }
        return things;
    }

    /** A template only tells what it consists of when it's saved. */
    private static List<Placed> blocksOf(StructureTemplate template) {
        var saved = template.save(new CompoundTag());
        var states = saved.getListOrEmpty(StructureTemplate.PALETTE_TAG).compoundStream().map(state -> NbtUtils.readBlockState(BuiltInRegistries.BLOCK, state)).toList();
        return saved.getListOrEmpty(StructureTemplate.BLOCKS_TAG).compoundStream().map(block -> {
            var pos = block.getListOrEmpty(StructureTemplate.BLOCK_TAG_POS);
            return new Placed(new BlockPos(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0)), states.get(block.getIntOr(StructureTemplate.BLOCK_TAG_STATE, 0)));
        }).filter(placed -> !placed.state().isAir()).toList();
    }
}

package io.github.halty323.tsukumogami.game.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Every rope in a dimension, also those in places that aren't loaded, so that two never cross. */
final class Places extends SavedData {
    private record Rope(BlockPos stand, BoundingBox box) {
        static final Codec<Rope> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("stand").forGetter(Rope::stand),
                BoundingBox.CODEC.fieldOf("box").forGetter(Rope::box)
        ).apply(i, Rope::new));
    }

    private static final Codec<Places> CODEC = Rope.CODEC.listOf().fieldOf("ropes").codec().xmap(Places::new, Places::all);
    private static final SavedDataType<Places> TYPE = new SavedDataType<>(Tsukumogami.id("places"), Places::new, CODEC);

    private final Map<BlockPos, BoundingBox> ropes = new HashMap<>();

    private Places() {}

    private Places(List<Rope> saved) {
        for (var rope : saved) ropes.put(rope.stand(), rope.box());
    }

    private List<Rope> all() {
        return ropes.entrySet().stream().map(rope -> new Rope(rope.getKey(), rope.getValue())).toList();
    }

    static Places of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE).without(level);
    }

    /** Forgets stands that something has removed without a word, such as a command. */
    private Places without(ServerLevel level) {
        boolean gone = ropes.keySet().removeIf(stand -> {
            var chunk = level.getChunkSource().getChunkNow(stand.getX() >> 4, stand.getZ() >> 4);
            return chunk != null && !(chunk.getBlockEntity(stand) instanceof YorishiroBlockEntity one && one.rope().isPresent());
        });
        if (gone) setDirty();
        return this;
    }

    boolean overlaps(BoundingBox box, BlockPos stand) {
        return ropes.entrySet().stream().anyMatch(rope -> !rope.getKey().equals(stand) && rope.getValue().intersects(box));
    }

    /** @return the stand with the rope around this block */
    Optional<BlockPos> standAround(BlockPos pos) {
        return ropes.entrySet().stream().filter(rope -> rope.getValue().isInside(pos)).map(Map.Entry::getKey).findFirst();
    }

    List<BlockPos> standsNear(BlockPos pos, int blocks) {
        return ropes.keySet().stream().filter(stand -> stand.closerThan(pos, blocks)).toList();
    }

    /** @return the stands whose rope goes around this block, or around something below it */
    List<BlockPos> standsBelow(BlockPos pos) {
        return ropes.entrySet().stream().filter(rope -> rope.getValue().isInside(pos.atY(Math.clamp(pos.getY(), rope.getValue().minY(), rope.getValue().maxY())))
                && pos.getY() >= rope.getValue().minY()).map(Map.Entry::getKey).toList();
    }

    void put(BlockPos stand, BoundingBox box) {
        if (!box.equals(ropes.put(stand, box))) setDirty();
    }

    void remove(BlockPos stand) {
        if (ropes.remove(stand) != null) setDirty();
    }
}

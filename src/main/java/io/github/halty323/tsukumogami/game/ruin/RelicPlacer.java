package io.github.halty323.tsukumogami.game.ruin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.RelicPair;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.Codecs;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Puts the relics into a building while it's placed in the world.
 *
 * @param warm whether only one of them can be taken, see {@link WarmHouse}
 */
record RelicPlacer(boolean warm) implements StructureProcessor {
    static final MapCodec<RelicPlacer> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.optionalFieldOf("warm", false).forGetter(RelicPlacer::warm)
    ).apply(i, RelicPlacer::new));

    @Override
    @SuppressWarnings("deprecation") // The other method gives nothing that this one needs.
    public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos origin, BlockPos reference, BlockPos inTemplate,
                                                             StructureTemplate.StructureBlockInfo block, StructurePlaceSettings settings) {
        if (!block.state().is(RuinBlocks.RELIC_MARKER.get())) return block;
        var state = RuinBlocks.RELIC_SPOT.get().defaultBlockState().setValue(RelicSpot.FACING, block.state().getValue(RelicMarker.FACING));
        var data = new CompoundTag();
        data.store(RelicSpotBlockEntity.KIND, Codecs.KIND, pair(level, origin).get(block.state().getValue(RelicMarker.NUMBER) - 1));
        if (warm) data.store(RelicSpotBlockEntity.HOUSE, House.CODEC, new House(origin, settings.getRotation()));
        return new StructureTemplate.StructureBlockInfo(block.pos(), state, data);
    }

    /** Both markers of a building must agree, even if their chunks are made at different times. */
    private static List<SpiritKind> pair(LevelReader level, BlockPos origin) {
        long seed = level instanceof ServerLevelAccessor world ? world.getLevel().getSeed() : 0;
        return RelicPair.pick(new Random(seed ^ Mth.getSeed(origin)));
    }

    @Override
    public MapCodec<RelicPlacer> codec() {
        return CODEC;
    }
}

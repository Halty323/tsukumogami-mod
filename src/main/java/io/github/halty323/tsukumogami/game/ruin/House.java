package io.github.halty323.tsukumogami.game.ruin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;

/**
 * Where a building stands.
 *
 * @param origin the corner from which it was placed
 */
record House(BlockPos origin, Rotation rotation) {
    static final Codec<House> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("origin").forGetter(House::origin),
            Rotation.CODEC.fieldOf("rotation").forGetter(House::rotation)
    ).apply(i, House::new));
}

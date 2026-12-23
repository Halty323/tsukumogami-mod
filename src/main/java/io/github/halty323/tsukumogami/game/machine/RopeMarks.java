package io.github.halty323.tsukumogami.game.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * What a player has marked so far with a rope in the hand.
 *
 * @param stand where the rope will be tied
 * @param box   the smallest one with every block that was clicked
 */
public record RopeMarks(GlobalPos stand, BoundingBox box) {
    public static final Codec<RopeMarks> CODEC = RecordCodecBuilder.create(i -> i.group(
            GlobalPos.CODEC.fieldOf("stand").forGetter(RopeMarks::stand),
            BoundingBox.CODEC.fieldOf("box").forGetter(RopeMarks::box)
    ).apply(i, RopeMarks::new));

    RopeMarks with(BoundingBox newBox) {
        return new RopeMarks(stand, newBox);
    }

    /** What it would be after a click on this block. */
    public BoundingBox grownTo(BlockPos pos) {
        return BoundingBox.encapsulating(box, new BoundingBox(pos));
    }

    boolean isOnlyTheStand() {
        return box.equals(new BoundingBox(stand.pos()));
    }
}

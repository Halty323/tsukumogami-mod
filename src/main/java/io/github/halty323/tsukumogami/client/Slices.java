package io.github.halty323.tsukumogami.client;

import net.minecraft.client.model.geom.builders.CubeListBuilder;

/**
 * Cloth that hangs, for models. It consists of thin slices on top of each other, so that it can get wider and narrower like a carved figure, and not
 * only be a box.
 */
final class Slices {
    /**
     * How wide and deep it is at some height. In between, it changes evenly.
     *
     * @param forward the middle of it, and less is further to the front
     */
    record At(float height, float width, float depth, float forward) {
        private static At between(At one, At other, float height) {
            float part = (height - one.height) / (other.height - one.height);
            return new At(height, one.width + part * (other.width - one.width), one.depth + part * (other.depth - one.depth),
                    one.forward + part * (other.forward - one.forward));
        }
    }

    /** Wider than this, the corners of a slice are cut by a whole pixel. */
    private static final float WIDE = 4;

    private final int middle;
    private final int top;

    /**
     * @param middle the column of the texture that is in the middle of the front
     * @param top    the row of the texture where the cloth begins. As many rows above it belong to it as it is deep
     */
    Slices(int middle, int top) {
        this.middle = middle;
        this.top = top;
    }

    static At at(float height, float width, float depth, float forward) {
        return new At(height, width, depth, forward);
    }

    CubeListBuilder of(At... shape) {
        var cubes = CubeListBuilder.create();
        int next = 1;
        for (float height = shape[0].height; height < shape[shape.length - 1].height; height++) {
            while (next < shape.length - 1 && height + 0.5F > shape[next].height) next++;
            var slice = At.between(shape[next - 1], shape[next], height + 0.5F);
            float corner = Math.min(slice.width, slice.depth) > WIDE ? 1 : 0.5F;
            int row = Math.round(top + height - shape[0].height);
            box(cubes, height, row, slice.width, slice.depth - 2 * corner, slice.forward);
            box(cubes, height, row, slice.width - 2 * corner, slice.depth, slice.forward);
        }
        return cubes;
    }

    private void box(CubeListBuilder cubes, float height, int row, float width, float depth, float forward) {
        cubes.texOffs(Math.round(middle - depth - width / 2), Math.round(row - depth)).addBox(-width / 2, height, forward - depth / 2, width, 1, depth);
    }
}

package io.github.halty323.tsukumogami.client.fall;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.halty323.tsukumogami.game.net.Placed;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Draws blocks that aren't there, with their own light. */
final class BlockModels {
    /** How bright it is somewhere, from 0 to 1. */
    @FunctionalInterface
    interface Light {
        float at(float x, float y, float z);
    }

    /** One surface of something that consists of several blocks. */
    record Surface(BakedQuad quad, BlockPos pos) {}

    private static final long ALWAYS_THE_SAME_LOOK = 42;
    private static final Direction[] SIDES = Direction.values();

    private final Map<BlockState, Map<Direction, List<BakedQuad>>> sides = new HashMap<>();
    private final Map<BlockState, List<BakedQuad>> insides = new HashMap<>();
    private final QuadInstance look = new QuadInstance();

    private void load(BlockState state) {
        if (insides.containsKey(state)) return;
        var parts = new ArrayList<BlockStateModelPart>();
        Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state).collectParts(RandomSource.create(ALWAYS_THE_SAME_LOOK), parts);
        var each = new EnumMap<Direction, List<BakedQuad>>(Direction.class);
        for (var side : SIDES) each.put(side, quads(parts, side));
        sides.put(state, each);
        insides.put(state, quads(parts, null));
    }

    private static List<BakedQuad> quads(List<BlockStateModelPart> parts, @Nullable Direction side) {
        return parts.stream().flatMap(part -> part.getQuads(side).stream()).toList();
    }

    /** What can be seen of them. The rest is hidden between the blocks. */
    List<Surface> surfaces(List<Placed> blocks) {
        var states = blocks.stream().collect(Collectors.toMap(Placed::pos, Placed::state, (one, other) -> one));
        var surfaces = new ArrayList<Surface>();
        states.forEach((pos, state) -> {
            load(state);
            insides.get(state).forEach(quad -> surfaces.add(new Surface(quad, pos)));
            for (var side : SIDES) {
                var beside = states.get(pos.relative(side));
                if (beside == null || !beside.isSolidRender()) sides.get(state).get(side).forEach(quad -> surfaces.add(new Surface(quad, pos)));
            }
        });
        return surfaces;
    }

    /** @param x the low corner of the block, and {@code y} and {@code z}, too */
    void draw(PoseStack pose, VertexConsumer buffer, BlockState state, float x, float y, float z, int tint, float shade, Light light, Direction... wanted) {
        load(state);
        pose.pushPose();
        pose.translate(x, y, z);
        for (var side : wanted) {
            for (var quad : sides.get(state).get(side)) draw(pose, buffer, quad, x, y, z, tint, shade, light);
        }
        pose.popPose();
    }

    /** Everything that isn't on one of the six sides, such as a ladder. */
    void drawInside(PoseStack pose, VertexConsumer buffer, BlockState state, float x, float y, float z, int tint, Light light) {
        load(state);
        pose.pushPose();
        pose.translate(x, y, z);
        for (var quad : insides.get(state)) draw(pose, buffer, quad, x, y, z, tint, 1, light);
        for (var side : SIDES) for (var quad : sides.get(state).get(side)) draw(pose, buffer, quad, x, y, z, tint, 1, light);
        pose.popPose();
    }

    /** Lamps don't need light from somewhere else. */
    void draw(PoseStack pose, VertexConsumer buffer, List<Surface> surfaces, int tint, Light light) {
        for (var surface : surfaces) {
            var pos = surface.pos();
            pose.pushPose();
            pose.translate(pos.getX(), pos.getY(), pos.getZ());
            boolean shines = surface.quad().materialInfo().lightEmission() > 0;
            draw(pose, buffer, surface.quad(), pos.getX(), pos.getY(), pos.getZ(), shines ? -1 : tint, 1, shines ? (x, y, z) -> 1 : light);
            pose.popPose();
        }
    }

    private void draw(PoseStack pose, VertexConsumer buffer, BakedQuad quad, float x, float y, float z, int tint, float shade, Light light) {
        look.setColor(ARGB.opaque(tint));
        for (int vertex = 0; vertex < BakedQuad.VERTEX_COUNT; vertex++) {
            var at = quad.position(vertex);
            look.setBrightness(vertex, (short) (255 * Math.clamp(shade * light.at(x + at.x(), y + at.y(), z + at.z()), 0, 1)));
        }
        buffer.putBakedQuad(pose.last(), quad, look);
    }
}

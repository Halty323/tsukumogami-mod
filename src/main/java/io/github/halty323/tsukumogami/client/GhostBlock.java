package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** A block that isn't there yet. */
final class GhostBlock {
    private static final long ALWAYS_THE_SAME_LOOK = 42;

    private GhostBlock() {}

    /** @param strength 1 is as solid as a real block */
    static void submit(SubmitNodeCollector collector, PoseStack pose, BlockState state, float strength) {
        var parts = new ArrayList<BlockStateModelPart>();
        Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state)
                .collectParts(RandomSource.create(ALWAYS_THE_SAME_LOOK), parts);
        var look = new QuadInstance();
        look.setColor(ARGB.white(strength));
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS),
                (at, buffer) -> parts.forEach(part -> put(part, at, buffer, look)));
    }

    private static void put(BlockStateModelPart part, PoseStack.Pose at, VertexConsumer buffer, QuadInstance look) {
        for (var side : Direction.values()) part.getQuads(side).forEach(quad -> buffer.putBakedQuad(at, quad, look));
        part.getQuads(null).forEach(quad -> buffer.putBakedQuad(at, quad, look));
    }
}

package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** Whatever is drawn with this, only its shape is left, and that is made of liquid silver. */
final class SilverCollector implements SubmitNodeCollector {
    private final SubmitNodeCollector collector;
    private final float time;
    private final float glow;

    /** The bands of light wander over it. */
    private record Shimmer(float time) implements UvMapping {
        @Override
        public float getU(float offset) {
            return offset + time * 0.012F;
        }

        @Override
        public float getV(float offset) {
            return offset - time * 0.021F;
        }
    }

    SilverCollector(SubmitNodeCollector collector, float time, float glow) {
        this.collector = collector;
        this.time = time;
        this.glow = glow;
    }

    static <S> void submitSilver(SubmitNodeCollector collector, Model<? super S> model, S state, PoseStack pose, int light, float time, float glow) {
        collector.submitModel(model, state, pose, RenderTypes.entityCutout(MirrorPane.SILVER), light, OverlayTexture.NO_OVERLAY, -1, new Shimmer(time), 0);
        if (glow > 0) {
            collector.submitModel(model, state, pose, RenderTypes.entityTranslucentEmissive(MirrorPane.SILVER), light, OverlayTexture.NO_OVERLAY,
                    ARGB.color(glow, 0xFFFFFF), new Shimmer(time), 0);
        }
    }

    @Override
    public OrderedSubmitNodeCollector order(int order) {
        return this;
    }

    @Override
    public <S> void submitModel(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int color, @Nullable UvMapping mapping,
                                int outline) {
        submitSilver(collector, model, state, pose, light, time, glow);
    }

    // The rest isn't part of its shape.

    @Override
    public void submitShadow(PoseStack pose, float radius, List<EntityRenderState.ShadowPiece> pieces) {}

    @Override
    public void submitNameTag(PoseStack pose, @Nullable Vec3 at, int offset, Component name, boolean seeThrough, int light, CameraRenderState camera) {}

    @Override
    public void submitText(PoseStack pose, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode, int light, int color,
                           int background, int outline) {}

    @Override
    public void submitTextBackground(PoseStack pose, float x0, float y0, float x1, float y1, int color, Font.DisplayMode mode, int light) {}

    @Override
    public void submitFlame(PoseStack pose, EntityRenderState state, Quaternionf rotation) {}

    @Override
    public void submitLeash(PoseStack pose, EntityRenderState.LeashState leash) {}

    @Override
    public <S> void submitCrumblingOverlay(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int color,
                                           ModelFeatureRenderer.CrumblingOverlay crumbling) {}

    @Override
    public void submitMovingBlock(PoseStack pose, MovingBlockRenderState block, int outline) {}

    @Override
    public void submitBlockModel(PoseStack pose, RenderType type, List<BlockStateModelPart> parts, int[] tints, int light, int overlay, int outline) {}

    @Override
    public void submitBreakingBlockModel(PoseStack pose, List<BlockStateModelPart> parts, int progress, boolean isTranslucent) {}

    @Override
    public void submitShapeOutline(PoseStack pose, VoxelShape shape, RenderType type, int color, float width, boolean afterTerrain) {}

    @Override
    public void submitItem(PoseStack pose, ItemDisplayContext context, int light, int overlay, int outline, int[] tints, ItemQuads quads,
                           ItemStackRenderState.FoilType foil) {}

    @Override
    public void submitCustomGeometry(PoseStack pose, RenderType type, CustomGeometryRenderer renderer) {}

    @Override
    public void submitQuadParticleGroup(QuadParticleRenderState particles) {}

    @Override
    public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop) {}
}

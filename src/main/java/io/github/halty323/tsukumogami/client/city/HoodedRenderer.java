package io.github.halty323.tsukumogami.client.city;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.client.HoodedModel;
import io.github.halty323.tsukumogami.game.kakuriyo.HoodedOne;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Somebody who sits on the floor. Only their sleeves move a little when they breathe. */
public final class HoodedRenderer extends EntityRenderer<HoodedOne, HoodedModel.State> {
    private static final float MODEL_HEIGHT = 1.501F;
    private static final float SHADOW = 0.5F;

    private final HoodedModel model;

    public HoodedRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new HoodedModel(context.bakeLayer(HoodedModel.LAYER));
        shadowRadius = SHADOW;
    }

    @Override
    public HoodedModel.State createRenderState() {
        return new HoodedModel.State();
    }

    @Override
    public void extractRenderState(HoodedOne somebody, HoodedModel.State state, float partialTicks) {
        super.extractRenderState(somebody, state, partialTicks);
        state.bodyRot = somebody.getYRot(partialTicks);
        state.sits = 1;
    }

    @Override
    public void submit(HoodedModel.State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, 180 - state.bodyRot);
        pose.scale(-1, -1, 1);
        pose.translate(0, -MODEL_HEIGHT, 0);
        collector.submitModel(model, state, pose, RenderTypes.entityCutout(HoodedModel.TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}

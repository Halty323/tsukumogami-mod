package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.game.power.Apparition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

/** Draws a spirit outside of its gear, or a tool that flies. It's just the item, with its face. */
final class ApparitionRenderer extends EntityRenderer<Apparition, ApparitionRenderer.State> {
    private static final int BRIGHT = 12;
    private static final float DEGREES_PER_TICK = 50;
    /** The head of a tool is in the corner of its picture, and so is the end of a broom. */
    private static final float DIAGONAL = 45;
    private static final float UNDER_THE_RIDER = 0.55F;

    static final class State extends ThrownItemRenderState {
        Apparition.Pose pose = Apparition.Pose.FLOATING;
        float yaw;
        float pitch;
        float lift;
    }

    private final ItemModelResolver models;

    ApparitionRenderer(EntityRendererProvider.Context context) {
        super(context);
        models = context.getItemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** Spirits shine a bit by themselves. */
    @Override
    protected int getBlockLightLevel(Apparition apparition, BlockPos pos) {
        return Math.max(BRIGHT, super.getBlockLightLevel(apparition, pos));
    }

    @Override
    public void extractRenderState(Apparition apparition, State state, float partialTicks) {
        super.extractRenderState(apparition, state, partialTicks);
        models.updateForNonLiving(state.item, apparition.item(), ItemDisplayContext.FIXED, apparition);
        state.pose = apparition.shownPose();
        state.yaw = apparition.getYRot(partialTicks);
        state.pitch = apparition.getXRot(partialTicks);
        state.lift = Mth.sin(state.ageInTicks * Mth.PI / 20) * 0.08F;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0, state.pose == Apparition.Pose.RIDDEN ? UNDER_THE_RIDER : state.boundingBoxHeight / 2, 0);
        switch (state.pose) {
            case FLOATING -> {
                pose.translate(0, state.lift, 0);
                pose.rotateDegrees(Axis.YP, (float) Math.toDegrees(Math.atan2(camera.pos.x - state.x, camera.pos.z - state.z)) + 180);
                pose.scale(0.8F, 0.8F, 0.8F);
            }
            case SPINNING -> {
                pose.rotateDegrees(Axis.YP, 90 - state.yaw);
                pose.rotateDegrees(Axis.ZP, state.ageInTicks * DEGREES_PER_TICK);
                pose.scale(0.9F, 0.9F, 0.9F);
            }
            case RIDDEN -> {
                pose.rotateDegrees(Axis.YP, 90 - state.yaw);
                pose.rotateDegrees(Axis.ZP, -state.pitch);
                pose.scale(1.8F, 1.8F, 1.8F);
                // Twice, crossed like grass. From behind, a single flat picture would only be a stick.
                pose.pushPose();
                pose.rotateDegrees(Axis.XP, 90);
                submitWithHandleAhead(state, pose, collector);
                pose.popPose();
            }
        }
        if (state.pose == Apparition.Pose.RIDDEN) submitWithHandleAhead(state, pose, collector);
        else submitItem(state, pose, collector);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    private static void submitWithHandleAhead(State state, PoseStack pose, SubmitNodeCollector collector) {
        pose.pushPose();
        pose.rotateDegrees(Axis.ZP, DIAGONAL);
        submitItem(state, pose, collector);
        pose.popPose();
    }

    private static void submitItem(State state, PoseStack pose, SubmitNodeCollector collector) {
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
    }
}

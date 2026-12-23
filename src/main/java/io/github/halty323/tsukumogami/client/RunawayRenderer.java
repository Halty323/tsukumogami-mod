package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.Shapes.Uv;
import io.github.halty323.tsukumogami.game.machine.copy.Runaway;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;

/** An item with two legs, in a hurry. */
final class RunawayRenderer extends EntityRenderer<Runaway, RunawayRenderer.State> {
    private static final RenderType LEG = RenderTypes.entityCutout(Tsukumogami.id("textures/entity/runaway_leg.png"));
    private static final float HIP = 0.24F;
    private static final float APART = 0.08F;
    private static final float HALF = 0.035F;
    private static final float ITEM_SIZE = 0.62F;
    private static final float STEPS_PER_TICK = 1.1F;
    /** How far a leg swings, in degrees. */
    private static final float SWING = 55;

    static final class State extends ThrownItemRenderState {
        float yaw;
    }

    private final ItemModelResolver models;

    RunawayRenderer(EntityRendererProvider.Context context) {
        super(context);
        models = context.getItemModelResolver();
        shadowRadius = 0.2F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Runaway runaway, State state, float partialTicks) {
        super.extractRenderState(runaway, state, partialTicks);
        models.updateForNonLiving(state.item, runaway.item(), ItemDisplayContext.FIXED, runaway);
        state.yaw = runaway.getYRot(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        float step = state.ageInTicks * STEPS_PER_TICK;
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, -state.yaw);
        int light = state.lightCoords;
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * APART, HIP, 0);
            pose.rotateDegrees(Axis.XP, side * SWING * Mth.sin(step));
            collector.submitCustomGeometry(pose, LEG, (at, buffer) -> leg(at, buffer, light));
            pose.popPose();
        }
        pose.popPose();
        pose.pushPose();
        pose.translate(0, HIP + ITEM_SIZE / 2 - 0.05F + 0.03F * Math.abs(Mth.sin(step)), 0);
        pose.rotateDegrees(Axis.YP, (float) Math.toDegrees(Math.atan2(camera.pos.x - state.x, camera.pos.z - state.z)) + 180);
        pose.rotateDegrees(Axis.ZP, 9 * Mth.sin(step));
        pose.scale(ITEM_SIZE, ITEM_SIZE, ITEM_SIZE);
        state.item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** Hangs down from the hip. The foot looks along z. */
    private static void leg(PoseStack.Pose at, VertexConsumer buffer, int light) {
        var up = new Vector3f(0, HIP, 0);
        var skin = new Uv(0, 0, 0.25F, 1);
        Shapes.quad(at, buffer, new Vector3f(-HALF, -HIP, HALF), new Vector3f(2 * HALF, 0, 0), up, skin, -1, light);
        Shapes.quad(at, buffer, new Vector3f(HALF, -HIP, -HALF), new Vector3f(-2 * HALF, 0, 0), up, skin, -1, light);
        Shapes.quad(at, buffer, new Vector3f(HALF, -HIP, HALF), new Vector3f(0, 0, -2 * HALF), up, skin, -1, light);
        Shapes.quad(at, buffer, new Vector3f(-HALF, -HIP, -HALF), new Vector3f(0, 0, 2 * HALF), up, skin, -1, light);
        // The sandal sticks out in front.
        var sole = new Uv(0.5F, 0.5F, 1, 1);
        float y = -HIP + 0.01F;
        Shapes.quad(at, buffer, new Vector3f(-HALF * 1.4F, y, HALF * 3.4F), new Vector3f(HALF * 2.8F, 0, 0), new Vector3f(0, 0.02F, -HALF * 4.8F), sole, -1, light);
        Shapes.quad(at, buffer, new Vector3f(-HALF * 1.4F, y, -HALF * 1.4F), new Vector3f(HALF * 2.8F, 0, 0), new Vector3f(0, 0, HALF * 4.8F), sole, -1, light);
    }
}

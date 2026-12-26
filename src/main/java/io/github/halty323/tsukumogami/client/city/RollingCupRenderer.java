package io.github.halty323.tsukumogami.client.city;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.client.Shapes;
import io.github.halty323.tsukumogami.game.kakuriyo.RollingCup;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A cup on its side. It rolls to one edge of its plate, and back again. */
public final class RollingCupRenderer implements BlockEntityRenderer<RollingCup.Rolling, RollingCupRenderer.State> {
    private static final int TICKS = 64;
    private static final float RADIUS = 2 / 16F;
    private static final float WAY = 4 / 16F;

    public static final class State extends BlockEntityRenderState {
        float away;
    }

    public RollingCupRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RollingCup.Rolling cup, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(cup, state, partialTicks, camera, breaking);
        float time = cup.getLevel() == null ? 0 : (cup.getLevel().getGameTime() % TICKS + partialTicks) / TICKS;
        state.away = WAY * Mth.sin(time * Mth.TWO_PI);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F + state.away, RADIUS, 0.5F);
        // It doesn't slide.
        pose.rotateDegrees(Axis.ZP, -state.away / RADIUS * Mth.RAD_TO_DEG);
        pose.translate(-0.5F, -0.5F, -0.5F);
        Shapes.submitPart(collector, pose, "rolling_cup", state.lightCoords);
        pose.popPose();
    }
}

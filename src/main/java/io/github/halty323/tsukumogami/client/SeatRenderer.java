package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Shows the item on a small shrine. A spirit floats, and always looks at you. */
final class SeatRenderer implements BlockEntityRenderer<SmallShrineBlockEntity, SeatRenderer.State> {
    private static final float HEIGHT = 1.05F;
    private static final float SIZE = 0.7F;

    static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        float yaw;
        float lift;
    }

    private final ItemModelResolver models;

    SeatRenderer(BlockEntityRendererProvider.Context context) {
        models = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SmallShrineBlockEntity shrine, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(shrine, state, partialTicks, camera, breaking);
        models.updateForTopItem(state.item, shrine.item(), ItemDisplayContext.FIXED, shrine.getLevel(), null, 0);
        boolean alive = SpiritItems.spiritOf(shrine.item()).isPresent() && !SpiritItems.isAsleep(shrine.item());
        if (alive && shrine.getLevel() != null) {
            var toCamera = camera.subtract(Vec3.atCenterOf(shrine.getBlockPos()));
            state.yaw = (float) Math.toDegrees(Math.atan2(toCamera.x, toCamera.z)) + 180;
            float time = shrine.getLevel().getGameTime() % 24_000 + partialTicks;
            state.lift = (float) Math.sin(time * Math.PI / 40) * 0.05F;
        } else {
            state.yaw = 0;
            state.lift = 0;
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.item.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5F, HEIGHT + state.lift, 0.5F);
        pose.rotateDegrees(Axis.YP, state.yaw);
        pose.scale(SIZE, SIZE, SIZE);
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}

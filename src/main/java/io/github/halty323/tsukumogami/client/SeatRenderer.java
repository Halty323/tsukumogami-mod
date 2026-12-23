package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.shrine.SeatBlockEntity;
import java.util.function.Supplier;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Shows the item on a small shrine or an upgrading core. A spirit floats, and always looks at you. */
class SeatRenderer<T extends SeatBlockEntity, S extends SeatRenderer.State> implements BlockEntityRenderer<T, S> {
    static final float ON_SHRINE = 1.05F;
    static final float ON_CORE = 1.3F;
    private static final float SIZE = 0.7F;

    static class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        float yaw;
        float lift;
    }

    final ItemModelResolver models;
    private final Supplier<S> newState;
    private final float height;

    /** @param height of the item's middle */
    SeatRenderer(BlockEntityRendererProvider.Context context, Supplier<S> newState, float height) {
        models = context.itemModelResolver();
        this.newState = newState;
        this.height = height;
    }

    @Override
    public S createRenderState() {
        return newState.get();
    }

    /** What floats there. */
    protected ItemStack shown(T seat) {
        return seat.item();
    }

    /** The item floats above the block, so it has to be drawn even when only that part is in view. */
    @Override
    public AABB getRenderBoundingBox(T seat) {
        return new AABB(seat.getBlockPos()).expandTowards(0, 1, 0);
    }

    @Override
    public void extractRenderState(T seat, S state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(seat, state, partialTicks, camera, breaking);
        models.updateForTopItem(state.item, shown(seat), ItemDisplayContext.FIXED, seat.getLevel(), null, 0);
        boolean alive = SpiritItems.spiritOf(seat.item()).isPresent() && !SpiritItems.isAsleep(seat.item());
        if (alive && seat.getLevel() != null) {
            var toCamera = camera.subtract(Vec3.atCenterOf(seat.getBlockPos()));
            state.yaw = (float) Math.toDegrees(Math.atan2(toCamera.x, toCamera.z)) + 180;
            float time = seat.getLevel().getGameTime() % 24_000 + partialTicks;
            state.lift = (float) Math.sin(time * Math.PI / 40) * 0.05F;
        } else {
            state.yaw = 0;
            state.lift = 0;
        }
    }

    @Override
    public void submit(S state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.item.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5F, height + state.lift, 0.5F);
        pose.rotateDegrees(Axis.YP, state.yaw);
        pose.scale(SIZE, SIZE, SIZE);
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}

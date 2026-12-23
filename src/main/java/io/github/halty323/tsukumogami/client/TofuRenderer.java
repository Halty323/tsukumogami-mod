package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.game.growth.TofuBlockEntity;
import java.util.ArrayList;
import java.util.List;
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

/** Shows the parts that rest in the tofu. They stick in it like old needles. */
final class TofuRenderer implements BlockEntityRenderer<TofuBlockEntity, TofuRenderer.State> {
    private static final float HEIGHT = 0.55F;
    private static final float SIZE = 0.35F;
    private static final float APART = 0.22F;

    static final class State extends BlockEntityRenderState {
        final List<ItemStackRenderState> items = new ArrayList<>();
    }

    private final ItemModelResolver models;

    TofuRenderer(BlockEntityRendererProvider.Context context) {
        models = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TofuBlockEntity tofu, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(tofu, state, partialTicks, camera, breaking);
        state.items.clear();
        for (var stack : tofu.items()) {
            var item = new ItemStackRenderState();
            models.updateForTopItem(item, stack, ItemDisplayContext.FIXED, tofu.getLevel(), null, 0);
            state.items.add(item);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < state.items.size(); i++) {
            pose.pushPose();
            pose.translate(0.5F + (i - 1) * APART, HEIGHT, 0.5F);
            pose.rotateDegrees(Axis.YP, 60);
            pose.scale(SIZE, SIZE, SIZE);
            state.items.get(i).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}

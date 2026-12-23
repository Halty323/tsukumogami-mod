package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

/**
 * Draws over the finished picture of the world. Minecraft can do that by itself, with Gizmo.setAlwaysOnTop. But a shader
 * pack paints over those when it finishes the picture, so ours come after that.
 */
final class OnTopDrawing {
    private static final double FARTHEST = 0;

    /** Our own depth, so that what's drawn here is only hidden by itself. */
    private static @Nullable RenderTarget depth;

    private OnTopDrawing() {}

    /**
     * No block hides it.
     *
     * @param content what to draw. It's empty afterwards.
     */
    static void draw(RenderLevelStageEvent.AfterLevel event, String name, SubmitNodeStorage content) {
        var picture = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        if (depth == null) {
            depth = new TextureTarget("On top", picture.width, picture.height, null, GpuFormat.D32_FLOAT);
        } else if (depth.width != picture.width || depth.height != picture.height) {
            depth.resize(picture.width, picture.height);
        }
        draw(event, name, content, picture, depth.getDepthTextureView(), OptionalDouble.of(FARTHEST));
    }

    /**
     * Blocks in front of it hide it.
     *
     * @param content what to draw. It's empty afterwards.
     */
    static void drawBehindBlocks(RenderLevelStageEvent.AfterLevel event, String name, SubmitNodeStorage content) {
        var picture = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        draw(event, name, content, picture, picture.getDepthTextureView(), OptionalDouble.empty());
    }

    private static void draw(RenderLevelStageEvent.AfterLevel event, String name, SubmitNodeStorage content, RenderTarget picture,
                             GpuTextureView depthView, OptionalDouble clearDepth) {
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix().mul(event.getModelViewMatrix());
        try (var frame = Minecraft.getInstance().gameRenderer.featureRenderDispatcher().prepareFrame(content);
             var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> name,
                     RenderPassLayouts.COLOR_DEPTH, picture.getColorTextureView(), Optional.empty(), depthView, clearDepth)) {
            RenderSystem.bindDefaultUniforms(pass);
            FeatureRenderDispatcher.renderAllFeatures(pass, frame);
        } finally {
            modelView.popMatrix();
        }
    }
}

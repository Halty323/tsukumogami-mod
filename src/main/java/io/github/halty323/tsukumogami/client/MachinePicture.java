package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.upgrade.Machines;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import io.github.halty323.tsukumogami.game.upgrade.UpgradingCore;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import org.jspecify.annotations.Nullable;

/** Draws a machine on the screen, turned as far as you like. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
public final class MachinePicture extends PictureInPictureRenderer<MachinePicture.State> {
    /** Machines are 5 wide, 5 deep and up to 4 high, so this many blocks fit side by side, however they are turned. */
    private static final float WIDEST = 7.2F;
    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
    private static final int UPSIDE_DOWN = 180;

    /**
     * @param yaw   0 shows the front
     * @param pitch how far it's seen from above
     * @param scale the size of one block
     */
    record State(Map<BlockPos, BlockState> machine, float yaw, float pitch, float scale, int x0, int y0, int x1, int y1,
                 @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds) implements PictureInPictureRenderState {}

    @SubscribeEvent
    static void register(RegisterPictureInPictureRenderersEvent event) {
        event.register(State.class, MachinePicture::new);
    }

    /** The finished machine with its core at 0 0 0. Its front faces north. */
    public static Map<BlockPos, BlockState> machineOf(UUID spirit) {
        var blocks = new LinkedHashMap<>(Machines.around(BlockPos.ZERO, Direction.NORTH, spirit));
        blocks.put(BlockPos.ZERO, UpgradeItems.UPGRADING_CORE.get().defaultBlockState().setValue(UpgradingCore.LIT, true));
        return blocks;
    }

    /** @param zoom 1 fills the width */
    public static void draw(GuiGraphicsExtractor graphics, Map<BlockPos, BlockState> machine, float yaw, float pitch, float zoom,
                     ScreenRectangle where) {
        var cut = graphics.peekScissorStack();
        graphics.submitPictureInPictureRenderState(new State(machine, yaw, pitch, where.width() / WIDEST * zoom,
                where.left(), where.top(), where.right(), where.bottom(), cut,
                PictureInPictureRenderState.getBounds(where.left(), where.top(), where.right(), where.bottom(), cut)));
    }

    @Override
    public Class<State> getRenderStateClass() {
        return State.class;
    }

    @Override
    protected void renderToTexture(State picture, PoseStack pose, SubmitNodeCollector collector) {
        var minecraft = Minecraft.getInstance();
        minecraft.gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);
        var models = new BlockModelResolver(minecraft.getModelManager());
        // On the screen, down is the positive direction.
        pose.rotateDegrees(Axis.ZP, UPSIDE_DOWN);
        pose.rotateDegrees(Axis.XN, picture.pitch());
        pose.rotateDegrees(Axis.YP, picture.yaw());
        float middle = (picture.machine().keySet().stream().mapToInt(BlockPos::getY).max().orElse(0) + 1) / 2F;
        picture.machine().forEach((pos, state) -> {
            pose.pushPose();
            pose.translate(pos.getX() - 0.5F, pos.getY() - middle, pos.getZ() - 0.5F);
            var model = new BlockModelRenderState();
            models.update(model, state, CONTEXT);
            model.submitMultiLayer(pose, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        });
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2F;
    }

    @Override
    protected String getTextureLabel() {
        return "machine";
    }
}

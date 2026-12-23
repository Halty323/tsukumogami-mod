package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import io.github.halty323.tsukumogami.game.upgrade.UpgradingCore;
import io.github.halty323.tsukumogami.game.upgrade.UpgradingCoreBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The gear on an upgrading core, and the clockwork on its sides. It turns while the machine is complete. While an upgrade is installed
 * it turns much faster, and the upgrade circles the gear until it's inside.
 */
final class CoreRenderer extends SeatRenderer<UpgradingCoreBlockEntity, CoreRenderer.State> {
    private static final float DEGREES_PER_TICK = 1.8F;
    private static final int FULL_TURN = 360;
    private static final float MIDDLE = 7 / 16F;
    /** Whole turns, so the wheels don't jump when the work is done. */
    private static final int WHEEL_TURNS = 4;
    private static final int UPGRADE_TURNS = 3;
    private static final float UPGRADE_DISTANCE = 0.9F;
    private static final float UPGRADE_SIZE = 0.45F;

    static final class State extends SeatRenderer.State {
        final ItemStackRenderState wheel = new ItemStackRenderState();
        final ItemStackRenderState upgrade = new ItemStackRenderState();
        float facing;
        float turn;
        float installed;
    }

    CoreRenderer(BlockEntityRendererProvider.Context context) {
        super(context, State::new, ON_CORE);
    }

    @Override
    public AABB getRenderBoundingBox(UpgradingCoreBlockEntity core) {
        return super.getRenderBoundingBox(core).inflate(UPGRADE_DISTANCE);
    }

    @Override
    public void extractRenderState(UpgradingCoreBlockEntity core, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(core, state, partialTicks, camera, breaking);
        models.updateForTopItem(state.wheel, new ItemStack(UpgradeItems.WOODEN_GEAR.get()), ItemDisplayContext.FIXED, core.getLevel(), null, 0);
        models.updateForTopItem(state.upgrade, core.upgrade(), ItemDisplayContext.FIXED, core.getLevel(), null, 0);
        state.installed = core.upgrade().isEmpty() ? 0 : Mth.smoothstep(core.progress(partialTicks));
        state.facing = -core.getBlockState().getValue(UpgradingCore.FACING).toYRot();
        state.turn = core.getBlockState().getValue(UpgradingCore.LIT) && core.getLevel() != null
                ? (core.getLevel().getGameTime() % FULL_TURN + partialTicks) * DEGREES_PER_TICK + state.installed * WHEEL_TURNS * FULL_TURN : 0;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        for (int side = -1; side <= 1; side += 2) {
            submitWheel(state, pose, collector, side, -0.1F * side, 0, 0.5F, 0.72F, state.turn);
            submitWheel(state, pose, collector, side, 0.3F * side, 0.2F, 0.54F, 0.36F, 22.5F - 2 * state.turn);
        }
        if (!state.upgrade.isEmpty()) submitUpgrade(state, pose, collector);
    }

    /** It comes closer in a spiral and gets smaller at the end. */
    private static void submitUpgrade(State state, PoseStack pose, SubmitNodeCollector collector) {
        float left = 1 - state.installed;
        float size = UPGRADE_SIZE * Math.min(1, 0.3F + 2 * left);
        pose.pushPose();
        pose.translate(0.5F, ON_CORE + 0.3F * left, 0.5F);
        pose.rotateDegrees(Axis.YP, state.installed * UPGRADE_TURNS * FULL_TURN);
        pose.translate(0, 0, UPGRADE_DISTANCE * left);
        pose.scale(size, size, size);
        state.upgrade.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** @param side 1 for the right side, -1 for the left one */
    private static void submitWheel(State state, PoseStack pose, SubmitNodeCollector collector, int side,
                                    float x, float y, float out, float size, float turn) {
        pose.pushPose();
        pose.translate(0.5F, MIDDLE, 0.5F);
        pose.rotateDegrees(Axis.YP, state.facing + 90 * side);
        pose.translate(x, y, out);
        pose.rotateDegrees(Axis.ZP, turn * side);
        pose.scale(size, size, 1);
        state.wheel.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}

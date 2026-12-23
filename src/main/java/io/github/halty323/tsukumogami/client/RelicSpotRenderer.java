package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.SpiritItem;
import io.github.halty323.tsukumogami.game.ruin.RelicSpot;
import io.github.halty323.tsukumogami.game.ruin.RelicSpotBlockEntity;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Shows the relic that waits in a ruin. It keeps its eyes shut, unless it thinks that nobody looks. */
final class RelicSpotRenderer implements BlockEntityRenderer<RelicSpotBlockEntity, RelicSpotRenderer.State> {
    /** Old things are drawn from corner to corner, and stand on their lower end. */
    private static final float DIAGONAL = 45;
    /** Flat things lie a bit above the floor, so they don't flicker. */
    private static final float ON_FLOOR = 0.04F;
    private static final float SWEEPS_ASIDE = 0.35F;
    private static final BlockState CANDLE = Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true);

    static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        SpiritKind kind = SpiritKind.LANTERN;
        float yaw;
        /** Only for brooms, see {@link io.github.halty323.tsukumogami.core.Sweeping}. */
        float up;
        float stroke;
        float flicker;
    }

    private final ItemModelResolver models;

    RelicSpotRenderer(BlockEntityRendererProvider.Context context) {
        models = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public AABB getRenderBoundingBox(RelicSpotBlockEntity spot) {
        return new AABB(spot.getBlockPos()).inflate(0.5);
    }

    @Override
    public void extractRenderState(RelicSpotBlockEntity spot, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(spot, state, partialTicks, camera, breaking);
        state.item.clear();
        if (!(spot.relic().getItem() instanceof SpiritItem relic)) return;
        var block = spot.getBlockState();
        state.kind = relic.kind();
        state.yaw = 180 - block.getValue(RelicSpot.FACING).toYRot();
        state.up = spot.sweeping().up(partialTicks);
        state.stroke = spot.sweeping().stroke(partialTicks);
        long time = spot.getLevel() == null ? 0 : spot.getLevel().getGameTime();
        state.flicker = 0.75F + 0.12F * (float) Math.sin((time + partialTicks) * 0.7) + 0.08F * (float) Math.sin((time + partialTicks) * 1.9);
        boolean awake = block.getValue(RelicSpot.LIT) || state.up > 0;
        models.updateForTopItem(state.item, awake ? spot.relic() : spot.sleepingRelic(), ItemDisplayContext.FIXED, spot.getLevel(), null, 0);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.item.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.rotateDegrees(Axis.YP, state.yaw);
        switch (state.kind) {
            case BROOM -> placeBroom(state, pose);
            case SANDALS -> layDown(pose, 0.75F);
            case LUTE -> lean(pose, 0.95F, DIAGONAL, 14);
            case UMBRELLA -> lean(pose, 0.95F, DIAGONAL, 6);
            case MIRROR -> lean(pose, 0.8F, 0, 12);
            case LANTERN, BOOK -> lean(pose, 0.8F, 0, 0);
        }
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        if (state.kind == SpiritKind.MIRROR) burn(state, pose, collector);
        pose.popPose();
    }

    private static void placeBroom(State state, PoseStack pose) {
        float up = state.up * state.up * (3 - 2 * state.up);
        pose.translate(state.stroke * SWEEPS_ASIDE * up, ON_FLOOR, 0);
        pose.rotateDegrees(Axis.ZP, -state.stroke * 16 * up);
        pose.rotateDegrees(Axis.XP, 90 * (1 - up));
        pose.translate(0, 0.62F * up, 0);
        pose.rotateDegrees(Axis.ZP, DIAGONAL);
    }

    private static void layDown(PoseStack pose, float size) {
        pose.translate(0, ON_FLOOR, 0);
        pose.rotateDegrees(Axis.XP, 90);
        pose.scale(size, size, size);
    }

    /** @param turn how far the picture is turned, so that its handle points up */
    private static void lean(PoseStack pose, float size, float turn, float back) {
        pose.rotateDegrees(Axis.XP, back);
        pose.translate(0, size * (turn == 0 ? 0.5F : 0.62F), 0);
        pose.rotateDegrees(Axis.ZP, turn);
        pose.scale(size, size, size);
    }

    /** A candle that is only in the mirror, not in the room. */
    private static void burn(State state, PoseStack pose, SubmitNodeCollector collector) {
        pose.pushPose();
        pose.scale(0.45F, 0.45F, 0.12F);
        pose.translate(-0.5F, -0.35F, -0.9F);
        GhostBlock.submit(collector, pose, CANDLE, state.flicker);
        pose.popPose();
    }
}

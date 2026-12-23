package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.client.Shapes.Uv;
import io.github.halty323.tsukumogami.game.machine.BookMachineBlock;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.MortarBlockEntity;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The long beam of the pounder. Water fills the trough and pulls it down slowly, runs out of it, and then the hammer at the other end
 * falls into the mortar.
 */
final class PounderRenderer implements BlockEntityRenderer<MortarBlockEntity, PounderRenderer.State> {
    /** How far the beam tips. */
    private static final float MOST_DEGREES = 21;
    /** The trough is full after this share of the time between two blows, and empty after this one. */
    private static final float FULL_AT = 0.68F;
    private static final float EMPTY_AT = 0.84F;
    /** The beam turns around the posts, 2 blocks behind the mortar. */
    private static final float PIVOT_Y = 1.5F;
    private static final float PIVOT_Z = 2.5F;
    private static final int TROUGH_Z = 4;
    private static final int WATER = 0x3F76E4;

    static final class State extends BlockEntityRenderState {
        boolean assembled;
        float facing;
        float swing;
        int beamLight;
        int waterColor;
    }

    private final SpriteGetter sprites;

    PounderRenderer(BlockEntityRendererProvider.Context context) {
        sprites = context.sprites();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public AABB getRenderBoundingBox(MortarBlockEntity mortar) {
        return new AABB(mortar.getBlockPos()).inflate(5, 0, 5).expandTowards(0, 3, 0);
    }

    @Override
    public void extractRenderState(MortarBlockEntity mortar, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(mortar, state, partialTicks, camera, breaking);
        state.assembled = mortar.isAssembled();
        if (!state.assembled) return;
        var facing = mortar.getBlockState().getValue(BookMachineBlock.FACING);
        state.facing = 180 - facing.toYRot();
        state.swing = mortar.swing(partialTicks);
        var middle = mortar.getBlockPos().relative(facing.getOpposite(), 2).above();
        state.beamLight = LightCoordsUtil.getLightCoords(mortar.getLevel(), middle);
        state.waterColor = mortar.getLevel() instanceof BlockAndTintGetter level ? BiomeColors.getAverageWaterColor(level, middle) : WATER;
    }

    /** From 0, while the hammer rests in the mortar, to 1. */
    private static float tipped(float swing) {
        if (swing < FULL_AT) {
            // The more water, the faster.
            float share = swing / FULL_AT;
            return share * share * (3 - 2 * share);
        }
        if (swing < EMPTY_AT) return 1;
        float fallen = (swing - EMPTY_AT) / (1 - EMPTY_AT);
        return 1 - fallen * fallen;
    }

    private static float water(float swing) {
        return swing < FULL_AT ? swing / FULL_AT : Math.max(0, 1 - (swing - FULL_AT) / (EMPTY_AT - FULL_AT));
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.assembled) return;
        float swing = Math.clamp(state.swing, 0, 1);
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.rotateDegrees(Axis.YP, state.facing);
        pose.translate(-0.5F, PIVOT_Y, PIVOT_Z - 0.5F);
        pose.rotateDegrees(Axis.XP, MOST_DEGREES * tipped(swing));
        pose.translate(0, 1 - PIVOT_Y, -PIVOT_Z);

        Shapes.submitPart(collector, pose, "pounder_hammer", state.beamLight);
        var beam = MachineItems.POUNDER_BEAM.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (int z = 1; z < TROUGH_Z; z++) {
            pose.pushPose();
            pose.translate(0, 0, z);
            Shapes.submitBlock(collector, pose, beam, state.beamLight);
            pose.popPose();
        }
        pose.translate(0, 0, TROUGH_Z);
        Shapes.submitBlock(collector, pose, MachineItems.POUNDER_TROUGH.get().defaultBlockState(), state.beamLight);
        float water = water(swing);
        if (water > 0.02F) {
            var uv = Uv.of(Shapes.blockSprite(sprites, "water_still"));
            float y = (5.5F + 5 * water) / 16;
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS), (at, buffer) ->
                    Shapes.quad(at, buffer, new Vector3f(2 / 16F, y, 14 / 16F), new Vector3f(12 / 16F, 0, 0), new Vector3f(0, 0, -12 / 16F),
                            uv, ARGB.color(200, state.waterColor), state.beamLight));
        }
        pose.popPose();
    }
}

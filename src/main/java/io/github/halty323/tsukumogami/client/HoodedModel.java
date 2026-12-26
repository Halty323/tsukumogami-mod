package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Somebody in dark robes and a black hood, with nothing in it. They walk, look around and use their hands like every other two-legged creature.
 * {@code tools/textures/draw_kakuriyo.py} draws them.
 */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
public final class HoodedModel extends HumanoidModel<HoodedModel.State> {
    public static final class State extends HumanoidRenderState {
        /** On their knees, on the floor, from 0 to 1. */
        public float sits;
    }

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Tsukumogami.id("hooded"), "main");
    public static final Identifier TEXTURE = Tsukumogami.id("textures/entity/hooded.png");
    private static final int SIZE = 64;
    private static final float HIPS = 12;
    private static final float ROBE = 12;
    /** How much of the robe is still upright on somebody who sits on their heels. */
    private static final float SITTING = 0.42F;

    private final ModelPart robe;

    public HoodedModel(ModelPart root) {
        super(root);
        robe = root.getChild("robe");
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, HoodedModel::create);
    }

    private static LayerDefinition create() {
        var mesh = createMesh(CubeDeformation.NONE, 0);
        var root = mesh.getRoot();
        var head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8), PartPose.ZERO);
        head.addOrReplaceChild("hat", CubeListBuilder.create().texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0.8F)), PartPose.ZERO);
        var body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(0.2F)), PartPose.ZERO);
        body.addOrReplaceChild("mantle", CubeListBuilder.create().texOffs(0, 32).addBox(-5, -0.6F, -3, 10, 5, 6, new CubeDeformation(0.25F)), PartPose.ZERO);
        for (boolean isLeft : new boolean[] {false, true}) {
            float x = isLeft ? -1 : -3;
            var arm = root.addOrReplaceChild(isLeft ? "left_arm" : "right_arm",
                    CubeListBuilder.create().texOffs(40, 16).mirror(isLeft).addBox(x, -2, -2, 4, 12, 4), PartPose.offset(isLeft ? 5 : -5, 2, 0));
            arm.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(32, 32).mirror(isLeft).addBox(x, 3, -2.5F, 4, 7, 7, new CubeDeformation(0.3F)), PartPose.ZERO);
            root.addOrReplaceChild(isLeft ? "left_leg" : "right_leg", CubeListBuilder.create(), PartPose.offset(isLeft ? 1.9F : -1.9F, HIPS, 0));
        }
        root.addOrReplaceChild("robe", CubeListBuilder.create().texOffs(0, 46).addBox(-4.5F, 0, -3, 9, 12, 6, new CubeDeformation(0.1F)), PartPose.offset(0, HIPS, 0));
        return LayerDefinition.create(mesh, SIZE, SIZE);
    }

    @Override
    public void setupAnim(State state) {
        super.setupAnim(state);
        // Nobody sees their feet, only that something moves under the robe.
        robe.xRot = 0.12F * rightLeg.xRot;
        robe.zRot = 0.03F * Mth.sin(state.walkAnimationPos * 0.6662F) * state.walkAnimationSpeed;
        if (state.sits > 0) sit(state.sits);
    }

    private void sit(float part) {
        float down = ROBE * (1 - SITTING) * part;
        for (var each : new ModelPart[] {head, body, rightArm, leftArm, robe}) each.y += down;
        robe.yScale = 1 - (1 - SITTING) * part;
        robe.zScale = 1 + 0.9F * part;
        robe.z += 1.5F * part;
        // The hands lie on the knees.
        rightArm.xRot = Mth.lerp(part, rightArm.xRot, -0.75F);
        leftArm.xRot = Mth.lerp(part, leftArm.xRot, -0.75F);
        rightArm.yRot = Mth.lerp(part, rightArm.yRot, -0.35F);
        leftArm.yRot = Mth.lerp(part, leftArm.yRot, 0.35F);
    }
}

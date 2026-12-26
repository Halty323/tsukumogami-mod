package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** A player whose body can be a little wrong. Its armor uses this model too, so it fits. */
final class ReflectionModel extends PlayerModel {
    private static final float ARM_PIXELS = 10;
    private static final float HIPS = 12;

    /** Everything that a player's body can't do. Angles are in radians. */
    static class Body extends AvatarRenderState {
        /** 1 is as long as a player's. */
        float armLength = 1;
        float legLength = 1;
        float headSize = 1;
        float width = 1;
        /** The head falls to one side. */
        float headRoll;
        /** The arm with the weapon is this far up, from 0 to 1. */
        float raised;
        /** Both arms are in front of the chest. */
        float guards;
        /** Both arms reach out to the front, or up when it lies down. */
        float reaches;
        /** The legs are pulled up, and the back is bent. */
        float kneels;
        /** Only the arms are there. */
        boolean isOnlyArms;
        /** A bow, deeper than anybody bows. */
        float bows;

        /** Whether something else draws the head. A model can't open one. */
        boolean isHeadless() {
            return false;
        }

        void beLikeAPlayer() {
            armLength = 1;
            legLength = 1;
            headSize = 1;
            width = 1;
            headRoll = 0;
            raised = 0;
            guards = 0;
            reaches = 0;
            kneels = 0;
            bows = 0;
            isOnlyArms = false;
        }
    }

    private final boolean isArmor;

    ReflectionModel(ModelPart root, boolean slim, boolean isArmor) {
        super(root, slim);
        this.isArmor = isArmor;
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        super.setupAnim(state);
        if (!(state instanceof Body body)) return;
        head.visible = !body.isOnlyArms;
        head.skipDraw = hat.skipDraw = body.isHeadless() && !isArmor;
        this.body.visible = !body.isOnlyArms;
        rightLeg.visible = !body.isOnlyArms;
        leftLeg.visible = !body.isOnlyArms;
        proportions(body);
        head.zRot += body.headRoll;
        if (body.raised > 0) raise(getArm(body.mainArm), body.mainArm == HumanoidArm.RIGHT ? 1 : -1, body.raised);
        if (body.guards > 0) {
            guard(rightArm, 1, body.guards);
            guard(leftArm, -1, body.guards);
        }
        if (body.reaches > 0) {
            reach(rightArm, 1, body);
            reach(leftArm, -1, body);
        }
        if (body.kneels > 0) kneel(body.kneels);
        if (body.bows > 0) bow(body.bows);
    }

    private void proportions(Body body) {
        rightArm.yScale = body.armLength;
        leftArm.yScale = body.armLength;
        rightLeg.yScale = body.legLength;
        leftLeg.yScale = body.legLength;
        head.xScale = head.yScale = head.zScale = body.headSize;
        this.body.xScale = body.width;
        this.body.zScale = body.width;
        // Everything above short legs is closer to the ground.
        float down = HIPS * (1 - body.legLength);
        for (var part : new ModelPart[] {head, this.body, rightArm, leftArm, rightLeg, leftLeg}) part.y += down;
        rightArm.x -= 4 * (body.width - 1);
        leftArm.x += 4 * (body.width - 1);
    }

    private static void raise(ModelPart arm, int side, float part) {
        arm.xRot = Mth.lerp(part, arm.xRot, -2.75F);
        arm.yRot = Mth.lerp(part, arm.yRot, 0);
        arm.zRot = Mth.lerp(part, arm.zRot, -0.3F * side);
    }

    private static void guard(ModelPart arm, int side, float part) {
        arm.xRot = Mth.lerp(part, arm.xRot, -1.35F);
        arm.yRot = Mth.lerp(part, arm.yRot, -0.75F * side);
        arm.zRot = Mth.lerp(part, arm.zRot, 0);
    }

    private static void reach(ModelPart arm, int side, Body body) {
        float shaking = 0.05F * Mth.sin(body.ageInTicks * 0.9F + side);
        arm.xRot = Mth.lerp(body.reaches, arm.xRot, -Mth.HALF_PI + shaking);
        arm.yRot = Mth.lerp(body.reaches, arm.yRot, 0.06F * side);
        arm.zRot = Mth.lerp(body.reaches, arm.zRot, 0);
    }

    private void kneel(float part) {
        rightLeg.xRot = Mth.lerp(part, rightLeg.xRot, -1.3F);
        leftLeg.xRot = Mth.lerp(part, leftLeg.xRot, 0.9F);
        lean(0.8F * part);
        for (var each : new ModelPart[] {head, body, rightArm, leftArm}) each.y += 3 * part;
    }

    private void bow(float part) {
        lean(1.35F * part);
        head.xRot += 0.5F * part;
    }

    /** Bends everything above the hips forwards. */
    private void lean(float angle) {
        for (var part : new ModelPart[] {head, body, rightArm, leftArm}) {
            float height = HIPS - part.y;
            part.y = HIPS - height * Mth.cos(angle);
            part.z -= height * Mth.sin(angle);
        }
        body.xRot += angle;
        head.xRot += angle * 0.4F;
    }

    /** What it holds stays in its hand, and doesn't get longer with the arm. */
    @Override
    public void translateToHand(AvatarRenderState state, HumanoidArm arm, PoseStack pose) {
        var part = getArm(arm);
        float length = part.yScale;
        part.yScale = 1;
        super.translateToHand(state, arm, pose);
        part.yScale = length;
        pose.translate(0, ARM_PIXELS * (length - 1) / 16, 0);
    }
}

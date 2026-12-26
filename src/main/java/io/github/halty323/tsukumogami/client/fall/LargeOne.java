package io.github.halty323.tsukumogami.client.fall;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.fall.FallScene;
import io.github.halty323.tsukumogami.core.fall.FallTimeline;
import java.util.random.RandomGenerator;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Something falls next to the player. It's only a little less black than the dark, and dust passes behind it, so its shape can be guessed. It never
 * does anything.
 */
final class LargeOne {
    private static final Identifier BODY = Tsukumogami.id("textures/entity/giant.png");
    private static final Identifier HAND = Tsukumogami.id("textures/entity/giant_hand.png");
    private static final float BODY_AWAY = 20;
    private static final float BODY_WIDTH = 24;
    private static final float HAND_AWAY = 11;
    private static final float HAND_WIDTH = 6.5F;
    private static final float HAND_HEIGHT = 12;
    /** In degrees beside where the player looks. */
    private static final float BESIDE = 30;
    private static final float HAND_CLOSER = 17;
    private static final int ROWS = 18;
    private static final int DUST = 110;

    private final FallTimeline fall;
    private final FallScene scene;
    private boolean isThere;
    private float side;
    private float angle;

    LargeOne(FallTimeline fall, FallScene scene) {
        this.fall = fall;
        this.scene = scene;
    }

    void tick(int tick, float yaw) {
        if (isThere || scene.giant(tick) <= 0) return;
        isThere = true;
        side = RandomGenerator.getDefault().nextBoolean() ? 1 : -1;
        angle = yaw + side * BESIDE;
    }

    /** Somewhere in the middle of it, from the player's feet. */
    Vec3 where(float away) {
        return new Vec3(-Mth.sin(angle * Mth.DEG_TO_RAD) * away, 3, Mth.cos(angle * Mth.DEG_TO_RAD) * away);
    }

    void draw(SubmitNodeCollector collector, PoseStack pose, float tick) {
        float strength = scene.giant(tick);
        if (!isThere || strength <= 0) return;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(BODY),
                (at, buffer) -> cloth(at, buffer, angle, BODY_AWAY, BODY_WIDTH, FallScene.GIANT_HEIGHT, scene.robeHeight(tick), tick, strength));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(HAND),
                (at, buffer) -> cloth(at, buffer, angle - side * HAND_CLOSER, HAND_AWAY, HAND_WIDTH, HAND_HEIGHT, scene.handHeight(tick), tick, 0.9F * strength));
        collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (at, buffer) -> dust(at, buffer, tick, strength));
    }

    /** It flutters slowly, more at its lower end. */
    private void cloth(PoseStack.Pose at, VertexConsumer buffer, float angle, float away, float width, float height, float bottom, float tick, float strength) {
        float sin = Mth.sin(angle * Mth.DEG_TO_RAD);
        float cos = Mth.cos(angle * Mth.DEG_TO_RAD);
        int color = ARGB.gray(strength);
        for (int row = 0; row < ROWS; row++) {
            for (int end = 0; end < 4; end++) {
                float up = (row + (end == 0 || end == 3 ? 0 : 1)) / (float) ROWS;
                float right = end < 2 ? 0 : 1;
                float wave = 0.045F * width * (1 - up) * Mth.sin(tick * 0.16F + up * 9 + right * 0.7F);
                // From the side it looks the other way.
                float across = (right - 0.5F) * width + wave;
                float x = -sin * away - cos * across;
                float z = cos * away - sin * across;
                buffer.addVertex(at, x, bottom + up * height, z).setColor(color).setUv(side > 0 ? right : 1 - right, 1 - up).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(at, 0, 1, 0);
            }
        }
    }

    /** Some of it is in front of it, and some behind it. */
    private void dust(PoseStack.Pose at, VertexConsumer buffer, float tick, float strength) {
        float deep = fall.depth(tick);
        for (int i = 0; i < DUST; i++) {
            float luck = Mth.frac(i * 0.618034F);
            float other = Mth.frac(i * 0.754878F);
            float away = 3 + 27 * other;
            float y = (Mth.frac(i * 0.569841F) * 56 + deep) % 56 - 26;
            int color = ARGB.color((int) (52 * strength), 0x8C94A8);
            FallWalls.streak(at, buffer, Mth.TWO_PI * luck, away, y, 0.5F + 0.05F * away, 0.004F + 0.0011F * away, color);
        }
    }
}

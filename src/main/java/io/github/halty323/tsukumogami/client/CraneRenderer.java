package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.Shapes.Uv;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Folded paper birds with something in their claws. How they fly also shows the quirk of the spirit that has folded them. */
final class CraneRenderer {
    private static final RenderType PAPER = RenderTypes.entityCutout(Tsukumogami.id("textures/entity/paper_crane.png"));
    private static final RenderType LIGHT = RenderTypes.entityCutout(Tsukumogami.id("textures/entity/crane_light.png"));
    private static final Uv SHEET = new Uv(0, 0, 0.5F, 1);
    private static final Uv NEWSPAPER = new Uv(0.5F, 0, 1, 1);
    /** Paper comes in many colors, but all of them are pale. */
    private static final int[] COLORS = {0xFFFFFFFF, 0xFFFFD8D4, 0xFFD6E8FF, 0xFFFFF0C4, 0xFFDDF4D4, 0xFFEADCFF, 0xFFFFE2C8, 0xFFD2F4F0};
    private static final float SIZE = 0.85F;
    private static final float ITEM_SIZE = 0.62F;
    private static final float CHICKEN_SIZE = 0.55F;
    private static final float HALF_SPAN = 0.27F;

    /** One bird, as it looks right now. Places are seen from the stand. */
    private static final class Bird {
        Vec3 at = Vec3.ZERO;
        float yaw;
        float pitch;
        float roll;
        float wings;
        float size;
        int color;
        int light;
        boolean hasHat;
        boolean hasLight;
        final ItemStackRenderState item = new ItemStackRenderState();
        @Nullable EntityRenderState chicken;
    }

    static final class State {
        private final List<Bird> birds = new ArrayList<>();
    }

    private final ItemModelResolver models;
    private final EntityRenderDispatcher entities;
    /** It isn't in the world, it only poses for the picture. */
    private @Nullable Chicken chicken;

    CraneRenderer(BlockEntityRendererProvider.Context context) {
        models = context.itemModelResolver();
        entities = context.entityRenderer();
    }

    void extract(YorishiroBlockEntity stand, State state, float partialTicks) {
        state.birds.clear();
        var level = stand.getLevel();
        if (level == null) return;
        var quirk = SpiritItems.spiritOf(stand.item()).map(Spirit::quirk).orElse(null);
        float now = level.getGameTime() + partialTicks;
        var pos = stand.getBlockPos();
        for (var actor : CraneShows.of(pos, now)) state.birds.add(bird(level, pos, actor.crane(), actor.shown(), quirk, partialTicks));
        if (CraneShows.needsTheCranes(pos)) return;
        for (var crane : CraneFlights.of(pos)) {
            crane.shown(now, quirk).forEach(shown -> state.birds.add(bird(level, pos, crane.number(), shown, quirk, partialTicks)));
        }
    }

    private Bird bird(Level level, BlockPos stand, int number, CraneFlights.Shown shown, @Nullable Quirk quirk, float partialTicks) {
        var bird = new Bird();
        bird.at = shown.at().subtract(Vec3.atLowerCornerOf(stand));
        bird.yaw = shown.yaw();
        bird.pitch = shown.pitch();
        bird.wings = shown.wings();
        bird.size = shown.size();
        bird.color = COLORS[Math.floorMod(number + stand.hashCode(), COLORS.length)];
        var pos = BlockPos.containing(shown.at());
        bird.light = lightAt(level, pos);
        boolean isNight = level.isDarkOutside();
        bird.hasHat = quirk == Quirk.HATES_RAIN && level.isRaining();
        bird.hasLight = quirk == Quirk.AFRAID_OF_THE_DARK && isNight;
        bird.roll = quirk == Quirk.SLEEPWALKS && isNight && shown.isFlying() ? 180 : shown.roll();
        if (!shown.item().isEmpty()) models.updateForTopItem(bird.item, shown.item(), ItemDisplayContext.GROUND, level, null, 0);
        if (quirk == Quirk.LOVES_CHICKENS && shown.isChicken()) bird.chicken = chicken(level, bird, partialTicks);
        return bird;
    }

    private @Nullable EntityRenderState chicken(Level level, Bird bird, float partialTicks) {
        if (chicken == null || chicken.level() != level) {
            chicken = EntityTypes.CHICKEN.create(level, EntitySpawnReason.LOAD);
            // Only entities in the world get a number by themselves, and nothing can be drawn without one.
            if (chicken != null) chicken.setId(-1);
        }
        if (chicken == null) return null;
        var state = entities.extractEntity(chicken, partialTicks);
        state.lightCoords = bird.light;
        state.shadowPieces.clear();
        if (state instanceof ChickenRenderState bold) {
            bold.flap = level.getGameTime() % 1_000 + partialTicks;
            bold.flapSpeed = 1;
            bold.bodyRot = 180;
        }
        return state;
    }

    // Drawing

    void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (var bird : state.birds) {
            pose.pushPose();
            pose.translate(bird.at.x, bird.at.y, bird.at.z);
            pose.rotateDegrees(Axis.YP, bird.yaw);
            if (!bird.item.isEmpty()) {
                pose.pushPose();
                pose.translate(0, -0.42F, 0);
                pose.scale(ITEM_SIZE, ITEM_SIZE, ITEM_SIZE);
                bird.item.submit(pose, collector, bird.light, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            pose.rotateDegrees(Axis.XP, bird.pitch);
            pose.rotateDegrees(Axis.ZP, bird.roll);
            if (bird.chicken != null) {
                pose.translate(0, -0.25F, 0);
                pose.scale(CHICKEN_SIZE, CHICKEN_SIZE, CHICKEN_SIZE);
                entities.submit(bird.chicken, camera, 0, 0, 0, pose, collector);
            } else {
                float size = SIZE * bird.size;
                pose.scale(size, size, size);
                collector.submitCustomGeometry(pose, PAPER, (at, buffer) -> paper(at, buffer, bird));
                if (bird.hasLight) collector.submitCustomGeometry(pose, LIGHT, CraneRenderer::light);
            }
            pose.popPose();
        }
    }

    /** It looks along z. */
    private static void paper(PoseStack.Pose pose, VertexConsumer buffer, Bird bird) {
        for (int side = -1; side <= 1; side += 2) {
            float x = side * 0.05F;
            // The body, the neck with the head, and the tail.
            face(pose, buffer, bird, v(0, -0.12F, 0), v(0, 0, 0.17F), v(x, 0.06F, 0.02F), v(0, 0, -0.17F));
            face(pose, buffer, bird, v(0, -0.05F, 0.1F), v(0, 0.27F, 0.36F), v(0, 0.24F, 0.31F), v(x, 0.03F, 0.04F));
            face(pose, buffer, bird, v(x / 2, 0.21F, 0.32F), v(0, 0.14F, 0.5F), v(0, 0.27F, 0.36F), v(0, 0.27F, 0.34F));
            face(pose, buffer, bird, v(0, -0.05F, -0.1F), v(x, 0.03F, -0.04F), v(0, 0.3F, -0.42F), v(0, 0.29F, -0.43F));
            wing(pose, buffer, bird, side);
        }
        if (bird.hasHat) hat(pose, buffer, bird);
    }

    /** Two parts, because it bends in the middle. */
    private static void wing(PoseStack.Pose pose, VertexConsumer buffer, Bird bird, int side) {
        float inner = (float) Math.toRadians(bird.wings);
        float outer = inner * 0.45F;
        float x = Mth.cos(inner) * HALF_SPAN;
        float y = 0.03F + Mth.sin(inner) * HALF_SPAN;
        float tipX = x + Mth.cos(outer) * HALF_SPAN;
        float tipY = y + Mth.sin(outer) * HALF_SPAN;
        face(pose, buffer, bird, v(0, 0.03F, -0.15F), v(side * x, y, -0.11F), v(side * x, y, 0.09F), v(0, 0.03F, 0.15F));
        face(pose, buffer, bird, v(side * x, y, -0.11F), v(side * tipX, tipY, -0.08F), v(side * tipX, tipY, -0.03F), v(side * x, y, 0.09F));
    }

    private static void hat(PoseStack.Pose pose, VertexConsumer buffer, Bird bird) {
        var top = v(0, 0.45F, 0.36F);
        for (int i = 0; i < 4; i++) {
            float angle = Mth.HALF_PI * i;
            float next = Mth.HALF_PI * (i + 1);
            var left = v(Mth.sin(angle) * 0.13F, 0.26F, 0.36F + Mth.cos(angle) * 0.13F);
            var right = v(Mth.sin(next) * 0.13F, 0.26F, 0.36F + Mth.cos(next) * 0.13F);
            Shapes.face(pose, buffer, left, right, top, top, NEWSPAPER, -1, bird.light, bird.light);
        }
    }

    /** A little lamp around the neck. */
    private static void light(PoseStack.Pose pose, VertexConsumer buffer) {
        float half = 0.07F;
        var corner = v(-half, -0.12F, 0.3F);
        Shapes.quad(pose, buffer, corner, v(2 * half, 0, 0), v(0, 2 * half, 0), Uv.ALL, -1, LightCoordsUtil.FULL_BRIGHT);
        Shapes.quad(pose, buffer, v(0, -0.12F, 0.3F - half), v(0, 0, 2 * half), v(0, 2 * half, 0), Uv.ALL, -1, LightCoordsUtil.FULL_BRIGHT);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, Bird bird, Vector3f a, Vector3f b, Vector3f c, Vector3f d) {
        Shapes.face(pose, buffer, a, b, c, d, SHEET, bird.color, bird.light, bird.light);
    }

    private static Vector3f v(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    /** Paper stays bright where it reaches into a wall. */
    static int lightAt(Level level, BlockPos pos) {
        int light = LightCoordsUtil.getLightCoords(level, pos);
        if (!level.getBlockState(pos).isSolidRender()) return light;
        for (var side : Direction.values()) light = LightCoordsUtil.max(light, LightCoordsUtil.getLightCoords(level, pos.relative(side)));
        return light;
    }
}

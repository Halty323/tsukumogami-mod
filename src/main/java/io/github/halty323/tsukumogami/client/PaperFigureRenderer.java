package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.PaperFigures.Shown;
import io.github.halty323.tsukumogami.client.Shapes.Uv;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import io.github.halty323.tsukumogami.game.net.PaperStep.Kind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Dolls cut out of paper, and foxes folded from it. */
final class PaperFigureRenderer {
    private static final RenderType PERSON = RenderTypes.entityCutout(Tsukumogami.id("textures/entity/paper_person.png"));
    private static final RenderType FACE = RenderTypes.entityCutout(Tsukumogami.id("textures/entity/paper_fox.png"));
    private static final RenderType PAPER = RenderTypes.entityCutout(Tsukumogami.id("textures/entity/paper_crane.png"));
    private static final Uv SHEET = new Uv(0, 0, 0.5F, 1);
    /** The picture of a doll is this many pixels wide and high. */
    private static final float PIXELS = 32;
    private static final float HEIGHT = 0.95F;
    private static final float PIXEL = HEIGHT / PIXELS;
    private static final float SLEEVE = 8;
    private static final float SLEEVE_TOP = 11;
    private static final float SLEEVE_BOTTOM = 20;
    private static final float ITEM_SIZE = 0.45F;
    private static final int FOX_COLOR = 0xFFFFDCB4;

    /** One of them, seen from the stand. */
    private record Figure(Shown shown, Vec3 at, int light, ItemStackRenderState item) {}

    static final class State {
        private final List<Figure> figures = new ArrayList<>();
    }

    private final ItemModelResolver models;

    PaperFigureRenderer(BlockEntityRendererProvider.Context context) {
        models = context.itemModelResolver();
    }

    void extract(YorishiroBlockEntity stand, State state, float partialTicks) {
        state.figures.clear();
        var level = stand.getLevel();
        if (level == null) return;
        for (var shown : PaperFigures.of(stand.getBlockPos(), level.getGameTime() + partialTicks)) {
            var item = new ItemStackRenderState();
            if (!shown.item().isEmpty()) models.updateForTopItem(item, shown.item(), ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, level, null, 0);
            var pos = BlockPos.containing(shown.at().add(0, 0.5, 0));
            int light = LightCoordsUtil.getLightCoords(level, level.getBlockState(pos).isSolidRender() ? pos.above() : pos);
            state.figures.add(new Figure(shown, shown.at().subtract(Vec3.atLowerCornerOf(stand.getBlockPos())), light, item));
        }
    }

    void submit(State state, PoseStack pose, SubmitNodeCollector collector) {
        for (var figure : state.figures) {
            var shown = figure.shown;
            pose.pushPose();
            pose.translate(figure.at.x, figure.at.y, figure.at.z);
            pose.rotateDegrees(Axis.YP, shown.yaw());
            // It unfolds upwards.
            pose.scale(Math.min(1, 0.3F + shown.size()), shown.size(), Math.min(1, 0.3F + shown.size()));
            if (shown.kind() == Kind.FOX) fox(figure, pose, collector);
            else person(figure, pose, collector);
            pose.popPose();
        }
    }

    // People

    private static void person(Figure figure, PoseStack pose, SubmitNodeCollector collector) {
        var shown = figure.shown;
        // From one foot to the other.
        pose.rotateDegrees(Axis.ZP, 9 * Mth.sin(shown.walk() * Mth.PI));
        pose.rotateDegrees(Axis.XP, 14 * shown.work());
        float raised = -15 + 25 * Math.abs(Mth.sin(shown.walk() * Mth.PI)) + 20 * shown.work();
        float forward = 95 * shown.work();
        int light = figure.light;
        collector.submitCustomGeometry(pose, PERSON, (at, buffer) -> {
            var top = v(0, HEIGHT, 0.05F);
            var foot = v(0, 0, 0.05F);
            for (int side = -1; side <= 1; side += 2) {
                float x = side * SLEEVE * PIXEL;
                var uv = side < 0 ? new Uv(0.5F, 0, 0.25F, 1) : new Uv(0.5F, 0, 0.75F, 1);
                Shapes.face(at, buffer, foot, v(x, 0, -0.03F), v(x, HEIGHT, -0.03F), top, uv, -1, light, light);
                sleeve(at, buffer, side, raised, forward, light);
            }
        });
        if (figure.item.isEmpty()) return;
        var hand = hand(1, raised, forward);
        pose.pushPose();
        pose.translate(hand.x, hand.y, hand.z);
        pose.rotateDegrees(Axis.XP, -60 + 90 * shown.work());
        pose.rotateDegrees(Axis.YP, 180);
        pose.scale(ITEM_SIZE, ITEM_SIZE, ITEM_SIZE);
        figure.item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    private static Vector3f along(int side, float raised, float forward) {
        float up = (float) Math.toRadians(raised);
        float ahead = (float) Math.toRadians(forward);
        return v(side * Mth.cos(up) * Mth.cos(ahead), Mth.sin(up), Mth.cos(up) * Mth.sin(ahead)).mul(SLEEVE * PIXEL);
    }

    private static Vector3f shoulder(int side) {
        return v(side * SLEEVE * PIXEL * 0.9F, HEIGHT - SLEEVE_BOTTOM * PIXEL, 0.01F);
    }

    private static Vector3f hand(int side, float raised, float forward) {
        return shoulder(side).add(along(side, raised, forward)).add(0, 0.12F, 0);
    }

    private static void sleeve(PoseStack.Pose at, VertexConsumer buffer, int side, float raised, float forward, int light) {
        var low = shoulder(side);
        var high = low.add(0, (SLEEVE_BOTTOM - SLEEVE_TOP) * PIXEL, 0, new Vector3f());
        var along = along(side, raised, forward);
        float u = side < 0 ? 0 : 1;
        float inner = side < 0 ? SLEEVE / PIXELS : 1 - SLEEVE / PIXELS;
        var uv = new Uv(inner, SLEEVE_TOP / PIXELS, u, SLEEVE_BOTTOM / PIXELS);
        Shapes.face(at, buffer, low, low.add(along, new Vector3f()), high.add(along, new Vector3f()), high, uv, -1, light, light);
    }

    // Foxes

    /** It looks along z, and jumps at what it bites. */
    private static void fox(Figure figure, PoseStack pose, SubmitNodeCollector collector) {
        var shown = figure.shown;
        float step = Mth.sin(shown.walk() * Mth.TWO_PI);
        pose.translate(0, 0.18F * shown.work(), 0.35F * shown.work());
        pose.rotateDegrees(Axis.XP, 5 * step - 18 * shown.work());
        float tail = 0.12F * Mth.sin(shown.walk() * Mth.PI + shown.number());
        int light = figure.light;
        collector.submitCustomGeometry(pose, PAPER, (at, buffer) -> {
            for (int side = -1; side <= 1; side += 2) {
                float x = side * 0.13F;
                // The body is folded along its back.
                paper(at, buffer, light, v(x, 0.2F, -0.26F), v(x, 0.2F, 0.24F), v(0, 0.42F, 0.2F), v(0, 0.4F, -0.28F));
                // Legs
                paper(at, buffer, light, v(x, 0, 0.2F + 0.1F * step * side), v(x, 0, 0.17F + 0.1F * step * side), v(x, 0.24F, 0.08F), v(x, 0.24F, 0.24F));
                paper(at, buffer, light, v(x, 0, -0.18F - 0.1F * step * side), v(x, 0, -0.21F - 0.1F * step * side), v(x, 0.24F, -0.26F), v(x, 0.24F, -0.1F));
                // The tail
                paper(at, buffer, light, v(0, 0.36F, -0.24F), v(side * 0.09F + tail, 0.46F, -0.46F), v(tail, 0.72F, -0.6F), v(tail, 0.5F, -0.42F));
                // The neck and the back of the head
                paper(at, buffer, light, v(x, 0.24F, 0.2F), v(side * 0.12F, 0.42F, 0.36F), v(0, 0.6F, 0.3F), v(0, 0.4F, 0.14F));
            }
        });
        collector.submitCustomGeometry(pose, FACE, (at, buffer) -> {
            var nose = v(0, 0.3F, 0.5F);
            var top = v(0, 0.68F, 0.36F);
            for (int side = -1; side <= 1; side += 2) {
                float x = side * 0.19F;
                Shapes.face(at, buffer, nose, v(x, 0.3F, 0.34F), v(x, 0.7F, 0.33F), top, side < 0 ? new Uv(0.5F, 0, 0, 1) : new Uv(0.5F, 0, 1, 1), -1, light, light);
            }
        });
    }

    private static void paper(PoseStack.Pose pose, VertexConsumer buffer, int light, Vector3f a, Vector3f b, Vector3f c, Vector3f d) {
        Shapes.face(pose, buffer, a, b, c, d, SHEET, FOX_COLOR, light, light);
    }

    private static Vector3f v(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }
}

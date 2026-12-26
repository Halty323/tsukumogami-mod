package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.halty323.tsukumogami.client.ReflectionLook.Skin;
import io.github.halty323.tsukumogami.client.Shapes.Uv;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * The head of somebody who has no face: only skin, with dents where the eyes and the mouth were. When it opens, it tears apart and gets much longer than a
 * head can be. Everything here is measured in pixels of the skin, from the neck, and up is less.
 */
final class ReflectionFace extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final float PIXEL = 1 / 16F;
    private static final float SKIN = 64;
    /** The head is as wide and as deep as it is high. */
    private static final int HEAD = 8;
    private static final int HALF = HEAD / 2;
    /** On the skin, the hat is this far to the right of the head. */
    private static final int HAT = 32;
    private static final float HAT_IS_LARGER = 0.5F;
    /** The first row of the face. What is above it is mostly hair, and stays. */
    private static final int FACE = 3;
    /** It tears above this row. */
    private static final int MOUTH = 6;
    /** This far. */
    private static final float OPENS = 5.5F;
    private static final int CELLS_PER_PIXEL = 2;
    private static final float CELL = 1F / CELLS_PER_PIXEL;
    /** Between the eyes, almost everybody has skin. */
    private static final Uv BARE = uv(HEAD + 3.4F, HEAD + 4.4F, 0.2F, 0.2F);
    private static final float EYES = 4.45F;
    private static final int DARKEST = 0xFF040307;
    /** A place on the silver that is all light. */
    private static final Uv BRIGHT = new Uv(0.53F, 0.53F, 0.53F, 0.53F);
    /** Drawn over the skin, but nobody sees the step. */
    private static final float IN_FRONT = 0.06F;
    /** Any deeper, and a breastplate would be in the way. */
    private static final float THROAT = 0.25F;
    /** What holds the skin together until it opens further than this. */
    private static final List<Thread> THREADS = List.of(new Thread(-1, 0.6F, 0.4F), new Thread(0.9F, 0.45F, 0.65F));
    private static final float CORNER = 0.8F;
    private static final int THREAD_COLOR = 0xFFD8C8C8;

    private record Thread(float x, float width, float holdsUntil) {}

    private record Brush(PoseStack.Pose at, VertexConsumer buffer, int light, int overlay) {
        void quad(Vector3f corner, Vector3f right, Vector3f up, Uv uv, int color) {
            Shapes.quad(at, buffer, corner.mul(PIXEL), right.mul(PIXEL), up.mul(PIXEL), uv, color, light, overlay);
        }

        /** Something on the front of the head. */
        void front(float x, float y, float width, float height, float inFront, Uv uv, int color) {
            quad(new Vector3f(x, y + height, -HALF - inFront), new Vector3f(width, 0, 0), new Vector3f(0, -height, 0), uv, color);
        }
    }

    ReflectionFace(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    private static Uv uv(float x, float y, float width, float height) {
        return new Uv(x / SKIN, y / SKIN, (x + width) / SKIN, (y + height) / SKIN);
    }

    /** Whether this place of a skin is part of the hat, in front of the face. Many skins have eyes or a beard there. */
    static boolean isInFrontOfFace(Uv skin) {
        float x = skin.middleU() * SKIN - HAT - HEAD;
        float y = skin.middleV() * SKIN - HEAD;
        return x > 0 && x < HEAD && y > FACE && y < HEAD;
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yaw, float pitch) {
        var look = (ReflectionLook) state;
        if (look.blank <= 0 || look.isOnlyArms || look.made == Skin.SILVER || look.made == Skin.IN_PIECES) return;
        var model = getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(look, 0);
        pose.pushPose();
        model.root().translateAndRotate(pose);
        model.head.translateAndRotate(pose);
        var skin = look.skin.body().texturePath();
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(skin), (at, buffer) -> {
            var brush = new Brush(at, buffer, light, overlay);
            if (look.isHeadless()) {
                drawHead(brush, look, false);
                if (look.open > 0) drawLips(brush, look);
            } else {
                coverFace(brush, look, model.head);
            }
        });
        if (look.isHeadless() && look.showHat) {
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(skin), (at, buffer) -> drawHead(new Brush(at, buffer, light, overlay), look, true));
        }
        if (look.open > 0) {
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(MirrorPane.SILVER), (at, buffer) -> drawHoles(new Brush(at, buffer, light, overlay), look.open));
        }
        if (look.eyes > 0) {
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(MirrorPane.SILVER),
                    (at, buffer) -> drawEyes(new Brush(at, buffer, LightCoordsUtil.FULL_BRIGHT, overlay), look));
        }
        pose.popPose();
    }

    // The skin

    /** The whole head in two parts, the skin that stretches between them, and what is left of the face. */
    private static void drawHead(Brush brush, ReflectionLook look, boolean isHat) {
        int tint = look.tint();
        float gap = OPENS * look.open;
        float more = isHat ? HAT_IS_LARGER : 0;
        int skin = isHat ? HAT : 0;
        float wide = HEAD + 2 * more;
        float top = -HEAD - more;
        float cut = MOUTH - HEAD;
        for (var side : Side.values()) {
            boolean isFront = side == Side.FRONT;
            drawSide(brush, side, more, top, isFront ? FACE - HEAD : cut, uv(skin + side.skin, HEAD, HEAD, isFront ? FACE : MOUTH), tint);
            if (isFront) continue;
            drawSide(brush, side, more, cut + gap, gap + more, uv(skin + side.skin, HEAD + MOUTH, HEAD, HEAD - MOUTH), tint);
            if (gap > 0) drawSide(brush, side, more, cut, cut + gap, uv(skin + side.skin, HEAD + MOUTH - 0.9F, HEAD, 0.8F), tint);
        }
        brush.quad(new Vector3f(-HALF - more, top, -HALF - more), new Vector3f(wide, 0, 0), new Vector3f(0, 0, wide), uv(skin + HEAD, 0, HEAD, HEAD), tint);
        brush.quad(new Vector3f(-HALF - more, gap + more, HALF + more), new Vector3f(wide, 0, 0), new Vector3f(0, 0, -wide), uv(skin + 2 * HEAD, 0, HEAD, HEAD), tint);
        for (int row = FACE * CELLS_PER_PIXEL; row < HEAD * CELLS_PER_PIXEL; row++) {
            for (int column = 0; column < HEAD * CELLS_PER_PIXEL; column++) {
                boolean isGone = isGone(look, column, row);
                if (isGone && isHat) continue;
                float size = CELL * wide / HEAD;
                float y = row * CELL - HEAD + (row >= MOUTH * CELLS_PER_PIXEL ? gap : 0);
                var uv = isGone ? BARE : uv(skin + HEAD + column * CELL, HEAD + row * CELL, CELL, CELL);
                brush.front(column * size - HALF - more, y, size, CELL, more, uv, isGone ? ARGB.scaleRGB(tint, brightness(column, row)) : tint);
            }
        }
    }

    private enum Side {
        FRONT(8, new Vector3f(-1, 0, -1), new Vector3f(1, 0, 0)),
        LEFT(16, new Vector3f(1, 0, -1), new Vector3f(0, 0, 1)),
        BACK(24, new Vector3f(1, 0, 1), new Vector3f(-1, 0, 0)),
        RIGHT(0, new Vector3f(-1, 0, 1), new Vector3f(0, 0, -1));

        private final int skin;
        private final Vector3f corner;
        private final Vector3f right;

        Side(int skin, Vector3f corner, Vector3f right) {
            this.skin = skin;
            this.corner = corner;
            this.right = right;
        }
    }

    private static void drawSide(Brush brush, Side side, float more, float top, float bottom, Uv uv, int tint) {
        brush.quad(side.corner.mul(HALF + more, new Vector3f()).add(0, bottom, 0), side.right.mul(HEAD + 2 * more, new Vector3f()), new Vector3f(0, top - bottom, 0), uv, tint);
    }

    /** While the skin still grows over the silver, the face never appears. */
    private static void coverFace(Brush brush, ReflectionLook look, ModelPart head) {
        for (int row = FACE * CELLS_PER_PIXEL; row < HEAD * CELLS_PER_PIXEL; row++) {
            float y = row * CELL - HEAD;
            // At least as early as the pixel below it.
            float height = BodyPixels.heightOf((head.y + (row / CELLS_PER_PIXEL + 1 - HEAD) * head.yScale) * PIXEL);
            if (height - ReflectionLook.UNEVEN / 2 > look.grown) continue;
            for (int column = 0; column < HEAD * CELLS_PER_PIXEL; column++) {
                if (isGone(look, column, row)) brush.front(column * CELL - HALF, y, CELL, CELL, IN_FRONT, BARE, ARGB.scaleRGB(look.tint(), brightness(column, row)));
            }
        }
    }

    /** The face goes away cell by cell. */
    private static boolean isGone(ReflectionLook look, int column, int row) {
        return Mth.frac(Mth.sin(column * 12.9898F + row * 78.233F) * 43758.547F) < look.blank;
    }

    /** Darker in the dents. */
    private static float brightness(int column, int row) {
        float eye = 1 - Mth.square((Math.abs(column - 7.5F) - 4) / 3.1F) - Mth.square((row - 8.6F) / 2.5F);
        float mouth = 0.45F * (1 - Mth.square((column - 7.5F) / 4) - Mth.square((row - 13.4F) / 1.8F));
        // Light comes from above, so the lower half of a dent is brighter.
        float dent = Math.clamp(row > 8 ? Math.max(0.65F * eye, mouth) : eye, 0, 1);
        return 1 - 0.34F * Math.round(dent * 4) / 4;
    }

    /** The skin beside the mouth, its corners, and the last threads. */
    private static void drawLips(Brush brush, ReflectionLook look) {
        float gap = OPENS * look.open;
        float top = MOUTH - HEAD;
        float corner = 0.16F * gap;
        // First it tears in the middle, then to both sides.
        float beside = Mth.lerp(Math.min(1, 1.4F * look.open), 2.8F, 1);
        for (int side = -1; side <= 1; side += 2) {
            float skin = side * (HALF - beside / 2);
            float inner = side * (HALF - beside - CORNER / 2);
            brush.front(skin - beside / 2, top, beside, gap, 0, BARE, look.tint());
            brush.front(inner - CORNER / 2, top, CORNER, corner, 0, BARE, look.tint());
            brush.front(inner - CORNER / 2, top + gap - corner, CORNER, corner, 0, BARE, look.tint());
        }
        for (var thread : THREADS) {
            float width = thread.width * (1 - look.open / thread.holdsUntil);
            if (width > 0) brush.front(thread.x - width / 2, top, width, gap, -IN_FRONT, BARE, THREAD_COLOR);
        }
    }

    // What is behind it

    private static void drawHoles(Brush brush, float open) {
        float top = MOUTH - HEAD;
        brush.front(0.1F - HALF, top - 0.1F, HEAD - 0.2F, OPENS * open + 0.2F, -THROAT, BRIGHT, DARKEST);
        float width = 2 * Math.min(1, 2 * open);
        float height = 2.1F * open;
        for (int side = -1; side <= 1; side += 2) brush.front(side * 2 - width / 2, EYES - HEAD - height / 2, width, height, IN_FRONT, BRIGHT, DARKEST);
    }

    /** In the dark, something shines where its eyes should be. */
    private static void drawEyes(Brush brush, ReflectionLook look) {
        float width = Mth.lerp(Math.min(1, look.open), 2, 0.8F);
        float height = Mth.lerp(Math.min(1, look.open), 1, 0.8F);
        int color = ARGB.color(look.eyes, 0xE8F4FF);
        for (int side = -1; side <= 1; side += 2) brush.front(side * 2 - width / 2, EYES - HEAD - height / 2, width, height, 2 * IN_FRONT, BRIGHT, color);
    }
}

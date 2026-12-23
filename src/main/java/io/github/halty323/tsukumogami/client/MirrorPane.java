package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** A mirror as tall as a player. Its silver stands upright, and it moves like water when something touches it. */
final class MirrorPane {
    static final Identifier SILVER = Tsukumogami.id("textures/entity/silver.png");
    static final float HALF_WIDTH = 0.74F;
    static final float HALF_HEIGHT = 1.2F;
    private static final int RINGS = 12;
    private static final int CORNERS = 44;
    private static final float ROUND = 0.75F;
    private static final float RIM = 0.075F;
    private static final int DEEP = 0x070B12;
    private static final int SHALLOW = 0xB4C6D8;
    private static final int BRIGHT_RIM = 0xF4FAFF;
    private static final float WAVES = 15;
    private static final float WAVE_SPEED = 0.55F;
    private static final float WAVE_HEIGHT = 0.05F;
    /** A wave travels this far in a tick. */
    private static final float SPREADS = 0.05F;

    /** Something that touches the glass at this place, seen from its middle. */
    record Touch(float x, float y, float since) {}

    static final class State {
        /** Seen from the feet of the reflection, which looks along z. */
        final Vector3f middle = new Vector3f();
        float size;
        float time;
        /** How much it shines by itself. */
        float glow;
        int light;
        Touch[] touches = {};
    }

    private record Point(Vector3f at, float u, float v, float bright) {}

    private MirrorPane() {}

    static void submit(State state, PoseStack pose, SubmitNodeCollector collector) {
        if (state.size <= 0.01F) return;
        pose.pushPose();
        pose.translate(state.middle.x, state.middle.y, state.middle.z);
        // It unfolds from a narrow line.
        pose.scale(Math.min(1.1F, state.size * state.size), state.size, state.size);
        var points = points(state);
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(SILVER), (at, buffer) -> draw(at, buffer, points, 1, state.light));
        if (state.glow > 0) {
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(SILVER),
                    (at, buffer) -> draw(at, buffer, points, state.glow, LightCoordsUtil.FULL_BRIGHT));
        }
        pose.popPose();
    }

    private static Point[][] points(State state) {
        var points = new Point[RINGS + 1][CORNERS + 1];
        for (int ring = 0; ring <= RINGS; ring++) {
            float part = (float) ring / RINGS;
            for (int corner = 0; corner <= CORNERS; corner++) points[ring][corner] = point(state, part, Mth.TWO_PI * corner / CORNERS);
        }
        return points;
    }

    private static Point point(State state, float part, float angle) {
        float edge = 1 + 0.018F * Mth.sin(5 * angle + state.time * 0.11F) + 0.012F * Mth.sin(8 * angle - state.time * 0.17F);
        float x = part * edge * HALF_WIDTH * rounded(Mth.cos(angle));
        float y = part * edge * HALF_HEIGHT * rounded(Mth.sin(angle));
        float high = 0;
        float slope = 0;
        for (var touch : state.touches) {
            if (touch.since <= 0) continue;
            float far = Mth.sqrt((x - touch.x) * (x - touch.x) + (y - touch.y) * (y - touch.y));
            float strength = (float) Math.exp(-1.1F * far - 0.035F * touch.since) * Math.clamp(8 * (touch.since * SPREADS - far) + 0.5F, 0, 1);
            high += strength * Mth.sin(far * WAVES - touch.since * WAVE_SPEED);
            slope += strength * Mth.cos(far * WAVES - touch.since * WAVE_SPEED);
        }
        float u = 0.5F * x + 0.03F * slope + 0.02F * Mth.sin(state.time * 0.02F);
        float v = -0.32F * y + 0.06F * slope + state.time * 0.0016F;
        return new Point(new Vector3f(x, y, WAVE_HEIGHT * high), u, v, slope);
    }

    /** A bit more like a door than an egg is. */
    private static float rounded(float value) {
        return Math.signum(value) * (float) Math.pow(Math.abs(value), ROUND);
    }

    private static void draw(PoseStack.Pose at, VertexConsumer buffer, Point[][] points, float alpha, int light) {
        for (int ring = 0; ring < RINGS; ring++) {
            for (int corner = 0; corner < CORNERS; corner++) {
                vertex(at, buffer, points[ring][corner], color(points[ring][corner], ring, alpha), light);
                vertex(at, buffer, points[ring + 1][corner], color(points[ring + 1][corner], ring + 1, alpha), light);
                vertex(at, buffer, points[ring + 1][corner + 1], color(points[ring + 1][corner + 1], ring + 1, alpha), light);
                vertex(at, buffer, points[ring][corner + 1], color(points[ring][corner + 1], ring, alpha), light);
            }
        }
        int shine = ARGB.color(alpha, BRIGHT_RIM);
        int shade = ARGB.color(alpha, SHALLOW);
        for (int corner = 0; corner < CORNERS; corner++) {
            var one = points[RINGS][corner];
            var next = points[RINGS][corner + 1];
            // Raised in the middle, so it's round.
            strip(at, buffer, out(one, 0, 0), out(next, 0, 0), out(one, 0.5F, 0.05F), out(next, 0.5F, 0.05F), shade, shine, light);
            strip(at, buffer, out(one, 0.5F, 0.05F), out(next, 0.5F, 0.05F), out(one, 1, 0), out(next, 1, 0), shine, shade, light);
            strip(at, buffer, out(one, 0.5F, -0.05F), out(next, 0.5F, -0.05F), out(one, 1, 0), out(next, 1, 0), shine, shade, light);
        }
    }

    private static void strip(PoseStack.Pose at, VertexConsumer buffer, Point inner, Point innerNext, Point outer, Point outerNext, int in, int out, int light) {
        vertex(at, buffer, inner, in, light);
        vertex(at, buffer, outer, out, light);
        vertex(at, buffer, outerNext, out, light);
        vertex(at, buffer, innerNext, in, light);
    }

    private static Point out(Point edge, float part, float front) {
        var way = new Vector3f(edge.at.x, edge.at.y, 0).normalize(RIM * part);
        return new Point(way.add(edge.at.x, edge.at.y, front), edge.u + 0.1F * part, edge.v + 0.07F * part, 0);
    }

    private static int color(Point point, int ring, float alpha) {
        float part = (float) ring / RINGS;
        int color = ARGB.srgbLerp(part * part * part, DEEP, SHALLOW);
        // The side of a wave that looks up is lighter.
        float bright = Math.max(0, point.bright);
        color = ARGB.srgbLerp(Math.min(1, 0.9F * bright), color, 0xE8F4FF);
        return ARGB.color(alpha, ARGB.scaleRGB(color, 1 + 0.6F * Math.min(0, point.bright)));
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Point point, int color, int light) {
        var place = pose.pose().transformPosition(point.at, new Vector3f());
        var normal = pose.transformNormal(new Vector3f(0, 0, 1), new Vector3f());
        buffer.addVertex(place.x(), place.y(), place.z(), color, point.u, point.v, OverlayTexture.NO_OVERLAY, light, normal.x(), normal.y(), normal.z());
    }
}

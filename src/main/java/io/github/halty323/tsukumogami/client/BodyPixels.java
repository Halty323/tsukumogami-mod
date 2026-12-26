package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.halty323.tsukumogami.client.Shapes.Uv;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Takes a player's body apart into the pixels of its skin, so that each of them can look different or go its own way. */
final class BodyPixels {
    private static final int SKIN = 64;
    /** In the model, the soles of the feet are here, and up is down. */
    private static final float SOLES = 1.5F;
    private static final float HEIGHT = 2;

    /**
     * One or more pixels that stay together.
     *
     * @param corner  its lower left corner in the model
     * @param right   from there to the lower right one
     * @param up      from there to the upper left one
     * @param skin    where it is on the skin
     * @param height  0 for the feet, 1 for the top of the head
     * @param number  the same each time
     * @param isOuter whether it belongs to a hat, a jacket or a sleeve
     */
    record Piece(Vector3f corner, Vector3f right, Vector3f up, Uv skin, float height, int number, boolean isOuter) {
        Vector3f middle() {
            return corner.fma(0.5F, right, new Vector3f()).fma(0.5F, up);
        }

        /** From 0 to 1, different for each piece and each {@code which}. */
        float random(int which) {
            return Mth.frac(Mth.sin(number * 12.9898F + which * 78.233F) * 43758.547F);
        }

        void draw(PoseStack.Pose pose, VertexConsumer buffer, Uv uv, int color, int light) {
            Shapes.quad(pose, buffer, new Vector3f(corner), right, up, uv, color, light);
        }
    }

    private BodyPixels() {}

    /**
     * The model has to be in its pose already.
     *
     * @param size how many pixels long and wide a piece is
     */
    static void forEach(PlayerModel model, int size, Consumer<Piece> consumer) {
        var numbers = new int[1];
        var outer = Map.of("hat", model.hat, "jacket", model.jacket, "left_sleeve", model.leftSleeve, "right_sleeve", model.rightSleeve,
                "left_pants", model.leftPants, "right_pants", model.rightPants);
        model.root().visit(new PoseStack(), (pose, path, index, cube) -> {
            var part = outer.get(path.substring(path.lastIndexOf('/') + 1));
            boolean isOuter = part != null;
            if (isOuter && !part.visible) return;
            for (var side : cube.polygons) cut(pose, side, size, isOuter, numbers, consumer);
        });
    }

    /** 0 for the feet, 1 for the top of the head. */
    static float heightOf(float y) {
        return Math.clamp((SOLES - y) / HEIGHT, 0, 1);
    }

    private static void cut(PoseStack.Pose pose, ModelPart.Polygon side, int size, boolean isOuter, int[] numbers, Consumer<Piece> consumer) {
        var corners = side.vertices();
        // Its corners go around: upper right, upper left, lower left, lower right.
        var a = corners[2];
        var b = corners[3];
        var c = corners[1];
        var from = at(pose, a);
        var right = at(pose, b).sub(from);
        var up = at(pose, c).sub(from);
        int columns = Math.max(1, Math.round(Math.abs(b.u() - a.u()) * SKIN));
        int rows = Math.max(1, Math.round(Math.abs(c.v() - a.v()) * SKIN));
        for (int column = 0; column < columns; column += size) {
            float left = (float) column / columns;
            float wide = Math.min(size, columns - column) / (float) columns;
            for (int row = 0; row < rows; row += size) {
                float low = (float) row / rows;
                float high = Math.min(size, rows - row) / (float) rows;
                var corner = from.fma(left, right, new Vector3f()).fma(low, up);
                var skin = new Uv(Mth.lerp(left, a.u(), b.u()), Mth.lerp(low + high, a.v(), c.v()), Mth.lerp(left + wide, a.u(), b.u()), Mth.lerp(low, a.v(), c.v()));
                consumer.accept(new Piece(corner, right.mul(wide, new Vector3f()), up.mul(high, new Vector3f()), skin, heightOf(corner.y()), numbers[0]++, isOuter));
            }
        }
    }

    private static Vector3f at(PoseStack.Pose pose, ModelPart.Vertex vertex) {
        return pose.pose().transformPosition(vertex.x() / 16, vertex.y() / 16, vertex.z() / 16, new Vector3f());
    }
}

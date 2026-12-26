package io.github.halty323.tsukumogami.client.fall;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.halty323.tsukumogami.client.Stage;
import io.github.halty323.tsukumogami.core.fall.FallScene;
import io.github.halty323.tsukumogami.core.fall.FallScene.Stone;
import io.github.halty323.tsukumogami.core.fall.FallTimeline;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

/** The well, and everything in it that is only stone and air. It goes up past the player, who stands still. */
final class FallWalls {
    /** @param side where the wall with the ladder is, and {@code isLeft} on which side of it */
    record Ladder(Direction side, boolean isLeft) {
        /** In the well that the player is in right now. */
        static Ladder near(Player player) {
            for (var pos : BlockPos.betweenClosed(player.blockPosition().offset(-1, -2, -1), player.blockPosition().offset(1, 3, 1))) {
                var state = player.level().getBlockState(pos);
                if (!(state.getBlock() instanceof LadderBlock)) continue;
                var side = state.getValue(LadderBlock.FACING).getOpposite();
                return new Ladder(side, player.level().getBlockState(pos.relative(side.getClockWise())).getCollisionShape(player.level(), pos).isEmpty());
            }
            return new Ladder(Direction.NORTH, true);
        }
    }

    private static final int PEBBLES = 16;
    private static final int STREAKS = 26;
    /** The edge of the well is this far above the feet when it begins. */
    private static final float EDGE = 6;
    /** The sky can't be drawn further away than this. */
    private static final float FURTHEST = 22;
    private static final float EYES = 1.62F;
    /** Everything is inside it, so nothing of the real world can be seen. */
    private static final float DARK_BOX = 60;
    private static final float DARKEST = 0.012F;
    /** For players who don't want it to get dark at all. */
    private static final float BRIGHTER = 1.2F;

    private final FallTimeline fall;
    private final FallScene scene;
    private final BlockModels models;
    private final BlockState ladder;
    private final Ladder rungs;
    private List<Lamp> lamps = List.of();
    private float glow;
    private float daylight;

    FallWalls(FallTimeline fall, FallScene scene, BlockModels models, Ladder rungs) {
        this.fall = fall;
        this.scene = scene;
        this.models = models;
        this.rungs = rungs;
        ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, rungs.side().getOpposite());
    }

    void draw(SubmitNodeCollector collector, PoseStack pose, float tick, Passers passers) {
        lamps = passers.lamps(tick);
        glow = fall.glow(tick) * (1 + BRIGHTER * (1 - Stage.strength(0)));
        daylight = fall.daylight(tick);
        collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (at, buffer) -> darkness(at, buffer));
        if (daylight > 0) collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (at, buffer) -> sky(at, buffer, tick));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutoutCull(TextureAtlas.LOCATION_BLOCKS), (at, buffer) -> {
            var stack = new PoseStack();
            stack.last().set(at);
            stones(stack, buffer, tick, passers);
            pebbles(stack, buffer, tick);
        });
        float fast = Math.clamp(fall.speed(tick) / 22, 0, 1) * fall.wind(tick);
        if (fast > 0.02F) collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (at, buffer) -> streaks(at, buffer, tick, fast));
    }

    /** What the player's own eyes see, and what comes down from the evening. */
    private float withoutLamps(float x, float y, float z) {
        float up = y - EYES;
        float near = 0.66F * glow * (float) Math.exp(-(x * x + up * up + z * z) / (20 + 70 * glow));
        return near + 0.55F * daylight * (float) Math.exp((y - 2) / 14 * (y < 2 ? 1 : 0.4F));
    }

    private float light(float x, float y, float z) {
        return Math.min(1, withoutLamps(x, y, z) + Lamp.all(lamps, x, y, z));
    }

    // Stones

    private static BlockState block(Stone stone) {
        return switch (stone) {
            case COBBLESTONE -> Blocks.COBBLESTONE.defaultBlockState();
            case MOSSY -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            case DEEPSLATE -> Blocks.COBBLED_DEEPSLATE.defaultBlockState();
            case WOOD -> Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState();
        };
    }

    private void stones(PoseStack pose, VertexConsumer buffer, float tick, Passers passers) {
        float deep = fall.depth(tick);
        int deepest = Mth.ceil(deep + FallScene.SHINES);
        for (int layer = Math.max(-(int) EDGE, Mth.floor(deep - FallScene.SEEN)); layer < deepest; layer++) {
            float y = deep - layer - 1;
            float radius = scene.radius(layer);
            int columns = scene.columns(layer);
            float above = scene.radius(layer - 1);
            for (int side = 0; side < 4; side++) {
                var out = Direction.from2DDataValue(side);
                var along = out.getClockWise();
                for (int column = 0; column < columns; column++) {
                    float across = column - radius + 0.5F;
                    if (passers.isInFrontOf(layer, out, across)) continue;
                    stone(pose, buffer, scene.place(layer, side, column), out, along, across, y, radius);
                    // Where it gets wider, the player sees the lower side of the stones above.
                    for (float edge = radius; edge > above; edge--) {
                        float x = out.getStepX() * (edge - 0.5F) + along.getStepX() * across;
                        float z = out.getStepZ() * (edge - 0.5F) + along.getStepZ() * across;
                        put(pose, buffer, Blocks.COBBLESTONE.defaultBlockState(), x, y + 1, z, 0.7F, Direction.DOWN);
                    }
                }
            }
            if (scene.hasRung(layer) && radius <= 1) rung(pose, buffer, y);
        }
    }

    private void stone(PoseStack pose, VertexConsumer buffer, FallScene.Place place, Direction out, Direction along, float across, float y, float radius) {
        float away = radius + 0.5F - place.sticksOut();
        float x = out.getStepX() * away + along.getStepX() * across;
        float z = out.getStepZ() * away + along.getStepZ() * across;
        put(pose, buffer, block(place.stone()), x, y, z, place.shade(), out.getOpposite());
        if (place.sticksOut() > 0) {
            put(pose, buffer, block(place.stone()), x, y, z, 0.7F * place.shade(), Direction.UP, Direction.DOWN, along, along.getOpposite());
        }
    }

    /** @param x the middle of the block, and {@code z}, too */
    private void put(PoseStack pose, VertexConsumer buffer, BlockState state, float x, float y, float z, float shade, Direction... sides) {
        float other = withoutLamps(x, y + 0.5F, z);
        if (other + Lamp.all(lamps, x, y + 0.5F, z) < DARKEST) return;
        models.draw(pose, buffer, state, x - 0.5F, y, z - 0.5F, Lamp.tint(lamps, x, y + 0.5F, z, other), shade, this::light, sides);
    }

    private void rung(PoseStack pose, VertexConsumer buffer, float y) {
        var along = rungs.side().getClockWise();
        float across = rungs.isLeft() ? -0.5F : 0.5F;
        float x = 0.5F * rungs.side().getStepX() + across * along.getStepX();
        float z = 0.5F * rungs.side().getStepZ() + across * along.getStepZ();
        if (light(x, y + 0.5F, z) > DARKEST) models.drawInside(pose, buffer, ladder, x - 0.5F, y, z - 0.5F, -1, this::light);
    }

    // What falls along

    /** Always the same number for the same thing, from 0 to 1. */
    private static float luck(int thing, int what) {
        return (float) Mth.frac(Math.sin(thing * 12.9898 + what * 78.233) * 43758.5453);
    }

    private void pebbles(PoseStack pose, VertexConsumer buffer, float tick) {
        var stone = Blocks.COBBLESTONE.defaultBlockState();
        for (int i = 0; i < PEBBLES; i++) {
            float y = (luck(i, 1) * 14 + tick / 20 * (0.7F + 1.6F * luck(i, 2))) % 14 - 5;
            float angle = Mth.TWO_PI * luck(i, 3);
            float away = 0.75F + 0.35F * luck(i, 4);
            float x = Mth.cos(angle) * away;
            float z = Mth.sin(angle) * away;
            float light = light(x, y, z) * Math.min(1, tick / 40);
            if (light < DARKEST) continue;
            float size = 0.04F + 0.07F * luck(i, 5) * luck(i, 6);
            pose.pushPose();
            pose.translate(x, y, z);
            pose.mulPose(new Matrix4f().rotationXYZ(tick * 0.3F * (luck(i, 7) - 0.5F), tick * 0.4F * (luck(i, 8) - 0.5F), 6 * luck(i, 9)));
            pose.scale(size, size, size);
            models.draw(pose, buffer, stone, -0.5F, -0.5F, -0.5F, -1, 1, (px, py, pz) -> light, Direction.values());
            pose.popPose();
        }
    }

    private void streaks(PoseStack.Pose at, VertexConsumer buffer, float tick, float fast) {
        for (int i = 0; i < STREAKS; i++) {
            float y = (luck(i, 11) * 30 + 1.25F * fall.depth(tick)) % 30 - 14;
            streak(at, buffer, Mth.TWO_PI * luck(i, 12), 0.8F + 1.4F * luck(i, 13), y, 1.6F * fast, 0.006F, ARGB.color((int) (46 * fast), 0xC8D2E6));
        }
    }

    /** Something small that is so fast that it's only a line. It fades towards its lower end. */
    static void streak(PoseStack.Pose at, VertexConsumer buffer, float angle, float away, float y, float length, float width, int color) {
        float cos = Mth.cos(angle);
        float sin = Mth.sin(angle);
        float x = cos * away;
        float z = sin * away;
        float dx = -sin * width;
        float dz = cos * width;
        int nothing = color & 0xFFFFFF;
        quad(buffer, at, x - dx, y, z - dz, nothing, x + dx, y, z + dz, nothing, x + dx, y + length, z + dz, color, x - dx, y + length, z - dz, color);
        quad(buffer, at, x - dx, y + length, z - dz, color, x + dx, y + length, z + dz, color, x + dx, y, z + dz, nothing, x - dx, y, z - dz, nothing);
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose at, float x0, float y0, float z0, int c0, float x1, float y1, float z1, int c1,
                             float x2, float y2, float z2, int c2, float x3, float y3, float z3, int c3) {
        buffer.addVertex(at, x0, y0, z0).setColor(c0);
        buffer.addVertex(at, x1, y1, z1).setColor(c1);
        buffer.addVertex(at, x2, y2, z2).setColor(c2);
        buffer.addVertex(at, x3, y3, z3).setColor(c3);
    }

    // Above and around

    /** The evening gets smaller, and then it's gone. */
    private void sky(PoseStack.Pose at, VertexConsumer buffer, float tick) {
        float edge = fall.depth(tick) + EDGE;
        float up = Math.min(edge, FURTHEST);
        float half = up / edge;
        int bright = (int) (255 * daylight);
        int west = ARGB.color(bright, 0xE08A5A);
        int east = ARGB.color(bright, 0x4A5A9A);
        float y = up + EYES;
        quad(buffer, at, -half, y, -half, west, half, y, -half, east, half, y, half, east, -half, y, half, west);
    }

    private static void darkness(PoseStack.Pose at, VertexConsumer buffer) {
        for (var side : Direction.values()) {
            var one = side.getAxis().isHorizontal() ? Direction.UP : Direction.NORTH;
            var other = side.getAxis().isHorizontal() ? side.getClockWise() : Direction.EAST;
            var corners = new float[4][];
            for (int i = 0; i < 4; i++) {
                int a = i == 0 || i == 3 ? -1 : 1;
                int b = i < 2 ? -1 : 1;
                corners[i] = new float[] {DARK_BOX * (side.getStepX() + a * one.getStepX() + b * other.getStepX()),
                        DARK_BOX * (side.getStepY() + a * one.getStepY() + b * other.getStepY()),
                        DARK_BOX * (side.getStepZ() + a * one.getStepZ() + b * other.getStepZ())};
            }
            for (int i = 0; i < 4; i++) buffer.addVertex(at, corners[i][0], corners[i][1], corners[i][2]).setColor(0xFF000000);
            for (int i = 3; i >= 0; i--) buffer.addVertex(at, corners[i][0], corners[i][1], corners[i][2]).setColor(0xFF000000);
        }
    }
}

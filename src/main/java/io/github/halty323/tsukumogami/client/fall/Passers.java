package io.github.halty323.tsukumogami.client.fall;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.client.HoodedModel;
import io.github.halty323.tsukumogami.core.fall.FallScene;
import io.github.halty323.tsukumogami.core.fall.FallScene.Passing;
import io.github.halty323.tsukumogami.core.fall.FallScene.Said;
import io.github.halty323.tsukumogami.core.fall.FallTimeline;
import io.github.halty323.tsukumogami.core.fall.FallTimeline.Thing;
import io.github.halty323.tsukumogami.game.net.Placed;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Whatever passes by on the way down: lanterns, doors, gates, rooms with somebody in them, and what they whisper. */
final class Passers {
    /** A thing from a structure file. Its north side is in the wall. */
    private record Shape(List<BlockModels.Surface> surfaces, int width, int height, int depth, Optional<BlockPos> somebody) {
        static Shape of(List<Placed> blocks, BlockModels models) {
            int width = 0;
            int height = 0;
            int depth = 0;
            var somebody = Optional.<BlockPos>empty();
            var solid = new ArrayList<Placed>();
            for (var each : blocks) {
                width = Math.max(width, each.pos().getX() + 1);
                height = Math.max(height, each.pos().getY() + 1);
                depth = Math.max(depth, each.pos().getZ() + 1);
                if (each.state().is(Blocks.LIGHT)) somebody = Optional.of(each.pos());
                else solid.add(each);
            }
            return new Shape(models.surfaces(solid), width, height, depth, somebody);
        }
    }

    /** @param across from the middle of that wall, to the right */
    private record Spot(Passing passing, Shape shape, Direction wall, float across, float radius) {
        boolean isRoom() {
            return passing.what().thing() == Thing.ROOM;
        }
    }

    private record Voice(Said said, List<FormattedCharSequence> lines, float x, float z) {}

    private static final float EYES = 1.62F;
    /** Rooms on the same side are at least this far away from other things, in layers. */
    private static final int ROOM_NEEDS = 9;
    private static final int LONGEST_LINE = 130;
    private static final int LINE_HEIGHT = 10;
    private static final float LETTERS = 0.017F;
    private static final int PALE = 0xC4CCDC;
    private static final float TURNS_FROM = -2.6F;
    private static final float TURNS_UNTIL = 2.8F;
    private static final float TURNS = 98;
    private static final int WARM_CLOTH = 0xFFE8D2BC;

    private final FallScene scene;
    private final BlockModels models;
    private final HoodedModel hooded;
    private final Map<String, Shape> shapes = new HashMap<>();
    private final List<Passing> waiting;
    private final List<Said> unsaid;
    private final List<Spot> spots = new ArrayList<>();
    private final List<Voice> voices = new ArrayList<>();

    Passers(FallScene scene, BlockModels models, Map<String, List<Placed>> things) {
        this.scene = scene;
        this.models = models;
        hooded = new HoodedModel(Minecraft.getInstance().getEntityModels().bakeLayer(HoodedModel.LAYER));
        things.forEach((name, blocks) -> shapes.put(name, Shape.of(blocks, models)));
        waiting = new ArrayList<>(scene.passings());
        unsaid = new ArrayList<>(scene.whispers());
    }

    private static String fileOf(FallTimeline.Cue.Passes what) {
        return switch (what.thing()) {
            case LANTERN -> "fall_lantern";
            case DOOR -> "fall_door";
            case GATE -> "fall_gate";
            case ROOM -> "room_" + what.number();
        };
    }

    /** Everything appears where the player looks at that moment, or a little beside it, and stays there. */
    void tick(int tick, float yaw) {
        waiting.removeIf(passing -> {
            if (scene.appears(passing) > tick) return false;
            var shape = shapes.get(fileOf(passing.what()));
            if (shape != null) spots.add(place(passing, shape, yaw));
            return true;
        });
        spots.removeIf(spot -> scene.height(spot.passing(), tick) > FallScene.SEEN);
        unsaid.removeIf(said -> {
            if (said.tick() > tick) return false;
            voices.add(voice(said, yaw));
            return true;
        });
        voices.removeIf(voice -> scene.strength(voice.said(), tick) <= 0 && tick > voice.said().tick());
    }

    private Spot place(Passing passing, Shape shape, float yaw) {
        float angle = yaw + passing.what().angle();
        var wall = Direction.fromYRot(angle);
        float radius = scene.radius(passing.depth());
        if (passing.what().thing() == Thing.ROOM) {
            // Whatever was there before moves out of the way.
            spots.replaceAll(spot -> spot.wall() == wall && isClose(spot.passing(), passing) ? beside(spot) : spot);
            return new Spot(passing, shape, wall, 0, radius);
        }
        float across = radius * (float) Math.tan(Mth.wrapDegrees(angle - wall.toYRot()) * Mth.DEG_TO_RAD);
        float most = Math.max(0, radius - shape.width() / 2F);
        var spot = new Spot(passing, shape, wall, Math.clamp(across, -most, most), radius);
        boolean isInTheWay = spots.stream().anyMatch(other -> other.isRoom() && other.wall() == wall && isClose(other.passing(), passing));
        return isInTheWay ? beside(spot) : spot;
    }

    private static Spot beside(Spot spot) {
        if (spot.isRoom()) return spot;
        var wall = spot.passing().what().number() % 2 == 0 ? spot.wall().getClockWise() : spot.wall().getCounterClockWise();
        return new Spot(spot.passing(), spot.shape(), wall, spot.across(), spot.radius());
    }

    private static boolean isClose(Passing one, Passing other) {
        return Math.abs(one.depth() - other.depth()) < ROOM_NEEDS;
    }

    private Voice voice(Said said, float yaw) {
        float angle = (yaw + said.what().angle()) * Mth.DEG_TO_RAD;
        float x = -Mth.sin(angle);
        float z = Mth.cos(angle);
        // Not inside the wall.
        float room = (scene.radiusAt(said.tick()) - 0.3F) / Math.max(Math.abs(x), Math.abs(z));
        float away = Math.min(said.distance(), room);
        var text = said.what().wasSaid() ? said.what().text() : I18n.get(said.what().text());
        return new Voice(said, Minecraft.getInstance().font.split(Component.literal(text), LONGEST_LINE), x * away, z * away);
    }

    /** Where the newest of these whispers comes from. */
    Vec3 whereItIsSaid(FallTimeline.Cue.Whisper whisper, float tick) {
        return voices.stream().filter(voice -> voice.said().what().equals(whisper)).findFirst()
                .map(voice -> new Vec3(voice.x(), EYES + scene.height(voice.said(), tick), voice.z())).orElse(new Vec3(0, 0, 0));
    }

    /** Whether a room is there instead of this part of the wall. */
    boolean isInFrontOf(int layer, Direction wall, float across) {
        for (var spot : spots) {
            if (!spot.isRoom() || spot.wall() != wall) continue;
            int up = spot.passing().depth() - layer;
            if (up >= 0 && up < spot.shape().height() && Math.abs(across - spot.across()) < spot.shape().width() / 2F) return true;
        }
        return false;
    }

    List<Lamp> lamps(float tick) {
        return spots.stream().filter(spot -> spot.passing().what().thing() != Thing.GATE).map(spot -> {
            float height = scene.height(spot.passing(), tick);
            var along = spot.wall().getClockWise();
            float away = spot.radius() - (spot.isRoom() ? -0.6F : 1.5F);
            float x = spot.wall().getStepX() * away + along.getStepX() * spot.across();
            float z = spot.wall().getStepZ() * away + along.getStepZ() * spot.across();
            return switch (spot.passing().what().thing()) {
                case ROOM -> new Lamp(x, height + 1.6F, z, 4.4F, 1, spot.passing().what().number() == 3 ? Lamp.RED_PAPER : Lamp.PAPER);
                case LANTERN -> new Lamp(x, height + 1.1F, z, 3.2F, 0.85F, Lamp.RED_PAPER);
                default -> new Lamp(x, height + EYES, z, 2.2F, 0.45F, Lamp.PAPER);
            };
        }).toList();
    }

    // Drawing

    void draw(SubmitNodeCollector collector, PoseStack pose, float tick, Quaternionf camera) {
        for (var spot : spots) {
            pose.pushPose();
            pose.rotateDegrees(Axis.YP, 180 - spot.wall().toYRot());
            float height = scene.height(spot.passing(), tick);
            if (spot.isRoom()) room(collector, pose, spot, height, tick);
            else thing(collector, pose, spot, height);
            pose.popPose();
        }
        for (var voice : voices) whisper(collector, pose, voice, tick, camera);
    }

    private void thing(SubmitNodeCollector collector, PoseStack pose, Spot spot, float height) {
        var shape = spot.shape();
        // A lantern hangs on a pole. The others stand a little out of the wall.
        float inTheWall = spot.passing().what().thing() == Thing.LANTERN ? 0 : shape.depth() - 1.05F;
        pose.translate(spot.across(), height + EYES, -spot.radius() - inTheWall);
        pose.rotateDegrees(Axis.ZP, spot.passing().what().tilt());
        pose.translate(-shape.width() / 2F, -shape.height() / 2F, 0);
        boolean isGate = spot.passing().what().thing() == Thing.GATE;
        float near = (float) Math.exp(-height * height / 90);
        float shine = isGate ? 0.85F * near : 0.75F;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutoutCull(TextureAtlas.LOCATION_BLOCKS), (at, buffer) -> {
            var stack = new PoseStack();
            stack.last().set(at);
            models.draw(stack, buffer, shape.surfaces(), isGate ? -1 : Lamp.PAPER, (x, y, z) -> shine);
        });
    }

    private void room(SubmitNodeCollector collector, PoseStack pose, Spot spot, float height, float tick) {
        var shape = spot.shape();
        // One layer of it is the floor. In front, it's just before the stones.
        pose.translate(spot.across() - shape.width() / 2F, height - 1, -spot.radius() - shape.depth() + 0.03F);
        float lampX = shape.width() / 2F;
        float lampY = shape.height() - 1.6F;
        float lampZ = shape.depth() / 2F;
        int tint = spot.passing().what().number() == 3 ? Lamp.RED_PAPER : Lamp.PAPER;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutoutCull(TextureAtlas.LOCATION_BLOCKS), (at, buffer) -> {
            var stack = new PoseStack();
            stack.last().set(at);
            models.draw(stack, buffer, shape.surfaces(), tint, (x, y, z) -> {
                float away = Mth.square(x - lampX) + Mth.square(y - lampY) + Mth.square(z - lampZ);
                return 0.3F + 0.75F / (1 + away / 7);
            });
        });
        shape.somebody().ifPresent(pos -> {
            pose.pushPose();
            pose.translate(pos.getX() + 0.5F, pos.getY(), pos.getZ() + 0.5F);
            pose.scale(-1, -1, 1);
            pose.translate(0, -1.501F, 0);
            collector.submitModel(hooded, somebody(spot.passing(), height, tick), pose, RenderTypes.entityCutout(HoodedModel.TEXTURE), LightCoordsUtil.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, WARM_CLOTH, null, 0);
            pose.popPose();
        });
    }

    /** They look away. Only the last one has begun to turn. */
    private static HoodedModel.State somebody(Passing passing, float height, float tick) {
        var state = new HoodedModel.State();
        state.ageInTicks = tick;
        state.xRot = 6;
        if (passing.what().number() == FallTimeline.ROOMS) {
            float part = Math.clamp((height - TURNS_FROM) / (TURNS_UNTIL - TURNS_FROM), 0, 1);
            state.yRot = TURNS * part * part * (3 - 2 * part);
        }
        return state;
    }

    private void whisper(SubmitNodeCollector collector, PoseStack pose, Voice voice, float tick, Quaternionf camera) {
        float strength = scene.strength(voice.said(), tick);
        if (strength < 0.05F) return;
        var font = Minecraft.getInstance().font;
        pose.pushPose();
        pose.translate(voice.x(), EYES + scene.height(voice.said(), tick), voice.z());
        pose.mulPose(new Matrix4f().rotation(camera));
        pose.scale(LETTERS, -LETTERS, LETTERS);
        float y = -LINE_HEIGHT * voice.lines().size() / 2F;
        for (var line : voice.lines()) {
            collector.submitText(pose, -font.width(line) / 2F, y, line, false, Font.DisplayMode.SEE_THROUGH,
                    LightCoordsUtil.FULL_BRIGHT, ARGB.color(0.72F * strength, PALE), 0, 0);
            y += LINE_HEIGHT;
        }
        pose.popPose();
    }
}

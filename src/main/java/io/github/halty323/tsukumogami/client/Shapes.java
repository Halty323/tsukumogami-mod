package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.joml.Vector3f;

/** Draws the moving parts of machines: block models at any place and angle, and single pictures. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
public final class Shapes {
    static final int[] NO_TINT = new int[0];
    private static final long ALWAYS_THE_SAME_LOOK = 42;
    /** Parts that are no blocks, by the names of their files in {@code models/block}. */
    private static final Map<String, StandaloneModelKey<BlockStateModelPart>> PARTS = new HashMap<>();

    static {
        for (var name : List.of("pounder_hammer", "rolling_cup")) PARTS.put(name, new StandaloneModelKey<>(() -> Tsukumogami.ID + " " + name));
    }

    private Shapes() {}

    @SubscribeEvent
    static void loadParts(ModelEvent.RegisterStandalone event) {
        PARTS.forEach((name, key) -> event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(Tsukumogami.id("block/" + name))));
    }

    public static void submitPart(SubmitNodeCollector collector, PoseStack pose, String name, int light) {
        submit(collector, pose, List.of(Minecraft.getInstance().getModelManager().getStandaloneModel(PARTS.get(name))), light);
    }

    static void submitBlock(SubmitNodeCollector collector, PoseStack pose, BlockState state, int light) {
        var parts = new ArrayList<BlockStateModelPart>();
        Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state)
                .collectParts(RandomSource.create(ALWAYS_THE_SAME_LOOK), parts);
        submit(collector, pose, parts, light);
    }

    private static void submit(SubmitNodeCollector collector, PoseStack pose, List<BlockStateModelPart> parts, int light) {
        collector.submitBlockModel(pose, RenderTypes.entityCutoutCull(TextureAtlas.LOCATION_BLOCKS), parts, NO_TINT, light, OverlayTexture.NO_OVERLAY, 0);
    }

    /** A picture that is part of the blocks' atlas, such as fire or water. */
    static TextureAtlasSprite blockSprite(SpriteGetter sprites, String name) {
        return sprites.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, Identifier.withDefaultNamespace("block/" + name)));
    }

    /** Where on a texture a picture is. */
    record Uv(float u0, float v0, float u1, float v1) {
        static final Uv ALL = new Uv(0, 0, 1, 1);

        static Uv of(TextureAtlasSprite sprite) {
            return new Uv(sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1());
        }

        float middleU() {
            return (u0 + u1) / 2;
        }

        float middleV() {
            return (v0 + v1) / 2;
        }

        /** Only the left and upper part of it. */
        Uv part(float width, float height) {
            return new Uv(u0, v0, u0 + (u1 - u0) * width, v0 + (v1 - v0) * height);
        }
    }

    /**
     * A flat picture.
     *
     * @param corner the lower left corner
     * @param right  from there to the lower right one
     * @param up     from there to the upper left one
     */
    static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vector3f corner, Vector3f right, Vector3f up, Uv uv, int color, int light) {
        quad(pose, buffer, corner, right, up, uv, color, light, OverlayTexture.NO_OVERLAY);
    }

    /** @param overlay turns those red who have just been hurt */
    static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vector3f corner, Vector3f right, Vector3f up, Uv uv, int color, int light, int overlay) {
        var normal = pose.transformNormal(right.cross(up, new Vector3f()).normalize(), new Vector3f());
        vertex(pose, buffer, corner, uv.u0, uv.v1, color, light, overlay, normal);
        vertex(pose, buffer, corner.add(right, new Vector3f()), uv.u1, uv.v1, color, light, overlay, normal);
        vertex(pose, buffer, corner.add(right, new Vector3f()).add(up), uv.u1, uv.v0, color, light, overlay, normal);
        vertex(pose, buffer, corner.add(up, new Vector3f()), uv.u0, uv.v0, color, light, overlay, normal);
    }

    /** A picture with any four corners: lower left, lower right, upper right, upper left. */
    static void face(PoseStack.Pose pose, VertexConsumer buffer, Vector3f lowLeft, Vector3f lowRight, Vector3f highRight, Vector3f highLeft,
                     Uv uv, int color, int lightLeft, int lightRight) {
        var normal = pose.transformNormal(lowRight.sub(lowLeft, new Vector3f()).cross(highLeft.sub(lowLeft, new Vector3f())).normalize(), new Vector3f());
        vertex(pose, buffer, lowLeft, uv.u0, uv.v1, color, lightLeft, OverlayTexture.NO_OVERLAY, normal);
        vertex(pose, buffer, lowRight, uv.u1, uv.v1, color, lightRight, OverlayTexture.NO_OVERLAY, normal);
        vertex(pose, buffer, highRight, uv.u1, uv.v0, color, lightRight, OverlayTexture.NO_OVERLAY, normal);
        vertex(pose, buffer, highLeft, uv.u0, uv.v0, color, lightLeft, OverlayTexture.NO_OVERLAY, normal);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, int color, int light, int overlay, Vector3f normal) {
        var place = pose.pose().transformPosition(at, new Vector3f());
        buffer.addVertex(place.x(), place.y(), place.z(), color, u, v, overlay, light, normal.x(), normal.y(), normal.z());
    }

    /** One side of a block, a little in front of it. The block starts at {@code x}, {@code y}, {@code z}. */
    static void side(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, Direction side, float out, int color, int light) {
        float low = -out;
        float high = 1 + out;
        switch (side) {
            case NORTH -> quad(pose, buffer, new Vector3f(x + 1, y, z + low), new Vector3f(-1, 0, 0), new Vector3f(0, 1, 0), Uv.ALL, color, light);
            case SOUTH -> quad(pose, buffer, new Vector3f(x, y, z + high), new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), Uv.ALL, color, light);
            case WEST -> quad(pose, buffer, new Vector3f(x + low, y, z), new Vector3f(0, 0, 1), new Vector3f(0, 1, 0), Uv.ALL, color, light);
            case EAST -> quad(pose, buffer, new Vector3f(x + high, y, z + 1), new Vector3f(0, 0, -1), new Vector3f(0, 1, 0), Uv.ALL, color, light);
            case UP -> quad(pose, buffer, new Vector3f(x, y + high, z + 1), new Vector3f(1, 0, 0), new Vector3f(0, 0, -1), Uv.ALL, color, light);
            case DOWN -> quad(pose, buffer, new Vector3f(x, y + low, z), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), Uv.ALL, color, light);
        }
    }
}

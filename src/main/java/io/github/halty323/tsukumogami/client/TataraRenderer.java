package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.Shapes.Uv;
import io.github.halty323.tsukumogami.game.machine.BookMachineBlock;
import io.github.halty323.tsukumogami.game.machine.TataraBlock;
import io.github.halty323.tsukumogami.game.machine.TataraBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The fire in a tatara: coals at the bottom of the tub, flames that reach out of it, and walls that glow the hotter it gets. */
final class TataraRenderer implements BlockEntityRenderer<TataraBlockEntity, TataraRenderer.State> {
    private static final Identifier GLOW = Tsukumogami.id("textures/entity/tatara_glow.png");
    private static final Identifier COALS = Tsukumogami.id("textures/entity/tatara_coals.png");
    private static final Identifier HOT_COALS = Tsukumogami.id("textures/entity/tatara_coals_on.png");
    private static final float IN_FRONT = 0.003F;
    /** The surface of the coals, seen from the core. */
    private static final float COALS_Y = 1.45F;
    private static final int FLAMES = 5;

    /** One side of one brick that can be seen. */
    private record Side(int x, int y, int z, Direction direction) {}

    static final class State extends BlockEntityRenderState {
        List<Side> sides = List.of();
        Direction back = Direction.SOUTH;
        boolean complete;
        boolean lit;
        float warmth;
        boolean air;
        float time;
    }

    private final Map<Map<BlockPos, BlockState>, List<Side>> sidesOf = new WeakHashMap<>();
    private final SpriteGetter sprites;

    TataraRenderer(BlockEntityRendererProvider.Context context) {
        sprites = context.sprites();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public AABB getRenderBoundingBox(TataraBlockEntity tatara) {
        return new AABB(tatara.getBlockPos()).inflate(3, 0, 3).expandTowards(0, 4, 0);
    }

    @Override
    public void extractRenderState(TataraBlockEntity tatara, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(tatara, state, partialTicks, camera, breaking);
        var core = tatara.getBlockPos();
        state.complete = tatara.wasComplete();
        state.sides = sidesOf.computeIfAbsent(tatara.machine(), machine -> sides(core, machine));
        state.back = tatara.getBlockState().getValue(BookMachineBlock.FACING).getOpposite();
        state.lit = tatara.getBlockState().getValue(TataraBlock.LIT);
        state.warmth = tatara.heat().share();
        state.air = tatara.heat().airTicks() > 0;
        state.time = tatara.getLevel() == null ? 0 : tatara.getLevel().getGameTime() % 24_000 + partialTicks;
    }

    private static List<Side> sides(BlockPos core, Map<BlockPos, BlockState> machine) {
        var sides = new ArrayList<Side>();
        machine.forEach((pos, state) -> {
            if (!state.is(Blocks.MUD_BRICKS)) return;
            var at = pos.subtract(core);
            for (var direction : Direction.values()) {
                var beside = pos.relative(direction);
                boolean hidden = beside.equals(core) || machine.containsKey(beside) && machine.get(beside).is(Blocks.MUD_BRICKS);
                if (!hidden && direction != Direction.DOWN) sides.add(new Side(at.getX(), at.getY(), at.getZ(), direction));
            }
        });
        return sides;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.complete) return;
        submitCoals(state, pose, collector);
        float glow = state.warmth * (0.75F + 0.15F * wave(state.time, 37) + 0.1F * wave(state.time, 11));
        if (glow > 0.02F) {
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(GLOW), (at, buffer) -> {
                int color = ARGB.white(Math.min(1, glow));
                for (var side : state.sides) {
                    Shapes.side(at, buffer, side.x(), side.y(), side.z(), side.direction(), IN_FRONT, color, LightCoordsUtil.FULL_BRIGHT);
                }
            });
        }
        if (state.lit) {
            var fire = Uv.of(Shapes.blockSprite(sprites, "fire_0"));
            var otherFire = Uv.of(Shapes.blockSprite(sprites, "fire_1"));
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(TextureAtlas.LOCATION_BLOCKS),
                    (at, buffer) -> flames(state, at, buffer, fire, otherFire));
        }
    }

    private static float wave(float time, float ticks) {
        return (float) Math.sin(time / ticks * 2 * Math.PI);
    }

    /** From the core's corner to a place in the tub: {@code along} is from -1.5 to 1.5 and {@code across} from -0.5 to 0.5. */
    private static Vector3f inTub(State state, float along, float y, float across) {
        var right = state.back.getClockWise();
        return new Vector3f(0.5F + state.back.getStepX() * (1 + across) + right.getStepX() * along, y,
                0.5F + state.back.getStepZ() * (1 + across) + right.getStepZ() * along);
    }

    private static void submitCoals(State state, PoseStack pose, SubmitNodeCollector collector) {
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(COALS), (at, buffer) -> coals(state, at, buffer, COALS_Y, -1, state.lightCoords));
        float hot = Math.min(1, state.warmth * 1.5F + (state.lit ? 0.6F : 0)) * (0.92F + 0.08F * wave(state.time, 23));
        if (hot <= 0) return;
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(HOT_COALS),
                (at, buffer) -> coals(state, at, buffer, COALS_Y + IN_FRONT, ARGB.white(hot), LightCoordsUtil.FULL_BRIGHT));
    }

    private static void coals(State state, PoseStack.Pose at, VertexConsumer buffer, float y, int color, int light) {
        for (int i = -1; i <= 1; i++) {
            var corner = inTub(state, i + 0.5F, y, -0.5F);
            var right = inTub(state, i - 0.5F, y, -0.5F).sub(corner);
            var up = inTub(state, i + 0.5F, y, 0.5F).sub(corner);
            Shapes.quad(at, buffer, corner, right, up, Uv.ALL, color, light);
            Shapes.quad(at, buffer, new Vector3f(corner).add(right), new Vector3f(right).negate(), up, Uv.ALL, color, light);
        }
    }

    private static void flames(State state, PoseStack.Pose at, VertexConsumer buffer, Uv fire, Uv otherFire) {
        for (int i = 0; i < FLAMES; i++) {
            float along = (i - (FLAMES - 1) / 2F) * 0.58F;
            float height = (0.9F + state.warmth + (state.air ? 0.8F : 0)) * (1 + 0.12F * wave(state.time + i * 13, 17 + 3 * i)) * (i % 2 == 0 ? 1 : 0.75F);
            float width = 0.42F;
            var uv = i % 2 == 0 ? fire : otherFire;
            int color = ARGB.white(0.9F);
            for (int turn = 0; turn < 2; turn++) {
                float dx = turn == 0 ? width : -width;
                var from = inTub(state, along - dx, COALS_Y - 0.05F, -width);
                var to = inTub(state, along + dx, COALS_Y - 0.05F, width);
                var right = to.sub(from, new Vector3f());
                Shapes.quad(at, buffer, from, right, new Vector3f(0, height, 0), uv, color, LightCoordsUtil.FULL_BRIGHT);
                Shapes.quad(at, buffer, to, right.negate(new Vector3f()), new Vector3f(0, height, 0), uv, color, LightCoordsUtil.FULL_BRIGHT);
            }
        }
    }
}

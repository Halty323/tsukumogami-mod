package io.github.halty323.tsukumogami.client;

import com.google.common.base.Suppliers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.Shapes.Uv;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The spirit on its stand, the rope with paper zigzags around everything it looks after, and all the paper and the rain that work in there. */
final class RopeRenderer extends SeatRenderer<YorishiroBlockEntity, RopeRenderer.State> {
    private static final Identifier ROPE = Tsukumogami.id("textures/entity/shimenawa.png");
    private static final Identifier PAPER = Tsukumogami.id("textures/entity/shide.png");
    private static final float ON_STAND = 1.05F;
    private static final int TICKS_BETWEEN_LOOKS = 20;
    /** So that it doesn't stick in the walls. */
    private static final float OFF_THE_WALL = 0.16F;
    private static final float BELOW_THE_TOP = 0.3F;
    private static final float SPAN = 5;
    private static final float PIECE = 0.5F;
    private static final float THIN = 0.05F;
    private static final float THICK = 0.12F;
    private static final float PAPER_WIDTH = 0.4F;
    private static final float PAPER_HEIGHT = 0.8F;

    /** A point on the rope, seen from the stand. */
    private record Point(Vector3f at, float radius, int light) {}

    /** @param along the direction of the rope there */
    private record Paper(Vector3f at, Vector3f along, int light, float phase) {}

    private record Rope(List<List<Point>> sides, List<Paper> papers, long seenAt) {
        static final Rope NONE = new Rope(List.of(), List.of(), 0);
    }

    static final class State extends SeatRenderer.State {
        Rope rope = Rope.NONE;
        float time;
        final CraneRenderer.State cranes = new CraneRenderer.State();
        final PaperFigureRenderer.State figures = new PaperFigureRenderer.State();
        final RainRenderer.State rain = new RainRenderer.State();
        final MirrorGlass.State glass = new MirrorGlass.State();
    }

    private static final Supplier<ItemStack> SECOND_SANDAL = Suppliers.memoize(() -> new ItemStack(ModItems.OLD_SANDALS.get()));

    private final CraneRenderer cranes;
    private final PaperFigureRenderer figures;
    private final RainRenderer rain = new RainRenderer();
    private final MirrorGlass glass;
    private final Map<YorishiroBlockEntity, Rope> ropes = new WeakHashMap<>();

    RopeRenderer(BlockEntityRendererProvider.Context context) {
        super(context, State::new, ON_STAND);
        cranes = new CraneRenderer(context);
        figures = new PaperFigureRenderer(context);
        glass = new MirrorGlass(context.itemModelResolver());
    }

    /** The second sandal has no spirit, so there's no real item for it. */
    @Override
    protected ItemStack shown(YorishiroBlockEntity stand) {
        return stand.hasTwin() ? SECOND_SANDAL.get() : super.shown(stand);
    }

    /** The rope is far away from its stand, so it's still there when nobody looks at the stand. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 112;
    }

    @Override
    public AABB getRenderBoundingBox(YorishiroBlockEntity stand) {
        var seat = super.getRenderBoundingBox(stand);
        var itself = CraneShows.bounds(stand.getBlockPos()).map(seat::minmax).orElse(seat);
        return stand.rope().map(rope -> AABB.of(rope).inflate(1).minmax(itself)).orElse(itself);
    }

    @Override
    public void extractRenderState(YorishiroBlockEntity stand, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(stand, state, partialTicks, camera, breaking);
        cranes.extract(stand, state.cranes, partialTicks);
        figures.extract(stand, state.figures, partialTicks);
        rain.extract(stand, state.rain, partialTicks, camera);
        glass.extract(stand, state.glass, state, ON_STAND, partialTicks);
        var level = stand.getLevel();
        if (level == null || stand.rope().isEmpty()) {
            state.rope = Rope.NONE;
            return;
        }
        long now = level.getGameTime();
        state.time = now % 24_000 + partialTicks;
        var known = ropes.get(stand);
        if (known == null || now - known.seenAt() >= TICKS_BETWEEN_LOOKS || now < known.seenAt()) {
            known = measure(level, stand.getBlockPos(), stand.rope().get(), now);
            ropes.put(stand, known);
        }
        state.rope = known;
    }

    // Where it hangs

    /** Along the inside of walls, or around the outside where there are none. */
    private static Rope measure(Level level, BlockPos stand, BoundingBox box, long now) {
        int top = isWall(level, box.getXSpan() * box.getZSpan(), 7, i ->
                new BlockPos(box.minX() + i % box.getXSpan(), box.maxY(), box.minZ() + i / box.getXSpan())) ? box.maxY() - 1 : box.maxY();
        float y = Math.max(top, box.minY()) + 1 - BELOW_THE_TOP - stand.getY();
        int row = Math.max(top, box.minY());
        float west = wall(level, box.getZSpan(), i -> new BlockPos(box.minX(), row, box.minZ() + i), Direction.WEST) - stand.getX();
        float east = wall(level, box.getZSpan(), i -> new BlockPos(box.maxX(), row, box.minZ() + i), Direction.EAST) - stand.getX();
        float north = wall(level, box.getXSpan(), i -> new BlockPos(box.minX() + i, row, box.minZ()), Direction.NORTH) - stand.getZ();
        float south = wall(level, box.getXSpan(), i -> new BlockPos(box.minX() + i, row, box.maxZ()), Direction.SOUTH) - stand.getZ();
        var corners = List.of(new Vector3f(west, y, north), new Vector3f(east, y, north), new Vector3f(east, y, south), new Vector3f(west, y, south));
        var sides = new ArrayList<List<Point>>();
        var papers = new ArrayList<Paper>();
        for (int i = 0; i < corners.size(); i++) {
            sides.add(side(level, stand, corners.get(i), corners.get((i + 1) % corners.size()), papers));
        }
        return new Rope(sides, papers, now);
    }

    private static boolean isWall(Level level, int blocks, int step, IntFunction<BlockPos> block) {
        int solid = 0;
        int seen = 0;
        for (int i = 0; i < blocks; i += step) {
            seen++;
            if (level.getBlockState(block.apply(i)).isSolidRender()) solid++;
        }
        return solid * 2 > seen;
    }

    /** The wall can be the last row inside the box or the first row outside of it. */
    private static float wall(Level level, int blocks, IntFunction<BlockPos> block, Direction side) {
        int inwards = -side.getAxisDirection().getStep();
        int outside = block.apply(0).get(side.getAxis()) + (inwards < 0 ? 1 : 0);
        if (isWall(level, blocks, 1, block)) return outside + inwards * (1 + OFF_THE_WALL);
        return isWall(level, blocks, 1, i -> block.apply(i).relative(side)) ? outside + inwards * OFF_THE_WALL : outside - inwards * OFF_THE_WALL;
    }

    private static List<Point> side(Level level, BlockPos stand, Vector3f from, Vector3f to, List<Paper> papers) {
        var along = to.sub(from, new Vector3f());
        float length = along.length();
        int spans = Math.max(1, Math.round(length / SPAN));
        int pieces = Math.max(4, Math.round(length / spans / PIECE));
        float sag = Math.min(0.4F, length / spans * 0.08F);
        var points = new ArrayList<Point>();
        for (int i = 0; i <= spans * pieces; i++) {
            float part = i % pieces / (float) pieces;
            float bow = 4 * part * (1 - part);
            var at = along.mul(i / (float) (spans * pieces), new Vector3f()).add(from).sub(0, sag * bow, 0);
            int light = LightCoordsUtil.getLightCoords(level, BlockPos.containing(at.x + stand.getX(), at.y + stand.getY(), at.z + stand.getZ()));
            points.add(new Point(at, THIN + (THICK - THIN) * bow, light));
            boolean hasPaper = pieces < 8 ? i % pieces == pieces / 2 : i % pieces == pieces / 4 || i % pieces == pieces - pieces / 4;
            if (hasPaper) papers.add(new Paper(at, along.normalize(new Vector3f()), light, papers.size() * 1.7F));
        }
        return points;
    }

    // Drawing

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        cranes.submit(state.cranes, pose, collector, camera);
        figures.submit(state.figures, pose, collector);
        rain.submit(state.rain, pose, collector);
        glass.submit(state.glass, pose, collector);
        if (state.rope.sides().isEmpty()) return;
        var rope = state.rope;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(ROPE), (at, buffer) -> {
            for (var side : rope.sides()) {
                for (int i = 0; i + 1 < side.size(); i++) piece(at, buffer, side.get(i), side.get(i + 1));
            }
        });
        float time = state.time;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(PAPER), (at, buffer) -> {
            for (var paper : rope.papers()) paper(at, buffer, paper, time);
        });
    }

    /** Four sides around a short straight piece. */
    private static void piece(PoseStack.Pose pose, VertexConsumer buffer, Point from, Point to) {
        var along = to.at().sub(from.at(), new Vector3f()).normalize();
        var beside = along.cross(0, 1, 0, new Vector3f()).normalize();
        var above = beside.cross(along, new Vector3f());
        var around = List.of(beside, above, beside.negate(new Vector3f()), above.negate(new Vector3f()));
        for (int i = 0; i < around.size(); i++) {
            var low = around.get(i);
            var high = around.get((i + 1) % around.size());
            Shapes.face(pose, buffer, on(from, low), on(to, low), on(to, high), on(from, high), Uv.ALL, -1, from.light(), to.light());
        }
    }

    private static Vector3f on(Point point, Vector3f direction) {
        return direction.mul(point.radius(), new Vector3f()).add(point.at());
    }

    private static void paper(PoseStack.Pose pose, VertexConsumer buffer, Paper paper, float time) {
        double swing = 0.12 * Math.sin(time * Math.PI / 50 + paper.phase());
        var beside = paper.along().cross(0, 1, 0, new Vector3f());
        var down = new Vector3f(0, (float) -Math.cos(swing), 0).add(beside.mul((float) Math.sin(swing), new Vector3f())).mul(PAPER_HEIGHT);
        var right = paper.along().mul(PAPER_WIDTH, new Vector3f());
        var corner = right.mul(-0.5F, new Vector3f()).add(paper.at()).add(down);
        Shapes.quad(pose, buffer, corner, right, down.negate(new Vector3f()), Uv.ALL, -1, paper.light());
    }
}

package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.Shapes.Uv;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;

/** The rain of an umbrella. It falls from the ceiling to the floor, and nowhere else. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class RainRenderer {
    private static final Identifier RAIN = Identifier.withDefaultNamespace("textures/environment/rain.png");
    private static final int SEEN = 14;
    private static final int TICKS_BETWEEN_LOOKS = 20;
    /** How many blocks one picture covers. */
    private static final float PICTURE = 4;
    private static final float SPEED = 0.55F;
    private static final int COLOR = 0xFFFFFF;
    private static final float DENSITY = 150;
    private static final int TICKS_PER_SOUND = 34;
    private static final float VOLUME = 0.09F;

    /** A free space above one block, with its bottom and top. */
    private record Column(int x, int z, float bottom, float top, int light) {}

    private record Clouds(List<Column> columns, BlockPos around, long seenAt) {}

    /** One column as it's drawn, seen from the stand. */
    private record Streak(float x, float z, float bottom, float top, float acrossX, float acrossZ, float phase, int color, int light) {}

    static final class State {
        List<Streak> streaks = List.of();
        float time;
    }

    private static final Map<YorishiroBlockEntity, Clouds> CLOUDS = new WeakHashMap<>();

    void extract(YorishiroBlockEntity stand, State state, float partialTicks, Vec3 camera) {
        var level = stand.getLevel();
        if (level == null || stand.rain().isEmpty() || stand.rain().stream().noneMatch(area -> isNear(area, camera))) {
            state.streaks = List.of();
            CLOUDS.remove(stand);
            return;
        }
        long now = level.getGameTime();
        state.time = now % 24_000 + partialTicks;
        var around = BlockPos.containing(camera);
        var known = CLOUDS.get(stand);
        if (known == null || now - known.seenAt() >= TICKS_BETWEEN_LOOKS || now < known.seenAt() || !known.around().closerThan(around, 3)) {
            known = new Clouds(look(level, stand.rain(), around), around, now);
            CLOUDS.put(stand, known);
        }
        state.streaks = known.columns().stream().map(column -> streak(column, stand.getBlockPos(), camera)).filter(streak -> streak.color() != 0).toList();
    }

    private static boolean isNear(BoundingBox area, Vec3 camera) {
        return area.inflatedBy(SEEN).isInside(BlockPos.containing(camera));
    }

    private static List<Column> look(Level level, List<BoundingBox> areas, BlockPos around) {
        var columns = new ArrayList<Column>();
        var at = new BlockPos.MutableBlockPos();
        for (int x = around.getX() - SEEN; x <= around.getX() + SEEN; x++) {
            for (int z = around.getZ() - SEEN; z <= around.getZ() + SEEN; z++) {
                int done = Integer.MAX_VALUE;
                for (var area : areas) {
                    if (x < area.minX() || x > area.maxX() || z < area.minZ() || z > area.maxZ() || done <= area.maxY()) continue;
                    done = area.minY();
                    int top = Integer.MIN_VALUE;
                    for (int y = area.maxY(); y >= area.minY() - 1; y--) {
                        boolean isFree = y >= area.minY() && isFree(level, at.set(x, y, z));
                        if (isFree && top == Integer.MIN_VALUE) top = y + 1;
                        if (isFree || top == Integer.MIN_VALUE) continue;
                        if (top - y - 1 >= 2) columns.add(new Column(x, z, y + 1, top, LightCoordsUtil.getLightCoords(level, at.set(x, y + 1, z))));
                        top = Integer.MIN_VALUE;
                    }
                }
            }
        }
        return columns;
    }

    private static boolean isFree(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.isAir() || state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }

    /** Always turned to whoever looks, and fading far away. */
    private static Streak streak(Column column, BlockPos stand, Vec3 camera) {
        double dx = column.x() + 0.5 - camera.x;
        double dz = column.z() + 0.5 - camera.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        int random = (column.x() * 31 + column.z()) * 17 & 63;
        float alpha = (float) (1 - distance / SEEN) * DENSITY;
        // Only two of three, so that it's gentle.
        int color = alpha <= 4 || random % 3 == 0 || distance < 0.7 ? 0 : (int) alpha << 24 | COLOR;
        return new Streak(column.x() + 0.5F - stand.getX(), column.z() + 0.5F - stand.getZ(), column.bottom() - stand.getY(), column.top() - stand.getY(),
                (float) (-dz / Math.max(distance, 0.1)), (float) (dx / Math.max(distance, 0.1)), random / 64F * PICTURE, color, column.light());
    }

    void submit(State state, PoseStack pose, SubmitNodeCollector collector) {
        if (state.streaks.isEmpty()) return;
        var streaks = state.streaks;
        float fallen = state.time * SPEED;
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(RAIN), (at, buffer) -> {
            for (var streak : streaks) draw(at, buffer, streak, fallen);
        });
    }

    /** In pieces, because the picture repeats. */
    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, Streak streak, float fallen) {
        var right = new Vector3f(streak.acrossX(), 0, streak.acrossZ());
        float start = Mth.positiveModulo(fallen + streak.phase(), PICTURE);
        for (float top = streak.top(); top > streak.bottom() + 0.01F; ) {
            float from = Mth.positiveModulo(streak.top() - top - start, PICTURE);
            float height = Math.min(top - streak.bottom(), PICTURE - from);
            if (height < 0.01F) height = Math.min(top - streak.bottom(), PICTURE);
            var corner = new Vector3f(streak.x() - right.x / 2, top - height, streak.z() - right.z / 2);
            var uv = new Uv(0, from / PICTURE, 1, Math.min(1, (from + height) / PICTURE));
            Shapes.quad(pose, buffer, corner, right, new Vector3f(0, height, 0), uv, streak.color(), streak.light());
            top -= height;
        }
    }

    /** Drops on the floor, and their sound. */
    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || minecraft.isPaused()) return;
        CLOUDS.forEach((stand, clouds) -> {
            if (stand.isRemoved() || stand.getLevel() != level || clouds.columns().isEmpty()) return;
            var random = level.getRandom();
            for (int i = 0; i < 1 + clouds.columns().size() / 24; i++) {
                var column = clouds.columns().get(random.nextInt(clouds.columns().size()));
                level.addParticle(ParticleTypes.RAIN, column.x() + random.nextDouble(), column.bottom() + 0.1, column.z() + random.nextDouble(), 0, 0, 0);
            }
            if (level.getGameTime() % TICKS_PER_SOUND != 0) return;
            var column = clouds.columns().get(random.nextInt(clouds.columns().size()));
            level.playLocalSound(column.x(), column.bottom(), column.z(), SoundEvents.WEATHER_RAIN, SoundSource.WEATHER, VOLUME, 1.1F, false);
        });
    }
}

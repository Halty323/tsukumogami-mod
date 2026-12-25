package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.client.Shapes.Uv;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import io.github.halty323.tsukumogami.game.machine.copy.BehindGlass;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * What can be seen in the glass of a mirror on its stand: whoever stands in front of it, a moment too late, and faintly the things that wait on the
 * other side.
 */
final class MirrorGlass {
    /** The glass is above the middle of the picture. */
    private static final float GLASS_Y = 0.12F;
    private static final float FACE = 0.26F;
    private static final float THING = 0.2F;
    private static final float IN_FRONT = 0.045F;
    private static final double SEES = 5;
    private static final float CATCHES_UP = 0.045F;
    private static final float FADES = 0.03F;
    private static final int MOST_VISIBLE = 150;
    private static final int THING_VISIBLE = 105;
    /** The front of the head, and the hat over it. */
    private static final Uv HEAD = new Uv(16 / 64F, 8 / 64F, 8 / 64F, 16 / 64F);
    private static final Uv HAT = new Uv(48 / 64F, 8 / 64F, 40 / 64F, 16 / 64F);

    /** What the mirror still sees. */
    private static final class Memory {
        float yaw;
        float visible;
        double time;
        @Nullable Identifier skin;
    }

    static final class State {
        boolean isMirror;
        float yaw;
        float height;
        float late;
        float visible;
        float time;
        int light;
        @Nullable Identifier skin;
        @Nullable TextureAtlasSprite thing;
    }

    private final ItemModelResolver models;
    private final Map<YorishiroBlockEntity, Memory> memories = new WeakHashMap<>();
    private final ItemStackRenderState scratch = new ItemStackRenderState();

    MirrorGlass(ItemModelResolver models) {
        this.models = models;
    }

    void extract(YorishiroBlockEntity stand, State state, SeatRenderer.State seat, float height, float partialTicks) {
        var level = stand.getLevel();
        state.isMirror = level != null && SpiritItems.spiritOf(stand.item()).filter(spirit -> spirit.kind() == SpiritKind.MIRROR).isPresent();
        if (!state.isMirror) {
            memories.remove(stand);
            return;
        }
        var memory = memories.computeIfAbsent(stand, key -> new Memory());
        double now = level.getGameTime() + partialTicks;
        float passed = (float) Math.clamp(now - memory.time, 0, 20);
        memory.time = now;
        var middle = Vec3.atCenterOf(stand.getBlockPos());
        boolean isSeen = level.getNearestPlayer(middle.x, middle.y, middle.z, SEES, player -> !player.isSpectator() && !player.isInvisible()) instanceof AbstractClientPlayer player
                && look(memory, player, middle, passed);
        memory.visible = Math.clamp(memory.visible + (isSeen ? FADES : -FADES / 2) * passed, 0, 1);
        state.yaw = seat.yaw;
        state.height = height + seat.lift;
        state.late = Math.clamp(Mth.wrapDegrees(memory.yaw - seat.yaw) / 60, -1, 1);
        state.visible = memory.visible;
        state.time = (float) (now % 24_000);
        state.light = seat.lightCoords;
        state.skin = memory.skin;
        state.thing = BehindGlass.of(stand.item()).filter(glass -> !glass.things().isEmpty()).map(glass -> {
            models.updateForTopItem(scratch, glass.things().getLast().create(), ItemDisplayContext.FIXED, level, null, 0);
            var material = scratch.pickParticleMaterial(RandomSource.create(0));
            return material == null ? null : material.sprite();
        }).orElse(null);
    }

    /** It follows the player, but not fast enough. */
    private static boolean look(Memory memory, AbstractClientPlayer player, Vec3 middle, float passed) {
        var way = player.position().subtract(middle);
        float yaw = (float) Math.toDegrees(Math.atan2(way.x, way.z)) + 180;
        if (memory.visible <= 0) memory.yaw = yaw;
        memory.yaw += Mth.wrapDegrees(yaw - memory.yaw) * Math.min(1, CATCHES_UP * passed);
        memory.skin = player.getSkin().body().texturePath();
        return true;
    }

    void submit(State state, PoseStack pose, SubmitNodeCollector collector) {
        if (!state.isMirror) return;
        pose.pushPose();
        pose.translate(0.5F, state.height, 0.5F);
        pose.rotateDegrees(Axis.YP, state.yaw);
        int light = state.light;
        if (state.skin != null && state.visible > 0.02F) {
            int color = ARGB.color((int) (MOST_VISIBLE * state.visible), 0xB8D0E0);
            float x = state.late * 0.09F;
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(state.skin), (at, buffer) -> {
                Shapes.quad(at, buffer, corner(x, GLASS_Y, FACE, IN_FRONT), new Vector3f(-FACE, 0, 0), new Vector3f(0, FACE, 0), HEAD, color, light);
                Shapes.quad(at, buffer, corner(x, GLASS_Y, FACE, IN_FRONT + 0.004F), new Vector3f(-FACE, 0, 0), new Vector3f(0, FACE, 0), HAT, color, light);
            });
        }
        var thing = state.thing;
        if (thing != null) {
            float x = 0.05F * Mth.sin(state.time * 0.03F);
            float y = GLASS_Y - 0.05F + 0.02F * Mth.sin(state.time * 0.05F);
            int color = ARGB.color(THING_VISIBLE + (int) (30 * Mth.sin(state.time * 0.07F)), 0xFFFFFF);
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(thing.atlasLocation()), (at, buffer) ->
                    Shapes.quad(at, buffer, corner(x, y, THING, IN_FRONT + 0.008F), new Vector3f(-THING, 0, 0), new Vector3f(0, THING, 0), Uv.of(thing), color, light));
        }
        pose.popPose();
    }

    /** The mirror looks along negative z, so its right side is on the left. */
    private static Vector3f corner(float x, float y, float size, float inFront) {
        return new Vector3f(x + size / 2, y - size / 2, -inFront);
    }
}

package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.machine.Place;
import io.github.halty323.tsukumogami.game.machine.RopeMarks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.gizmos.CuboidGizmo;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

/** Shows what is marked while a player puts a rope around a room, and what the next click would add. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class RopeMarking {
    private static final int STRAW = 0xE8C872;
    private static final int RED = 0xFF4038;
    private static final double LARGER = 0.02;
    private static final SubmitNodeStorage PICTURE = new SubmitNodeStorage();

    private RopeMarking() {}

    @SubscribeEvent
    static void onDrawn(RenderLevelStageEvent.AfterLevel event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;
        var marks = marks(minecraft.player);
        if (marks == null || !marks.stand().dimension().equals(minecraft.level.dimension())) return;
        var boxes = new DrawableGizmoPrimitives();
        add(boxes, marks.box(), STRAW, 40);
        if (minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            var next = marks.grownTo(hit.getBlockPos());
            if (!next.equals(marks.box())) add(boxes, next, Place.isSmallEnough(next) ? STRAW : RED, 0);
        }
        boxes.submit(PICTURE, event.getLevelRenderState().cameraRenderState, true);
        OnTopDrawing.drawBehindBlocks(event, "Rope", PICTURE);
    }

    private static @Nullable RopeMarks marks(LocalPlayer player) {
        var main = player.getMainHandItem().get(ModComponents.ROPE_MARKS.get());
        return main != null ? main : player.getOffhandItem().get(ModComponents.ROPE_MARKS.get());
    }

    private static void add(DrawableGizmoPrimitives boxes, BoundingBox box, int color, int inside) {
        var style = inside == 0 ? GizmoStyle.stroke(ARGB.color(150, color), 2) : GizmoStyle.strokeAndFill(ARGB.opaque(color), 3, ARGB.color(inside, color));
        new CuboidGizmo(AABB.of(box).inflate(LARGER), style, false).emit(boxes, 1);
    }
}

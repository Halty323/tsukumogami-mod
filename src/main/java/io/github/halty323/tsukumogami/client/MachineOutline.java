package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.shrine.SeatBlockEntity;
import io.github.halty323.tsukumogami.game.upgrade.Machines;
import io.github.halty323.tsukumogami.game.upgrade.UpgradingCoreBlockEntity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.CuboidGizmo;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

/** Shows what is still missing around an upgrading core to players who have dreamt of its machine. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class MachineOutline {
    private static final int DISTANCE = 12;
    private static final int TICKS_BETWEEN_LOOKS = 5;
    private static final int RED = 0xFF4038;
    /** Slightly larger than the block, so that it doesn't flicker on its surface. */
    private static final double LARGER = 0.01;
    private static final float WEAKEST = 0.35F;
    private static final float STRONGEST = 0.6F;
    private static final int PULSE_TICKS = 40;
    private static final int WHITE = 0xFFFFFFFF;

    private static final SubmitNodeStorage PICTURE = new SubmitNodeStorage();
    private static Map<BlockPos, BlockState> missing = Map.of();
    private static List<BlockPos> inTheWay = List.of();

    private MachineOutline() {}

    @SubscribeEvent
    static void register(RegisterHudLayersEvent event) {
        event.registerAboveAll(Tsukumogami.id("missing_block"), MachineOutline::drawName);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            missing = Map.of();
            inTheWay = List.of();
        } else if (minecraft.player.tickCount % TICKS_BETWEEN_LOOKS == 0) {
            look(minecraft);
        }
    }

    private static void look(Minecraft minecraft) {
        var player = minecraft.player;
        var toBuild = new LinkedHashMap<BlockPos, BlockState>();
        var toRemove = new ArrayList<BlockPos>();
        SeatBlockEntity.near(player, DISTANCE).forEach(seat -> {
            if (seat instanceof UpgradingCoreBlockEntity core && core.isKnownTo(player)) look(minecraft, core, toBuild, toRemove);
        });
        missing = toBuild;
        inTheWay = toRemove;
    }

    private static void look(Minecraft minecraft, UpgradingCoreBlockEntity core, Map<BlockPos, BlockState> toBuild, List<BlockPos> toRemove) {
        core.machine().forEach((pos, wanted) -> {
            var there = minecraft.level.getBlockState(pos);
            if (Machines.fits(there, wanted)) return;
            if (there.canBeReplaced()) toBuild.put(pos, wanted);
            else if (!toRemove.contains(pos)) toRemove.add(pos);
        });
    }

    @SubscribeEvent
    static void onDrawn(RenderLevelStageEvent.AfterLevel event) {
        if (missing.isEmpty() && inTheWay.isEmpty()) return;
        var camera = event.getLevelRenderState().cameraRenderState;
        var pose = new PoseStack();
        float strength = strength();
        missing.forEach((pos, state) -> {
            pose.pushPose();
            pose.translate(pos.getX() - camera.pos.x, pos.getY() - camera.pos.y, pos.getZ() - camera.pos.z);
            GhostBlock.submit(PICTURE, pose, state, strength);
            pose.popPose();
        });
        OnTopDrawing.drawBehindBlocks(event, "Missing blocks", PICTURE);
        if (inTheWay.isEmpty()) return;
        var boxes = new DrawableGizmoPrimitives();
        var style = GizmoStyle.strokeAndFill(ARGB.opaque(RED), 3, ARGB.color(70, RED));
        for (var pos : inTheWay) new CuboidGizmo(new AABB(pos).inflate(LARGER), style, false).emit(boxes, 1);
        boxes.submit(PICTURE, camera, true);
        OnTopDrawing.draw(event, "Blocks in the way", PICTURE);
    }

    private static float strength() {
        if (!FlyingLight.hasMovement()) return (WEAKEST + STRONGEST) / 2;
        var minecraft = Minecraft.getInstance();
        float time = minecraft.level.getGameTime() % PULSE_TICKS + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        return WEAKEST + (STRONGEST - WEAKEST) * (0.5F + 0.5F * (float) Math.sin(time / PULSE_TICKS * 2 * Math.PI));
    }

    /** Under the crosshair, because see-through blocks are hard to tell apart. */
    private static void drawName(GuiGraphicsExtractor graphics) {
        var minecraft = Minecraft.getInstance();
        if (missing.isEmpty() || minecraft.player == null || minecraft.gui.screen() != null) return;
        var block = lookedAt(minecraft);
        if (block == null) return;
        var name = block.getName();
        int left = (graphics.guiWidth() - minecraft.font.width(name) - 20) / 2;
        int y = graphics.guiHeight() / 2 + 12;
        graphics.item(new ItemStack(block), left, y);
        graphics.text(minecraft.font, name, left + 20, y + 4, WHITE, true);
    }

    private static @Nullable Block lookedAt(Minecraft minecraft) {
        var player = minecraft.player;
        var from = player.getEyePosition();
        var to = from.add(player.getViewVector(1).scale(player.blockInteractionRange() + 2));
        Block nearest = null;
        double shortest = Double.MAX_VALUE;
        for (var ghost : missing.entrySet()) {
            var hit = new AABB(ghost.getKey()).clip(from, to);
            if (hit.isPresent() && hit.get().distanceToSqr(from) < shortest) {
                shortest = hit.get().distanceToSqr(from);
                nearest = ghost.getValue().getBlock();
            }
        }
        return nearest;
    }
}

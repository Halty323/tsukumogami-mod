package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.upgrade.MoreBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;

/** Shows which blocks a spring hammer is about to break, so nobody digs up their floor by accident. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class HammerOutline {
    /** Like Minecraft's own outline around one block. */
    private static final int COLOR = ARGB.black(102);

    private static BlockPos first = BlockPos.ZERO;
    private static long made = Long.MIN_VALUE;
    private static VoxelShape shape = Shapes.empty();

    private HammerOutline() {}

    @SubscribeEvent
    static void onOutline(ExtractBlockOutlineRenderStateEvent event) {
        var player = Minecraft.getInstance().player;
        if (player == null || event.getCamera().entity() != player) return;
        // Joining so many blocks takes a moment, so once per tick has to be enough.
        long now = event.getLevel().getGameTime();
        if (now != made || !first.equals(event.getBlockPos())) {
            first = event.getBlockPos().immutable();
            made = now;
            shape = around(player, first);
        }
        if (shape.isEmpty()) return;
        var outline = shape;
        var pos = first;
        event.addCustomRenderer((state, collector, pose, level) -> {
            var camera = level.cameraRenderState.pos;
            pose.pushPose();
            pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            collector.submitShapeOutline(pose, outline, RenderTypes.linesTranslucent(), COLOR,
                    Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth, state.isTranslucent());
            pose.popPose();
            return false;
        });
    }

    private static VoxelShape around(Player player, BlockPos first) {
        var tool = player.getMainHandItem();
        var level = player.level();
        if (player.isSecondaryUseActive() || !tool.isCorrectToolForDrops(level.getBlockState(first))) return Shapes.empty();
        float hardest = level.getBlockState(first).getDestroySpeed(level, first);
        VoxelShape all = Shapes.empty();
        for (var pos : MoreBlocks.aroundHammer(player, tool, first)) {
            if (!MoreBlocks.canBreakToo(level, tool, pos, hardest)) continue;
            all = Shapes.joinUnoptimized(all, Shapes.block().move(pos.subtract(first)), BooleanOp.OR);
        }
        return all.isEmpty() ? all : Shapes.join(all, Shapes.block(), BooleanOp.OR);
    }
}

package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.Powers;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.power.LanternPower;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.Tags;

/** Draws a glowing box around ores near a player who holds a tool with a lantern spirit. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class OreGlow {
    private static final int TICKS_BETWEEN_SCANS = 10;
    private static final float SMALLER = -0.02F;
    private static final int LANTERN_LIGHT = 0xFFC850;

    private static List<BlockPos> ores = List.of();

    private OreGlow() {}

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.level == null) return;
        int radius = LanternPower.oreRadius(player);
        long time = minecraft.level.getGameTime();
        if (radius == 0 || !Powers.oresGlowAt(time)) {
            ores = List.of();
            return;
        }
        if (ores.isEmpty() || time % TICKS_BETWEEN_SCANS == 0) ores = scan(player, radius);
        int color = wispColor(player.getMainHandItem());
        var style = GizmoStyle.strokeAndFill(ARGB.opaque(color), 2, ARGB.color(60, color));
        for (var pos : ores) Gizmos.cuboid(pos, SMALLER, style).setAlwaysOnTop();
    }

    private static List<BlockPos> scan(Player player, int radius) {
        var center = BlockPos.containing(player.getEyePosition());
        var found = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            if (pos.distSqr(center) <= radius * radius && player.level().getBlockState(pos).is(Tags.BlockItems.ORES.block())) {
                found.add(pos.immutable());
            }
        }
        return found;
    }

    /** Every spirit shines in the colour of its own flame. */
    static int wispColor(ItemStack stack) {
        return SpiritItems.spiritOf(stack).map(spirit -> spirit.face().parts().get(LookLayer.WISP))
                .map(part -> part.color()).orElse(LANTERN_LIGHT);
    }
}

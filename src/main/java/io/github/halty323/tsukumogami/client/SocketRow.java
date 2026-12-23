package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.growth.GrowthTooltip;
import io.github.halty323.tsukumogami.game.upgrade.Sockets;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;

/** One frame for each socket of the gear, in the colour of its rarity. Free sockets are empty, resting upgrades dark. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
record SocketRow(Sockets sockets) implements ClientTooltipComponent {
    private static final int PICTURE = 16;
    private static final int FRAME = PICTURE + 2;
    private static final int GAP = 2;
    private static final int INSIDE = 0xFF1A1420;
    private static final int RESTING = 0xB01A1420;
    private static final float FREE_FRAME = 0.45F;

    @SubscribeEvent
    static void register(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(Sockets.class, SocketRow::new);
    }

    private int count() {
        return sockets.filled().size() + sockets.free();
    }

    @Override
    public int getHeight(Font font) {
        return FRAME + 3;
    }

    @Override
    public int getWidth(Font font) {
        return count() * (FRAME + GAP) - GAP;
    }

    @Override
    public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
        int color = ARGB.opaque(GrowthTooltip.color(sockets.rarity()));
        for (int i = 0; i < count(); i++) {
            boolean filled = i < sockets.filled().size();
            int left = x + i * (FRAME + GAP);
            graphics.fill(left, y, left + FRAME, y + FRAME, filled ? color : ARGB.scaleRGB(color, FREE_FRAME));
            graphics.fill(left + 1, y + 1, left + 1 + PICTURE, y + 1 + PICTURE, INSIDE);
            if (!filled) continue;
            graphics.item(new ItemStack(UpgradeItems.of(sockets.filled().get(i))), left + 1, y + 1);
            if (sockets.resting()) graphics.fill(left + 1, y + 1, left + 1 + PICTURE, y + 1 + PICTURE, RESTING);
        }
    }
}

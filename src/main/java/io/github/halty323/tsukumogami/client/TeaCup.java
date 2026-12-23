package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.net.TeaServed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** A tea server holds a steaming cup beside the hotbar for a moment. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class TeaCup {
    private static final Identifier CUP = Tsukumogami.id("textures/gui/tea_cup.png");
    private static final int PICTURE = 16;
    private static final int SIZE = 32;
    /** Half of the hotbar, and room for the second hand's slot or the attack indicator. */
    private static final int FROM_THE_MIDDLE = 91 + 32;
    private static final int SHOWN_TICKS = 60;
    private static final int MOVING_TICKS = 8;
    private static final int STEAM = 0xFFFFFF;
    private static final int PUFFS = 3;

    private static int ticksLeft;

    private TeaCup() {}

    @SubscribeEvent
    static void register(RegisterHudLayersEvent event) {
        event.registerAboveAll(Tsukumogami.id("tea_cup"), TeaCup::draw);
    }

    @SubscribeEvent
    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(TeaServed.TYPE, (tea, context) -> ticksLeft = SHOWN_TICKS);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        if (ticksLeft > 0 && !Minecraft.getInstance().isPaused()) ticksLeft--;
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        if (ticksLeft == 0) return;
        float left = ticksLeft - graphics.deltaTracker().getGameTimeDeltaPartialTick(false);
        float there = Math.clamp(Math.min(SHOWN_TICKS - left, left) / MOVING_TICKS, 0, 1);
        boolean moving = FlyingLight.hasMovement();
        float strength = moving ? 1 : there;
        float hidden = moving ? (1 - there) * (1 - there) * SIZE : 0;
        graphics.pose().pushMatrix();
        graphics.pose().translate(graphics.guiWidth() / 2F + FROM_THE_MIDDLE, graphics.guiHeight() - SIZE + hidden);
        graphics.blit(GuiPipeline.TEXTURED, CUP, 0, 0, 0, 0, SIZE, SIZE, PICTURE, PICTURE, PICTURE, PICTURE, ARGB.color(strength, 0xFFFFFF));
        if (moving) drawSteam(graphics, (SHOWN_TICKS - left) / 14);
        graphics.pose().popMatrix();
    }

    /** @param time in puffs */
    private static void drawSteam(GuiGraphicsExtractor graphics, float time) {
        for (int i = 0; i < PUFFS; i++) {
            float rising = (time + (float) i / PUFFS) % 1;
            int x = SIZE / 2 - 5 + 4 * i + Math.round(1.5F * Mth.sin(rising * Mth.TWO_PI + i));
            int y = Math.round(4 - 12 * rising);
            graphics.fill(x, y, x + 2, y + 3, ARGB.color(0.55F * Mth.sin(rising * Mth.PI), STEAM));
        }
    }
}

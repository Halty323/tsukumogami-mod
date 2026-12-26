package io.github.halty323.tsukumogami.client.fall;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.kakuriyo.Kakuriyo;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionTransitionScreenEvent;

/** What Minecraft shows while it loads another dimension. On the way to Kakuriyo and back, that is nothing at all. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class BlackScreen extends LevelLoadingScreen {
    private BlackScreen(LevelLoadTracker tracker, Reason reason) {
        super(tracker, reason);
    }

    @SubscribeEvent
    static void register(RegisterDimensionTransitionScreenEvent event) {
        event.registerIncomingEffect(Kakuriyo.LEVEL, BlackScreen::new);
        event.registerOutgoingEffect(Kakuriyo.LEVEL, BlackScreen::new);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {}

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, width, height, 0xFF000000);
    }
}

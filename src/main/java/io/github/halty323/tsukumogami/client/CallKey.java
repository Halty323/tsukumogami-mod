package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.net.CallSpirit;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/** Calls a spirit. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class CallKey {
    /** Minecraft repeats recipes with the same key, but only inside of books and trades. */
    static final KeyMapping KEY = new KeyMapping("key.tsukumogami.call", KeyConflictContext.IN_GAME,
            InputConstants.getKey("key.keyboard.r"), NotebookKey.CATEGORY);

    private CallKey() {}

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) {
        event.register(KEY);
    }

    /** How long to hold the key for a duet. */
    static final int HOLD_TICKS = 20;
    /** Since the key was pressed, or -1. */
    private static int held = -1;
    /** After a duet has begun. A key that is held down longer keeps on clicking, and nobody wants a call as well. */
    private static boolean mustLetGo;

    /** From 0 to 1. */
    static float held(float partialTick) {
        return held < 0 ? 0 : Math.min(1, (held + partialTick) / HOLD_TICKS);
    }

    /** While a duet is possible, it's not clear before the key is let go what the player wants. */
    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        boolean isPressed = false;
        while (KEY.consumeClick()) isPressed = true;
        if (mustLetGo || Minecraft.getInstance().player == null) {
            held = -1;
            mustLetGo &= KEY.isDown();
        } else if (held >= 0) {
            if (!KEY.isDown()) call(false);
            else if (++held >= HOLD_TICKS) call(true);
        } else if (isPressed) {
            if (CallHud.isDuetReady()) held = 0;
            else call(false);
        }
    }

    private static void call(boolean isDuet) {
        held = -1;
        mustLetGo = isDuet;
        ClientPacketDistributor.sendToServer(new CallSpirit(isDuet));
    }
}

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

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        while (KEY.consumeClick()) if (Minecraft.getInstance().player != null) ClientPacketDistributor.sendToServer(new CallSpirit());
    }
}

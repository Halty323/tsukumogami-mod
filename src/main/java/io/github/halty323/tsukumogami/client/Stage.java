package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHudLayerEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/**
 * What all scenes have in common that take over a player's screen for a while: the player stands still, their hands and the numbers on the screen
 * are gone, and the world is silent. Nothing of it changes the world, and it ends together with the scene.
 */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
public final class Stage {
    public interface Scene {
        /** Whether this player can only watch right now. */
        boolean isWatchedBy(LocalPlayer player);

        /** @return whether this part of the screen stays while they watch */
        boolean keeps(Identifier layer);

        /** Whether nothing else in the world makes a sound right now. */
        boolean isSilent();
    }

    /** Something between 0 and 1 that is never switched on or off at once. */
    public static final class Fading {
        private float before;
        private float now;

        /** Once every tick. */
        public void go(float next) {
            before = now;
            now = next;
        }

        /** Without a way there. */
        public void set(float value) {
            before = now = value;
        }

        public float now() {
            return now;
        }

        public float before() {
            return before;
        }

        public float at(float partialTicks) {
            return Mth.lerp(partialTicks, before, now);
        }
    }

    /** Somebody who stands still. */
    private static final class Nothing extends ClientInput {}

    private static final List<Scene> SCENES = new ArrayList<>();
    private static boolean isOurs;

    private Stage() {}

    public static void add(Scene scene) {
        SCENES.add(scene);
    }

    private static boolean isWatching() {
        var player = Minecraft.getInstance().player;
        return player != null && SCENES.stream().anyMatch(scene -> scene.isWatchedBy(player));
    }

    /**
     * How dark it may get. It respects what the player has chosen in Minecraft's own settings.
     *
     * @param least for those who don't want it to get dark at all, because the scene needs some of it
     */
    public static float strength(float least) {
        return least + (1 - least) * Minecraft.getInstance().options.darknessEffectScale().get().floatValue();
    }

    /** Darker towards the edges. In the middle something can still be seen. */
    static void drawDark(GuiGraphicsExtractor graphics, float strength) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        graphics.blit(GuiPipeline.TEXTURED, Tsukumogami.id("textures/gui/darkness.png"), 0, 0, 0, 0, width, height, width, height, ARGB.color(strength, 0xFFFFFF));
    }

    public static void fill(GuiGraphicsExtractor graphics, float strength, int color) {
        if (strength > 0) graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), ARGB.color(Math.min(1, strength), color));
    }

    /** A sound of the scene, which can be heard while everything else is silent. */
    public static void play(SoundInstance sound) {
        isOurs = true;
        try {
            Minecraft.getInstance().getSoundManager().play(sound);
        } finally {
            isOurs = false;
        }
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.player.input instanceof Nothing && !isWatching()) minecraft.player.input = new KeyboardInput(minecraft.options);
    }

    @SubscribeEvent
    static void onMove(MovementInputUpdateEvent event) {
        if (event.getEntity() instanceof LocalPlayer player && !(player.input instanceof Nothing) && isWatching()) player.input = new Nothing();
    }

    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (!isWatching()) return;
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    @SubscribeEvent
    static void onHand(RenderHandEvent event) {
        if (isWatching()) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onHud(RenderHudLayerEvent.Pre event) {
        var player = Minecraft.getInstance().player;
        if (player != null && SCENES.stream().anyMatch(scene -> scene.isWatchedBy(player) && !scene.keeps(event.getName()))) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onSound(PlaySoundEvent event) {
        if (!isOurs && SCENES.stream().anyMatch(Scene::isSilent)) event.setSound(null);
    }
}

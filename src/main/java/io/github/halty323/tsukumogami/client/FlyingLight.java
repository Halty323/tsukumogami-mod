package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.growth.GrowthItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import org.joml.Vector2f;
import org.joml.Vector2fc;

/** What the player has just learned flies across the screen into their notebook, as many small lights. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
public final class FlyingLight {
    static final Identifier LIGHT = Tsukumogami.id("textures/gui/light.png");
    private static final int LIGHT_SIZE = 16;
    private static final int COUNT = 40;
    /** They don't all start at once. */
    private static final int LATEST_START = 14;
    private static final int FLIGHT_TICKS = 26;
    private static final int FADE_TICKS = 12;
    private static final int TRAIL = 5;
    private static final float TRAIL_GAP = 0.035F;

    /** @param bend how far it swings to the side, as a part of the way */
    private record Light(Vector2fc from, float bend, float delay, float size) {}

    private static final class Flight {
        final List<Light> lights;
        final int color;
        int ticks;

        Flight(List<Light> lights, int color) {
            this.lights = lights;
            this.color = color;
        }
    }

    private static final List<Flight> FLIGHTS = new ArrayList<>();

    private FlyingLight() {}

    /** Last, so that the lights fly over everything else of ours. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void register(RegisterHudLayersEvent event) {
        event.registerAboveAll(Tsukumogami.id("flying_light"), FlyingLight::draw);
    }

    /** @param from where the lights rise, on the screen */
    public static void start(List<Vector2f> from, int color) {
        var random = RandomSource.create();
        var lights = new ArrayList<Light>();
        // "Screen effects" at 0 means that nothing should fly around.
        if (hasMovement() && !from.isEmpty()) {
            for (int i = 0; i < COUNT; i++) {
                lights.add(new Light(from.get(i % from.size()), Mth.nextFloat(random, -0.45F, 0.45F),
                        random.nextFloat() * LATEST_START, Mth.nextFloat(random, 0.35F, 0.7F)));
            }
        }
        FLIGHTS.add(new Flight(lights, color));
    }

    public static boolean hasMovement() {
        return Minecraft.getInstance().options.screenEffectScale().get() > 0;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null) FLIGHTS.clear();
        if (minecraft.isPaused()) return;
        for (var flight : FLIGHTS) {
            flight.ticks++;
            if (flight.ticks == LATEST_START + FLIGHT_TICKS) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
                        BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.AMETHYST_BLOCK_CHIME), 1.4F, 0.6F));
                minecraft.player.sendOverlayMessage(NotebookKey.hint());
            }
        }
        FLIGHTS.removeIf(flight -> flight.ticks > LATEST_START + FLIGHT_TICKS + FADE_TICKS);
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        if (FLIGHTS.isEmpty()) return;
        var target = target(graphics);
        for (var flight : FLIGHTS) {
            float time = flight.ticks + graphics.deltaTracker().getGameTimeDeltaPartialTick(false);
            for (var light : flight.lights) drawLight(graphics, light, (time - light.delay()) / FLIGHT_TICKS, target, flight.color);
            drawArrival(graphics, time, target, flight.color);
        }
    }

    private static void drawLight(GuiGraphicsExtractor graphics, Light light, float progress, Vector2fc target, int color) {
        if (progress >= 1) return;
        for (int i = TRAIL - 1; i >= 0; i--) {
            float at = progress - i * TRAIL_GAP;
            if (at < 0 && i > 0) continue;
            var pos = position(light, target, Math.max(0, at));
            float strength = (1 - (float) i / TRAIL) * Math.clamp(progress * FLIGHT_TICKS / 6 + 1, 0, 1);
            glow(graphics, pos, light.size() * (1 - 0.12F * i), color, strength);
            if (i == 0) glow(graphics, pos, light.size() * 0.45F, 0xFFFFFF, strength);
        }
    }

    /** Slow at first, then faster and faster. */
    private static Vector2f position(Light light, Vector2fc target, float progress) {
        float along = progress * progress * (1.6F - 0.6F * progress);
        var way = target.sub(light.from(), new Vector2f());
        float side = light.bend() * Mth.sin(along * Mth.PI);
        return new Vector2f(light.from()).fma(along, way).add(-way.y() * side, way.x() * side);
    }

    private static void drawArrival(GuiGraphicsExtractor graphics, float time, Vector2fc target, int color) {
        float end = LATEST_START + FLIGHT_TICKS;
        float strength = time < end ? Math.clamp((time - FLIGHT_TICKS) / LATEST_START, 0, 1) : 1 - (time - end) / FADE_TICKS;
        if (strength <= 0) return;
        glow(graphics, target, 2.4F, color, 0.9F * strength);
        glow(graphics, target, 1.2F, 0xFFFFFF, 0.6F * strength);
    }

    /** @param size 1 is as large as an item */
    static void glow(GuiGraphicsExtractor graphics, Vector2fc center, float size, int color, float strength) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(center.x(), center.y()).scale(size, size);
        graphics.blit(GuiPipeline.TEXTURED, LIGHT, -LIGHT_SIZE / 2, -LIGHT_SIZE / 2, 0, 0, LIGHT_SIZE, LIGHT_SIZE,
                LIGHT_SIZE, LIGHT_SIZE, ARGB.color(Math.clamp(strength, 0, 1), color));
        graphics.pose().popMatrix();
    }

    /** The middle of the slot with the notebook, or the lower right corner when it isn't in the hotbar. */
    private static Vector2f target(GuiGraphicsExtractor graphics) {
        var inventory = Minecraft.getInstance().player.getInventory();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            if (inventory.getItem(slot).is(GrowthItems.NOTEBOOK.get())) {
                return new Vector2f(graphics.guiWidth() / 2F - 80 + slot * 20, graphics.guiHeight() - 11);
            }
        }
        return new Vector2f(graphics.guiWidth() - 14, graphics.guiHeight() - 14);
    }
}

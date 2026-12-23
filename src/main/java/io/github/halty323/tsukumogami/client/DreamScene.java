package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.book.BookInbox;
import io.github.halty323.tsukumogami.game.net.Dreamt;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

/**
 * A machine turns in the fog, until it becomes a light that flies into the notebook. The dream starts on the dark screen
 * of a sleeping player and goes on after they wake up, but it never holds them back: moving ends it.
 */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class DreamScene {
    private static final int APPEAR_TICKS = 24;
    private static final int SHRINK_AT = 112;
    private static final int SHRINK_TICKS = 16;
    private static final int WAKE_AT = SHRINK_AT + SHRINK_TICKS;
    private static final int FADE_TICKS = 20;
    private static final int NIGHT = 0x0A0C18;
    private static final int FOG = 0x8A93B8;
    /** Minecraft's screen is this dark when a player has slept long enough. */
    private static final float DARK_ALREADY = 220 / 255F;
    private static final float FROM_THE_FRONT = -70;
    private static final float DEGREES_PER_TICK = 0.9F;
    private static final float FROM_ABOVE = 16;
    private static final int CLOUDS = 22;

    /**
     * Its place is a part of the screen's width and height.
     *
     * @param speed how far it drifts in a tick
     * @param size  1 is as large as an item
     */
    private record Cloud(float x, float y, float speed, float size, float strength, boolean inFront) {}

    private static @Nullable Dreamt dream;
    private static Map<BlockPos, BlockState> machine = Map.of();
    private static List<Cloud> clouds = List.of();
    private static int ticks;

    private DreamScene() {}

    @SubscribeEvent
    static void register(RegisterHudLayersEvent event) {
        event.registerAboveAll(Tsukumogami.id("dream"), DreamScene::draw);
    }

    @SubscribeEvent
    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(Dreamt.TYPE, (dreamt, context) -> {
            dream = dreamt;
            machine = MachinePicture.machineOf(dreamt.spirit());
            clouds = someClouds(RandomSource.create());
            ticks = 0;
            BookInbox.openNextAt(dreamt.spirit(), true);
        });
    }

    private static List<Cloud> someClouds(RandomSource random) {
        var some = new ArrayList<Cloud>();
        for (int i = 0; i < CLOUDS; i++) {
            some.add(new Cloud(random.nextFloat(), Mth.nextFloat(random, 0.35F, 1.05F), Mth.nextFloat(random, 0.0004F, 0.0016F),
                    Mth.nextFloat(random, 9, 20), Mth.nextFloat(random, 0.08F, 0.2F), i % 3 == 0));
        }
        return some;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null) dream = null;
        if (dream == null || minecraft.isPaused()) return;
        var screen = minecraft.gui.screen();
        if (minecraft.player.hurtTime > 0 || screen != null && !(screen instanceof InBedChatScreen)) wakeUp();
        ticks++;
        if (ticks == WAKE_AT) FlyingLight.start(List.of(new Vector2f(minecraft.getWindow().getGuiScaledWidth() / 2F,
                minecraft.getWindow().getGuiScaledHeight() / 2F)), dream.color());
        if (ticks > WAKE_AT + FADE_TICKS) dream = null;
    }

    @SubscribeEvent
    static void onKey(InputEvent.Key event) {
        if (event.getAction() != InputConstants.RELEASE) onPress(InputConstants.getKey(event.getKeyEvent()));
    }

    @SubscribeEvent
    static void onMouse(InputEvent.MouseButton.Post event) {
        if (event.getAction() != InputConstants.RELEASE) onPress(InputConstants.Type.MOUSE.getOrCreate(event.getButton()));
    }

    private static void onPress(InputConstants.Key key) {
        var minecraft = Minecraft.getInstance();
        if (dream == null || minecraft.player == null || minecraft.player.isSleeping()) return;
        var options = minecraft.options;
        if (Stream.of(options.keyUp, options.keyDown, options.keyLeft, options.keyRight, options.keyJump, options.keyAttack, options.keyUse)
                .anyMatch(mapping -> mapping.matches(key))) wakeUp();
    }

    private static void wakeUp() {
        if (ticks < WAKE_AT) ticks = WAKE_AT - 1;
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        if (dream == null) return;
        float time = ticks + graphics.deltaTracker().getGameTimeDeltaPartialTick(false);
        float awake = Math.clamp((time - WAKE_AT) / FADE_TICKS, 0, 1);
        float appeared = Math.clamp(time / APPEAR_TICKS, 0, 1);
        float shrunk = Math.clamp((time - SHRINK_AT) / SHRINK_TICKS, 0, 1);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        graphics.nextStratum();
        graphics.fill(0, 0, width, height, ARGB.color(Mth.lerp(appeared, DARK_ALREADY, 0.97F) * (1 - awake), NIGHT));

        var middle = new Vector2f(width / 2F, height / 2F);
        float size = height / 16F;
        FlyingLight.glow(graphics, middle, 1.5F * size, dream.color(), 0.28F * appeared * (1 - awake));
        drawClouds(graphics, time, false, appeared * (1 - awake));
        if (shrunk < 1) {
            boolean moving = FlyingLight.hasMovement();
            float smaller = moving ? 1 - shrunk * shrunk : 1;
            MachinePicture.draw(graphics, machine, FROM_THE_FRONT + (moving ? time * DEGREES_PER_TICK : 40), FROM_ABOVE,
                    0.95F * smaller, new ScreenRectangle((width - height) / 2, 0, height, height));
            graphics.nextStratum();
            // The machine comes out of the dark, and without movement it goes back there.
            float hidden = Math.max(1 - appeared, moving ? 0 : shrunk);
            if (hidden > 0) graphics.fill(0, 0, width, height, ARGB.color(hidden, NIGHT));
        }
        drawClouds(graphics, time, true, appeared * (1 - awake));
        if (shrunk > 0 && awake == 0 && FlyingLight.hasMovement()) {
            FlyingLight.glow(graphics, middle, 0.5F * size * (0.4F + shrunk), dream.color(), shrunk);
            FlyingLight.glow(graphics, middle, 0.2F * size * (0.4F + shrunk), 0xFFFFFF, shrunk);
        }
        if (!Minecraft.getInstance().player.isSleeping() && ticks < SHRINK_AT) {
            graphics.centeredText(Minecraft.getInstance().font, Component.translatable("tsukumogami.dream.wake_up"),
                    width / 2, height - 24, ARGB.color(0.6F, 0xFFFFFF));
        }
    }

    private static void drawClouds(GuiGraphicsExtractor graphics, float time, boolean inFront, float strength) {
        float drift = FlyingLight.hasMovement() ? time : 0;
        for (var cloud : clouds) {
            if (cloud.inFront() != inFront) continue;
            // They leave on one side and come back on the other, both far outside of the screen.
            float x = ((cloud.x() + cloud.speed() * drift) % 1) * 1.6F - 0.3F;
            FlyingLight.glow(graphics, new Vector2f(x * graphics.guiWidth(), cloud.y() * graphics.guiHeight()),
                    cloud.size(), FOG, cloud.strength() * strength);
        }
    }
}

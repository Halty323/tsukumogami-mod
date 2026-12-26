package io.github.halty323.tsukumogami.client.fall;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.FlyingLight;
import io.github.halty323.tsukumogami.client.Stage;
import io.github.halty323.tsukumogami.core.fall.FallScene;
import io.github.halty323.tsukumogami.core.fall.FallTimeline;
import io.github.halty323.tsukumogami.core.fall.FallTimeline.Moment;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.kakuriyo.Falling.Kind;
import io.github.halty323.tsukumogami.game.kakuriyo.Kakuriyo;
import io.github.halty323.tsukumogami.game.kakuriyo.Visits;
import io.github.halty323.tsukumogami.game.net.FallNews;
import io.github.halty323.tsukumogami.game.net.FallStarts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/**
 * The way through the dark, as the player sees it. The server only says that it begins, and waits at the end. In between, this counts by itself, so a
 * slow connection never makes it jump. Whenever something isn't ready, it's black.
 */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
public final class FallView {
    private enum Phase {
        /** Until the player is somewhere else, and their game knows the place. */
        GOES_DARK,
        SHOWS,
        /** Until the place at the end is there. */
        STAYS_DARK
    }

    private static final Identifier LAYER = Tsukumogami.id("the_way_down");
    private static final float FADES_IN = 1 / 9F;
    private static final float FADES_OUT = 1 / 14F;
    private static final float GOES_OUT = 1 / 24F;
    /** Things are drawn slowly at first in a new place. Nobody has to see that. */
    private static final int TICKS_TO_SETTLE = 12;
    /** Longer than the server ever waits. */
    private static final int LONGEST_WAIT = 230;
    private static final int TICKS_TO_SKIP = 20;
    private static final float WIDER = 0.16F;
    private static final int CLOUDS = 0xFFFFFFFF;
    private static final float HIGH = 200;

    /** One way, from the first tick to the last. */
    private static final class Way {
        final FallStarts starts;
        final @Nullable ClientLevel from;
        final FallTimeline fall;
        final FallScene scene;
        final FallWalls walls;
        final Passers passers;
        final LargeOne large;
        final FallSounds sounds;
        Phase phase = Phase.GOES_DARK;
        /** In this phase. */
        int ticks;
        int settled;
        int skips;

        Way(FallStarts starts, LocalPlayer player) {
            this.starts = starts;
            from = Minecraft.getInstance().level;
            fall = starts.timeline().orElseGet(FallTimeline::home);
            scene = new FallScene(fall, starts.seed());
            var models = new BlockModels();
            walls = new FallWalls(fall, scene, models, FallWalls.Ladder.near(player));
            passers = new Passers(scene, models, starts.things());
            large = new LargeOne(fall, scene);
            sounds = new FallSounds(fall, scene, passers, large);
        }

        boolean isDown() {
            return starts.kind() == Kind.FIRST || starts.kind() == Kind.LATER;
        }

        void go(Phase next) {
            phase = next;
            ticks = 0;
            settled = 0;
        }
    }

    private static final Stage.Fading BLACK = new Stage.Fading();
    private static @Nullable Way way;

    private FallView() {}

    @SubscribeEvent
    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(FallStarts.TYPE, (starts, context) -> {
            if (way != null) way.sounds.stop();
            if (Minecraft.getInstance().player == null) return;
            way = new Way(starts, Minecraft.getInstance().player);
            if (starts.kind() == Kind.SUDDEN) BLACK.set(1);
        });
    }

    /** Whether the player sees something else than the world around them. */
    private static boolean isFalling() {
        return way != null && way.isDown() && way.phase == Phase.SHOWS && Kakuriyo.isIn(Minecraft.getInstance().player);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.level == null) {
            way = null;
            BLACK.set(0);
            return;
        }
        if (minecraft.isPaused()) return;
        if (way != null && player.isDeadOrDying()) end();
        if (way == null) {
            BLACK.go(Math.max(0, BLACK.now() - FADES_OUT));
            return;
        }
        way.ticks++;
        switch (way.phase) {
            case GOES_DARK -> {
                BLACK.go(Math.min(1, BLACK.now() + FADES_IN));
                boolean isThere = minecraft.level != way.from && !(minecraft.gui.screen() instanceof LevelLoadingScreen);
                // On the way home, the player sees the place itself at the end.
                if (isThere && (way.isDown() || isDrawn(minecraft, player) || way.ticks > LONGEST_WAIT / 2)) way.settled++;
                if (way.settled >= TICKS_TO_SETTLE) begin();
                else if (way.ticks > 2 * LONGEST_WAIT) end();
            }
            case SHOWS -> show(minecraft, player);
            case STAYS_DARK -> {
                BLACK.go(1);
                boolean isThere = !way.isDown() || player.getY() < HIGH && player.getData(ModAttachments.KAKURIYO).state() != Visits.State.FALLING;
                way.settled = isThere && isDrawn(minecraft, player) ? way.settled + 1 : 0;
                if (way.settled >= TICKS_TO_SETTLE || way.ticks > LONGEST_WAIT + TICKS_TO_SETTLE) end();
            }
        }
    }

    /** Whether everything around the player is on the screen. */
    private static boolean isDrawn(Minecraft minecraft, LocalPlayer player) {
        return minecraft.levelRenderer.isSectionCompiledAndVisible(player.blockPosition(), 0) && minecraft.levelRenderer.hasRenderedAllSections();
    }

    private static void begin() {
        way.go(Phase.SHOWS);
        ClientPacketDistributor.sendToServer(new FallNews(FallNews.What.READY));
        if (way.isDown()) way.sounds.start();
        if (way.starts.timeline().isEmpty()) isSeen();
    }

    private static void show(Minecraft minecraft, LocalPlayer player) {
        int tick = way.ticks;
        if (way.isDown()) {
            // Somebody or something has taken them out of it.
            if (!Kakuriyo.isIn(player) || player.getY() < HIGH) {
                isSeen();
                return;
            }
            float yaw = player.getYRot();
            way.passers.tick(tick, yaw);
            way.large.tick(tick, yaw);
            way.sounds.tick(tick);
            way.skips = way.starts.kind() == Kind.LATER && minecraft.options.keyUse.isDown() ? way.skips + 1 : 0;
        }
        // It ends suddenly, but it doesn't begin like that.
        BLACK.go(tick >= way.fall.stop() ? 1 : Math.max(0, BLACK.now() - GOES_OUT));
        if (tick >= way.fall.length() || way.skips >= TICKS_TO_SKIP) isSeen();
    }

    /** It's black until the server has moved the player. */
    private static void isSeen() {
        way.sounds.stop();
        way.go(Phase.STAYS_DARK);
        BLACK.go(1);
        ClientPacketDistributor.sendToServer(new FallNews(FallNews.What.SEEN));
        if (way.starts.kind() == Kind.HOME) {
            BLACK.set(0);
            way = null;
        }
    }

    private static void end() {
        if (way != null) way.sounds.stop();
        way = null;
    }

    // What the player sees

    @SubscribeEvent
    static void onDraw(SubmitCustomGeometryEvent event) {
        if (!isFalling()) return;
        var minecraft = Minecraft.getInstance();
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float tick = way.ticks + partial;
        var camera = event.getLevelRenderState().cameraRenderState;
        var feet = minecraft.player.getPosition(partial).subtract(camera.pos);
        var pose = new PoseStack();
        pose.translate(feet.x, feet.y, feet.z);
        var collector = event.getSubmitNodeCollector();
        way.walls.draw(collector, pose, tick, way.passers);
        way.passers.draw(collector, pose, tick, camera.orientation);
        way.large.draw(collector, pose, tick);
    }

    /** The well ends in the dark. Whatever shines can be seen from further away. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onFog(ViewportEvent.RenderFog event) {
        if (!isFalling()) return;
        var moment = way.fall.moment(way.ticks);
        boolean isWide = moment == Moment.GROANS;
        event.setNearPlaneDistance(isWide ? 26 : moment == Moment.LEAKS ? 6 : 3);
        event.setFarPlaneDistance(isWide ? 58 : moment == Moment.LEAKS ? FallScene.SHINES + 2 : 28);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (!isFalling()) return;
        event.setRed(0);
        event.setGreen(0);
        event.setBlue(0);
    }

    @SubscribeEvent
    static void onFov(ViewportEvent.ComputeFov event) {
        if (!isFalling() || !FlyingLight.hasMovement()) return;
        float tick = way.ticks + (float) event.getPartialTick();
        float fast = way.fall.wind(tick) * Math.min(1, way.fall.speed(tick) / 22);
        event.setFOV(event.getFOV() * (1 + WIDER * fast * Minecraft.getInstance().options.fovEffectScale().get().floatValue()));
    }

    /** Everybody falls alone. */
    @SubscribeEvent
    static void onOthers(RenderLivingEvent.Pre<?, ?, ?> event) {
        if (isFalling() && !(event.getRenderState() instanceof AvatarRenderState avatar && avatar.id == Minecraft.getInstance().player.getId())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onScreen(ScreenEvent.Opening event) {
        boolean isOurs = event.getNewScreen() != null && event.getNewScreen().getClass().getPackageName().startsWith("io.github.halty323")
                && !(event.getNewScreen() instanceof LevelLoadingScreen);
        if (way != null && (isOurs || event.getNewScreen() instanceof AbstractContainerScreen<?>)) event.setCanceled(true);
    }

    // The screen

    /** Nobody is locked out of the chat. */
    @SubscribeEvent
    static void register(RegisterHudLayersEvent event) {
        event.registerBelow(VanillaHudLayers.CHAT, LAYER, FallView::draw);
        Stage.add(new Stage.Scene() {
            @Override
            public boolean isWatchedBy(LocalPlayer player) {
                return way != null;
            }

            @Override
            public boolean keeps(Identifier layer) {
                return layer.equals(LAYER) || layer.equals(VanillaHudLayers.CHAT) || layer.equals(VanillaHudLayers.SUBTITLE_OVERLAY);
            }

            @Override
            public boolean isSilent() {
                return way != null;
            }
        });
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        float partial = graphics.deltaTracker().getGameTimeDeltaPartialTick(false);
        if (way != null && way.starts.kind() == Kind.HOME && way.phase == Phase.SHOWS) drawSky(graphics, (way.ticks + partial) / way.fall.length());
        else Stage.fill(graphics, BLACK.at(partial), 0);
        if (way != null && way.starts.kind() == Kind.LATER && way.phase == Phase.SHOWS) drawSkip(graphics);
    }

    /** A circle of sky, as if somebody looked up from the bottom of a well. It comes closer, and then the player stands beside it. */
    private static void drawSky(GuiGraphicsExtractor graphics, float part) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float there = Math.clamp((part - 0.72F) / 0.28F, 0, 1);
        float open = part * part * part;
        double radius = Math.hypot(width, height) / 2 * (0.02F + 1.4F * open);
        int sky = ARGB.srgbLerp(0.12F, skyColor(), CLOUDS);
        float strength = 1 - there;
        int inside = ARGB.color(strength * Math.min(1, part * 8), sky);
        int rim = ARGB.color(strength * Math.min(1, part * 8), ARGB.scaleRGB(ARGB.opaque(sky), 0.45F));
        int outside = ARGB.color(strength, 0);
        double inner = radius * 0.94;
        for (int y = 0; y < height; y++) {
            double up = y + 0.5 - height / 2.0;
            int wide = half(radius, up);
            int bright = half(inner, up);
            int middle = width / 2;
            graphics.fill(0, y, middle - wide, y + 1, outside);
            graphics.fill(middle + wide, y, width, y + 1, outside);
            graphics.fill(middle - wide, y, middle - bright, y + 1, rim);
            graphics.fill(middle + bright, y, middle + wide, y + 1, rim);
            graphics.fill(middle - bright, y, middle + bright, y + 1, inside);
        }
    }

    private static int half(double radius, double up) {
        return radius <= Math.abs(up) ? 0 : (int) Math.round(Math.sqrt(radius * radius - up * up));
    }

    private static int skyColor() {
        var minecraft = Minecraft.getInstance();
        var color = minecraft.gameRenderer.mainCamera().attributeProbe().getValue(EnvironmentAttributes.SKY_COLOR, 1);
        return ARGB.colorFromFloat(1, color.x(), color.y(), color.z());
    }

    private static void drawSkip(GuiGraphicsExtractor graphics) {
        var minecraft = Minecraft.getInstance();
        var text = Component.translatable("tsukumogami.kakuriyo.skip", minecraft.options.keyUse.getTranslatedKeyMessage());
        // Only for a moment, unless they do it.
        float strength = way.skips > 0 ? 1 : Math.clamp(Math.min(way.ticks - 10, 80 - way.ticks) / 20F, 0, 1);
        if (strength < 0.05F || way.ticks >= way.fall.stop()) return;
        int left = graphics.guiWidth() - minecraft.font.width(text) - 8;
        int top = graphics.guiHeight() - 18;
        graphics.text(minecraft.font, text, left, top, ARGB.color(0.45F * strength, 0xFFFFFF));
        if (way.skips > 0) graphics.fill(left, top + 11, left + minecraft.font.width(text) * way.skips / TICKS_TO_SKIP, top + 12, ARGB.color(0.8F, 0xFFFFFF));
    }
}

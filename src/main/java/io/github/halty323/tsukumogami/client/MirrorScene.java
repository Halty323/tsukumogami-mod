package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.machine.copy.CursedReflection;
import io.github.halty323.tsukumogami.game.machine.copy.DuelPicture;
import io.github.halty323.tsukumogami.game.machine.copy.DuelPicture.Phase;
import io.github.halty323.tsukumogami.game.net.DuelAnswer;
import io.github.halty323.tsukumogami.game.net.DuelOffer;
import io.github.halty323.tsukumogami.game.net.SkipScene;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHudLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jspecify.annotations.Nullable;

/**
 * How a player sees and hears their reflection climb out. Nothing here changes the world or the player, only the picture: all of it depends on the
 * reflection, so when it's gone, everything is as before.
 */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class MirrorScene {
    private static final Identifier LAYER = Tsukumogami.id("mirror_scene");
    private static final int MOST_LIGHTS = 9;
    private static final int TICKS_TO_SKIP = 20;
    private static final int BLACK = 0x04060A;
    private static final float BAR = 0.12F;
    private static final float NARROWEST = 26;
    /** The glass fills this much of the screen's height. */
    private static final float FILLS = 0.6F;
    private static final int LETTERS_PER_TICK = 3;
    private static final float SEEN_IN_THE_DARK = 5;
    /** Whoever fights has to see something. */
    private static final float DARK_IN_FIGHT = 0.5F;

    /** Somebody who stands still. */
    private static final class Nothing extends ClientInput {}

    private static final List<CursedReflection> REFLECTIONS = new ArrayList<>();
    private static @Nullable CursedReflection shown;
    private static @Nullable CursedReflection heard;
    private static List<BlockPos> lights = List.of();
    private static int heardUntil;
    private static int skips;
    /** Between 0 and 1, so that nothing is switched on or off at once. */
    private static float dark;
    private static float darkBefore;
    private static float pale;
    private static float paleBefore;
    private static boolean isOurs;

    private MirrorScene() {}

    // Asking

    @SubscribeEvent
    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(DuelOffer.TYPE, (offer, context) -> ask(offer));
    }

    private static void ask(DuelOffer offer) {
        var gui = Minecraft.getInstance().gui;
        var what = offer.isForGlass() ? Component.translatable("tsukumogami.duel.for_glass") : Component.translatable("tsukumogami.duel.for_thing", offer.thing());
        var text = Component.empty().append(what).append("\n\n")
                .append(Component.translatable("tsukumogami.duel.level." + offer.level().name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GOLD)).append("\n\n")
                .append(Component.translatable("tsukumogami.duel.rules").withStyle(ChatFormatting.GRAY));
        gui.setScreen(new ConfirmScreen(isYes -> {
            gui.setScreen(null);
            if (isYes) ClientPacketDistributor.sendToServer(new DuelAnswer(offer.stand(), offer.isForGlass()));
        }, Component.translatable("tsukumogami.duel.title"), text, Component.translatable("tsukumogami.duel.yes"), Component.translatable("tsukumogami.duel.no")));
    }

    // Looking for it

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof CursedReflection reflection) REFLECTIONS.add(reflection);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null) {
            REFLECTIONS.clear();
            shown = null;
            heard = null;
            dark = darkBefore = pale = paleBefore = 0;
            return;
        }
        if (minecraft.isPaused()) return;
        REFLECTIONS.removeIf(each -> each.isRemoved() || each.level() != player.level());
        shown = REFLECTIONS.stream().filter(each -> !each.isFake() && each.picture().isAround(player)).findFirst().orElse(null);
        if (!isInScene(player) && player.input instanceof Nothing) player.input = new KeyboardInput(minecraft.options);
        darkBefore = dark;
        paleBefore = pale;
        var phase = shown == null ? null : shown.picture().phase();
        float wantedDark = phase == Phase.DARK ? 1 : phase == Phase.SCENE ? darknessOfScene(time(0)) : 0;
        dark = Mth.approach(dark, wantedDark * strength(), 0.08F);
        pale = Mth.approach(pale, phase == Phase.FIGHT || phase == Phase.SHATTERS || phase == Phase.LEAVES ? 1 : 0, 0.025F);
        if (phase == Phase.SCENE) hear(shown, player);
        else heard = null;
        skip(minecraft, player);
    }

    private static float time(float partialTicks) {
        return shown == null ? 0 : shown.level().getGameTime() - shown.picture().since() + partialTicks;
    }

    /** Respects what the player has chosen in Minecraft's own settings. */
    private static float strength() {
        return 0.45F + 0.55F * Minecraft.getInstance().options.darknessEffectScale().get().floatValue();
    }

    private static float darknessOfScene(float time) {
        return ReflectionLook.ease(time, DuelPicture.LIGHTS_OUT_AT, DuelPicture.HAND_AT - 6) * (1 - ReflectionLook.ease(time, DuelPicture.SCREAMS_AT + 6, DuelPicture.SCENE_TICKS));
    }

    /** Whose view follows the scene. Friends in the room only stand in the dark. */
    private static boolean isInScene(@Nullable LocalPlayer player) {
        return player != null && shown != null && shown.picture().phase() == Phase.SCENE && shown.picture().challenger().equals(player.getUUID())
                && !shown.isRemoved() && shown.level() == player.level();
    }

    // The view

    @SubscribeEvent
    static void onMove(MovementInputUpdateEvent event) {
        if (event.getEntity() instanceof LocalPlayer player && isInScene(player) && !(player.input instanceof Nothing)) player.input = new Nothing();
    }

    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (!isInScene(Minecraft.getInstance().player)) return;
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    @SubscribeEvent
    static void onHand(RenderHandEvent event) {
        if (isInScene(Minecraft.getInstance().player)) event.setCanceled(true);
    }

    /** What the view is on: first the glass, then whatever comes out of it. */
    private static Vec3 focus(CursedReflection reflection, float time) {
        var forward = Vec3.directionFromRotation(0, reflection.yBodyRot);
        var glass = reflection.position().add(forward.scale(-ReflectionLook.GLASS_BEHIND)).add(0, ReflectionLook.GLASS_Y, 0);
        var face = reflection.position().add(0, 1.45, 0);
        double low = 0.35 * ReflectionLook.ease(time, DuelPicture.CLIMBS_OUT_AT + 6, DuelPicture.CLIMBS_OUT_AT + 18) * (1 - ReflectionLook.ease(time, 150, 180));
        return glass.lerp(face, ReflectionLook.ease(time, 176, 200)).add(0, -low, 0);
    }

    @SubscribeEvent
    static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        var player = Minecraft.getInstance().player;
        if (!isInScene(player) || !FlyingLight.hasMovement()) return;
        float partial = (float) event.getPartialTick();
        float time = time(partial);
        var way = focus(shown, time).subtract(event.getCamera().position());
        float yaw = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        // At first the player can still look around a little, and sees their reflection do the same.
        float follows = ReflectionLook.ease(time, 0, 22) * (0.8F + 0.2F * ReflectionLook.ease(time, 40, DuelPicture.STOPS_MOVING_AT))
                * (1 - ReflectionLook.ease(time, DuelPicture.SCREAMS_AT + 14, DuelPicture.SCENE_TICKS));
        float shaking = shaking(time);
        event.setYaw(event.getYaw() + Mth.wrapDegrees(yaw - event.getYaw()) * follows + shaking * Mth.sin(time * 2.9F));
        event.setPitch(Mth.lerp(follows, event.getPitch(), pitch) + shaking * Mth.sin(time * 3.7F + 1));
        event.setRoll(event.getRoll() + 5 * ReflectionLook.ease(time, DuelPicture.SPEAKS_AT - 2, DuelPicture.SPEAKS_AT + 8) * (1 - ReflectionLook.ease(time, DuelPicture.SCREAMS_AT + 14, DuelPicture.SCENE_TICKS)));
    }

    /** When something hits the glass, when it falls on the floor, and when it screams. */
    private static float shaking(float time) {
        float most = 0;
        for (int hit : new int[] {DuelPicture.HAND_AT, DuelPicture.HAND_AT + 9, DuelPicture.CLIMBS_OUT_AT + 14}) {
            if (time >= hit) most = Math.max(most, 0.7F * (float) Math.exp(-0.35F * (time - hit)));
        }
        if (time >= DuelPicture.SCREAMS_AT) most = 1.1F * (float) Math.exp(-0.12F * (time - DuelPicture.SCREAMS_AT));
        return most;
    }

    @SubscribeEvent
    static void onFov(ViewportEvent.ComputeFov event) {
        var player = Minecraft.getInstance().player;
        if (!isInScene(player) || !FlyingLight.hasMovement()) return;
        float time = time((float) event.getPartialTick());
        double far = Math.max(1, focus(shown, time).distanceTo(event.getCamera().position()));
        float needed = 2 * (float) Math.toDegrees(Math.atan(MirrorPane.HALF_HEIGHT / FILLS / far));
        // Slowly closer, all the time.
        needed *= 1 - 0.08F * Math.clamp(time / 190, 0, 1);
        needed *= Mth.lerp(ReflectionLook.ease(time, DuelPicture.IS_YOU_AT, DuelPicture.SPEAKS_AT + 6), 1, 0.7F);
        // Suddenly it's right in front of you.
        needed *= Mth.lerp(ReflectionLook.ease(time, DuelPicture.SCREAMS_AT, DuelPicture.SCREAMS_AT + 4), 1, 0.7F);
        float follows = ReflectionLook.ease(time, 4, 40) * (1 - ReflectionLook.ease(time, DuelPicture.SCREAMS_AT + 12, DuelPicture.SCENE_TICKS));
        event.setFOV(Mth.lerp(follows, event.getFOV(), Math.clamp(needed, NARROWEST, event.getFOV())));
    }

    // The light

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onFog(ViewportEvent.RenderFog event) {
        float partial = (float) event.getPartialTick();
        float black = Mth.lerp(partial, darkBefore, dark);
        float white = Mth.lerp(partial, paleBefore, pale);
        if (shown == null || black <= 0 && white <= 0) return;
        var data = event.getFogData();
        // In the scene it never disappears in the fog itself. In the fight nobody should know from the fog where it is.
        float far = shown.picture().phase() == Phase.DARK ? SEEN_IN_THE_DARK : (float) shown.distanceTo(Minecraft.getInstance().player);
        float from = Mth.lerp(black, 9, far + 0.8F);
        float to = Mth.lerp(black, 40, far + 5);
        float part = Math.max(black, white);
        event.setNearPlaneDistance(Math.min(data.environmentalStart, Mth.lerp(part, Math.min(data.environmentalStart, 60), from)));
        event.setFarPlaneDistance(Math.min(data.environmentalEnd, Mth.lerp(part, Math.min(data.environmentalEnd, 120), to)));
        data.skyEnd = Math.min(data.skyEnd, Mth.lerp(part, data.skyEnd, to));
        data.cloudEnd = Math.min(data.cloudEnd, Mth.lerp(part, data.cloudEnd, to));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float partial = (float) event.getPartialTick();
        float black = Mth.lerp(partial, darkBefore, dark);
        float white = 0.85F * Mth.lerp(partial, paleBefore, pale);
        float light = 0.15F + 0.5F * Math.max(event.getBlue(), Math.max(event.getGreen(), event.getRed()));
        event.setRed(Mth.lerp(black, Mth.lerp(white, event.getRed(), 0.88F * light), 0.01F));
        event.setGreen(Mth.lerp(black, Mth.lerp(white, event.getGreen(), 0.97F * light), 0.015F));
        event.setBlue(Mth.lerp(black, Mth.lerp(white, event.getBlue(), 1.06F * light), 0.03F));
    }

    // The screen

    @SubscribeEvent
    static void register(RegisterHudLayersEvent event) {
        event.registerAboveAll(LAYER, MirrorScene::draw);
    }

    @SubscribeEvent
    static void onHud(RenderHudLayerEvent.Pre event) {
        if (!event.getName().equals(LAYER) && isInScene(Minecraft.getInstance().player)) event.setCanceled(true);
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        float partial = graphics.deltaTracker().getGameTimeDeltaPartialTick(false);
        float black = Mth.lerp(partial, darkBefore, dark);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        var minecraft = Minecraft.getInstance();
        if (shown == null) return;
        boolean isScene = isInScene(minecraft.player);
        // The light that comes back is a cold one.
        float cold = Mth.lerp(partial, paleBefore, pale);
        if (cold > 0) graphics.fill(0, 0, width, height, ARGB.color(0.1F * cold, 0xB8D4F0));
        if (black > 0) drawDark(graphics, width, height, black * (isScene ? 1 : DARK_IN_FIGHT));
        if (!isScene) return;
        float time = time(partial);
        // Just before something touches the glass there's nothing at all.
        float nothing = 0.8F * ReflectionLook.ease(time, 78, 86) * (1 - ReflectionLook.ease(time, DuelPicture.HAND_AT - 1, DuelPicture.HAND_AT + 1));
        if (nothing > 0) graphics.fill(0, 0, width, height, ARGB.color(nothing, BLACK));
        float bars = ReflectionLook.ease(time, 0, 20) * (1 - ReflectionLook.ease(time, DuelPicture.SCREAMS_AT + 12, DuelPicture.SCENE_TICKS - 2));
        int bar = Math.round(BAR * height * bars);
        graphics.fill(0, 0, width, bar, 0xFF000000);
        graphics.fill(0, height - bar, width, height, 0xFF000000);
        var picture = shown.picture();
        int spoken = (int) ((time - DuelPicture.SPEAKS_AT) * LETTERS_PER_TICK);
        if (spoken > 0 && !picture.line().isEmpty()) {
            var line = "\u201c" + picture.line() + "\u201d";
            graphics.centeredText(minecraft.font, line.substring(0, Math.min(spoken, line.length())), width / 2, height - Math.max(bar, 30) - 14,
                    ARGB.color(bars, 0xE8F2FF));
        } else if (picture.isKnown() && time > 12) {
            var text = Component.translatable("tsukumogami.duel.skip", minecraft.options.keyUse.getTranslatedKeyMessage());
            int left = width - minecraft.font.width(text) - 8;
            int top = height - bar / 2 - 4;
            graphics.text(minecraft.font, text, left, top, ARGB.color(0.55F * bars, 0xFFFFFF));
            if (skips > 0) graphics.fill(left, top + 11, left + minecraft.font.width(text) * skips / TICKS_TO_SKIP, top + 12, ARGB.color(bars, 0xFFFFFF));
        }
    }

    /** Darker towards the edges. In the middle something can still be seen. */
    private static void drawDark(GuiGraphicsExtractor graphics, int width, int height, float strength) {
        graphics.blit(GuiPipeline.TEXTURED, Tsukumogami.id("textures/gui/darkness.png"), 0, 0, 0, 0, width, height, width, height, ARGB.color(strength, 0xFFFFFF));
    }

    private static void skip(Minecraft minecraft, LocalPlayer player) {
        boolean isSkipping = isInScene(player) && shown.picture().isKnown() && minecraft.options.keyUse.isDown();
        skips = isSkipping ? skips + 1 : 0;
        if (skips == TICKS_TO_SKIP) ClientPacketDistributor.sendToServer(new SkipScene());
    }

    // The sound

    /** For a moment nothing else in the world makes a sound. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onSound(PlaySoundEvent event) {
        if (isOurs || shown == null || shown.picture().phase() != Phase.SCENE) return;
        float time = time(0);
        if (time > DuelPicture.LIGHTS_OUT_AT && time < DuelPicture.CLIMBS_OUT_AT + 20) event.setSound(null);
    }

    /** Plays all that belongs to the moments since the last tick. */
    private static void hear(CursedReflection reflection, LocalPlayer player) {
        int now = (int) time(0);
        if (heard != reflection) {
            heard = reflection;
            heardUntil = now - 1;
            lights = lightsAround(reflection);
        }
        // After a long pause, only what is new.
        for (int tick = Math.max(heardUntil + 1, now - 3); tick <= now; tick++) hear(reflection, player, tick);
        heardUntil = Math.max(heardUntil, now);
    }

    private static List<BlockPos> lightsAround(CursedReflection reflection) {
        var level = reflection.level();
        var room = reflection.picture().room();
        var found = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(room.minX() - 1, room.minY() - 1, room.minZ() - 1, room.maxX() + 1, room.maxY() + 1, room.maxZ() + 1)) {
            if (level.getBlockState(pos).getLightEmission(level, pos) > 4) found.add(pos.immutable());
        }
        // The dark comes closer to the mirror.
        found.sort(Comparator.comparingDouble(pos -> -pos.distSqr(reflection.picture().mirror())));
        while (found.size() > MOST_LIGHTS) found.remove(found.size() / 2);
        return found;
    }

    private static void hear(CursedReflection reflection, LocalPlayer player, int tick) {
        var at = reflection.position().add(0, 1, 0);
        int between = Math.max(2, 20 / Math.max(1, lights.size()));
        int light = (tick - DuelPicture.LIGHTS_OUT_AT) / between;
        if (tick >= DuelPicture.LIGHTS_OUT_AT && (tick - DuelPicture.LIGHTS_OUT_AT) % between == 0 && light < lights.size()) goOut(lights.get(light), player);
        switch (tick) {
            case 1 -> play(SoundEvents.AMETHYST_BLOCK_RESONATE, at, 1.4F, 0.5F);
            case 14 -> play(SoundEvents.CONDUIT_AMBIENT_SHORT, at, 1.2F, 0.6F);
            case DuelPicture.STOPS_MOVING_AT -> play(SoundEvents.AMETHYST_BLOCK_CHIME, at, 0.7F, 0.5F);
            case DuelPicture.LIGHTS_OUT_AT -> stopMusic();
            case DuelPicture.HAND_AT -> knock(at, 0.55F);
            case DuelPicture.HAND_AT + 9 -> knock(at, 0.5F);
            case DuelPicture.HAND_AT + 17 -> play(SoundEvents.CONDUIT_AMBIENT_SHORT, at, 1.5F, 0.5F);
            case DuelPicture.CLIMBS_OUT_AT -> {
                play(SoundEvents.SLIME_SQUISH, at, 1.2F, 0.5F);
                play(SoundEvents.PLAYER_SPLASH, at, 0.5F, 0.5F);
            }
            case DuelPicture.CLIMBS_OUT_AT + 14 -> play(SoundEvents.SLIME_SQUISH, at, 1.6F, 0.4F);
            case DuelPicture.CHANGES_AT + 27, DuelPicture.CHANGES_AT + 38 -> play(SoundEvents.WARDEN_HEARTBEAT, at, 1.6F, 0.8F);
            case DuelPicture.IS_YOU_AT -> play(SoundEvents.WARDEN_HEARTBEAT, at, 1.8F, 0.6F);
            case DuelPicture.SPEAKS_AT -> play(SoundEvents.AMETHYST_BLOCK_RESONATE, at, 1.5F, 0.5F);
            case DuelPicture.SCREAMS_AT - 1 -> play(SoundEvents.SHEEP_SHEAR, at, 1.5F, 0.5F);
            case DuelPicture.SCREAMS_AT + 1 -> {
                play(SoundEvents.ENDERMAN_SCREAM, at, 1.2F, 0.5F);
                play(SoundEvents.GHAST_SCREAM, at, 0.8F, 0.5F);
                play(SoundEvents.ELDER_GUARDIAN_CURSE, at, 1, 0.6F);
            }
            default -> {}
        }
        var creatures = reflection.picture().creatures();
        int since = tick - DuelPicture.CHANGES_AT;
        if (!creatures.isEmpty() && since >= 0 && since < 27 && since % 9 == 0) cry(creatures.get(since / 9 % creatures.size()), at);
    }

    private static void knock(Vec3 at, float pitch) {
        SoundEvents.GLASS.hitSound().map(Holder::value).ifPresent(sound -> play(sound, at, 2, pitch));
        play(SoundEvents.WOODEN_DOOR_CLOSE, at, 0.6F, 0.5F);
    }

    /** What died for the copy can still be heard, far too low. */
    private static void cry(String creature, Vec3 at) {
        var id = Identifier.tryParse(creature);
        if (id == null) return;
        BuiltInRegistries.SOUND_EVENT.getOptional(id.withPath(path -> "entity." + path + ".ambient")).ifPresent(sound -> play(sound, at, 1, 0.5F));
        play(SoundEvents.SLIME_SQUISH, at, 0.7F, 0.6F);
    }

    /** Only in the picture. The block still shines. */
    private static void goOut(BlockPos light, LocalPlayer player) {
        var at = Vec3.atCenterOf(light);
        play(SoundEvents.FIRE_EXTINGUISH, at, 0.35F, 0.6F);
        for (int i = 0; i < 6; i++) {
            player.level().addParticle(ParticleTypes.SMOKE, at.x + 0.2 * (Math.random() - 0.5), at.y + 0.2, at.z + 0.2 * (Math.random() - 0.5), 0, 0.03, 0);
        }
    }

    private static void stopMusic() {
        Minecraft.getInstance().getMusicManager().stopPlaying();
    }

    private static void play(Holder<SoundEvent> sound, Vec3 at, float volume, float pitch) {
        play(sound.value(), at, volume, pitch);
    }

    private static void play(SoundEvent sound, Vec3 at, float volume, float pitch) {
        isOurs = true;
        try {
            Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.HOSTILE, volume, pitch, RandomSource.create(), at.x, at.y, at.z));
        } finally {
            isOurs = false;
        }
    }
}

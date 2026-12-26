package io.github.halty323.tsukumogami.client;

import com.mojang.authlib.GameProfile;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.OwnBack;
import io.github.halty323.tsukumogami.game.net.FollowerNear;
import io.github.halty323.tsukumogami.game.net.LookedBack;
import java.util.UUID;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RenderHudLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/**
 * What players see when they turn around while somebody walks behind them: their own back. It only exists on this screen, and it's there in the same
 * picture in which they turn, no matter how far away the server is.
 */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class BehindYou {
    /** No real entity has a number below zero. */
    private static final int NUMBER = -7_302;
    private static final float FADES_IN = 1 / 3F;
    private static final float FADES_OUT = 1 / 20F;
    /** For players who don't want it to get dark at all. */
    private static final float LEAST_DARK = 0.5F;
    /** In blocks. A figure is there before the first pixel of it can be seen. */
    private static final double WIDER = 0.8;
    private static final double MUCH_WIDER = 1.4;
    private static final double INSIDE_THE_PICTURE = -0.2;
    /** In front of players whose camera is behind them. */
    private static final double IN_FRONT = -0.2;
    private static final double NEAREST = 1.2;
    /** For players whose camera isn't in their head. */
    private static final double CLOSE = 2.2;
    private static final double[] BESIDE = {1.7, -1.7, 1.15, -1.15};

    /** The player as they are now, seen from the outside. Nobody can touch it. */
    private static final class Figure extends RemotePlayer {
        private final LocalPlayer player;

        Figure(ClientLevel level, LocalPlayer player, Vec3 place, float yaw) {
            super(level, new GameProfile(UUID.randomUUID(), player.getGameProfile().name()));
            this.player = player;
            setId(NUMBER);
            setSilent(true);
            setMainArm(player.getMainArm());
            setInvisible(player.isInvisible());
            for (var slot : EquipmentSlot.values()) setItemSlot(slot, player.getItemBySlot(slot).copy());
            snapTo(place.x, place.y, place.z, yaw, 0);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
            setOldPosAndRot();
            yBodyRotO = yHeadRotO = yaw;
            // Capes follow slowly. This one has been standing here for a while.
            for (int i = 0; i < 40; i++) avatarState().tick(place, Vec3.ZERO);
        }

        /** It only breathes. */
        @Override
        public void tick() {
            avatarState().tick(position(), Vec3.ZERO);
        }

        @Override
        protected @Nullable PlayerInfo getPlayerInfo() {
            var connection = Minecraft.getInstance().getConnection();
            return connection == null ? null : connection.getPlayerInfo(player.getUUID());
        }

        @Override
        public boolean isModelPartShown(PlayerModelPart part) {
            return player.isModelPartShown(part);
        }

        @Override
        public Parrot.@Nullable Variant getParrotVariantOnShoulder(boolean left) {
            return player.getParrotVariantOnShoulder(left);
        }

        @Override
        public boolean shouldShowName() {
            return false;
        }

        @Override
        public boolean isPickable() {
            return false;
        }

        @Override
        public boolean isPushable() {
            return false;
        }
    }

    private static @Nullable Vec3 near;
    private static @Nullable Figure shown;
    private static @Nullable OwnBack back;
    private static boolean isSeen;
    /** Black before its time, because the player would have seen its face. */
    private static boolean isTooSoon;
    private static int ticks;
    /** Between 0 and 1. */
    private static float black;
    private static float blackBefore;

    private BehindYou() {}

    @SubscribeEvent
    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(FollowerNear.TYPE, (follower, context) -> {
            switch (follower.state()) {
                case BEHIND -> near = follower.place();
                case GONE -> forget();
                case SEEN -> {
                    if (isSeen) return;
                    near = follower.place();
                    var player = Minecraft.getInstance().player;
                    if (player != null && shown == null) appear(player);
                    isSeen();
                }
            }
        });
    }

    // Appearing

    /** Once for each picture, after it's clear where the camera looks, and before anything is drawn. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || near == null && shown == null || event.getCamera().entity() != player) return;
        var view = new View(minecraft, event.getCamera(), player, event.getYaw(), event.getPitch(), (float) event.getPartialTick());
        if (isSeen) {
            hideItsFace(view, (float) event.getPartialTick());
            return;
        }
        if (shown != null && !view.shows(shown.position(), MUCH_WIDER)) disappear();
        if (shown == null && near != null && view.shows(near, WIDER)) appear(player);
        if (shown == null || !view.shows(shown.position(), INSIDE_THE_PICTURE) || !view.isClear(shown)) return;
        isSeen();
        ClientPacketDistributor.sendToServer(new LookedBack());
    }

    /** What can be seen on the screen, from the player's own eyes even when the camera is somewhere else. */
    private static final class View {
        private final LocalPlayer player;
        private final Vec3 eyes;
        private final Vec3 camera;
        private final Vec3 forwards;
        private final Vec3 up;
        private final Vec3 left;
        private final double width;
        private final double height;

        View(Minecraft minecraft, Camera camera, LocalPlayer player, float yaw, float pitch, float partialTicks) {
            var type = minecraft.options.getCameraType();
            this.player = player;
            eyes = player.getEyePosition(partialTicks);
            this.camera = type == CameraType.FIRST_PERSON ? eyes : camera.position();
            forwards = type.isMirrored() ? Vec3.directionFromRotation(-pitch, yaw + 180) : Vec3.directionFromRotation(pitch, yaw);
            up = type.isMirrored() ? Vec3.directionFromRotation(-pitch - 90, yaw + 180) : Vec3.directionFromRotation(pitch - 90, yaw);
            left = up.cross(forwards);
            height = Math.tan(camera.getFov() * Mth.DEG_TO_RAD / 2);
            width = height * minecraft.getWindow().getWidth() / minecraft.getWindow().getHeight();
        }

        /** @param more blocks beside the picture that count, too */
        boolean shows(Vec3 feet, double more) {
            for (double y : new double[] {1.6, 0.9, 0.2}) {
                var way = feet.add(0, y, 0).subtract(eyes);
                double far = way.dot(forwards);
                if (far < IN_FRONT * more) continue;
                if (Math.abs(way.dot(left)) < far * width + more && Math.abs(way.dot(up)) < far * height + more) return true;
            }
            return false;
        }

        boolean isClear(Entity entity) {
            for (double y : new double[] {1.6, 0.9}) {
                var context = new ClipContext(eyes, entity.position().add(0, y, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player);
                if (player.level().clip(context).getType() == HitResult.Type.MISS) return true;
            }
            return false;
        }
    }

    private static void appear(LocalPlayer player) {
        var level = Minecraft.getInstance().level;
        var place = near == null || level == null ? null : place(player, near);
        if (place == null) return;
        var way = place.subtract(player.position());
        float yaw = (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
        shown = new Figure(level, player, place, yaw);
        back = new OwnBack(yaw);
        level.addEntity(shown);
    }

    /** Never inside a wall. When somebody has shut a door there, it's on this side of the door. */
    private static @Nullable Vec3 place(LocalPlayer player, Vec3 wanted) {
        var way = player.position().subtract(wanted);
        if (!Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            // Players who see themselves would stand in front of it, so it looks over their shoulder.
            var close = wanted.add(way.scale(Math.max(0, 1 - CLOSE / Math.max(0.1, way.horizontalDistance()))));
            var side = new Vec3(-way.z, 0, way.x).normalize();
            for (double beside : BESIDE) {
                var place = close.add(side.scale(beside));
                if (fits(player, place)) return place;
            }
        }
        double most = way.horizontalDistance() - NEAREST;
        for (double closer = 0; closer == 0 || closer < most; closer += 0.25) {
            var place = wanted.add(way.normalize().scale(closer));
            if (fits(player, place)) return place;
        }
        return null;
    }

    private static boolean fits(LocalPlayer player, Vec3 place) {
        return player.level().noCollision(null, player.getType().getDimensions().makeBoundingBox(place).deflate(0.05));
    }

    private static void disappear() {
        if (shown != null && shown.level() instanceof ClientLevel level) level.removeEntity(NUMBER, Entity.RemovalReason.DISCARDED);
        shown = null;
    }

    private static void forget() {
        disappear();
        near = null;
        isSeen = false;
    }

    // After it has been seen

    private static void isSeen() {
        isSeen = true;
        isTooSoon = false;
        near = null;
        ticks = 0;
    }

    /** Whoever walks around it to see its face sees nothing at all, until the lights are back. */
    private static void hideItsFace(View view, float partialTicks) {
        if (shown == null) return;
        double dx = view.camera.x - shown.getX();
        double dz = view.camera.z - shown.getZ();
        if (back.hidesItsFace(ticks + partialTicks, dx, dz)) return;
        if (ticks < OwnBack.SEEN_TICKS) {
            beat();
            isTooSoon = true;
        }
        black = blackBefore = strength();
        disappear();
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.isPaused()) return;
        var player = minecraft.player;
        if (player == null || shown != null && shown.level() != player.level()) {
            forget();
            black = blackBefore = 0;
            return;
        }
        blackBefore = black;
        if (isSeen) {
            ticks++;
            if (shown != null) turnItsHead(player);
            if (ticks == OwnBack.SEEN_TICKS && !isTooSoon) beat();
        }
        boolean isBlack = isSeen && (isTooSoon || ticks >= OwnBack.SEEN_TICKS);
        black = isBlack ? Math.min(strength(), black + FADES_IN) : Math.max(0, black - FADES_OUT);
        if (isBlack && blackBefore >= strength()) disappear();
        if (ticks >= OwnBack.SEEN_TICKS + OwnBack.BLACK_TICKS) isSeen = false;
    }

    private static void turnItsHead(LocalPlayer player) {
        if (ticks == OwnBack.STILL_TICKS) back.turnTowards(player.getX() - shown.getX(), player.getZ() - shown.getZ(), player.getYHeadRot());
        shown.yHeadRotO = shown.yHeadRot;
        shown.setYHeadRot(back.headYaw(ticks));
    }

    private static void beat() {
        // The warden's, but the subtitles don't say so.
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(Tsukumogami.id("heartbeat"), SoundSource.AMBIENT, 1, 0.8F,
                RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    // The black moment

    /** Respects what the player has chosen in Minecraft's own settings. */
    private static float strength() {
        return LEAST_DARK + (1 - LEAST_DARK) * Minecraft.getInstance().options.darknessEffectScale().get().floatValue();
    }

    /** Nobody is locked out of the chat. */
    @SubscribeEvent
    static void register(RegisterHudLayersEvent event) {
        event.registerBelow(VanillaHudLayers.CHAT, Tsukumogami.id("black_moment"), BehindYou::draw);
    }

    /** It would be right on the back of its head. */
    @SubscribeEvent
    static void onHud(RenderHudLayerEvent.Pre event) {
        if (isSeen && shown != null && event.getName().equals(VanillaHudLayers.CROSSHAIR)) event.setCanceled(true);
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        float now = Mth.lerp(graphics.deltaTracker().getGameTimeDeltaPartialTick(false), blackBefore, black);
        if (now > 0) graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), ARGB.color(now, 0));
    }
}

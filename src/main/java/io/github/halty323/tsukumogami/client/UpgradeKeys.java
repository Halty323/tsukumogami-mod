package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.core.Zoom;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.net.Dash;
import io.github.halty323.tsukumogami.game.upgrade.ArmorUpgrades;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Two upgrades have keys: the clockwork eye zooms while its key is held, and the wind-up dash dashes. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class UpgradeKeys {
    private static final KeyMapping ZOOM = key(Upgrade.CLOCKWORK_EYE, "key.keyboard.v");
    private static final KeyMapping DASH = key(Upgrade.WIND_UP_DASH, "key.keyboard.b");
    private static final int DASH_TICKS = 5;
    private static final double WALKING_SPEED = 0.2;
    /** How many blocks somebody at that speed still slides on the ground. */
    private static final double SLIDING = 0.4;
    /** Presses the player onto the ground, so that they can dash up stairs. */
    private static final double DOWN = -0.1;

    /** Blocks per tick. */
    private static Vec3 way = Vec3.ZERO;
    private static int ticksLeft;
    private static boolean windingUp;

    private UpgradeKeys() {}

    /** The tooltip of the upgrade finds the key by this name. */
    private static KeyMapping key(Upgrade upgrade, String standard) {
        return new KeyMapping("key.tsukumogami." + Codecs.lowerCase(upgrade), InputConstants.getKey(standard).getValue(), NotebookKey.CATEGORY);
    }

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) {
        event.register(ZOOM);
        event.register(DASH);
    }

    // Zoom

    /** How many times nearer things look now. */
    private static int zoom() {
        var player = Minecraft.getInstance().player;
        if (player == null || !ZOOM.isDown()) return 1;
        return Math.max(1, UpgradeItems.activeAmount(player.getItemBySlot(EquipmentSlot.HEAD), Upgrade.CLOCKWORK_EYE));
    }

    @SubscribeEvent
    static void onFieldOfView(ComputeFovModifierEvent event) {
        int times = zoom();
        if (times == 1) return;
        double setting = Minecraft.getInstance().options.fov().get();
        event.setNewFovModifier((float) (Zoom.angle(setting * event.getNewFovModifier(), times) / setting));
    }

    @SubscribeEvent
    static void onTurn(CalculatePlayerTurnEvent event) {
        int times = zoom();
        if (times > 1) event.setMouseSensitivity(Zoom.mouseSetting(event.getMouseSensitivity(), times));
    }

    // Dash

    @SubscribeEvent
    static void onTick(ClientTickEvent.Pre event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        while (DASH.consumeClick()) {
            if (player != null && ArmorUpgrades.startDash(player)) dash(player);
        }
        if (!windingUp || player == null || player.getCooldowns().isOnCooldown(player.getItemBySlot(EquipmentSlot.FEET))) return;
        windingUp = false;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CROSSBOW_LOADING_END, 1.6F, 0.4F));
    }

    /** Where the player walks, or where they look while they stand still. */
    private static void dash(LocalPlayer player) {
        var walking = player.input.getMoveVector();
        var direction = walking.lengthSquared() > 0 ? new Vec3(walking.x, 0, walking.y) : new Vec3(0, 0, 1);
        int blocks = UpgradeItems.activeAmount(player.getItemBySlot(EquipmentSlot.FEET), Upgrade.WIND_UP_DASH);
        way = direction.yRot(-player.getYRot() * Mth.DEG_TO_RAD).normalize().scale((blocks - SLIDING) / DASH_TICKS);
        ticksLeft = DASH_TICKS + 1;
        windingUp = true;
        ClientPacketDistributor.sendToServer(new Dash());
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        var player = event.getEntity();
        if (ticksLeft == 0 || player != Minecraft.getInstance().player) return;
        ticksLeft--;
        var speed = ticksLeft > 0 ? way : way.normalize().scale(WALKING_SPEED);
        player.setDeltaMovement(speed.x, player.onGround() ? DOWN : 0, speed.z);
    }
}

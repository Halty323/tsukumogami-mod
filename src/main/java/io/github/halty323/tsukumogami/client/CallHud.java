package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Call;
import io.github.halty323.tsukumogami.core.Duet;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.power.Apparition;
import io.github.halty323.tsukumogami.game.power.call.Caller;
import io.github.halty323.tsukumogami.game.power.duet.Partners;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import org.jspecify.annotations.Nullable;

/** Beside the hotbar: which spirit would come, in a ring that fills up until it's ready again. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class CallHud {
    /** Right of the hotbar and of the sword that shows how strong the next hit is. */
    private static final int FROM_THE_MIDDLE = 134;
    private static final int FROM_THE_BOTTOM = 15;
    private static final int RADIUS = 12;
    private static final int THICKNESS = 2;
    private static final int DUET_RADIUS = 14;
    private static final int DUET = 0xFFFF8FC0;
    private static final int DUET_DIM = 0xFFB0597F;
    private static final int READY = 0xFFFFD35A;
    private static final int RESTING = 0xFF8FB4C8;
    private static final int EMPTY = 0x90000000;
    private static final int DIMMED = 0xA0101010;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int SECOND = 20;

    private static @Nullable Caller caller;
    /** From 0 to 1. */
    private static float ready;
    private static int secondsLeft;
    private static ItemStack icon = ItemStack.EMPTY;
    private static @Nullable UUID shown;
    /** The other one in the duet, or nothing while no duet is possible. */
    private static @Nullable Caller friend;
    private static ItemStack friendIcon = ItemStack.EMPTY;
    private static @Nullable UUID shownFriend;
    /** From 0 to 1. */
    private static float duetReady;

    private CallHud() {}

    @SubscribeEvent
    static void register(RegisterHudLayersEvent event) {
        event.registerAbove(VanillaHudLayers.HOTBAR, Tsukumogami.id("call"), CallHud::draw);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        showFriend(player == null || player.isSpectator() || !ServerConfig.isEnabled(ServerConfig.Power.DUETS) ? null : player);
        caller = player == null || player.isSpectator() || !ServerConfig.isEnabled(ServerConfig.Power.CALLS) ? null : Caller.of(player).orElse(null);
        if (caller == null) return;
        long ticks = player.getData(ModAttachments.POWER_TIMES).ticksUntil(caller.call(), player.level().getGameTime());
        ready = 1 - Math.clamp((float) ticks / Call.COOLDOWN_TICKS, 0, 1);
        secondsLeft = Mth.positiveCeilDiv((int) ticks, SECOND);
        if (caller.spirit().id().equals(shown)) return;
        shown = caller.spirit().id();
        icon = Apparition.itemOf(caller.spirit());
    }

    private static void showFriend(@Nullable Player player) {
        var partners = player == null ? Optional.<Partners>empty() : Partners.of(player);
        friend = partners.map(pair -> pair.both().stream().filter(one -> caller == null || !one.spirit().id().equals(caller.spirit().id()))
                .findFirst().orElseThrow()).orElse(null);
        if (friend == null) return;
        long ticks = player.getData(ModAttachments.POWER_TIMES).ticksUntilDuet(player.level().getGameTime());
        duetReady = 1 - Math.clamp((float) ticks / Duet.COOLDOWN_TICKS, 0, 1);
        if (friend.spirit().id().equals(shownFriend)) return;
        shownFriend = friend.spirit().id();
        friendIcon = Apparition.itemOf(friend.spirit());
    }

    static boolean isDuetReady() {
        return friend != null && duetReady == 1;
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        if (caller == null) return;
        int x = graphics.guiWidth() / 2 + FROM_THE_MIDDLE;
        int y = graphics.guiHeight() - FROM_THE_BOTTOM;
        drawRing(graphics, x, y, RADIUS, THICKNESS, ready, ready == 1 ? READY : RESTING);
        graphics.item(icon, x - 8, y - 8);
        if (friend != null) drawDuet(graphics, x, y, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        var font = Minecraft.getInstance().font;
        if (secondsLeft > 0) {
            graphics.fill(x - 8, y - 8, x + 8, y + 8, DIMMED);
            graphics.centeredText(font, String.valueOf(secondsLeft), x, y - 4, TEXT);
        } else if (!CallKey.KEY.isUnbound()) {
            graphics.text(font, CallKey.KEY.getTranslatedKeyMessage(), x + RADIUS - 2, y + 4, READY);
        }
    }

    /** A second ring around the first one, with the friend. It shows how long the two still rest, and then how long the key was held. */
    private static void drawDuet(GuiGraphicsExtractor graphics, int x, int y, float partialTick) {
        float held = CallKey.held(partialTick);
        boolean isReady = duetReady == 1;
        drawRing(graphics, x, y, DUET_RADIUS, 1, isReady && held == 0 ? 1 : isReady ? held : duetReady, isReady && held == 0 ? DUET_DIM : isReady ? DUET : RESTING);
        graphics.pose().pushMatrix();
        graphics.pose().translate(x - DUET_RADIUS - 4, y - DUET_RADIUS - 2).scale(0.625F, 0.625F);
        graphics.item(friendIcon, 0, 0);
        graphics.pose().popMatrix();
    }

    /** Clockwise from the top. */
    private static void drawRing(GuiGraphicsExtractor graphics, int middleX, int middleY, int radius, int thickness, float full, int color) {
        for (int x = -radius; x < radius; x++) {
            for (int y = -radius; y < radius; y++) {
                double distance = Math.hypot(x + 0.5, y + 0.5);
                if (distance > radius || distance < radius - thickness) continue;
                double turn = Math.atan2(x + 0.5, -(y + 0.5)) / Mth.TWO_PI;
                boolean isFull = (turn < 0 ? turn + 1 : turn) <= full;
                graphics.fill(middleX + x, middleY + y, middleX + x + 1, middleY + y + 1, isFull ? color : EMPTY);
            }
        }
    }
}

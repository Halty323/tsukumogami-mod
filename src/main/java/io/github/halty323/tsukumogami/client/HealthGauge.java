package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import org.jspecify.annotations.Nullable;

/** The strongest clockwork eye shows the health of whoever its owner looks at, also from far away. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class HealthGauge {
    private static final int DISTANCE = 64;
    private static final int BELOW_THE_CROSSHAIR = 14;
    private static final int WIDTH = 60;
    private static final int HEIGHT = 5;
    private static final int BACKGROUND = 0xA0000000;
    private static final int HEALTH = 0xFFD2362F;
    private static final int TEXT = 0xFFFFFFFF;

    private static @Nullable LivingEntity seen;

    private HealthGauge() {}

    @SubscribeEvent
    static void register(RegisterHudLayersEvent event) {
        event.registerAboveAll(Tsukumogami.id("health_gauge"), HealthGauge::draw);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        seen = player != null && UpgradeItems.activeLevel(player.getItemBySlot(EquipmentSlot.HEAD), Upgrade.CLOCKWORK_EYE)
                == Upgrade.CLOCKWORK_EYE.maxLevel() ? lookedAt(player) : null;
    }

    private static @Nullable LivingEntity lookedAt(Player player) {
        var eye = player.getEyePosition();
        var end = eye.add(player.getLookAngle().scale(DISTANCE));
        end = player.level().clip(new ClipContext(eye, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getLocation();
        // Whoever hides stays hidden.
        var hit = ProjectileUtil.getEntityHitResult(player, eye, end, new AABB(eye, end).inflate(1),
                entity -> entity instanceof LivingEntity && !(entity instanceof ArmorStand) && entity.isPickable()
                        && !entity.isInvisibleTo(player) && !entity.isDiscrete(), eye.distanceToSqr(end));
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        if (seen == null || !seen.isAlive()) return;
        var font = Minecraft.getInstance().font;
        int middle = graphics.guiWidth() / 2;
        int top = graphics.guiHeight() / 2 + BELOW_THE_CROSSHAIR;
        int left = middle - WIDTH / 2;
        float full = Math.clamp(seen.getHealth() / seen.getMaxHealth(), 0, 1);
        graphics.centeredText(font, seen.getDisplayName(), middle, top, TEXT);
        top += font.lineHeight + 1;
        graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, BACKGROUND);
        graphics.fill(left, top, left + Mth.ceil(full * WIDTH), top + HEIGHT, HEALTH);
        graphics.centeredText(font, Component.translatable("tsukumogami.health", Mth.ceil(seen.getHealth()), Mth.ceil(seen.getMaxHealth())),
                middle, top + HEIGHT + 3, TEXT);
    }
}

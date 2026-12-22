package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Powers;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.ServerConfig.Power;
import java.util.Collection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** What a broom spirit sweeps: drops into the inventory, and arrows aside. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class BroomPower {
    private static final double SPEED_AFTER_SWEEP = 0.5;

    private BroomPower() {}

    // Lowest priority: everything else that looks at the drops comes first, such as the memory of the first diamond.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBlockDrops(BlockDropsEvent event) {
        if (event.getBreaker() instanceof ServerPlayer player) collect(player, event.getDrops());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onMonsterDrops(LivingDropsEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && !(event.getEntity() instanceof Player)) {
            collect(player, event.getDrops());
        }
    }

    /** What doesn't fit stays in the drops and falls to the ground as usual. */
    private static void collect(ServerPlayer player, Collection<ItemEntity> drops) {
        var tool = player.getMainHandItem();
        if (SpiritPower.level(tool, SpiritKind.BROOM) == 0 || !SpiritPower.isTool(tool)
                || !ServerConfig.isEnabled(Power.COLLECT_DROPS)) return;
        boolean any = drops.removeIf(drop -> {
            var rest = drop.getItem().copy();
            player.getInventory().add(rest);
            drop.setItem(rest);
            return rest.isEmpty();
        });
        if (any) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F,
                    1.5F + player.getRandom().nextFloat());
        }
    }

    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow)
                || !(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer player)) return;
        if (arrow.getData(ModAttachments.SWEPT_ASIDE)) {
            event.setCanceled(true);
            return;
        }
        if (!ServerConfig.isEnabled(Power.SWEEP_ARROWS)) return;
        double chance = SpiritPower.armorLevels(player, SpiritKind.BROOM).stream().mapToDouble(Powers::sweepChance).sum();
        if (player.getRandom().nextFloat() >= chance) return;
        event.setCanceled(true);
        arrow.setData(ModAttachments.SWEPT_ASIDE, true);
        var movement = arrow.getDeltaMovement();
        int side = player.getRandom().nextBoolean() ? 1 : -1;
        arrow.setDeltaMovement(new Vec3(-movement.z * side, movement.y, movement.x * side).scale(SPEED_AFTER_SWEEP));
        arrow.needsSync = true;
        player.level().playSound(null, player.blockPosition(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 1, 1.4F);
    }
}

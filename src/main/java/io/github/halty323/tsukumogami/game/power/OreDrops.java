package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.game.ModAttachments;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * An ore that a player has mined with a talent.
 *
 * @param natural whether it may give more than usual. One that somebody has put there never does
 */
record OreDrops(PowerContext power, boolean natural) {
    /** @return empty for other blocks, without this talent, and with silk touch, which leaves the ore as it is */
    static Optional<OreDrops> with(Talent talent, BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer player) || !PlacedOres.isOre(event.getState())) return Optional.empty();
        var silkTouch = event.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
        if (event.getTool().getEnchantmentLevel(silkTouch) > 0) return Optional.empty();
        return PowerContext.ofTool(player, talent)
                .map(power -> new OreDrops(power, !PlacedOres.isPlaced(event.getLevel(), event.getPos())));
    }

    /** Counts for vain spirits, whatever they can do with ores. */
    @EventBusSubscriber(modid = Tsukumogami.ID)
    static final class Streak {
        private Streak() {}

        @SubscribeEvent(priority = EventPriority.HIGH)
        static void onDrops(BlockDropsEvent event) {
            if (event.getBreaker() instanceof ServerPlayer player && PlacedOres.isOre(event.getState())
                    && !PlacedOres.isPlaced(event.getLevel(), event.getPos())) player.getData(ModAttachments.POWER_STATE).streak++;
        }
    }
}

package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * The sockets of gear, for the row of pictures in its tooltip.
 *
 * @param resting whether the upgrades do nothing, because no spirit is awake in the gear
 */
public record Sockets(Rarity rarity, List<Upgrade> filled, int free, boolean resting) implements TooltipComponent {
    public static Sockets of(ItemStack gear) {
        var rarity = GrowthTracker.growthOf(gear).rarity();
        var filled = UpgradeItems.installedIn(gear).sockets();
        return new Sockets(rarity, filled, Math.max(0, rarity.sockets() - filled.size()),
                SpiritItems.spiritOf(gear).isEmpty() || SpiritItems.isAsleep(gear));
    }

    /** @return empty when a map maker hides the upgrades */
    public static Optional<TooltipComponent> picture(ItemStack gear) {
        var display = gear.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
        return display.shows(ModComponents.UPGRADES.get()) ? Optional.of(of(gear)) : Optional.empty();
    }
}

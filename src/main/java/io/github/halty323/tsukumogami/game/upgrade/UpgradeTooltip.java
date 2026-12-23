package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.item.ItemStack;

/** What the tooltip of gear says about its sockets. */
public final class UpgradeTooltip {
    private UpgradeTooltip() {}

    public static void add(ItemStack gear, Consumer<Component> lines) {
        var installed = UpgradeItems.installedIn(gear);
        int used = installed.sockets().size();
        int sockets = GrowthTracker.growthOf(gear).rarity().sockets();
        if (used == 0) {
            lines.accept(Component.translatable("tsukumogami.sockets", used, sockets).withStyle(ChatFormatting.GRAY));
            return;
        }
        var names = installed.sockets().stream().distinct().map(upgrade -> name(upgrade, installed)).toList();
        lines.accept(Component.translatable("tsukumogami.sockets.list", used, sockets,
                ComponentUtils.formatList(names, Component.literal(", "))).withStyle(ChatFormatting.GRAY));
        if (SpiritItems.spiritOf(gear).isEmpty() || SpiritItems.isAsleep(gear)) {
            lines.accept(Component.translatable("tsukumogami.sockets.resting").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** Such as "Spring Hammer II". */
    private static Component name(Upgrade upgrade, Installed installed) {
        return Component.translatable("tsukumogami.upgrade.level", Component.translatable(UpgradeItems.of(upgrade).getDescriptionId()),
                Component.translatable("enchantment.level." + installed.level(upgrade)));
    }
}

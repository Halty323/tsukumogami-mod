package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.Upgrade;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.item.ItemStack;

/** What the tooltip of gear says about its sockets. */
public final class UpgradeTooltip {
    private UpgradeTooltip() {}

    public static void add(ItemStack gear, Consumer<Component> lines) {
        var sockets = Sockets.of(gear);
        int used = sockets.filled().size();
        int all = sockets.rarity().sockets();
        if (used == 0) {
            lines.accept(Component.translatable("tsukumogami.sockets", used, all).withStyle(ChatFormatting.GRAY));
            return;
        }
        var installed = UpgradeItems.installedIn(gear);
        var names = sockets.filled().stream().distinct().map(upgrade -> name(upgrade, installed, sockets.rarity())).toList();
        lines.accept(Component.translatable("tsukumogami.sockets.list", used, all,
                ComponentUtils.formatList(names, Component.literal(", "))).withStyle(ChatFormatting.GRAY));
        if (sockets.resting()) {
            lines.accept(Component.translatable("tsukumogami.sockets.resting").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** Such as "Flywheel II". A spring hammer says how much it breaks, because that depends on the rarity too. */
    private static Component name(Upgrade upgrade, Installed installed, Rarity rarity) {
        var name = Component.translatable(UpgradeItems.of(upgrade).getDescriptionId());
        int level = installed.level(upgrade);
        if (upgrade != Upgrade.SPRING_HAMMER) {
            return Component.translatable("tsukumogami.upgrade.level", name, Component.translatable("enchantment.level." + level));
        }
        int size = Upgrade.hammerSize(rarity);
        return Component.translatable("tsukumogami.upgrade.hammer", name, size, size, upgrade.amount(level));
    }
}

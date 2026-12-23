package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.core.Installed;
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
        var names = sockets.filled().stream().distinct().map(upgrade -> name(upgrade, installed)).toList();
        lines.accept(Component.translatable("tsukumogami.sockets.list", used, all,
                ComponentUtils.formatList(names, Component.literal(", "))).withStyle(ChatFormatting.GRAY));
        if (sockets.resting()) {
            lines.accept(Component.translatable("tsukumogami.sockets.resting").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** Such as "Spring Hammer II". */
    private static Component name(Upgrade upgrade, Installed installed) {
        return Component.translatable("tsukumogami.upgrade.level", Component.translatable(UpgradeItems.of(upgrade).getDescriptionId()),
                Component.translatable("enchantment.level." + installed.level(upgrade)));
    }
}

package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ServerConfig;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** An upgrade that isn't installed yet. Its tooltip says plainly what it does. */
public final class UpgradeItem extends Item {
    private static final int LINES = 2;

    private final Upgrade upgrade;

    UpgradeItem(Upgrade upgrade, Properties properties) {
        super(properties);
        this.upgrade = upgrade;
    }

    public Upgrade upgrade() {
        return upgrade;
    }

    /** Such as "pickaxes" or "all armor". */
    static Component fittingGear(Upgrade upgrade) {
        var bodies = Arrays.stream(BodyType.values()).filter(upgrade::fits).toList();
        String key;
        if (bodies.size() == 1) key = Codecs.lowerCase(bodies.getFirst());
        else if (bodies.stream().allMatch(BodyType::isTool)) key = "tools";
        else if (bodies.stream().allMatch(BodyType::isArmor)) key = "armor";
        else key = "everything";
        return Component.translatable("tsukumogami.upgrade.for." + key);
    }

    @Override
    @SuppressWarnings("deprecation") // Minecraft's own items still use it for tooltips.
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tsukumogami.upgrade.for", fittingGear(upgrade)).withStyle(ChatFormatting.GOLD));
        var values = new ArrayList<Object>();
        for (int level = 1; level <= upgrade.maxLevel(); level++) values.add(upgrade.amount(level));
        // Only the texts of upgrades with a key mention it.
        values.add(Component.keybind("key.tsukumogami." + Codecs.lowerCase(upgrade)));
        for (int line = 1; line <= LINES; line++) {
            lines.accept(Component.translatable("tsukumogami.upgrade." + Codecs.lowerCase(upgrade) + "." + line, values.toArray())
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.accept(Component.translatable("tsukumogami.upgrade.again", upgrade.maxLevel()).withStyle(ChatFormatting.DARK_GRAY));
        if (!ServerConfig.isEnabled(upgrade)) {
            lines.accept(Component.translatable("tsukumogami.upgrade.switched_off").withStyle(ChatFormatting.RED));
        }
    }
}

package io.github.halty323.tsukumogami.game.book;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.SpiritBody;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.SpiritTooltip;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Shows what the player has learned. With a spirit in it, it's the living book. Without one, it's a silent notebook. */
public final class NotebookItem extends Item implements SpiritBody {
    public NotebookItem(Properties properties) {
        super(properties);
    }

    @Override
    public BodyType body() {
        return BodyType.BOOK;
    }

    @Override
    public Component getName(ItemStack stack) {
        return SpiritItems.spiritOf(stack).map(Spirit::name).<Component>map(Component::literal).orElseGet(() -> super.getName(stack));
    }

    @Override
    @SuppressWarnings("deprecation") // Minecraft's own items still use it for tooltips.
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        SpiritItems.spiritOf(stack).ifPresent(spirit -> lines.accept(SpiritTooltip.mood(spirit)));
    }
}

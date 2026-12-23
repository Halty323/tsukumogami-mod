package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.SpiritKind;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** An old object with a spirit in it. */
public final class SpiritItem extends Item implements SpiritBody {
    private final SpiritKind kind;

    SpiritItem(SpiritKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    /** The nature of the spirit that wakes up in it. */
    public SpiritKind kind() {
        return kind;
    }

    @Override
    public BodyType body() {
        return switch (kind) {
            case LANTERN -> BodyType.LANTERN;
            case BROOM -> BodyType.BROOM;
            case UMBRELLA -> BodyType.UMBRELLA;
            case MIRROR -> BodyType.MIRROR;
            case LUTE -> BodyType.LUTE;
            case SANDALS -> BodyType.SANDALS;
        };
    }

    @Override
    @SuppressWarnings("deprecation") // Minecraft's own items still use it for tooltips.
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        SpiritTooltip.add(stack, lines);
        if (stack.has(ModComponents.EMPTIED.get())) {
            lines.accept(Component.translatable("tsukumogami.emptied").withStyle(ChatFormatting.GRAY));
        }
    }
}

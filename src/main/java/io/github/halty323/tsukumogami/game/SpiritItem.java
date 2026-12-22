package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.MoodLevel;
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
        };
    }

    @Override
    @SuppressWarnings("deprecation") // Minecraft's own items still use it for tooltips.
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        SpiritItems.spiritOf(stack).ifPresent(spirit -> {
            lines.accept(Speech.nameOf(spirit));
            lines.accept(Component.translatable("tsukumogami.temperament." + Codecs.lowerCase(spirit.temperament()))
                    .withStyle(ChatFormatting.GRAY));
            lines.accept(Component.translatable("tsukumogami.mood." + Codecs.lowerCase(MoodLevel.of(spirit.mood())))
                    .withStyle(ChatFormatting.GRAY));
        });
    }
}

package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.SpiritKind;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** An old object with a spirit in it. */
public final class SpiritItem extends Item {
    private final SpiritKind kind;

    SpiritItem(SpiritKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public SpiritKind kind() {
        return kind;
    }

    @Override
    @SuppressWarnings("deprecation") // Minecraft's own items still use it for tooltips.
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        SpiritItems.spiritOf(stack).ifPresent(spirit -> {
            lines.accept(Speech.nameOf(spirit));
            lines.accept(Component.translatable("tsukumogami.temperament." + Codecs.lowerCase(spirit.temperament()))
                    .withStyle(ChatFormatting.GRAY));
            lines.accept(Component.translatable("tsukumogami.mood." + moodWord(spirit.mood()))
                    .withStyle(ChatFormatting.GRAY));
        });
    }

    private static String moodWord(int mood) {
        if (mood < -60) return "furious";
        if (mood < -20) return "upset";
        if (mood <= 20) return "calm";
        return mood <= 60 ? "happy" : "devoted";
    }
}

package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.MoodLevel;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** What a tooltip says about the spirit, in every item it can live in. */
public final class SpiritTooltip {
    private SpiritTooltip() {}

    public static void add(ItemStack stack, Consumer<Component> lines) {
        SpiritItems.spiritOf(stack).ifPresent(spirit -> {
            lines.accept(Speech.nameOf(spirit));
            lines.accept(Component.translatable("tsukumogami.temperament." + Codecs.lowerCase(spirit.temperament()))
                    .withStyle(ChatFormatting.GRAY));
            lines.accept(Component.translatable("tsukumogami.mood." + Codecs.lowerCase(MoodLevel.of(spirit.mood())))
                    .withStyle(ChatFormatting.GRAY));
        });
    }
}

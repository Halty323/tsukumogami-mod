package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.Wishes;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/** What a tooltip says about the spirit, in every item it can live in. */
public final class SpiritTooltip {
    private SpiritTooltip() {}

    public static void add(ItemStack stack, Consumer<Component> lines) {
        addSpirit(stack, lines);
        addWishes(stack, lines);
    }

    public static void addSpirit(ItemStack stack, Consumer<Component> lines) {
        SpiritItems.spiritOf(stack).ifPresent(spirit -> {
            lines.accept(Speech.nameOf(spirit));
            lines.accept(Component.translatable("tsukumogami.temperament." + Codecs.lowerCase(spirit.temperament()))
                    .withStyle(ChatFormatting.GRAY));
            lines.accept(Component.translatable("tsukumogami.mood." + Codecs.lowerCase(MoodLevel.of(spirit.mood())))
                    .withStyle(ChatFormatting.GRAY));
        });
    }

    /** The wishes it has told so far. */
    public static void addWishes(ItemStack stack, Consumer<Component> lines) {
        SpiritItems.spiritOf(stack).ifPresent(spirit -> {
            for (int number = 1; number <= spirit.wishesKnown(); number++) lines.accept(wish(spirit, number).withStyle(ChatFormatting.GRAY));
            if (spirit.wishesKnown() == Wishes.COUNT) lines.accept(hatedMetal(spirit));
        });
    }

    /** Says plainly what the spirit wants. */
    public static MutableComponent wish(Spirit spirit, int number) {
        var wish = Wishes.of(spirit.id()).inOrder().get(number - 1);
        return Component.translatable("tsukumogami.wish", number, Wishes.COUNT,
                Component.translatable("tsukumogami.wish." + Codecs.name(wish)));
    }

    public static Component hatedMetal(Spirit spirit) {
        return Component.translatable("tsukumogami.wish.hates",
                Component.translatable("tsukumogami.material." + Codecs.lowerCase(Wishes.of(spirit.id()).hates()))).withStyle(ChatFormatting.GRAY);
    }
}

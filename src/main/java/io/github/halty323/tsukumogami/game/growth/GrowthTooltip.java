package io.github.halty323.tsukumogami.game.growth;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Shows the rarity of gear, and says plainly what it needs to grow. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class GrowthTooltip {
    private static final int TICKS_PER_MINUTE = 1_200;

    private GrowthTooltip() {}

    public static int color(Rarity rarity) {
        return switch (rarity) {
            case COMMON -> 0xFFFFFF;
            case UNCOMMON -> 0x55E05A;
            case RARE -> 0x5AA0FF;
            case EPIC -> 0xC77DFF;
            case LEGENDARY -> 0xFFA42B;
        };
    }

    public static MutableComponent name(Rarity rarity) {
        return Component.translatable("tsukumogami.rarity." + Codecs.lowerCase(rarity)).withColor(color(rarity));
    }

    /** Common gear keeps the colour that Minecraft gives it, such as the one of enchanted items. */
    public static Component inItsColor(ItemStack stack, Component text) {
        var rarity = GrowthTracker.growthOf(stack).rarity();
        return rarity == Rarity.COMMON ? text : text.copy().withColor(color(rarity));
    }

    public static void add(ItemStack stack, Consumer<Component> lines) {
        var growth = GrowthTracker.growthOf(stack);
        lines.accept(name(growth.rarity()));
        if (growth.rarity().next().isPresent()) lines.accept(whatIsMissing(stack).withStyle(ChatFormatting.GRAY));
    }

    /** Such as "12 of 30 minutes of work until its next ritual". */
    public static MutableComponent minutes(ItemStack stack) {
        var growth = GrowthTracker.growthOf(stack);
        return Component.translatable("tsukumogami.growth." + (((GearItem) stack.getItem()).body().isTool() ? "tool" : "armor"),
                growth.usedTicks() / TICKS_PER_MINUTE, growth.rarity().usedTicksNeeded() / TICKS_PER_MINUTE);
    }

    public static MutableComponent whatIsMissing(ItemStack stack) {
        var growth = GrowthTracker.growthOf(stack);
        if (growth.rarity().next().isEmpty()) return text("legendary");
        var mood = SpiritItems.spiritOf(stack).map(Spirit::mood).map(MoodLevel::of);
        if (mood.isEmpty()) return text("empty");
        if (!growth.isUsedEnough()) return minutes(stack);
        return text(growth.isReady(mood.get()) ? "ready" : Codecs.lowerCase(growth.rarity().moodNeeded()));
    }

    private static MutableComponent text(String key) {
        return Component.translatable("tsukumogami.growth." + key);
    }

    /** Minecraft doesn't ask the item for the colour of a name from an anvil. */
    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (stack.getItem() instanceof GearItem && stack.has(DataComponents.CUSTOM_NAME) && !event.getToolTip().isEmpty()) {
            event.getToolTip().set(0, inItsColor(stack, event.getToolTip().getFirst()));
        }
    }
}

package io.github.halty323.tsukumogami.game.machine.copy;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.GrindstoneEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** What is different about things that came out of a mirror. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class CopyEvents {
    private CopyEvents() {}

    /** The magic on a copy is only a picture of magic, so it can't be turned into experience. */
    @SubscribeEvent
    static void onGrind(GrindstoneEvent.OnTakeItem event) {
        if (CopyMark.of(event.getTopItem()).isPresent() || CopyMark.of(event.getBottomItem()).isPresent()) event.setXp(0);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        var lines = event.getToolTip();
        if (CopyMark.isCursed(stack) && !lines.isEmpty()) lines.set(0, CopyVoice.mirrored(lines.getFirst().getString()).withColor(0xA9C8D8));
        int at = Math.min(1, lines.size());
        CopyMark.of(stack).ifPresent(mark -> {
            switch (mark.state()) {
                case PLAIN -> lines.add(at, say("plain").withStyle(ChatFormatting.DARK_GRAY));
                case WON_BACK -> lines.add(at, say("won_back").withStyle(ChatFormatting.AQUA));
                case CURSED -> {
                    lines.add(at, say("cursed").withStyle(ChatFormatting.RED));
                    lines.add(at + 1, say("cursed.how").withStyle(ChatFormatting.GRAY));
                }
            }
        });
        BehindGlass.of(stack).ifPresent(glass -> {
            lines.add(say("behind_the_glass").withStyle(ChatFormatting.RED));
            for (var thing : glass.things()) lines.add(Component.literal(thing.count() + " × ").append(thing.create().getHoverName()).withStyle(ChatFormatting.GRAY));
        });
    }

    private static MutableComponent say(String what) {
        return Component.translatable("tsukumogami.copy." + what);
    }
}

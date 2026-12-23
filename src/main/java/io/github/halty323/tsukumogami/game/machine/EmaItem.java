package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.machine.Hanging;
import io.github.halty323.tsukumogami.game.ModComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

/** A plaque in the hand. It keeps its sentence. */
public final class EmaItem extends BlockItem {
    EmaItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** Before the block itself, so that nobody has to sneak to hang a plaque on a chest. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || player.isSecondaryUseActive()) return InteractionResult.PASS;
        var where = Place.whereIs(context.getLevel(), context.getClickedPos(), context.getClickedFace());
        return where == Hanging.BLOCK ? InteractionResult.PASS : useOn(context);
    }

    @Override
    @SuppressWarnings("deprecation") // Minecraft's own items still use it for tooltips.
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        var sentence = stack.get(ModComponents.SENTENCE.get());
        if (sentence == null) {
            lines.accept(Component.translatable("tsukumogami.ema.tooltip").withStyle(ChatFormatting.GRAY));
        } else {
            lines.accept(SentenceText.of(sentence).withStyle(ChatFormatting.GOLD));
            lines.accept(Component.translatable("tsukumogami.ema.tooltip.written").withStyle(ChatFormatting.GRAY));
        }
    }
}

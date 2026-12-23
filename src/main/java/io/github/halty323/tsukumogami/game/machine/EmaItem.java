package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.machine.Hanging;
import io.github.halty323.tsukumogami.game.ModComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;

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
        if (where == Hanging.BLOCK) return InteractionResult.PASS;
        var result = useOn(context);
        // On a pile of chests, it's easy to hit the lid of a lower one, and there's no room.
        if (!result.consumesAction() && where != Hanging.MACHINE) result = useOn(inFront(context, player));
        if (!result.consumesAction() && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatable("tsukumogami.ema.no_room"));
        }
        return result;
    }

    /** The side that looks at the player. On a machine, every side means something else, so there the player has to choose. */
    private static UseOnContext inFront(UseOnContext context, Player player) {
        return new UseOnContext(player, context.getHand(),
                new BlockHitResult(context.getClickLocation(), player.getDirection().getOpposite(), context.getClickedPos(), false));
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

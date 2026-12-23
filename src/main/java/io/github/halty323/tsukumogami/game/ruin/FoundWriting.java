package io.github.halty323.tsukumogami.game.ruin;

import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.book.Steps;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import io.github.halty323.tsukumogami.game.net.WritingFound;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A torn page from an abandoned farm. What it says is decided when somebody reads it, so players always find something new. */
public final class FoundWriting extends Item {
    public FoundWriting(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer reader)) return InteractionResult.SUCCESS;
        if (!reader.hasData(ModAttachments.BOOK)) {
            reader.sendOverlayMessage(Component.translatable("tsukumogami.writing.no_book"));
            return InteractionResult.FAIL;
        }
        var known = reader.getData(ModAttachments.WRITINGS);
        var found = WritingLoader.writings().next(known);
        if (found.isEmpty()) {
            reader.sendOverlayMessage(Component.translatable("tsukumogami.writing.known"));
            return InteractionResult.FAIL;
        }
        reader.setData(ModAttachments.WRITINGS, Stream.concat(known.stream(), Stream.of(found.get().id())).toList());
        player.getItemInHand(hand).consume(1, player);
        // Somebody who got the page from a friend can read it too.
        Steps.did(reader, Step.FARM);
        level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 1);
        ModPayloads.send(reader, new WritingFound(found.get().id()));
        return InteractionResult.SUCCESS;
    }

    @Override
    @SuppressWarnings("deprecation") // The game's own items still use it for tooltips.
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tsukumogami.writing.use").withStyle(ChatFormatting.GRAY));
    }
}

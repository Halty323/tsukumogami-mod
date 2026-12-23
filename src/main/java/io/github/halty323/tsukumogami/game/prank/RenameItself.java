package io.github.halty323.tsukumogami.game.prank;

import io.github.halty323.tsukumogami.game.ModComponents;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The item shows a silly name for ten minutes. */
public final class RenameItself implements Prank {
    private static final int DURATION_TICKS = 12_000;
    /** The names are in the language file: tsukumogami.prank_name.1 and so on. */
    private static final int NAMES = 10;

    @Override
    public boolean canRun(ServerPlayer player, ItemStack spiritItem) {
        return !spiritItem.has(ModComponents.PRANK_NAME.get());
    }

    @Override
    public void run(ServerPlayer player, ItemStack spiritItem, RandomGenerator rng) {
        var original = Optional.ofNullable(spiritItem.get(DataComponents.CUSTOM_NAME));
        Component shown = Component.translatable("tsukumogami.prank_name." + (1 + rng.nextInt(NAMES)));
        long until = player.level().getGameTime() + DURATION_TICKS;
        spiritItem.set(ModComponents.PRANK_NAME.get(), new PrankName(shown, original, until));
        spiritItem.set(DataComponents.CUSTOM_NAME, shown);
    }

    public static void restoreIfOver(ItemStack stack, long now) {
        var prank = stack.get(ModComponents.PRANK_NAME.get());
        if (prank != null && now >= prank.until()) restore(stack, prank);
    }

    /** Ends the joke early. */
    public static void restore(ItemStack stack) {
        var prank = stack.get(ModComponents.PRANK_NAME.get());
        if (prank != null) restore(stack, prank);
    }

    /** Puts the old name back, unless the player has given the item a new one since. */
    private static void restore(ItemStack stack, PrankName prank) {
        stack.remove(ModComponents.PRANK_NAME.get());
        if (prank.shown().equals(stack.get(DataComponents.CUSTOM_NAME))) {
            stack.set(DataComponents.CUSTOM_NAME, prank.original().orElse(null));
        }
    }
}

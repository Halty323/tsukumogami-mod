package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.book.BookScreen;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import io.github.halty323.tsukumogami.game.growth.GrowthItems;
import java.util.Optional;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Opens the notebook, with a key or by using it. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
public final class NotebookKey {
    static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Tsukumogami.id("main"));
    private static final KeyMapping KEY = new KeyMapping("key.tsukumogami.notebook",
            InputConstants.getKey("key.keyboard.n").getValue(), CATEGORY);

    private NotebookKey() {}

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(KEY);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        while (KEY.consumeClick()) {
            if (minecraft.player == null || minecraft.gui.screen() != null) continue;
            find(minecraft.player).ifPresentOrElse(BookScreen::open,
                    () -> minecraft.player.sendOverlayMessage(Component.translatable("tsukumogami.notes.no_notebook")));
        }
    }

    @SubscribeEvent
    static void onUse(PlayerInteractEvent.RightClickItem event) {
        if (!event.getLevel().isClientSide() || !event.getItemStack().is(GrowthItems.NOTEBOOK.get())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        BookScreen.open(event.getItemStack());
    }

    /** The player's own living book, or else any notebook. */
    private static Optional<ItemStack> find(Player player) {
        return LivingBook.carriedBy(player).or(() -> {
            for (var stack : player.getInventory()) if (stack.is(GrowthItems.NOTEBOOK.get())) return Optional.of(stack);
            return Optional.empty();
        });
    }

    public static boolean matches(KeyEvent event) {
        return KEY.matches(event);
    }

    /** Where to look for what was just learned. */
    static Component hint() {
        return KEY.isUnbound() ? Component.translatable("tsukumogami.notes.arrived_without_key")
                : Component.translatable("tsukumogami.notes.arrived", KEY.getTranslatedKeyMessage());
    }
}

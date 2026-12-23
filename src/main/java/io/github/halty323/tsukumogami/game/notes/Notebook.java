package io.github.halty323.tsukumogami.game.notes;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Notes;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.growth.GrowthItems;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;

/** Writes into the notebooks of players. */
public final class Notebook {
    private Notebook() {}

    /** @return whether that was news */
    public static boolean learnRitual(ServerPlayer player, Spirit spirit, BodyType body, Ritual ritual) {
        return write(player, player.getData(ModAttachments.NOTES).learnRitual(spirit, body, ritual));
    }

    /** @return whether that was news */
    public static boolean learnMachine(ServerPlayer player, Spirit spirit, BodyType body) {
        return write(player, player.getData(ModAttachments.NOTES).learnMachine(spirit, body));
    }

    private static boolean write(ServerPlayer player, Notes notes) {
        var before = player.getData(ModAttachments.NOTES);
        if (notes.equals(before)) return false;
        player.setData(ModAttachments.NOTES, notes);
        // Only the first one is a gift. Later the player may keep it in a chest.
        if (before.pages().isEmpty() && !player.getInventory().contains(stack -> stack.is(GrowthItems.NOTEBOOK.get()))) {
            player.getInventory().placeItemBackInInventory(new ItemStack(GrowthItems.NOTEBOOK.get()), Prediction.SERVER_ONLY);
        }
        return true;
    }

    /** For everybody who knows it, because friends can draw the same fortune. */
    public static void forgetRitual(MinecraftServer server, UUID spirit) {
        for (var player : server.getPlayerList().getPlayers()) {
            var before = player.getData(ModAttachments.NOTES);
            var after = before.forgetRitual(spirit);
            if (!after.equals(before)) player.setData(ModAttachments.NOTES, after);
        }
    }
}

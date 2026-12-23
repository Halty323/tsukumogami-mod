package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.JewelSteel;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.net.ChaptersLearned;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import java.util.HashSet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Things that a player has to learn before the book and the machines show them. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Knowledge {
    /** How to make jewel steel on purpose. Nobody alive can teach it. */
    public static final String JEWEL_STEEL = JewelSteel.ID;
    /** That it exists at all. */
    public static final String LUCKY_STEEL = "lucky_jewel_steel";
    private static final String MACHINES = "tsukumogami:machines";
    private static final int SECOND = 20;

    private Knowledge() {}

    /** Works on both sides, but the player's own game only knows about its own player. */
    public static boolean has(Player player, String id) {
        return player.getData(ModAttachments.KNOWLEDGE).contains(id);
    }

    /** @return false when the player knew it already */
    public static boolean learn(ServerPlayer player, String id) {
        var known = new HashSet<>(player.getData(ModAttachments.KNOWLEDGE));
        if (!known.add(id)) return false;
        player.setData(ModAttachments.KNOWLEDGE, known);
        return true;
    }

    /** Whoever holds the first lump finds a new page in their book. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % SECOND != 0) return;
        if (has(player, LUCKY_STEEL) || !player.getInventory().contains(stack -> stack.is(MachineItems.JEWEL_STEEL_LUMP))) return;
        learn(player, LUCKY_STEEL);
        if (player.hasData(ModAttachments.BOOK)) ModPayloads.send(player, new ChaptersLearned(MACHINES));
    }
}

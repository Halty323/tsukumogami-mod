package io.github.halty323.tsukumogami.game.book;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.SpiritBody;
import io.github.halty323.tsukumogami.game.SpiritItems;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Keeps the family album in the living book up to date. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class AlbumKeeper {
    private static final int SECOND = 20;

    private AlbumKeeper() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % SECOND == 0 && !player.isSpectator()) update(player);
    }

    /** Spirits remember once in a minute that they were carried, so nothing is sent more often than that. */
    public static void update(ServerPlayer player) {
        var before = player.getData(ModAttachments.ALBUM);
        var after = before;
        for (var stack : SpiritItems.carriedBy(player)) {
            var spirit = SpiritItems.spiritOf(stack).orElseThrow();
            if (spirit.kind() == SpiritKind.BOOK || !(stack.getItem() instanceof SpiritBody item)) continue;
            var known = after.of(spirit.id());
            boolean isNews = known.isEmpty() || known.get().body() != item.body() || known.get().spirit().lastCarried() != spirit.lastCarried();
            if (isNews) after = after.with(spirit, item.body());
        }
        if (after != before) player.setData(ModAttachments.ALBUM, after);
    }
}

package io.github.halty323.tsukumogami.game.prank;

import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import io.github.halty323.tsukumogami.game.book.Reading;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import io.github.halty323.tsukumogami.game.net.ShutBook;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The living book closes itself while it's being read. Never when the player needs the page, and never to a companion. */
public final class SnapShut implements Prank {
    @Override
    public boolean canRun(ServerPlayer player, ItemStack spiritItem) {
        var reading = player.getData(ModAttachments.READING);
        return LivingBook.isCurrent(spiritItem, player) && reading.open() && !reading.important()
                && !LivingBook.stage(player).isAtLeast(Friendship.COMPANION);
    }

    @Override
    public void run(ServerPlayer player, ItemStack spiritItem, RandomGenerator rng) {
        player.setData(ModAttachments.READING, Reading.NOTHING);
        ModPayloads.send(player, new ShutBook());
    }
}

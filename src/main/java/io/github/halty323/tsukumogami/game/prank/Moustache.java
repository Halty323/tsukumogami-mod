package io.github.halty323.tsukumogami.game.prank;

import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The living book paints a moustache on a portrait in the album. It's in on it with the player, and it's gone the next morning. */
public final class Moustache implements Prank {
    @Override
    public boolean canRun(ServerPlayer player, ItemStack spiritItem) {
        var album = player.getData(ModAttachments.ALBUM);
        return LivingBook.isCurrent(spiritItem, player) && LivingBook.stage(player).isAtLeast(Friendship.COMPANION)
                && !album.portraits().isEmpty() && album.moustache().isEmpty();
    }

    @Override
    public boolean gloats() {
        return false;
    }

    @Override
    public void run(ServerPlayer player, ItemStack spiritItem, RandomGenerator rng) {
        var album = player.getData(ModAttachments.ALBUM);
        var victim = album.portraits().get(rng.nextInt(album.portraits().size())).spirit();
        player.setData(ModAttachments.ALBUM, album.withMoustache(Optional.of(victim.id())));
        SpiritItems.spiritOf(spiritItem).ifPresent(book -> Speech.sayLine(player, book, LineUse.BOOK_DRAWS, rng));
    }

    public static void wipeOff(ServerPlayer player) {
        var album = player.getData(ModAttachments.ALBUM);
        if (album.moustache().isPresent()) player.setData(ModAttachments.ALBUM, album.withMoustache(Optional.empty()));
    }
}

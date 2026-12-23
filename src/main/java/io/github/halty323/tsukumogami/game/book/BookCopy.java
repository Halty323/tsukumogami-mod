package io.github.halty323.tsukumogami.game.book;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.player.Player;

/** On a notebook with a living book in it: whose it is, and which of its items this is. */
public record BookCopy(UUID owner, int copy) {
    public static final Codec<BookCopy> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(BookCopy::owner),
            Codec.INT.fieldOf("copy").forGetter(BookCopy::copy)
    ).apply(i, BookCopy::new));

    public boolean belongsTo(Player player) {
        return owner.equals(player.getUUID());
    }
}

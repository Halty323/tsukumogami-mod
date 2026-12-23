package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The player has opened their book, turned to another page or closed the book.
 *
 * @param important whether the page is about a ritual that is going on
 */
public record ReadsBook(boolean open, boolean important) implements CustomPacketPayload {
    public static final Type<ReadsBook> TYPE = new Type<>(Tsukumogami.id("reads_book"));
    static final StreamCodec<ByteBuf, ReadsBook> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ReadsBook::open,
            ByteBufCodecs.BOOL, ReadsBook::important,
            ReadsBook::new);

    @Override
    public Type<ReadsBook> type() {
        return TYPE;
    }
}

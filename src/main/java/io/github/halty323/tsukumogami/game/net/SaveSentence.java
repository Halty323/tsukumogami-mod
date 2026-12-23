package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.machine.Sentence;
import io.github.halty323.tsukumogami.game.machine.EmaMenu;
import io.github.halty323.tsukumogami.game.machine.Sentences;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

/**
 * The player has changed what stands on a plaque.
 *
 * @param menu the number of the open menu
 */
public record SaveSentence(int menu, Sentence sentence) implements CustomPacketPayload {
    public static final Type<SaveSentence> TYPE = new Type<>(Tsukumogami.id("save_sentence"));
    static final StreamCodec<ByteBuf, SaveSentence> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SaveSentence::menu, Sentences.STREAM_CODEC, SaveSentence::sentence, SaveSentence::new);

    void save(Player player) {
        if (player.containerMenu instanceof EmaMenu open && open.containerId == menu) open.write(player, sentence);
    }

    @Override
    public Type<SaveSentence> type() {
        return TYPE;
    }
}

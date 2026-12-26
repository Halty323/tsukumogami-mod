package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.book.BookContents;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import io.github.halty323.tsukumogami.game.book.Steps;
import io.github.halty323.tsukumogami.game.kakuriyo.Falling;
import io.github.halty323.tsukumogami.game.machine.copy.ReflectionDuel;
import io.github.halty323.tsukumogami.game.power.call.Calls;
import io.github.halty323.tsukumogami.game.power.duet.Duets;
import io.github.halty323.tsukumogami.game.terror.FollowerScene;
import io.github.halty323.tsukumogami.game.upgrade.ArmorUpgrades;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Everything this mod sends between the server and its players. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class ModPayloads {
    private static final String VERSION = "1";

    private ModPayloads() {}

    /** Does nothing for players whose game doesn't know this mod. */
    public static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection.hasChannel(payload)) PacketDistributor.sendToPlayer(player, payload);
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(VERSION)
                .playToClient(FortuneDrawn.TYPE, FortuneDrawn.CODEC)
                .playToClient(Dreamt.TYPE, Dreamt.CODEC)
                .playToClient(TeaServed.TYPE, TeaServed.CODEC)
                .playToClient(ShutBook.TYPE, ShutBook.CODEC)
                .playToClient(BookContents.TYPE, BookContents.CODEC)
                .playToClient(ChaptersLearned.TYPE, ChaptersLearned.CODEC)
                .playToClient(BookScene.TYPE, BookScene.CODEC)
                .playToClient(WritingFound.TYPE, WritingFound.CODEC)
                .playToClient(CraneFlight.TYPE, CraneFlight.CODEC)
                .playToClient(CraneShow.TYPE, CraneShow.CODEC)
                .playToClient(PaperStep.TYPE, PaperStep.CODEC)
                .playToClient(PlaceContents.TYPE, PlaceContents.CODEC)
                .playToClient(PlaqueNews.TYPE, PlaqueNews.CODEC)
                .playToClient(Glimpse.TYPE, Glimpse.CODEC)
                .playToClient(FollowerNear.TYPE, FollowerNear.CODEC)
                .playToServer(LookedBack.TYPE, LookedBack.CODEC, (looked, context) -> FollowerScene.isSeen((ServerPlayer) context.player()))
                .playToClient(FallStarts.TYPE, FallStarts.CODEC)
                .playToServer(FallNews.TYPE, FallNews.CODEC, (news, context) -> Falling.hear((ServerPlayer) context.player(), news))
                .playToClient(DuelOffer.TYPE, DuelOffer.CODEC)
                .playToServer(DuelAnswer.TYPE, DuelAnswer.CODEC, (answer, context) -> ReflectionDuel.accept((ServerPlayer) context.player(), answer))
                .playToServer(SkipScene.TYPE, SkipScene.CODEC, (skip, context) ->
                        ReflectionDuel.of(context.player()).ifPresent(duel -> duel.skipScene((ServerPlayer) context.player())))
                .playToServer(SaveSentence.TYPE, SaveSentence.CODEC, (written, context) -> written.save(context.player()))
                .playToServer(ChapterRead.TYPE, ChapterRead.CODEC, (read, context) -> Steps.isRead((ServerPlayer) context.player(), read))
                .playToServer(Dash.TYPE, Dash.CODEC, (dash, context) -> ArmorUpgrades.startDash(context.player()))
                .playToServer(CallSpirit.TYPE, CallSpirit.CODEC, (call, context) -> {
                    if (call.isDuet()) Duets.start((ServerPlayer) context.player());
                    else Calls.call((ServerPlayer) context.player());
                })
                .playToServer(ReadsBook.TYPE, ReadsBook.CODEC, (reads, context) -> LivingBook.isRead((ServerPlayer) context.player(), reads));
    }
}

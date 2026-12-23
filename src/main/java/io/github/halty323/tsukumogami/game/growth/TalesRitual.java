package io.github.halty323.tsukumogami.game.growth;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.game.LineLoader;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.Terror;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;

/** Tells an item one tale for each candle at night. Each candle goes out after its tale, and the last one is the player's choice. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class TalesRitual {
    /** How far the candles may be from the small shrine, in every direction. */
    public static final int CANDLE_DISTANCE = 5;
    private static final int LEAVING_DISTANCE = 16;

    private TalesRitual() {}

    /** Runs on the client too, so the candle doesn't flicker there. */
    @SubscribeEvent
    static void onUseCandle(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty()
                || !AbstractCandleBlock.isLit(event.getLevel().getBlockState(event.getPos()))) return;
        var shrine = shrineNear(event.getLevel(), event.getPos());
        if (shrine == null) return;
        if (!Rituals.timeOfDay(event.getLevel()).equals(Optional.of(Ritual.TimeOfDay.NIGHT))) {
            if (player instanceof ServerPlayer) player.sendOverlayMessage(Component.translatable("tsukumogami.ritual.tales.only_at_night"));
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player instanceof ServerPlayer serverPlayer) shrine.withRitual(state -> tell(serverPlayer, shrine, state, event.getPos().immutable()));
    }

    private static @Nullable SmallShrineBlockEntity shrineNear(Level level, BlockPos candle) {
        for (var pos : around(candle)) {
            if (level.getBlockEntity(pos) instanceof SmallShrineBlockEntity shrine
                    && Rituals.readyFor(shrine.item(), Ritual.Tales.class).isPresent()) return shrine;
        }
        return null;
    }

    private static Iterable<BlockPos> around(BlockPos center) {
        return BlockPos.betweenClosed(center.offset(-CANDLE_DISTANCE, -CANDLE_DISTANCE, -CANDLE_DISTANCE),
                center.offset(CANDLE_DISTANCE, CANDLE_DISTANCE, CANDLE_DISTANCE));
    }

    /** All burning candles close enough to the shrine. Several candles in one block count as one. */
    public static List<BlockPos> burningCandles(Level level, BlockPos shrine) {
        var found = new ArrayList<BlockPos>();
        for (var pos : around(shrine)) {
            if (AbstractCandleBlock.isLit(level.getBlockState(pos))) found.add(pos.immutable());
        }
        return found;
    }

    private static void tell(ServerPlayer player, SmallShrineBlockEntity shrine, ShrineRitual state, BlockPos candle) {
        var level = player.level();
        int tales = Rituals.readyFor(shrine.item(), Ritual.Tales.class).orElseThrow().candles();
        var spirit = SpiritItems.spiritOf(shrine.item()).orElseThrow();
        if (!state.isHeldBy(player)) {
            state.stop(level);
            state.start(player, spirit.id());
        }
        if (state.told.contains(candle)) {
            player.sendOverlayMessage(Component.translatable("tsukumogami.ritual.tales.told"));
            return;
        }
        var burning = burningCandles(level, shrine.getBlockPos());
        burning.removeAll(state.told);
        int missing = tales - state.told.size() - burning.size();
        if (missing > 0) {
            player.sendOverlayMessage(Component.translatable("tsukumogami.ritual.tales.more_candles", missing));
            return;
        }
        var lines = new ArrayList<>(LineLoader.book(spirit.kind()).all(LineUse.TALE, spirit));
        Collections.shuffle(lines, new Random(spirit.id().hashCode()));
        if (!lines.isEmpty()) Speech.say(player, spirit, lines.get(state.told.size() % lines.size()));
        AbstractCandleBlock.extinguish(player, level.getBlockState(candle), level, candle);
        state.told.add(candle);
        int told = state.told.size();
        level.playSound(null, shrine.getBlockPos(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 1, 1.2F - 0.6F * told / tales);
        Rituals.sparkle(level, shrine.getBlockPos(), spirit, 10);
        if (told >= tales) {
            putOut(player, level, shrine);
            finish(player, shrine);
            return;
        }
        Rituals.showProgress(player, spirit.id(), told);
        player.sendOverlayMessage(told == tales - 1 ? Component.translatable("tsukumogami.ritual.tales.last")
                : Component.translatable("tsukumogami.ritual.tales.count", told, tales));
    }

    private static void putOut(ServerPlayer player, ServerLevel level, SmallShrineBlockEntity shrine) {
        for (var other : burningCandles(level, shrine.getBlockPos())) {
            AbstractCandleBlock.extinguish(player, level.getBlockState(other), level, other);
        }
    }

    private static void finish(ServerPlayer player, SmallShrineBlockEntity shrine) {
        Rituals.finish(player, shrine);
        var item = shrine.item().copy();
        if (Terror.stareAfterTheLastTale(player, item, Rituals.RNG)) shrine.setItem(item);
    }

    /** Ends the evening when the player leaves or the sun comes up. That costs nothing. */
    static void tick(ServerLevel level, SmallShrineBlockEntity shrine, ShrineRitual state) {
        var holder = state.holder(level);
        boolean stays = holder != null && holder.isAlive() && holder.level() == level
                && holder.distanceToSqr(Vec3.atCenterOf(shrine.getBlockPos())) < LEAVING_DISTANCE * LEAVING_DISTANCE;
        if (stays && Rituals.timeOfDay(level).equals(Optional.of(Ritual.TimeOfDay.NIGHT))) return;
        if (holder != null && !state.told.isEmpty()) {
            holder.sendOverlayMessage(Component.translatable("tsukumogami.ritual.tales.over"));
        }
        state.stop(level);
    }
}

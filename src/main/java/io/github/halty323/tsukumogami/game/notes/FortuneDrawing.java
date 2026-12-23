package io.github.halty323.tsukumogami.game.notes;

import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.growth.GrowthTooltip;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.growth.Rituals;
import io.github.halty323.tsukumogami.game.net.FortuneDrawn;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** Paper on a small shrine becomes a fortune strip that tells what the item there asks for. */
public final class FortuneDrawing {
    private FortuneDrawing() {}

    public static void draw(ServerPlayer player, SmallShrineBlockEntity shrine, ItemStack paper) {
        var gear = shrine.item();
        if (!GrowthTracker.isReady(gear)) {
            player.sendOverlayMessage(whyNot(gear));
            return;
        }
        var spirit = SpiritItems.spiritOf(gear).orElseThrow();
        var growth = GrowthTracker.growthOf(gear);
        var server = player.level().getServer();
        var known = growth.ritual().filter(ritual -> isPossible(server, ritual));
        var ritual = known.orElseGet(() -> Ritual.of(spirit, growth.rarity(),
                Memories.placeOf(player.level(), shrine.getBlockPos()), dimension -> exists(server, dimension)));
        if (known.isEmpty()) {
            var asking = gear.copy();
            asking.set(ModComponents.GROWTH.get(), growth.withRitual(ritual));
            shrine.setItem(asking);
        }
        // Looking at the same strip again is free.
        if (Notebook.learnRitual(player, spirit, ((GearItem) gear.getItem()).body(), ritual)) paper.consume(1, player);
        player.level().playSound(null, shrine.getBlockPos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 0.8F);
        ModPayloads.send(player, new FortuneDrawn(spirit.id(), Fortunes.of(spirit, ritual), Rituals.lightColor(spirit)));
    }

    /** A dimension can disappear, for example together with the mod that it's from. */
    private static boolean isPossible(MinecraftServer server, Ritual ritual) {
        return !(ritual instanceof Ritual.Remembered remembered) || exists(server, remembered.place().dimension());
    }

    private static boolean exists(MinecraftServer server, String dimension) {
        var id = Identifier.tryParse(dimension);
        return id != null && server.getLevel(ResourceKey.create(Registries.DIMENSION, id)) != null;
    }

    private static Component whyNot(ItemStack gear) {
        if (!(gear.getItem() instanceof GearItem)) return Component.translatable("tsukumogami.fortune.no_gear");
        if (SpiritItems.isAsleep(gear)) {
            return Component.translatable("tsukumogami.offering.asleep", SpiritItems.spiritOf(gear).map(Speech::nameOf).orElse(gear.getHoverName()));
        }
        return GrowthTooltip.whatIsMissing(gear);
    }
}

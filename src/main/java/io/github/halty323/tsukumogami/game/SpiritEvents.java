package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.SpiritNames;
import io.github.halty323.tsukumogami.game.book.BookLoader;
import io.github.halty323.tsukumogami.game.machine.ItemGroups;
import io.github.halty323.tsukumogami.game.machine.Values;
import io.github.halty323.tsukumogami.game.notes.Fortunes;
import io.github.halty323.tsukumogami.game.prank.RefuseSwing;
import io.github.halty323.tsukumogami.game.ruin.WritingLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Connects the mod to what happens in the game. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class SpiritEvents {
    private SpiritEvents() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()) {
            Mischief.tick(player);
        }
    }

    /** On a server the clock keeps running while a player is away. That must not count as neglect. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        long now = player.level().getGameTime();
        for (var stack : SpiritItems.carriedBy(player)) {
            SpiritItems.update(stack, spirit -> spirit.withLastCarried(now));
            Mischief.giveName(player, stack);
        }
        nameTheOthers(player);
    }

    /** Pages about spirits that are somewhere else. They get the real name as soon as somebody carries the spirit. */
    private static void nameTheOthers(ServerPlayer player) {
        var notes = player.getData(ModAttachments.NOTES);
        var named = notes;
        for (var page : notes.pages()) {
            if (SpiritNames.isMissing(page.spiritName())) named = named.rename(page.spirit(), "?");
        }
        if (!named.equals(notes)) player.setData(ModAttachments.NOTES, named);
    }

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getInflictedDamage() > 0) {
            player.setData(ModAttachments.LAST_HURT, player.level().getGameTime());
            RefuseSwing.endInDanger(player);
        }
    }

    // Lowest priority: another mod may still cancel the death.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Memories.onDeath(player);
    }

    @SubscribeEvent
    static void onBlockDrops(BlockDropsEvent event) {
        if (event.getBreaker() instanceof ServerPlayer player
                && event.getDrops().stream().anyMatch(drop -> drop.getItem().is(Items.DIAMOND))) {
            Memories.onDiamondMined(player);
        }
    }

    @SubscribeEvent
    static void onReload(AddServerReloadListenersEvent event) {
        event.addListener(LineLoader.ID, new LineLoader());
        event.addListener(Fortunes.ID, new Fortunes());
        event.addListener(BookLoader.ID, new BookLoader());
        event.addListener(WritingLoader.ID, new WritingLoader());
        event.addListener(ItemGroups.ID, new ItemGroups());
        event.addListener(Values.ID, new Values());
    }

    @SubscribeEvent
    static void onTagsUpdated(TagsUpdatedEvent event) {
        ItemGroups.forget();
        Values.forget();
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        ModCommands.register(event.getDispatcher());
    }
}

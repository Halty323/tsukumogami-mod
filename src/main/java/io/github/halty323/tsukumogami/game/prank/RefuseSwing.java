package io.github.halty323.tsukumogami.game.prank;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.game.LineLoader;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritBody;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** A furious tool neither hits nor mines for three seconds, and says why. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class RefuseSwing implements Prank {
    private static final int DURATION_TICKS = 60;

    @Override
    public boolean canRun(ServerPlayer player, ItemStack spiritItem) {
        return spiritItem == player.getMainHandItem()
                && spiritItem.getItem() instanceof SpiritBody item && item.body().isTool()
                && SpiritItems.spiritOf(spiritItem).filter(spirit -> MoodLevel.of(spirit.mood()) == MoodLevel.FURIOUS).isPresent();
    }

    @Override
    public void run(ServerPlayer player, ItemStack spiritItem, RandomGenerator rng) {
        spiritItem.set(ModComponents.REFUSES_UNTIL.get(), player.level().getGameTime() + DURATION_TICKS);
        SpiritItems.spiritOf(spiritItem).ifPresent(spirit -> LineLoader.book(spirit.kind()).grudge(spirit, rng)
                .ifPresent(text -> Speech.say(player, spirit, text)));
    }

    /** It has just said everything it wants to say. */
    @Override
    public boolean gloats() {
        return false;
    }

    public static void endIfOver(ItemStack stack, long now) {
        var until = stack.get(ModComponents.REFUSES_UNTIL.get());
        // The clock runs backwards when an item was brought over from another world.
        if (until != null && (now >= until || now < until - DURATION_TICKS)) stack.remove(ModComponents.REFUSES_UNTIL.get());
    }

    /** A joke must not get anyone killed. */
    public static void endInDanger(ServerPlayer player) {
        for (var stack : SpiritItems.carriedBy(player)) stack.remove(ModComponents.REFUSES_UNTIL.get());
    }

    private static boolean refuses(Player player) {
        return player.getMainHandItem().has(ModComponents.REFUSES_UNTIL.get());
    }

    // Both run on the client too, so nothing flickers there.
    @SubscribeEvent
    static void onHit(AttackEntityEvent event) {
        if (refuses(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onMine(PlayerEvent.BreakSpeed event) {
        if (refuses(event.getEntity())) event.setCanceled(true);
    }
}

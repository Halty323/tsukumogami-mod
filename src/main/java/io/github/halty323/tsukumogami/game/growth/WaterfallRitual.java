package io.github.halty323.tsukumogami.game.growth;

import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Cleanses an item under a waterfall, while the player holds or wears it. */
public final class WaterfallRitual {
    public static final int SECONDS = 20;
    /** The water pushes players around, so a short step to the side doesn't end the ritual. */
    private static final int TICKS_TO_COME_BACK = 40;
    private static final int TICKS_BETWEEN_HINTS = 40;
    private static final int HIGHEST = 32;

    /** How long each spirit has been under the waterfall. Not saved. */
    public static final class Washing {
        private final Map<UUID, Integer> ticks = new HashMap<>();
        private final Map<UUID, Integer> away = new HashMap<>();
    }

    private WaterfallRitual() {}

    /** Runs 20 times per second for every player. */
    public static void tick(ServerPlayer player) {
        var washing = player.getData(ModAttachments.WASHING);
        for (var stack : heldOrWorn(player)) {
            var ritual = Rituals.readyFor(stack, Ritual.Waterfall.class);
            if (ritual.isPresent()) wash(player, stack, ritual.get(), washing);
        }
        for (var id : List.copyOf(washing.ticks.keySet())) {
            if (washing.away.merge(id, 1, Integer::sum) > TICKS_TO_COME_BACK) {
                washing.ticks.remove(id);
                washing.away.remove(id);
                Rituals.forget(player, id);
            }
        }
    }

    private static void wash(ServerPlayer player, ItemStack stack, Ritual.Waterfall ritual, Washing washing) {
        int height = heightAbove(player.level(), player.blockPosition());
        if (height == 0) return;
        if (height < ritual.height()) {
            hint(player, Component.translatable("tsukumogami.ritual.waterfall.too_low", height, ritual.height()));
            return;
        }
        if (!Rituals.timeOfDay(player.level()).equals(Optional.of(ritual.time()))) {
            hint(player, Component.translatable("tsukumogami.ritual.waterfall.wrong_time", timeName(ritual.time())));
            return;
        }
        var id = SpiritItems.spiritOf(stack).orElseThrow().id();
        int ticks = washing.ticks.merge(id, 1, Integer::sum);
        washing.away.put(id, -1);
        // The ritual takes longer than a player can hold their breath.
        player.setAirSupply(player.getMaxAirSupply());
        if (ticks % 5 == 0) {
            player.level().sendParticles(ParticleTypes.SPLASH, player.getX(), player.getEyeY(), player.getZ(), 12, 0.4, 0.3, 0.4, 0.1);
        }
        if (ticks % 20 == 0) {
            Rituals.showProgress(player, id, ticks / 20);
            player.sendOverlayMessage(Component.translatable("tsukumogami.ritual.waterfall.seconds", ticks / 20, SECONDS));
            player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                    0.6F, 0.6F + 0.8F * ticks / (SECONDS * 20));
        }
        if (ticks < SECONDS * 20) return;
        washing.ticks.remove(id);
        washing.away.remove(id);
        Rituals.finish(player, stack);
    }

    private static void hint(ServerPlayer player, Component text) {
        if (player.tickCount % TICKS_BETWEEN_HINTS == 0) player.sendOverlayMessage(text);
    }

    private static List<ItemStack> heldOrWorn(ServerPlayer player) {
        var found = new ArrayList<ItemStack>();
        for (var slot : EquipmentSlot.values()) {
            var stack = player.getItemBySlot(slot);
            if (!stack.isEmpty()) found.add(stack);
        }
        return found;
    }

    /** How many blocks of falling water are above somebody who stands here. The pool at the bottom doesn't count. */
    public static int heightAbove(Level level, BlockPos feet) {
        var bottom = level.getFluidState(feet);
        if (!bottom.is(FluidTags.WATER)) return 0;
        var start = bottom.isFalling() ? feet : feet.above();
        int height = 0;
        while (height < HIGHEST) {
            var water = level.getFluidState(start.above(height));
            if (!water.is(FluidTags.WATER) || !water.isFalling()) break;
            height++;
        }
        return height;
    }

    public static boolean isUnder(Player player, Ritual.Waterfall ritual) {
        return heightAbove(player.level(), player.blockPosition()) >= ritual.height();
    }

    public static Component timeName(Ritual.TimeOfDay time) {
        return Component.translatable("tsukumogami.time." + Codecs.lowerCase(time));
    }
}

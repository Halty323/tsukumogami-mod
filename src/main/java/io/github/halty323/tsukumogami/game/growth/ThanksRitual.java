package io.github.halty323.tsukumogami.game.growth;

import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Thanks an item for its work, by laying the materials it's made of to rest in tofu beside its shrine. */
public final class ThanksRitual {
    private ThanksRitual() {}

    /** @return the small shrine that holds an item with this ritual, right beside the tofu */
    static @Nullable SmallShrineBlockEntity shrineBeside(Level level, BlockPos tofu) {
        for (var side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockEntity(tofu.relative(side)) instanceof SmallShrineBlockEntity shrine
                    && Rituals.readyFor(shrine.item(), Ritual.Thanks.class).isPresent()) return shrine;
        }
        return null;
    }

    /** How many of the parts in the tofu are right, counted from the first one. */
    public static int laid(ItemStack gear, Ritual.Thanks ritual, List<ItemStack> tofu) {
        int right = 0;
        for (var slot : ritual.order()) {
            if (right >= tofu.size() || !GearItems.isMadeOf(gear, slot, tofu.get(right))) break;
            right++;
        }
        return right;
    }

    static void lay(ServerPlayer player, SmallShrineBlockEntity shrine, TofuBlockEntity tofu, ItemStack held) {
        var gear = shrine.item();
        var order = Rituals.readyFor(gear, Ritual.Thanks.class).orElseThrow();
        int laid = laid(gear, order, tofu.items());
        if (laid < tofu.items().size()) {
            player.sendOverlayMessage(Component.translatable("tsukumogami.ritual.thanks.other_parts"));
            return;
        }
        var next = order.order().get(laid);
        if (!GearItems.isMadeOf(gear, next, held)) {
            player.sendOverlayMessage(Component.translatable("tsukumogami.ritual.thanks.next", GearItems.partName(gear, next)));
            return;
        }
        tofu.lay(held.consumeAndReturn(1, player));
        var pos = Vec3.atBottomCenterOf(tofu.getBlockPos()).add(0, 0.6, 0);
        player.level().playSound(null, tofu.getBlockPos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1, 0.8F + 0.2F * laid);
        player.level().sendParticles(ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, 6, 0.2, 0.1, 0.2, 0.01);
        if (laid + 1 < order.order().size()) return;
        tofu.setItems(List.of());
        player.level().removeBlock(tofu.getBlockPos(), false);
        Rituals.finish(player, shrine);
    }
}

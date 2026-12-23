package io.github.halty323.tsukumogami.game.notes;

import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Where the gear of a spirit is, as far as the player can see. Works on both sides.
 *
 * @param shrine the small shrine it's on, or null while the player carries it
 * @param inUse  whether the player holds or wears it
 */
public record Whereabouts(ItemStack gear, @Nullable BlockPos shrine, boolean inUse) {
    private static final int CHUNKS = 1;
    private static final int BLOCKS = 16;

    public static Optional<Whereabouts> find(Player player, UUID spirit) {
        for (var slot : EquipmentSlot.values()) {
            var stack = player.getItemBySlot(slot);
            if (isBodyOf(stack, spirit)) return Optional.of(new Whereabouts(stack, null, true));
        }
        for (var stack : player.getInventory()) {
            if (isBodyOf(stack, spirit)) return Optional.of(new Whereabouts(stack, null, false));
        }
        return onShrine(player, spirit);
    }

    private static Optional<Whereabouts> onShrine(Player player, UUID spirit) {
        var chunk = player.chunkPosition();
        for (int x = -CHUNKS; x <= CHUNKS; x++) {
            for (int z = -CHUNKS; z <= CHUNKS; z++) {
                var near = player.level().getChunkSource().getChunkNow(chunk.x() + x, chunk.z() + z);
                if (near == null) continue;
                for (var entity : near.getBlockEntities().values()) {
                    if (entity instanceof SmallShrineBlockEntity shrine && isBodyOf(shrine.item(), spirit)
                            && shrine.getBlockPos().closerThan(player.blockPosition(), BLOCKS)) {
                        return Optional.of(new Whereabouts(shrine.item(), shrine.getBlockPos(), false));
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static boolean isBodyOf(ItemStack stack, UUID spirit) {
        return SpiritItems.spiritOf(stack).filter(found -> found.id().equals(spirit)).isPresent();
    }
}

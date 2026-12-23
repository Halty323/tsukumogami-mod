package io.github.halty323.tsukumogami.game.upgrade;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Builds machines from the blocks that a player carries. */
public final class MachineBuilder {
    private MachineBuilder() {}

    /** @return whether a block was placed. It's the first one that is missing, that the player has, and that holds there. */
    public static boolean placeNext(ServerPlayer player, Map<BlockPos, BlockState> machine) {
        for (var block : machine.entrySet()) {
            var there = player.level().getBlockState(block.getKey());
            if (Machines.fits(there, block.getValue()) || !there.canBeReplaced()
                    || !block.getValue().canSurvive(player.level(), block.getKey())) continue;
            var stack = find(player, block.getValue().getBlock());
            if (!stack.isEmpty() && place(player, block.getKey(), block.getValue(), stack)) return true;
        }
        return false;
    }

    private static ItemStack find(ServerPlayer player, Block block) {
        if (player.hasInfiniteMaterials()) return new ItemStack(block);
        for (var stack : player.getInventory()) {
            if (stack.is(block.asItem())) return stack;
        }
        return ItemStack.EMPTY;
    }

    /** Places it like a player does, so that protected ground stays protected. */
    private static boolean place(ServerPlayer player, BlockPos pos, BlockState wanted, ItemStack stack) {
        var level = player.level();
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, Direction.UP, stack)) return false;
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        if (!stack.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, stack, hit)).consumesAction()) return false;
        // The player looks at the core, so the block may have turned the wrong way.
        var turned = Block.updateFromNeighbourShapes(wanted, level, pos);
        if (!level.getBlockState(pos).equals(turned)) level.setBlockAndUpdate(pos, turned);
        var sounds = turned.getSounds(level, pos, player);
        // Everybody else has heard it already.
        sounds.placeSound().ifPresent(sound -> player.connection.send(new ClientboundSoundPacket(sound, SoundSource.BLOCKS,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, (sounds.volume() + 1) / 2, sounds.pitch() * 0.8F, level.getRandom().nextLong())));
        return true;
    }
}

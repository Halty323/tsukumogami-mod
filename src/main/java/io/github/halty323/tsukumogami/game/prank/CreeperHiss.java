package io.github.halty323.tsukumogami.game.prank;

import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.random.RandomGenerator;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A creeper fuse right behind the player. Nobody else hears it. */
public final class CreeperHiss implements Prank {
    private static final double BLOCKS_BEHIND = 3;

    @Override
    public boolean canRun(ServerPlayer player, ItemStack spiritItem) {
        return true;
    }

    @Override
    public void run(ServerPlayer player, ItemStack spiritItem, RandomGenerator rng) {
        var behind = player.position().subtract(Vec3.directionFromRotation(0, player.getYRot()).scale(BLOCKS_BEHIND));
        player.connection.send(new ClientboundSoundPacket(
                BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.CREEPER_PRIMED), SoundSource.HOSTILE,
                behind.x, behind.y, behind.z, 1, 0.5F, rng.nextLong()));
        SpiritItems.turnCreepy(spiritItem, player.level().getGameTime());
    }
}

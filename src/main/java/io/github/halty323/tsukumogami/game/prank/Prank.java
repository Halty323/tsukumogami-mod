package io.github.halty323.tsukumogami.game.prank;

import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A harmless joke. It must never destroy anything. */
public interface Prank {
    boolean canRun(ServerPlayer player, ItemStack spiritItem);

    void run(ServerPlayer player, ItemStack spiritItem, RandomGenerator rng);
}

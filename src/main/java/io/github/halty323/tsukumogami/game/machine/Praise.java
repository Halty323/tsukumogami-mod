package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Advancements that don't come from the living book. */
public final class Praise {
    private static final int DISTANCE = 16;

    private Praise() {}

    /** Everybody who stands around it gets the advancement. */
    public static void everybodyAround(ServerLevel level, BlockPos pos, String id) {
        level.getPlayers(player -> player.blockPosition().closerThan(pos, DISTANCE)).forEach(player -> give(player, id));
    }

    public static void give(ServerPlayer player, String id) {
        var advancement = player.level().getServer().getAdvancements().get(Tsukumogami.id(id));
        if (advancement == null) return;
        for (var criterion : advancement.value().criteria().keySet()) player.getAdvancements().award(advancement, criterion);
    }
}

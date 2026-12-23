package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Advancements for things that people build together. */
public final class Praise {
    private static final int DISTANCE = 16;

    private Praise() {}

    /** Everybody who stands around it gets the advancement. */
    public static void everybodyAround(ServerLevel level, BlockPos pos, String id) {
        var advancement = level.getServer().getAdvancements().get(Tsukumogami.id(id));
        if (advancement == null) return;
        for (var player : level.getPlayers(player -> player.blockPosition().closerThan(pos, DISTANCE))) {
            for (var criterion : advancement.value().criteria().keySet()) player.getAdvancements().award(advancement, criterion);
        }
    }
}

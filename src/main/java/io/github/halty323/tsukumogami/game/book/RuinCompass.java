package io.github.halty323.tsukumogami.game.book;

import io.github.halty323.tsukumogami.core.RuinWay;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ruin.Ruins;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** The living book smells old things. It knows the way to the nearest farm that nobody has been to. */
public final class RuinCompass {
    /** In steps of the distance between ruins. Minecraft's treasure maps search further. */
    private static final int RADIUS = 30;

    private RuinCompass() {}

    /** When the book is opened. Searching takes a moment, so it only happens when there's nothing to go by. */
    public static void look(ServerPlayer player) {
        var way = player.getData(ModAttachments.RUIN_WAY);
        var here = Memories.placeOf(player.level(), player.blockPosition());
        if (player.level().dimension() != Level.OVERWORLD || !way.isWorthSearching(here)) return;
        var ruin = find(player).map(pos -> Memories.placeOf(player.level(), pos));
        player.setData(ModAttachments.RUIN_WAY, new RuinWay(ruin, Optional.of(here)));
    }

    /** Skips those that the book has shown to somebody before, like treasure maps do. So two players get two farms. */
    static Optional<BlockPos> find(ServerPlayer player) {
        return Optional.ofNullable(player.level().findNearestMapStructure(Ruins.TAG, player.blockPosition(), RADIUS, true));
    }

    /** The book doesn't lead anybody to a place where they have been. */
    public static void visit(ServerPlayer player, StructureStart ruin) {
        if (ruin.canBeReferenced()) player.level().structureManager().addReference(ruin);
        var way = player.getData(ModAttachments.RUIN_WAY);
        var chunk = ruin.getChunkPos();
        boolean isThere = way.ruin().filter(place -> chunk.equals(ChunkPos.containing(new BlockPos(place.x(), 0, place.z())))).isPresent();
        if (isThere) player.setData(ModAttachments.RUIN_WAY, way.afterVisit());
    }
}

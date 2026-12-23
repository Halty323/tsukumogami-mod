package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.Memory;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.Place;
import java.util.HashMap;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Turns things that happen to the player into memories of the spirits they carry. */
public final class Memories {
    private static final double LONG_TRIP_BLOCKS = 1_000;

    private Memories() {}

    static void onDeath(ServerPlayer player) {
        for (var stack : SpiritItems.carriedBy(player)) remember(player, stack, MemoryType.PLAYER_DEATH);
    }

    static void onDiamondMined(ServerPlayer player) {
        for (var stack : SpiritItems.carriedBy(player)) {
            boolean first = SpiritItems.spiritOf(stack).orElseThrow().memories().stream()
                    .noneMatch(memory -> memory.type() == MemoryType.FIRST_DIAMOND);
            if (first) remember(player, stack, MemoryType.FIRST_DIAMOND);
        }
    }

    /** A trip is measured from where the spirit was picked up, or from where its last long trip ended. */
    public static void trackTrips(ServerPlayer player) {
        var here = GlobalPos.of(player.level().dimension(), player.blockPosition());
        var before = player.getData(ModAttachments.TRIP_STARTS);
        var after = new HashMap<UUID, GlobalPos>();
        for (var stack : SpiritItems.carriedBy(player)) {
            var id = SpiritItems.spiritOf(stack).orElseThrow().id();
            var start = before.getOrDefault(id, here);
            if (!start.dimension().equals(here.dimension())) start = here;
            double x = here.pos().getX() - start.pos().getX();
            double z = here.pos().getZ() - start.pos().getZ();
            if (Math.hypot(x, z) >= LONG_TRIP_BLOCKS) {
                remember(player, stack, MemoryType.LONG_TRIP);
                start = here;
            }
            after.put(id, start);
        }
        if (!after.equals(before)) player.setData(ModAttachments.TRIP_STARTS, after);
    }

    public static void remember(ServerPlayer player, ItemStack stack, MemoryType type) {
        var memory = memoryOf(type, player.level(), player.blockPosition());
        SpiritItems.update(stack, spirit -> spirit.remember(memory));
    }

    /** Something that happens here and now. */
    public static Memory memoryOf(MemoryType type, Level level, BlockPos pos) {
        return new Memory(type, biomeName(level, pos), level.getGameTime(), Optional.of(placeOf(level, pos)));
    }

    public static Place placeOf(Level level, BlockPos pos) {
        return new Place(level.dimension().identifier().toString(), pos.getX(), pos.getY(), pos.getZ());
    }

    private static String biomeName(Level level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey()
                .map(key -> Language.getInstance().getOrDefault(Util.makeDescriptionId("biome", key.identifier())))
                .orElse("?");
    }
}

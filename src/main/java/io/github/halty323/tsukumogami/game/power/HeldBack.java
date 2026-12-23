package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.TickContainerAccess;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * An area where umbrellas hold back lava, water and falling blocks. It throws away what Minecraft has planned there, so afterwards
 * nothing starts to move until a block beside it changes.
 */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class HeldBack {
    private static final int TICKS_BETWEEN_RAIN = 10;
    /** Somebody who digs fast makes many. The oldest one is over soon anyway. */
    private static final int MOST = 200;

    private BoundingBox area;
    private final int radius;
    private final long since;
    private final long until;

    private HeldBack(BoundingBox area, int radius, long since, long until) {
        this.area = area;
        this.radius = radius;
        this.since = since;
        this.until = until;
    }

    /** Blocks that break together, such as those of a spring hammer, belong to one area. Somebody else far away has their own. */
    static void around(ServerLevel level, BlockPos mined, int radius, int ticks) {
        long now = level.getGameTime();
        var all = level.getData(ModAttachments.HELD_BACK);
        var added = new BoundingBox(mined).inflatedBy(radius);
        if (!all.isEmpty() && all.getLast().since == now && all.getLast().area.intersects(added)) {
            all.getLast().area = BoundingBox.encapsulatingBoxes(List.of(all.getLast().area, added)).orElseThrow();
        } else {
            all.add(new HeldBack(added, radius, now, now + ticks));
            if (all.size() > MOST) all.removeFirst();
        }
        hold(level, all.getLast());
    }

    /** Before the blocks and fluids of this tick. */
    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var all = level.getExistingDataOrNull(ModAttachments.HELD_BACK);
        if (all == null || all.isEmpty()) return;
        long now = level.getGameTime();
        all.removeIf(area -> now >= area.until);
        for (var area : new ArrayList<>(all)) hold(level, area);
    }

    private static void hold(ServerLevel level, HeldBack held) {
        var area = held.area;
        boolean any = false;
        for (int x = SectionPos.blockToSectionCoord(area.minX()); x <= SectionPos.blockToSectionCoord(area.maxX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(area.minZ()); z <= SectionPos.blockToSectionCoord(area.maxZ()); z++) {
                if (!level.hasChunk(x, z)) continue;
                var chunk = level.getChunk(x, z);
                any |= forget(chunk.getFluidTicks(), area, false);
                any |= forget(chunk.getBlockTicks(), area, true);
            }
        }
        if (any && level.getRandom().nextInt(TICKS_BETWEEN_RAIN) < 3) drawRain(level, held);
    }

    /** @return whether something was going to move */
    private static <T> boolean forget(TickContainerAccess<T> planned, BoundingBox area, boolean onlyFalling) {
        if (!(planned instanceof LevelChunkTicks<T> ticks) || ticks.count() == 0) return false;
        int before = ticks.count();
        ticks.removeIf(tick -> area.isInside(tick.pos()) && (!onlyFalling || tick.type() instanceof Fallable));
        return ticks.count() < before;
    }

    private static void drawRain(ServerLevel level, HeldBack held) {
        var middle = Vec3.atBottomCenterOf(held.area.getCenter());
        for (int i = 0; i < 16; i++) {
            float angle = i * Mth.TWO_PI / 16;
            level.sendParticles(ParticleTypes.FALLING_WATER, middle.x + Mth.cos(angle) * held.radius, middle.y + 1.5,
                    middle.z + Mth.sin(angle) * held.radius, 1, 0.1, 0.3, 0.1, 0);
        }
    }
}

package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.net.PaperStep;
import io.github.halty323.tsukumogami.game.net.PaperStep.Kind;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/** Where all paper people and paper foxes are right now. The server only says where they go, everything in between is made up here. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class PaperFigures {
    /** From farther away than this it doesn't walk, but unfolds where it's needed. */
    private static final double NEAR = 7;
    private static final int TICKS_TO_UNFOLD = 6;
    private static final int TICKS_OF_WORK = 8;
    private static final int TICKS_BEFORE_LEAVING = 60;
    private static final double HOP = 0.16;
    private static final float VOLUME = 0.12F;

    private static final Map<BlockPos, Map<Who, Figure>> FIGURES = new HashMap<>();
    private static @Nullable Level level;

    private PaperFigures() {}

    private record Who(Kind kind, int number) {}

    /**
     * @param walk how far it has got, in steps
     * @param work how far its arms are raised, up to 1
     */
    record Shown(Kind kind, int number, Vec3 at, float yaw, float walk, float work, float size, ItemStack item) {}

    /** One of them, with its last way. */
    private static final class Figure {
        private final Who who;
        private PaperStep step;
        private Vec3 before;
        private float yawBefore;
        private boolean isUnfolding;
        private long start;

        Figure(Who who, PaperStep step, long now) {
            this.who = who;
            this.step = step;
            var home = Vec3.atCenterOf(step.stand()).add(0, 0.2, 0);
            before = home.closerThan(step.at(), NEAR) ? home : step.at();
            isUnfolding = true;
            yawBefore = CraneFlights.yaw(before, step.looks());
            start = now;
        }

        void take(PaperStep next, long now) {
            var here = shown(now);
            isUnfolding = !here.at().closerThan(next.at(), NEAR);
            before = isUnfolding ? next.at() : here.at();
            yawBefore = here.yaw();
            step = next;
            start = now;
        }

        boolean isGone(long now) {
            return now < start || now - start > step.ticks() + TICKS_BEFORE_LEAVING + TICKS_TO_UNFOLD;
        }

        Shown shown(float now) {
            float time = now - start;
            float part = Math.clamp(time / Math.max(1, step.ticks()), 0F, 1F);
            double way = before.distanceTo(step.at());
            float steps = (float) Math.max(1, Math.round(way * 1.5));
            float walk = part * steps;
            var at = before.lerp(step.at(), part).add(0, HOP * Math.abs(Math.sin(walk * Math.PI)) * Math.min(1, way), 0);
            float ahead = way < 0.1 ? CraneFlights.yaw(step.at(), step.looks()) : CraneFlights.yaw(before, step.at());
            float yaw = part < 0.8F ? Mth.rotLerp(Math.min(1, part * 5), yawBefore, ahead)
                    : Mth.rotLerp((part - 0.8F) * 5, ahead, CraneFlights.yaw(step.at(), step.looks()));
            float worked = time - step.ticks() + TICKS_OF_WORK / 2F;
            float work = worked < 0 || worked > TICKS_OF_WORK ? 0 : Mth.sin(Mth.PI * worked / TICKS_OF_WORK);
            float left = step.ticks() + TICKS_BEFORE_LEAVING + TICKS_TO_UNFOLD - time;
            float size = Math.clamp(Math.min(isUnfolding ? time / TICKS_TO_UNFOLD : 1, left / TICKS_TO_UNFOLD), 0F, 1F);
            return new Shown(who.kind(), who.number(), at, yaw, walk, work, size, step.item());
        }
    }

    static List<Shown> of(BlockPos stand, float now) {
        if (Minecraft.getInstance().level != level) return List.of();
        Collection<Figure> figures = FIGURES.getOrDefault(stand, Map.of()).values();
        return figures.stream().map(figure -> figure.shown(now)).toList();
    }

    @SubscribeEvent
    static void receiveSteps(RegisterClientPayloadHandlersEvent event) {
        event.register(PaperStep.TYPE, (step, context) -> {
            forgetOtherWorlds();
            if (level == null) return;
            long now = level.getGameTime();
            var who = new Who(step.kind(), step.number());
            var figures = FIGURES.computeIfAbsent(step.stand(), stand -> new HashMap<>());
            var known = figures.get(who);
            if (known != null) {
                known.take(step, now);
                return;
            }
            figures.put(who, new Figure(who, step, now));
            level.playLocalSound(step.at().x, step.at().y, step.at().z, SoundEvents.BOOK_PAGE_TURN.value(), SoundSource.BLOCKS, VOLUME, 1.8F, false);
        });
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        forgetOtherWorlds();
        if (level == null || FIGURES.isEmpty()) return;
        long now = level.getGameTime();
        for (var figures : FIGURES.values()) figures.values().removeIf(figure -> figure.isGone(now));
        FIGURES.values().removeIf(Map::isEmpty);
    }

    private static void forgetOtherWorlds() {
        if (Minecraft.getInstance().level == level) return;
        level = Minecraft.getInstance().level;
        FIGURES.clear();
    }
}

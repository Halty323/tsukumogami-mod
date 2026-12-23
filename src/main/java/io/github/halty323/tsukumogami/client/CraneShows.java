package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.CraneFlights.Shown;
import io.github.halty323.tsukumogami.game.net.CraneShow;
import io.github.halty323.tsukumogami.game.net.CraneShow.Act;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/** What paper cranes do when they aren't working. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class CraneShows {
    private static final double FARTHEST = 64;
    private static final float ROUNDS = 1.7F;
    private static final double AROUND_THE_HEAD = 0.62;
    private static final int TICKS_TO_LINE_UP = 24;
    private static final double BESIDE = 0.62;
    private static final float DEEP = 55;
    private static final int TICKS_BETWEEN_DRUMS = 22;
    /** Now and then, the one on the head leans over to see who is down there. */
    private static final int TICKS_BETWEEN_LOOKS = 180;
    private static final int TICKS_OF_LOOKING = 50;
    private static final float VOLUME = 0.2F;

    private static final List<Running> SHOWS = new ArrayList<>();
    private static @Nullable Level level;

    private CraneShows() {}

    /** @param crane its number, which decides about its color */
    record Actor(int crane, Shown shown) {}

    /** @param end of the show, for the last crane */
    private record Running(CraneShow show, long start, long end) {
        private @Nullable Player player() {
            return level == null || !(level.getEntity(show.player()) instanceof Player player) || !player.isAlive() ? null : player;
        }

        private Stream<Actor> actors(float now) {
            var player = player();
            if (player == null) return Stream.empty();
            var actors = new ArrayList<Actor>();
            for (int i = 0; i < show.cranes(); i++) actors.add(new Actor(i, new Moment(this, player, i, now).shown()));
            return actors.stream();
        }

        /** How long one crane does more than flying there and back. */
        private int middle() {
            return show.ticks() - CraneShow.BETWEEN * show.cranes() - CraneShow.COMING - CraneShow.GOING;
        }
    }

    /** One crane at one time. */
    private record Moment(Running running, Player player, int crane, float now) {
        private float time() {
            return now - running.start - (float) CraneShow.BETWEEN * crane;
        }

        private float partialTicks() {
            return now - (float) Math.floor(now);
        }

        private Vec3 home() {
            return CraneFlights.home(running.show.stand(), crane);
        }

        Shown shown() {
            float time = time();
            int middle = running.middle();
            if (time < 0 || time > CraneShow.COMING + middle + CraneShow.GOING) return CraneFlights.sitting(home(), crane * 45, 0);
            boolean isAtWork = time >= CraneShow.COMING && time < CraneShow.COMING + middle;
            if (running.show.act() == Act.HEAD && isAtWork) return onTheHead(time - CraneShow.COMING);
            var before = at(time - 0.5F);
            var after = at(time + 0.5F);
            var item = running.show.act() == Act.PROCESSION && crane == 0 && isAtWork ? new ItemStack(Items.WHEAT_SEEDS) : ItemStack.EMPTY;
            float wings = 12 + 38 * Mth.sin((now + crane * 2.3F) * 0.85F);
            float yaw = after.distanceToSqr(before) < 1E-5 ? 0 : CraneFlights.yaw(before, after);
            float bow = running.show.act() == Act.PROCESSION && isAtWork ? bow(time - CraneShow.COMING - middle + CraneShow.BOWING) : 0;
            if (running.show.act() == Act.PROCESSION && isAtWork) {
                float turned = Math.clamp((time - CraneShow.COMING - middle + CraneShow.BOWING + TICKS_TO_LINE_UP) / TICKS_TO_LINE_UP, 0F, 1F);
                yaw = Mth.rotLerp(turned, yaw, CraneFlights.yaw(at(time), player.getEyePosition(partialTicks())));
            }
            float size = Mth.lerp(Math.clamp(Math.min(time / CraneShow.COMING, (CraneShow.COMING + middle + CraneShow.GOING - time) / CraneShow.GOING), 0F, 1F),
                    CraneFlights.SIZE_AT_HOME, 1);
            return new Shown(at(time), yaw, bow * DEEP, 0, wings * (1 - 0.6F * bow), size, item, true, false);
        }

        /** Where it is, some ticks after it took off. */
        private Vec3 at(float time) {
            int middle = running.middle();
            if (time < CraneShow.COMING) return arch(home(), there(0), time / CraneShow.COMING);
            if (time < CraneShow.COMING + middle) return there(time - CraneShow.COMING);
            return arch(there(middle), home(), (time - CraneShow.COMING - middle) / CraneShow.GOING);
        }

        private static Vec3 arch(Vec3 from, Vec3 to, float part) {
            float way = Math.clamp(part, 0F, 1F);
            return from.lerp(to, Mth.smoothstep(way)).add(0, Math.min(1.5, from.distanceTo(to) * 0.2) * 4 * way * (1 - way), 0);
        }

        private Vec3 there(float time) {
            return switch (running.show.act()) {
                case ROUND -> aroundTheHead(time);
                case HEAD -> top();
                case PROCESSION -> onTheWay(time);
            };
        }

        // Around and on a head

        private Vec3 top() {
            return player.getPosition(partialTicks()).add(0, player.getBbHeight() + 0.12, 0);
        }

        private Vec3 aroundTheHead(float time) {
            double angle = 2 * Math.PI * ROUNDS * time / CraneShow.CIRCLING + crane * 0.9;
            double wide = AROUND_THE_HEAD + 0.14 * Math.sin(angle * 2.3 + crane);
            return player.getEyePosition(partialTicks()).add(wide * Math.sin(angle), 0.08 + 0.16 * Math.sin(angle * 1.7 + crane * 2), wide * Math.cos(angle));
        }

        private Shown onTheHead(float time) {
            var minecraft = Minecraft.getInstance();
            boolean isMine = minecraft.getCameraEntity() == player && minecraft.options.getCameraType().isFirstPerson();
            float look = time % TICKS_BETWEEN_LOOKS - (TICKS_BETWEEN_LOOKS - TICKS_OF_LOOKING);
            float yaw = -player.getViewYRot(partialTicks());
            if (isMine && look > 0) {
                // Upside down, from above, right into the player's eyes.
                float down = Mth.sin(Mth.PI * look / TICKS_OF_LOOKING);
                var ahead = Vec3.directionFromRotation(0, player.getViewYRot(partialTicks()));
                var at = player.getEyePosition(partialTicks()).add(ahead.scale(0.95)).add(0, 1.1 - 0.72 * Math.min(1, 1.4 * down), 0);
                return new Shown(at, yaw + 180, 0, 180 + 6 * Mth.sin(now * 0.3F), 72, 1, ItemStack.EMPTY, false, false);
            }
            var fall = player.getDeltaMovement().y;
            // It holds on when the ground goes away.
            float wings = fall < -0.3 ? 12 + 38 * Mth.sin(now * 1.4F) : 66 + 3 * Mth.sin(now * 0.08F);
            return new Shown(top(), yaw, 0, 4 * Mth.sin(now * 0.05F), wings, 1, ItemStack.EMPTY, false, false);
        }

        // A procession

        private Vec3 onTheWay(float time) {
            var way = running.show.way();
            float left = time;
            for (int i = 1; i < way.size(); i++) {
                float ticks = (float) CraneShow.ticksBetween(way.get(i - 1), way.get(i));
                if (left < ticks) {
                    float part = left / Math.max(1, ticks);
                    boolean isLast = i == way.size() - 1;
                    var to = isLast ? inTheRow(way) : way.get(i);
                    return way.get(i - 1).lerp(to, part).add(0, 0.5 * 4 * part * (1 - part), 0);
                }
                left -= ticks;
            }
            return inTheRow(way);
        }

        /** Side by side, so that everybody can be seen. */
        private Vec3 inTheRow(List<Vec3> way) {
            var last = way.getLast();
            var toPlayer = player.getEyePosition(partialTicks()).subtract(last).multiply(1, 0, 1).normalize();
            int place = crane % 2 == 0 ? crane / 2 : -(crane + 1) / 2;
            return last.add(toPlayer.cross(new Vec3(0, 1, 0)).scale(BESIDE * place));
        }

        /** @return how deep, up to 1 */
        private static float bow(float time) {
            if (time < 0) return 0;
            float part = time / CraneShow.BOWING;
            return Mth.smoothstep(Math.clamp(Math.min(part, 1 - part) * 4, 0F, 1F));
        }
    }

    static List<Actor> of(BlockPos stand, float now) {
        return running(stand).flatMap(one -> one.actors(now)).toList();
    }

    /** While all of them are somewhere else, nobody sits on the stand. */
    static boolean needsTheCranes(BlockPos stand) {
        return running(stand).anyMatch(one -> one.show.act() != Act.HEAD);
    }

    /** Where to look for them. */
    static Optional<AABB> bounds(BlockPos stand) {
        return running(stand).map(Running::player).filter(player -> player != null).findFirst().map(player -> player.getBoundingBox().inflate(3));
    }

    private static Stream<Running> running(BlockPos stand) {
        return Minecraft.getInstance().level != level ? Stream.empty() : SHOWS.stream().filter(one -> one.show.stand().equals(stand));
    }

    @SubscribeEvent
    static void receiveShows(RegisterClientPayloadHandlersEvent event) {
        event.register(CraneShow.TYPE, (show, context) -> {
            forgetOtherWorlds();
            if (level == null) return;
            long now = level.getGameTime();
            SHOWS.removeIf(one -> one.show.stand().equals(show.stand()) && one.show.act() == show.act());
            SHOWS.add(new Running(show, now, now + show.ticks()));
        });
    }

    private static void forgetOtherWorlds() {
        if (Minecraft.getInstance().level == level) return;
        level = Minecraft.getInstance().level;
        SHOWS.clear();
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        forgetOtherWorlds();
        if (level == null || SHOWS.isEmpty()) return;
        long now = level.getGameTime();
        SHOWS.removeIf(one -> now >= one.end || now < one.start || one.player() == null
                || !one.show.stand().closerToCenterThan(one.player().position(), FARTHEST));
        for (var one : SHOWS) sounds(one, now - one.start);
    }

    private static void sounds(Running one, long time) {
        var leader = one.actors(one.start + time).findFirst();
        if (leader.isEmpty()) return;
        var at = leader.get().shown().at();
        for (int i = 0; i < one.show.cranes(); i++) {
            if (time == (long) i * CraneShow.BETWEEN || one.show.act() == Act.ROUND && time == (long) i * CraneShow.BETWEEN + CraneShow.COMING) {
                play(at, SoundEvents.BOOK_PAGE_TURN, 1.3F + 0.05F * i);
            }
        }
        if (one.show.act() != Act.PROCESSION) return;
        long walking = time - CraneShow.COMING;
        int untilBow = one.middle() - CraneShow.BOWING;
        if (walking >= 0 && walking < untilBow && walking % TICKS_BETWEEN_DRUMS == 0) play(at, SoundEvents.NOTE_BLOCK_BASEDRUM, 0.6F);
        if (walking == untilBow) play(at, SoundEvents.NOTE_BLOCK_CHIME, 0.8F);
    }

    private static void play(Vec3 at, Holder<SoundEvent> sound, float pitch) {
        if (level != null) level.playLocalSound(at.x, at.y, at.z, sound.value(), SoundSource.BLOCKS, VOLUME, pitch, false);
    }
}

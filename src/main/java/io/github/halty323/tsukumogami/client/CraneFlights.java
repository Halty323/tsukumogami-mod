package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import io.github.halty323.tsukumogami.game.net.CraneFlight;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/** Where all paper cranes are right now. The server only says when one takes off, everything in between is made up here. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class CraneFlights {
    private static final TagKey<Item> SHINY = TagKey.create(Registries.ITEM, Tsukumogami.id("shiny"));
    /** The first part of a flight, in which it comes to the chest. The server counts it, too. */
    private static final int BOARDING = 10;
    /** From farther away than this it doesn't come, but unfolds beside the chest. */
    private static final double NEAR = 8;
    private static final int TICKS_BEFORE_GOING_HOME = 40;
    private static final double TICKS_PER_BLOCK = 20 / 12.0;
    private static final int TICKS_AT_HOME = 200;
    private static final int TICKS_TO_FOLD = 10;
    private static final int TICKS_OF_SHRUG = 16;
    /** Above the lid, with something in its claws. */
    private static final double HOVER = 0.5;
    private static final double SITTING = 0.13;
    /** There are up to eight of them on one small stand. */
    static final float SIZE_AT_HOME = 0.6F;
    private static final int FOLDED_WINGS = 68;
    private static final int ONE_IS_A_CHICKEN = 100;
    private static final float VOLUME = 0.12F;

    private static final Map<BlockPos, Map<Integer, Crane>> CRANES = new HashMap<>();
    private static @Nullable Level level;

    private CraneFlights() {}

    /** @param wings the angle, in degrees */
    record Shown(Vec3 at, float yaw, float pitch, float roll, float wings, float size, ItemStack item, boolean isFlying, boolean isChicken) {
        Shown resized(float newSize) {
            return new Shown(at, yaw, pitch, roll, wings, newSize, item, isFlying, isChicken);
        }
    }

    /** One crane, with its last flight. */
    static final class Crane {
        private final BlockPos stand;
        private final int number;
        private CraneFlight flight;
        private Vec3 before;
        private float sizeBefore;
        private long start;
        private long shrugged = Long.MIN_VALUE;
        private boolean hasLanded;

        private Crane(CraneFlight flight, long now) {
            stand = flight.stand();
            number = flight.crane();
            before = Vec3.atCenterOf(stand).add(0, 1, 0);
            this.flight = flight;
            start = now;
        }

        int number() {
            return number;
        }

        private void take(CraneFlight next, long now) {
            if (next.isShrug()) {
                shrugged = now;
                return;
            }
            var here = shown(now, null).getFirst();
            before = here.at();
            sizeBefore = here.size();
            flight = next;
            start = now;
            hasLanded = false;
        }

        private Vec3 home() {
            return CraneFlights.home(stand, number);
        }

        private int ticksHome() {
            return (int) Math.round(flight.to().distanceTo(home()) * TICKS_PER_BLOCK) + BOARDING;
        }

        private boolean isGone(long now) {
            return now < start || now - start > flight.ticks() + TICKS_BEFORE_GOING_HOME + ticksHome() + TICKS_AT_HOME;
        }

        private boolean isChicken() {
            return Math.floorMod(start * 31 + number * 7L, ONE_IS_A_CHICKEN) == 0;
        }

        /** The crane, and another one if two things trade places. */
        List<Shown> shown(float now, @Nullable Quirk quirk) {
            float time = now - start;
            var from = flight.from().add(0, HOVER, 0);
            var to = flight.to().add(0, HOVER, 0);
            if (time < BOARDING) {
                float part = Math.clamp(time / BOARDING, 0F, 1F);
                boolean isNear = before.distanceTo(from) < NEAR;
                return List.of(isNear ? fly(before, from, part, 0, ItemStack.EMPTY, now, false).resized(Mth.lerp(part, sizeBefore, 1)) : fly(from, from.add(to.subtract(from).scale(0.01)), 0, 0,
                        ItemStack.EMPTY, now, false).resized(part));
            }
            float part = (time - BOARDING) / Math.max(1, flight.ticks() - BOARDING);
            if (part < 1) {
                boolean isHonoured = quirk == Quirk.HOARDS_SHINY_THINGS && flight.item().is(SHINY);
                var one = fly(from, to, part, 0.15, flight.item(), now, isHonoured);
                if (flight.back().isEmpty()) return List.of(one);
                float size = Math.clamp(Math.min(part, 1 - part) * 8, 0F, 1F);
                return List.of(one, fly(to, from, part, 0.32, flight.back(), now + 3, false).resized(size));
            }
            float waited = time - flight.ticks();
            boolean isCat = quirk == Quirk.THINKS_ITS_A_CAT;
            if (waited < TICKS_BEFORE_GOING_HOME || isCat) {
                var lid = flight.to().add(0, SITTING, 0);
                float down = Math.clamp(waited / BOARDING, 0F, 1F);
                float left = isCat ? flight.ticks() + TICKS_BEFORE_GOING_HOME + ticksHome() + TICKS_AT_HOME - time : TICKS_TO_FOLD;
                return List.of(sit(to.lerp(lid, down), yaw(from, to), now, down, isCat ? down : 0).resized(Math.clamp(left / TICKS_TO_FOLD, 0F, 1F)));
            }
            float wayHome = (waited - TICKS_BEFORE_GOING_HOME) / ticksHome();
            if (wayHome < 1) return List.of(fly(flight.to().add(0, SITTING, 0), home(), wayHome, 0.15, ItemStack.EMPTY, now, false)
                    .resized(Mth.lerp(wayHome, 1, SIZE_AT_HOME)));
            float left = TICKS_BEFORE_GOING_HOME + ticksHome() + TICKS_AT_HOME - waited;
            return List.of(sit(home(), number * 45, now, 1, 0).resized(SIZE_AT_HOME * Math.clamp(left / TICKS_TO_FOLD, 0F, 1F)));
        }

        private Shown fly(Vec3 from, Vec3 to, float part, double arch, ItemStack item, float now, boolean lapOfHonour) {
            // It speeds up and slows down again.
            var at = along(from, to, Mth.smoothstep(part), arch, lapOfHonour);
            var ahead = along(from, to, Mth.smoothstep(Math.min(1, part + 0.03F)), arch, lapOfHonour);
            var back = part + 0.03F > 1 ? along(from, to, Mth.smoothstep(part - 0.03F), arch, lapOfHonour) : at;
            float pitch = (float) -Math.toDegrees(Math.atan2(ahead.y - back.y, ahead.subtract(back).horizontalDistance())) * 0.6F;
            float wings = 12 + 38 * Mth.sin((now + number * 2.3F) * 0.85F);
            return new Shown(at.add(0, 0.03 * Math.sin(now * 0.85F + number), 0), yaw(back, ahead), pitch, 0, wings, 1, item, true, isChicken());
        }

        private static Vec3 along(Vec3 from, Vec3 to, float part, double arch, boolean lapOfHonour) {
            double height = Math.min(2.2, from.distanceTo(to) * arch) * 4 * part * (1 - part);
            var at = from.lerp(to, part).add(0, height, 0);
            if (!lapOfHonour) return at;
            double angle = 2 * Math.PI * Math.clamp((part - 0.25) / 0.5, 0.0, 1.0);
            return at.add(0.9 * Math.sin(angle), 0.35 * (1 - Math.cos(angle)), 0.9 * (1 - Math.cos(angle)));
        }

        /** @param asleep how far its head hangs down, up to 1 */
        private Shown sit(Vec3 at, float yaw, float now, float down, float asleep) {
            float shrug = now - shrugged;
            boolean isShrugging = shrug >= 0 && shrug < TICKS_OF_SHRUG;
            float wiggle = isShrugging ? Mth.sin(shrug * 1.2F) : 0;
            float breath = asleep * Mth.sin(now * 0.08F + number);
            float wings = Mth.lerp(down, 20, FOLDED_WINGS - 100 * asleep) - (isShrugging ? 40 * Math.abs(wiggle) : 0) + 3 * breath;
            return new Shown(at.add(0, 0.01 * breath, 0), yaw + 25 * wiggle, 0, 10 * wiggle, wings, 1, ItemStack.EMPTY, false, isChicken());
        }

    }

    /** The place of a crane on the edge of its stand. */
    static Vec3 home(BlockPos stand, int number) {
        double angle = Math.PI / 4 * number;
        return Vec3.atCenterOf(stand).add(Math.sin(angle) * 0.38, 0.19 + SITTING, Math.cos(angle) * 0.38);
    }

    static Shown sitting(Vec3 at, float yaw, float roll) {
        return new Shown(at, yaw, 0, roll, FOLDED_WINGS, SIZE_AT_HOME, ItemStack.EMPTY, false, false);
    }

    static float yaw(Vec3 from, Vec3 to) {
        return (float) Math.toDegrees(Math.atan2(to.x - from.x, to.z - from.z));
    }

    static Collection<Crane> of(BlockPos stand) {
        return Minecraft.getInstance().level != level ? List.of() : CRANES.getOrDefault(stand, Map.of()).values();
    }

    @SubscribeEvent
    static void receiveFlights(RegisterClientPayloadHandlersEvent event) {
        event.register(CraneFlight.TYPE, (flight, context) -> {
            forgetOtherWorlds();
            if (level == null) return;
            long now = level.getGameTime();
            var cranes = CRANES.computeIfAbsent(flight.stand(), stand -> new HashMap<>());
            var known = cranes.get(flight.crane());
            if (known != null) known.take(flight, now);
            else if (!flight.isShrug()) cranes.put(flight.crane(), new Crane(flight, now));
        });
    }

    private static void forgetOtherWorlds() {
        if (Minecraft.getInstance().level == level) return;
        level = Minecraft.getInstance().level;
        CRANES.clear();
    }

    // What you hear

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        forgetOtherWorlds();
        if (level == null || CRANES.isEmpty()) return;
        long now = level.getGameTime();
        for (var cranes : CRANES.values()) {
            cranes.values().removeIf(crane -> crane.isGone(now));
            for (var crane : cranes.values()) {
                if (now - crane.start == BOARDING) play(crane.flight.from(), SoundEvents.BOOK_PAGE_TURN.value(), VOLUME, 1.5F);
                if (crane.hasLanded || now - crane.start < crane.flight.ticks()) continue;
                crane.hasLanded = true;
                if (likesFood(crane.stand) && crane.flight.item().has(DataComponents.FOOD)) play(crane.flight.to(), SoundEvents.PLAYER_BURP, 3 * VOLUME, 1.7F);
            }
        }
        CRANES.values().removeIf(Map::isEmpty);
    }

    private static boolean likesFood(BlockPos stand) {
        return level != null && level.getBlockEntity(stand) instanceof YorishiroBlockEntity seat
                && SpiritItems.spiritOf(seat.item()).map(Spirit::quirk).filter(quirk -> quirk == Quirk.EATS_EVERYTHING).isPresent();
    }

    private static void play(Vec3 at, SoundEvent sound, float volume, float pitch) {
        if (level != null) level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch, false);
    }
}

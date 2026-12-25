package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.net.CraneShow;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What a spirit on a stand does when it's its turn to play a prank. None of it ever moves an item: lids go up and down without opening the chest,
 * and the seed that the cranes carry around doesn't exist.
 */
public final class MachinePranks {
    public enum Trick {
        /** All cranes fly a round through the player's hair. */
        ROUND,
        /** A crane sits on the player's head for a minute. */
        HEAD,
        /** The cranes solemnly carry one seed through the whole room, and bow. */
        PROCESSION,
        /** The chests open and close to a rhythm. */
        RHYTHM,
        /** A lid claps shut in front of the player's nose. */
        NOSE,
        /** The spirit reads out what is in the most embarrassing chest. */
        READING
    }

    /** How close to the stand its owner has to be. */
    public static final int NEAR = 24;
    private static final int SAFE_FROM_MONSTERS = 16;
    private static final int TICKS_UNTIL_LINE = 80;

    /** Low chests and high chests, one letter for each beat. */
    private static final String LOW = "x..x..x.x..x.x..";
    private static final String HIGH = "....x..x....x.xx";
    private static final int TICKS_PER_BEAT = 4;
    private static final int BARS = 3;
    private static final int CHESTS_IN_A_BAND = 3;
    private static final int BAND_DISTANCE = 16;

    /** The event that tells a lid how many people look into the chest. */
    private static final int LID = 1;
    private static final int NOSE_DISTANCE = 4;
    private static final double IN_VIEW = 0.5;
    private static final int TICKS_WIDE_OPEN = 14;

    private static final int PLACES_TO_VISIT = 6;
    private static final double IN_FRONT = 2.2;

    private static final TagKey<Item> EMBARRASSING = TagKey.create(Registries.ITEM, Tsukumogami.id("embarrassing"));
    private static final int ENOUGH_TO_LAUGH = 32;

    /** What a lid does at a certain time. */
    private record Lid(long at, BlockPos chest, boolean isUp, float volume, float pitch) {}

    private final ServerLevel level;
    private final Place place;
    private List<Lid> lids = List.of();
    /** Waits until all cranes have landed. */
    private @Nullable CraneShow next;
    private long busyUntil;

    MachinePranks(ServerLevel level, Place place) {
        this.level = level;
        this.place = place;
    }

    /** @return false when this spirit can't do anything funny right now */
    public static boolean runOne(ServerPlayer player, YorishiroBlockEntity seat, RandomGenerator rng) {
        var tricks = new ArrayList<>(Arrays.asList(Trick.values()));
        while (!tricks.isEmpty()) {
            if (run(player, seat, tricks.remove(rng.nextInt(tricks.size())), rng)) return true;
        }
        return false;
    }

    /** @return false when it can't happen right now */
    public static boolean run(ServerPlayer player, YorishiroBlockEntity seat, Trick trick, RandomGenerator rng) {
        var place = seat.around();
        var spirit = SpiritItems.spiritOf(seat.item());
        if (place.isEmpty() || spirit.isEmpty() || isMonsterNear(player)) return false;
        return place.get().pranks().play(player, spirit.get(), trick, rng);
    }

    private static boolean isMonsterNear(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SAFE_FROM_MONSTERS), one -> one instanceof Enemy)
                .isEmpty();
    }

    /** While they fool around, nobody works. */
    boolean needsTheCranes() {
        return next != null || isBusy();
    }

    private boolean isBusy() {
        long left = busyUntil - level.getGameTime();
        return left > 0;
    }

    void tick(long now) {
        if (next != null && !place.cranes().isWorking()) {
            start(next, now);
            next = null;
        }
        if (lids.isEmpty()) return;
        lids.stream().filter(lid -> lid.at() <= now).forEach(this::move);
        lids = lids.stream().filter(lid -> lid.at() > now).toList();
    }

    private boolean play(ServerPlayer player, Spirit spirit, Trick trick, RandomGenerator rng) {
        if (!ServerConfig.isPlaceEnabled() || needsTheCranes() || !lids.isEmpty()) return false;
        int cranes = place.cranes().count();
        boolean works = switch (trick) {
            case ROUND -> {
                next = new CraneShow(place.stand().getBlockPos(), CraneShow.Act.ROUND, player.getId(), cranes, List.of());
                yield true;
            }
            case HEAD -> {
                start(new CraneShow(place.stand().getBlockPos(), CraneShow.Act.HEAD, player.getId(), 1, List.of()), level.getGameTime());
                yield true;
            }
            case PROCESSION -> walkAround(player, cranes);
            case RHYTHM -> makeMusic(player);
            case NOSE -> clap(player);
            case READING -> readAloud(player, spirit, rng);
        };
        if (works && trick != Trick.READING) {
            Speech.linesFor(player, spirit.kind()).pick(LineUse.TRICK, spirit, rng)
                    .ifPresent(text -> Speech.sayLater(player, spirit, text, next == null ? TICKS_UNTIL_LINE : next.ticks()));
        }
        return works;
    }

    // Cranes

    private void start(CraneShow show, long now) {
        // A single crane on a head doesn't keep the others from working.
        if (show.act() != CraneShow.Act.HEAD) busyUntil = now + show.ticks();
        for (var player : level.players()) {
            if (place.stand().getBlockPos().closerToCenterThan(player.position(), Cranes.SEEN_DISTANCE)) ModPayloads.send(player, show);
        }
    }

    /** Always on to the nearest chest where they haven't been, and at last to the player. */
    private boolean walkAround(ServerPlayer player, int cranes) {
        var left = new ArrayList<>(place.containers().stream().filter(one -> !one.isFar() && !one.isMachine()).map(Storage::landing).toList());
        if (left.size() < 2) return false;
        var way = new ArrayList<Vec3>();
        way.add(Vec3.atCenterOf(place.stand().getBlockPos()).add(0, 1, 0));
        while (!left.isEmpty() && way.size() <= PLACES_TO_VISIT) {
            var here = way.getLast();
            var nearest = left.stream().min(Comparator.comparingDouble(here::distanceToSqr)).orElseThrow();
            left.remove(nearest);
            way.add(nearest.add(0, 0.4, 0));
        }
        var ahead = Vec3.directionFromRotation(0, player.getYRot());
        way.add(player.getEyePosition().add(ahead.scale(IN_FRONT)).subtract(0, 0.4, 0));
        next = new CraneShow(place.stand().getBlockPos(), CraneShow.Act.PROCESSION, player.getId(), cranes, List.copyOf(way));
        return true;
    }

    // Lids

    private List<Storage> chestsNear(ServerPlayer player, int blocks) {
        return place.containers().stream().filter(one -> !one.isFar() && one.pos().closerToCenterThan(player.getEyePosition(), blocks)
                && level.getBlockState(one.pos()).getBlock() instanceof ChestBlock).toList();
    }

    private boolean makeMusic(ServerPlayer player) {
        var band = chestsNear(player, BAND_DISTANCE);
        if (band.size() < CHESTS_IN_A_BAND) return false;
        var music = new ArrayList<Lid>();
        long start = level.getGameTime() + TICKS_PER_BEAT;
        int beats = BARS * LOW.length();
        for (int i = 0; i < band.size(); i++) {
            var chest = band.get(i).pos();
            boolean isLow = i % 2 == 0;
            var beat = isLow ? LOW : HIGH;
            for (int j = 0; j < beats; j++) {
                if (beat.charAt(j % beat.length()) != 'x') continue;
                long at = start + (long) j * TICKS_PER_BEAT;
                music.add(new Lid(at - TICKS_PER_BEAT + 1, chest, true, 0, 1));
                // More chests aren't louder.
                music.add(new Lid(at, chest, false, i < 2 ? 0.6F : 0, isLow ? 0.7F : 1.5F));
            }
            long end = start + (long) beats * TICKS_PER_BEAT;
            music.add(new Lid(end, chest, true, 0, 1));
            music.add(new Lid(end + 2 * TICKS_PER_BEAT, chest, false, i == 0 ? 0.9F : 0, 0.8F));
        }
        lids = List.copyOf(music);
        return true;
    }

    /** Only where the player can see it. */
    private boolean clap(ServerPlayer player) {
        var eyes = player.getEyePosition();
        var ahead = player.getLookAngle();
        var chest = chestsNear(player, NOSE_DISTANCE).stream()
                .filter(one -> looksAt(eyes, ahead, one) > IN_VIEW).max(Comparator.comparingDouble(one -> looksAt(eyes, ahead, one)));
        if (chest.isEmpty()) return false;
        long now = level.getGameTime();
        lids = List.of(new Lid(now, chest.get().pos(), true, 0.5F, 0.6F), new Lid(now + TICKS_WIDE_OPEN, chest.get().pos(), false, 1, 0.8F));
        return true;
    }

    private static double looksAt(Vec3 eyes, Vec3 ahead, Storage chest) {
        return chest.landing().subtract(eyes).normalize().dot(ahead);
    }

    /** It only looks and sounds like it. Nobody has opened anything. */
    private void move(Lid lid) {
        var state = level.getBlockState(lid.chest());
        if (!(state.getBlock() instanceof ChestBlock) || ChestBlockEntity.getOpenCount(level, lid.chest()) > 0) return;
        level.blockEvent(lid.chest(), state.getBlock(), LID, lid.isUp() ? 1 : 0);
        if (lid.volume() == 0) return;
        level.playSound(null, lid.chest(), lid.isUp() ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, lid.volume(), lid.pitch());
    }

    // Words

    private boolean readAloud(ServerPlayer player, Spirit spirit, RandomGenerator rng) {
        var found = mostEmbarrassing();
        return found.isPresent() && Speech.sayLine(player, spirit, LineUse.READS_ALOUD, rng, text -> text
                .replace("{count}", String.format(Locale.ROOT, "%,d", found.get().getValue()))
                .replace("{item}", found.get().getKey().getDefaultInstance().getItemName().getString()));
    }

    private Optional<Map.Entry<Item, Integer>> mostEmbarrassing() {
        var counts = new HashMap<Item, Integer>();
        for (var storage : place.containers()) {
            if (storage.isMachine()) continue;
            var slots = storage.slots(level);
            for (int i = 0; i < slots.size(); i++) {
                var item = slots.getResource(i);
                if (!item.isEmpty() && item.is(EMBARRASSING)) counts.merge(item.getItem(), slots.getAmountAsInt(i), Integer::sum);
            }
        }
        return counts.entrySet().stream().filter(one -> one.getValue() >= ENOUGH_TO_LAUGH).max(Map.Entry.comparingByValue());
    }
}

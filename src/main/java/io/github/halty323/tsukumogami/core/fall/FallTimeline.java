package io.github.halty323.tsukumogami.core.fall;

import io.github.halty323.tsukumogami.core.LineUse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.stream.IntStream;

/**
 * What happens in which tick of the way down. The player stands still meanwhile: the walls move, and this says how fast. The same seed always leads
 * to the same fall, so the server and the player's game don't have to talk about it.
 */
public final class FallTimeline {
    /** What the first way down consists of. They follow each other in this order. */
    public enum Moment {
        /** The well that the player knows. A circle of sky gets smaller above them. */
        WELL(0),
        /** It goes on for too long, and the wind stops. */
        TOO_DEEP(12),
        /** Somebody repeats what the player's spirits have said. */
        WHISPERS(25),
        /** Things from Kakuriyo stick out of the walls. */
        LEAKS(45),
        /** The walls are gone, and something large falls next to the player. */
        GROANS(65),
        /** Everything stops at once. */
        SILENCE(84);

        /** In seconds, when the whole way takes {@link #USUAL_SECONDS}. */
        private final float start;

        Moment(float start) {
            this.start = start;
        }
    }

    public enum Thing {
        /** Made of paper, and lit. */
        LANTERN,
        /** A sliding door. */
        DOOR,
        /** The gate of a shrine. */
        GATE,
        /** Lit, with somebody in it. */
        ROOM
    }

    public sealed interface Cue {
        /** The spirit that trusts the player says something. */
        record Speaks(LineUse line) implements Cue {}

        /**
         * @param text    what the player's spirits have really said, or else the translation key of a stranger's words
         * @param angle   where it is, in degrees to the right of where the player looks
         */
        record Whisper(String text, boolean wasSaid, float angle) implements Cue {}

        /**
         * It is as high as the player's eyes now. It has been visible below before.
         *
         * @param number which one of its kind. In the {@link #ROOMS}th room, somebody has begun to turn their head
         * @param angle  where it is, in degrees to the right of where the player looks
         * @param tilt   how crooked it is, in degrees
         */
        record Passes(Thing thing, int number, float angle, float tilt) implements Cue {}

        /** @param number from 1 to 3. Each is deeper and closer */
        record Groan(int number) implements Cue {}

        record Stop() implements Cue {}
    }

    public static final int ROOMS = 4;
    /** How many different things strangers can say, see the language files. */
    public static final int STRANGERS = 14;
    private static final String STRANGER = "tsukumogami.kakuriyo.whisper.";

    private static final int SECOND = 20;
    private static final float USUAL_SECONDS = 90;
    private static final int WHISPERS = 12;
    private static final int LANTERNS = 8;
    private static final int DOORS = 3;
    private static final int GATES = 3;

    // Speeds in blocks per second
    private static final float START = 3;
    private static final float FAST = 22;
    private static final float DEEP = 15;
    private static final float DRIFTING = 8;
    private static final float PAST_A_ROOM = 3.6F;

    private final int length;
    /** How many seconds of the usual way one second of this one is. */
    private final float pace;
    private final int stop;
    private final boolean isFirst;
    private final Map<Integer, List<Cue>> cues = new TreeMap<>();
    private final List<Integer> rooms = new ArrayList<>();
    /** How far the player has fallen at the start of each tick. */
    private final float[] depths;

    private FallTimeline(int length, float pace, int stop, boolean isFirst) {
        this.length = length;
        this.pace = pace;
        this.stop = stop;
        this.isFirst = isFirst;
        depths = new float[length + 1];
    }

    /**
     * @param seconds from 10 to 120. Nothing is left out when it's shorter, there's only less of it
     * @param heard   what the player's own spirits have said lately
     */
    public static FallTimeline first(int seconds, long seed, List<String> heard) {
        float pace = USUAL_SECONDS / seconds;
        var fall = new FallTimeline(seconds * SECOND, pace, Math.round(Moment.SILENCE.start / pace * SECOND), true);
        var random = new Random(seed);
        fall.add(20, new Cue.Speaks(LineUse.TOO_DEEP));
        fall.whisper(heard, random);
        fall.leak(random);
        fall.add(67.5F, new Cue.Groan(1));
        fall.add(73.5F, new Cue.Groan(2));
        fall.add(80, new Cue.Groan(3));
        fall.finish();
        return fall;
    }

    /** For those who know the way: the well, two lanterns, a room, and black. */
    public static FallTimeline later(long seed) {
        var fall = new FallTimeline(10 * SECOND, 1, 9 * SECOND, false);
        var random = new Random(seed);
        fall.add(4.6F, new Cue.Passes(Thing.LANTERN, 1, side(random, 20, 60), tilt(random, 25)));
        fall.add(5.9F, new Cue.Passes(Thing.LANTERN, 2, side(random, 20, 60), tilt(random, 25)));
        fall.addRoom(7.4F, 1 + random.nextInt(ROOMS - 1), side(random, 0, 40));
        fall.finish();
        return fall;
    }

    /** Up again. Nothing passes by, there's only a circle of sky that gets bigger. */
    public static FallTimeline home() {
        return new FallTimeline(3 * SECOND, 1, 3 * SECOND, false);
    }

    /** Half of them are the player's own spirits. Strangers fill the gaps. */
    private void whisper(List<String> heard, Random random) {
        int amount = Math.max(2, few(WHISPERS));
        var said = new ArrayList<>(heard);
        Collections.shuffle(said, random);
        var strangers = new ArrayList<>(IntStream.rangeClosed(1, STRANGERS).mapToObj(i -> STRANGER + i).toList());
        Collections.shuffle(strangers, random);
        int own = Math.min(said.size(), amount / 2);
        var whispers = new ArrayList<Cue.Whisper>();
        for (int i = 0; i < amount; i++) {
            float angle = (i % 2 == 0 ? 1 : -1) * between(random, 8, 36);
            whispers.add(i < own ? new Cue.Whisper(said.get(i), true, angle) : new Cue.Whisper(strangers.get(i - own), false, angle));
        }
        Collections.shuffle(whispers, random);
        for (int i = 0; i < amount; i++) add(26 + 17.5F * i / (amount - 1) + between(random, 0, 0.6F), whispers.get(i));
    }

    private void leak(Random random) {
        int amount = Math.clamp(Math.round(1.5F * ROOMS / pace), 1, ROOMS);
        for (int i = 0; i < amount; i++) {
            float time = amount == 1 ? 57 : 49 + 13.5F * i / (amount - 1);
            addRoom(time, ROOMS - amount + 1 + i, side(random, 0, 45));
        }
        var things = new ArrayList<Thing>();
        for (int i = 0; i < few(DOORS); i++) things.add(Thing.DOOR);
        for (int i = 0; i < few(GATES); i++) things.add(Thing.GATE);
        for (int i = 1; i < few(LANTERNS); i++) things.add(Thing.LANTERN);
        Collections.shuffle(things, random);
        things.addFirst(Thing.LANTERN);
        var numbers = new int[Thing.values().length];
        for (int i = 0; i < things.size(); i++) {
            var thing = things.get(i);
            float tilt = tilt(random, thing == Thing.GATE ? 60 : 35);
            add(45.6F + 18.6F * i / Math.max(1, things.size() - 1), new Cue.Passes(thing, ++numbers[thing.ordinal()], side(random, 25, 140), tilt));
        }
    }

    private int few(int usual) {
        return Math.clamp(Math.round(usual / pace), 1, usual);
    }

    /** To the left or to the right. */
    private static float side(Random random, float from, float to) {
        return (random.nextBoolean() ? 1 : -1) * between(random, from, to);
    }

    private static float tilt(Random random, float most) {
        return side(random, most / 4, most);
    }

    private static float between(Random random, float from, float to) {
        return from + (to - from) * random.nextFloat();
    }

    private void addRoom(float time, int number, float angle) {
        rooms.add(add(time, new Cue.Passes(Thing.ROOM, number, angle, 0)));
    }

    /** @param time in seconds of the usual way */
    private int add(float time, Cue cue) {
        int tick = Math.round(time / pace * SECOND);
        cues.computeIfAbsent(tick, t -> new ArrayList<>()).add(cue);
        return tick;
    }

    private void finish() {
        cues.computeIfAbsent(stop, t -> new ArrayList<>()).add(new Cue.Stop());
        for (int tick = 0; tick < length; tick++) depths[tick + 1] = depths[tick] + (speed(tick) + speed(Math.min(tick + 1, stop - 1))) / 2 / SECOND * (tick < stop ? 1 : 0);
    }

    // What to ask

    /** In ticks. The last part of it is black and silent. */
    public int length() {
        return length;
    }

    public int stop() {
        return stop;
    }

    public List<Cue> at(int tick) {
        return cues.getOrDefault(tick, List.of());
    }

    /** Everything, by its tick. */
    public Map<Integer, List<Cue>> cues() {
        return Collections.unmodifiableMap(cues);
    }

    /** On the first way down. */
    int startOf(Moment moment) {
        return Math.round(moment.start / pace * SECOND);
    }

    public Moment moment(int tick) {
        float time = usual(tick);
        var moment = Moment.WELL;
        for (var one : Moment.values()) if (tick >= startOf(one)) moment = one;
        if (isFirst) return moment;
        return tick >= stop ? Moment.SILENCE : time < 4 ? Moment.WELL : Moment.LEAKS;
    }

    /** In blocks per second. */
    public float speed(float tick) {
        if (tick >= stop) return 0;
        float time = usual(tick);
        float speed = isFirst ? between(time, 0.5F, START, 3.5F, FAST, 12, FAST, 20, DEEP, 43, DEEP, 47, DRIFTING, 64, DRIFTING, 67, FAST)
                : between(time, 0.3F, START, 2.2F, FAST, 3.2F, FAST, 4.6F, DRIFTING);
        // There's just enough time to see who is in there.
        for (int room : rooms) speed += (PAST_A_ROOM - speed) * smooth(1 - Math.abs(tick - room) / SECOND / (1.7F / Math.min(pace, 2)));
        return speed;
    }

    /** How far the player has fallen, in blocks. */
    public float depth(float tick) {
        if (tick <= 0) return 0;
        if (tick >= length) return depths[length];
        int before = (int) tick;
        return depths[before] + (depths[before + 1] - depths[before]) * (tick - before);
    }

    /** When the player is as deep as that. */
    public float tickAt(float depth) {
        if (depth <= 0) return 0;
        if (depth >= depths[stop]) return stop;
        int low = 0;
        int high = stop;
        while (high - low > 1) {
            int middle = (low + high) / 2;
            if (depths[middle] <= depth) low = middle;
            else high = middle;
        }
        return low + (depth - depths[low]) / (depths[high] - depths[low]);
    }

    /** How far the walls are from the middle, in blocks. The well that the player knows is narrow. */
    public float wallRadius(float tick) {
        float time = usual(tick);
        return isFirst ? between(time, 2.1F, 1, 3, 2, 3.6F, 2.5F, 45, 2.5F, 47, 3, 66, 3, 75, 16) : between(time, 1, 1, 2, 2.5F, 4, 2.5F, 5, 3);
    }

    /** From 0 to 1. */
    public float wind(float tick) {
        if (tick >= stop) return 0;
        float time = usual(tick);
        return isFirst ? between(time, 0, 0.1F, 3, 1, 12, 1, 20, 0) : between(time, 0, 0.1F, 1.5F, 1, 4, 1, 6, 0);
    }

    /** How much of the evening comes down from above, from 0 to 1. */
    public float daylight(float tick) {
        float time = usual(tick);
        return isFirst ? between(time, 0, 1, 11.5F, 0) : between(time, 0, 1, 3, 0);
    }

    /** How well the player sees the walls next to them, from 0 to 1. */
    public float glow(float tick) {
        if (tick >= stop) return 0;
        float time = usual(tick);
        return isFirst ? between(time, 12, 1, 22, 0.55F, 44, 0.45F, 47, 0.8F, 65, 0.8F, 75, 0) : between(time, 3, 1, 5, 0.7F);
    }

    private float usual(float tick) {
        return tick / SECOND * pace;
    }

    /** Goes smoothly from one value to the next. @param points when, what, when, what, and so on */
    private static float between(float time, float... points) {
        if (time <= points[0]) return points[1];
        for (int i = 2; i < points.length; i += 2) {
            if (time < points[i]) return points[i - 1] + (points[i + 1] - points[i - 1]) * smooth((time - points[i - 2]) / (points[i] - points[i - 2]));
        }
        return points[points.length - 1];
    }

    private static float smooth(float part) {
        float one = Math.clamp(part, 0, 1);
        return one * one * (3 - 2 * one);
    }
}

package io.github.halty323.tsukumogami.core.fall;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.fall.FallTimeline.Cue;
import io.github.halty323.tsukumogami.core.fall.FallTimeline.Moment;
import io.github.halty323.tsukumogami.core.fall.FallTimeline.Thing;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class FallTimelineTest {
    private static final int SECOND = 20;
    private static final List<String> HEARD = IntStream.range(0, 12).mapToObj(i -> "Line " + i).toList();
    private static final List<Integer> LENGTHS = List.of(10, 30, 90, 120);

    private static FallTimeline first(int seconds) {
        return FallTimeline.first(seconds, 5, HEARD);
    }

    private static List<Integer> ticksOf(FallTimeline fall, Class<? extends Cue> type) {
        return IntStream.range(0, fall.length()).filter(tick -> fall.at(tick).stream().anyMatch(type::isInstance)).boxed().toList();
    }

    private static <C extends Cue> List<C> all(FallTimeline fall, Class<C> type) {
        return IntStream.range(0, fall.length()).boxed().flatMap(tick -> fall.at(tick).stream()).filter(type::isInstance).map(type::cast).toList();
    }

    @Test
    void theSixMomentsComeInOrder() {
        var fall = first(90);
        var starts = Arrays.stream(Moment.values()).map(moment -> IntStream.range(0, fall.length()).filter(tick -> fall.moment(tick) == moment).min().orElseThrow() / SECOND);
        assertEquals(List.of(0, 12, 25, 45, 65, 84), starts.toList());
        assertEquals(List.of(20 * SECOND), ticksOf(fall, Cue.Speaks.class));
        assertEquals(List.of(new Cue.Speaks(LineUse.TOO_DEEP)), all(fall, Cue.Speaks.class));
        for (int length : LENGTHS) {
            var one = first(length);
            var where = List.of(Moment.WHISPERS, Moment.LEAKS, Moment.GROANS, Moment.SILENCE);
            var what = List.of(Cue.Whisper.class, Cue.Passes.class, Cue.Groan.class, Cue.Stop.class);
            for (int i = 0; i < where.size(); i++) {
                for (int tick : ticksOf(one, what.get(i))) assertEquals(where.get(i), one.moment(tick), what.get(i) + " at " + tick + " of " + length + " seconds");
            }
        }
    }

    @Test
    void ninetySecondsAreExactly1800Ticks() {
        var fall = first(90);
        assertEquals(1_800, fall.length());
        assertEquals(List.of(84 * SECOND), ticksOf(fall, Cue.Stop.class));
        assertEquals(List.of(1, 2, 3), all(fall, Cue.Groan.class).stream().map(Cue.Groan::number).toList());
        assertEquals(200, FallTimeline.later(5).length());
        assertEquals(60, FallTimeline.home().length());
    }

    @Test
    void aShorterFallKeepsEveryMoment() {
        var kinds = kinds(first(90));
        assertEquals(EnumSet.allOf(Thing.class), things(first(90)));
        for (int length : LENGTHS) {
            assertEquals(length * SECOND, first(length).length());
            assertEquals(kinds, kinds(first(length)), length + " seconds");
            assertEquals(EnumSet.allOf(Thing.class), things(first(length)), length + " seconds");
            assertEquals(3, all(first(length), Cue.Groan.class).size(), length + " seconds");
        }
        assertEquals(Set.of(Thing.LANTERN, Thing.ROOM), things(FallTimeline.later(5)));
    }

    private static Set<Class<?>> kinds(FallTimeline fall) {
        return all(fall, Cue.class).stream().map(Object::getClass).collect(Collectors.toSet());
    }

    private static Set<Thing> things(FallTimeline fall) {
        return all(fall, Cue.Passes.class).stream().map(Cue.Passes::thing).collect(Collectors.toSet());
    }

    @Test
    void halfOfTheWhispersWereReallySaid() {
        var whispers = all(first(90), Cue.Whisper.class);
        assertEquals(12, whispers.size());
        assertEquals(6, whispers.stream().filter(Cue.Whisper::wasSaid).count());
        for (var whisper : whispers) assertEquals(whisper.wasSaid(), HEARD.contains(whisper.text()));
        assertEquals(12, whispers.stream().map(Cue.Whisper::text).distinct().count());
        // Somebody whose spirits don't say much hears more from strangers.
        var quiet = all(FallTimeline.first(90, 5, List.of("Only this")), Cue.Whisper.class);
        assertEquals(12, quiet.size());
        assertEquals(1, quiet.stream().filter(Cue.Whisper::wasSaid).count());
    }

    @Test
    void onlyTheFourthRoomTurnsItsHead() {
        for (int length : LENGTHS) {
            var rooms = all(first(length), Cue.Passes.class).stream().filter(passes -> passes.thing() == Thing.ROOM).toList();
            assertEquals(FallTimeline.ROOMS, rooms.getLast().number());
            for (var room : rooms.subList(0, rooms.size() - 1)) assertTrue(room.number() < FallTimeline.ROOMS);
        }
        assertEquals(List.of(1, 2, 3, 4), all(first(90), Cue.Passes.class).stream().filter(passes -> passes.thing() == Thing.ROOM).map(Cue.Passes::number).toList());
        for (int seed = 0; seed < 50; seed++) {
            for (var passes : all(FallTimeline.later(seed), Cue.Passes.class)) assertTrue(passes.number() < FallTimeline.ROOMS);
        }
    }

    @Test
    void nothingAfterTheStop() {
        for (var fall : List.of(first(90), first(10), FallTimeline.later(3))) {
            int stop = ticksOf(fall, Cue.Stop.class).getFirst();
            assertTrue(stop < fall.length());
            assertTrue(fall.speed(stop - 1) > 3, "It has already slowed down before");
            for (int tick = stop; tick < fall.length() + 100; tick++) {
                assertEquals(0, fall.speed(tick));
                assertEquals(0, fall.wind(tick));
                if (tick > stop) assertEquals(List.of(), fall.at(tick));
            }
        }
    }

    @Test
    void sameSeedSameFall() {
        var one = new ArrayList<List<Cue>>();
        var same = new ArrayList<List<Cue>>();
        var other = new ArrayList<List<Cue>>();
        for (int tick = 0; tick < 1_800; tick++) {
            one.add(first(90).at(tick));
            same.add(first(90).at(tick));
            other.add(FallTimeline.first(90, 6, HEARD).at(tick));
        }
        assertEquals(one, same);
        assertNotEquals(one, other);
    }

    @Test
    void theDepthNeverJumps() {
        for (var fall : List.of(first(90), first(10), FallTimeline.later(3))) {
            for (float tick = 0.25F; tick < fall.length(); tick += 0.25F) {
                float step = fall.depth(tick) - fall.depth(tick - 0.25F);
                assertTrue(step >= 0 && step < 0.5F, "The depth changes by " + step + " at tick " + tick);
                if (fall.speed(tick) > 1) assertEquals(tick, fall.tickAt(fall.depth(tick)), 0.05F);
            }
        }
    }
}

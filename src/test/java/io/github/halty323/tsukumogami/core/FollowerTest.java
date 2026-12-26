package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.halty323.tsukumogami.core.Follower.Ending;
import io.github.halty323.tsukumogami.core.Follower.Event;
import io.github.halty323.tsukumogami.core.Follower.Light;
import io.github.halty323.tsukumogami.core.Follower.Walker;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class FollowerTest {
    private static final double SPEED = 0.22;
    private static final int SECOND = 20;
    /** In Minecraft, 180 is north, and north is where z gets smaller. */
    private static final float NORTH = 180;
    private static final float EAST = -90;
    private static final float SOUTH = 0;

    /** Somebody who walks north through a tunnel, and what happens to them. */
    private static final class Walk {
        final List<Event> events = new ArrayList<>();
        final Follower follower;
        /** How far behind the player the last step was. */
        double lastStep;
        double x;
        double z;
        float view = NORTH;
        boolean isSneaking;
        boolean isNarrow;
        int ticks;

        Walk(Light... lights) {
            this(true, lights);
        }

        Walk(boolean seesFar, Light... lights) {
            var trail = new Trail();
            for (double before = 20; before > 0; before -= SPEED) trail.add(0, 64, before);
            follower = new Follower(trail, List.of(lights), (toX, toY, toZ) -> seesFar);
        }

        List<Event> tick(double dx, double dz) {
            x += dx;
            z += dz;
            ticks++;
            var now = follower.tick(new Walker(x, 64, z, view, dx != 0 || dz != 0, isSneaking, isNarrow, false));
            events.addAll(now);
            for (var event : now) if (event instanceof Event.Step step) lastStep = distance(step);
            return now;
        }

        Walk north(int count) {
            for (int i = 0; i < count; i++) tick(0, -SPEED);
            return this;
        }

        Walk stand(int count) {
            for (int i = 0; i < count; i++) tick(0, 0);
            return this;
        }

        <T extends Event> List<T> all(Class<T> type) {
            return events.stream().filter(type::isInstance).map(type::cast).toList();
        }

        List<Ending> endings() {
            return all(Event.Over.class).stream().map(Event.Over::ending).toList();
        }

        double distance(Event.Step step) {
            return Math.hypot(step.x() - x, step.z() - z);
        }
    }

    private static Light behind(int blocks) {
        return new Light(blocks, 1, blocks);
    }

    @Test void lightsGoOutFromFarToNear() {
        var walk = new Walk(behind(6), behind(20), behind(12), new Light(-8, 1, -8)).stand(5 * SECOND);
        assertEquals(List.of(20L, 12L, 6L), walk.all(Event.LightOut.class).stream().map(Event.LightOut::pos).toList());
    }

    @Test void nothingHappensInTheFirstTwoSeconds() {
        assertEquals(List.of(), new Walk(behind(20)).stand(2 * SECOND - 1).events);
    }

    /** One after another, faster and faster. */
    @Test void lightsHurry() {
        var walk = new Walk(IntStream.rangeClosed(3, 23).mapToObj(FollowerTest::behind).toArray(Light[]::new));
        var times = new ArrayList<Integer>();
        for (int i = 0; i < 20 * SECOND; i++) {
            long out = walk.tick(0, 0).stream().filter(Event.LightOut.class::isInstance).count();
            assertTrue(out <= 1, "two at once");
            if (out == 1) times.add(i);
        }
        assertEquals(21, times.size());
        for (int i = 2; i < times.size(); i++) assertTrue(times.get(i) - times.get(i - 1) <= times.get(i - 1) - times.get(i - 2), "slower");
    }

    /** What the player has just walked past goes out, too. */
    @Test void theDarkComesAlong() {
        var ahead = IntStream.range(1, 10).mapToObj(i -> new Light(-i, 1, -6 * i)).toArray(Light[]::new);
        var walk = new Walk(ahead).north(10 * SECOND);
        var out = walk.all(Event.LightOut.class).stream().map(Event.LightOut::pos).toList();
        assertTrue(out.size() >= 5, "only " + out);
        assertTrue(out.stream().allMatch(pos -> 6 * pos > walk.z), "one ahead is out: " + out);
    }

    @Test void theOldestWhispersFirstAWarningAndThenAHint() {
        var walk = new Walk().north(5 * SECOND);
        assertEquals(List.of(new Event.Whisper(1)), walk.all(Event.Whisper.class));
        walk.north(10 * SECOND);
        assertEquals(List.of(new Event.Whisper(1), new Event.Whisper(2)), walk.all(Event.Whisper.class));
    }

    @Test void stepsFollowTheWayThePlayerWalked() {
        var walk = new Walk().north(6 * SECOND);
        walk.events.clear();
        double corner = walk.z;
        walk.view = EAST;
        for (int i = 0; i < 6 * SECOND; i++) walk.tick(SPEED, 0);
        var steps = walk.all(Event.Step.class);
        assertTrue(steps.size() > 8, "only " + steps.size() + " steps");
        for (var step : steps) {
            boolean isOnTheWay = Math.abs(step.x()) < 0.3 && step.z() > corner - 0.3 || Math.abs(step.z() - corner) < 0.3 && step.x() > -0.3;
            assertTrue(isOnTheWay, "a step inside the wall: " + step);
        }
    }

    /** Between two steps of the player, never at the same time. */
    @Test void stepsAreHalfABeatLate() {
        var walk = new Walk().north(6 * SECOND);
        int sinceStep = 0;
        var late = new ArrayList<Integer>();
        for (int i = 0; i < 10 * SECOND; i++) {
            boolean stepped = i % 8 == 0;
            sinceStep = stepped ? 0 : sinceStep + 1;
            walk.z -= SPEED;
            var events = walk.follower.tick(new Walker(walk.x, 64, walk.z, NORTH, true, false, false, stepped));
            if (events.stream().anyMatch(Event.Step.class::isInstance)) late.add(sinceStep);
        }
        assertTrue(late.size() >= 24, "only " + late.size() + " steps");
        assertTrue(late.stream().skip(1).allMatch(ticks -> ticks >= 3 && ticks <= 5), "late: " + late);
    }

    @Test void theyWalkEvenWhenThePlayerSneaksSilently() {
        var walk = new Walk().north(6 * SECOND);
        walk.isSneaking = true;
        walk.events.clear();
        for (int i = 0; i < 5 * SECOND; i++) walk.tick(0, -0.065);
        assertTrue(walk.all(Event.Step.class).size() >= 3);
    }

    @Test void twoMoreStepsAfterStopping() {
        var walk = new Walk().north(8 * SECOND);
        double before = walk.lastStep;
        walk.events.clear();
        walk.stand(5 * SECOND);
        var steps = walk.all(Event.Step.class);
        assertEquals(2, steps.size());
        assertEquals(before - 2, walk.lastStep, 0.4);
    }

    @Test void theyComeCloserWhileWalking() {
        var walk = new Walk().north(6 * SECOND);
        double before = walk.lastStep;
        walk.north(12 * SECOND);
        assertEquals(before - 4, walk.lastStep, 0.5);
    }

    @Test void neverCloserThanOneAndAHalfBlocks() {
        var walk = new Walk();
        for (int i = 0; i < 55 * SECOND && walk.endings().isEmpty(); i++) {
            // Stops again and again.
            boolean stops = i % 60 > 30;
            for (var event : walk.tick(0, stops ? 0 : -SPEED)) {
                if (event instanceof Event.Step step) assertTrue(walk.distance(step) > 1.2, "too close: " + walk.distance(step));
            }
        }
        assertEquals(List.of(Ending.WALKED_ON), walk.endings());
    }

    /** They come closer then. But whoever backs into them pushes them away. */
    @Test void walkingBackwardsIsNotLookingBack() {
        var walk = new Walk().north(8 * SECOND);
        for (int i = 0; i < 6 * SECOND; i++) {
            for (var event : walk.tick(0, SPEED * 0.8)) {
                if (event instanceof Event.Step step) assertTrue(step.z() > walk.z + 1.2, "it isn't behind anymore");
            }
        }
        assertEquals(List.of(), walk.endings());
    }

    private static Walk stepAside(Walk walk) {
        for (int i = 0; i < 9; i++) walk.tick(0.2, 0);
        return walk.stand(2 * SECOND + 5);
    }

    @Test void steppingAsideLetsItPass() {
        var walk = new Walk().north(10 * SECOND);
        double left = walk.z;
        stepAside(walk);
        assertEquals(1, walk.all(Event.Passes.class).size());
        walk.events.clear();
        walk.stand(20 * SECOND);
        var steps = walk.all(Event.Step.class);
        assertTrue(steps.getFirst().z() > left + 2, "it doesn't start behind the player");
        assertTrue(steps.getLast().z() < left - 10, "it doesn't walk on");
        assertTrue(steps.stream().allMatch(step -> Math.abs(step.x()) < 0.7), "it walks around the player");
        assertEquals(List.of(Ending.STEPPED_ASIDE), walk.endings());
    }

    @Test void sneakingBesideTheWayIsEnough() {
        var walk = new Walk().north(10 * SECOND);
        for (int i = 0; i < 9; i++) walk.tick(0.2, 0);
        walk.isSneaking = true;
        for (int i = 0; i < 2 * SECOND + 5; i++) walk.tick(0.01, 0);
        assertEquals(1, walk.all(Event.Passes.class).size());
    }

    @Test void standingInTheWayIsNotSteppingAside() {
        var walk = new Walk().north(10 * SECOND);
        walk.isSneaking = true;
        walk.stand(10 * SECOND);
        assertEquals(List.of(), walk.all(Event.Passes.class));
    }

    @Test void sneakingStillIsEnoughInANarrowCorridor() {
        var walk = new Walk().north(10 * SECOND);
        walk.isNarrow = true;
        walk.stand(5 * SECOND);
        assertEquals(List.of(), walk.all(Event.Passes.class));
        walk.isSneaking = true;
        walk.stand(20 * SECOND);
        assertEquals(1, walk.all(Event.Passes.class).size());
        assertEquals(List.of(Ending.STEPPED_ASIDE), walk.endings());
    }

    @Test void standingAtTheWallIsEnoughInANarrowTunnel() {
        for (boolean isNarrow : new boolean[] {false, true}) {
            var walk = new Walk().north(10 * SECOND);
            walk.isNarrow = isNarrow;
            for (int i = 0; i < 5; i++) walk.tick(0.2, 0);
            walk.stand(5 * SECOND);
            assertEquals(isNarrow ? 1 : 0, walk.all(Event.Passes.class).size(), "narrow: " + isNarrow);
        }
    }

    @Test void nobodyIsThereAnymoreWhileItPasses() {
        var walk = stepAside(new Walk().north(10 * SECOND));
        walk.view = SOUTH;
        walk.stand(20 * SECOND);
        assertEquals(List.of(), walk.follower.lookedBack());
        assertEquals(List.of(Ending.STEPPED_ASIDE), walk.endings());
    }

    @Test void standsCloserThanItSounded() {
        var walk = new Walk().north(8 * SECOND);
        assertTrue(walk.lastStep > 8, "the steps are only " + walk.lastStep + " blocks away");
        assertEquals(3.5, walk.follower.place().z() - walk.z, 0.3);
        walk.stand(37 * SECOND + 10);
        assertEquals(1.5, walk.follower.place().z() - walk.z, 0.3);
    }

    @Test void turningASharpCornerIsNotLookingBack() {
        for (float turn : new float[] {EAST, 90, NORTH + 120}) {
            var walk = new Walk().north(25 * SECOND);
            walk.view = turn;
            double dx = -Math.sin(Math.toRadians(turn)) * SPEED;
            double dz = Math.cos(Math.toRadians(turn)) * SPEED;
            for (int i = 0; i < 5 * SECOND; i++) walk.tick(dx, dz);
            assertEquals(List.of(), walk.endings(), "after a turn to " + turn);
        }
    }

    @Test void turningAroundIsLookingBack() {
        var walk = new Walk().north(10 * SECOND);
        walk.view = SOUTH;
        walk.stand(5);
        assertEquals(List.of(), walk.endings());
        walk.stand(5);
        assertEquals(List.of(Ending.LOOKED_BACK), walk.endings());
    }

    /** Behind a bend, there's a wall between them. */
    @Test void aWallBetweenThemIsNotLookingBack() {
        var walk = new Walk(false).north(10 * SECOND);
        walk.view = SOUTH;
        walk.stand(3 * SECOND);
        assertEquals(List.of(), walk.endings());
    }

    /** The player's own game knows better what they see. */
    @Test void thePlayersGameCanSayIt() {
        var walk = new Walk().north(10 * SECOND);
        assertEquals(List.of(new Event.Over(Ending.LOOKED_BACK)), walk.follower.lookedBack());
        assertEquals(List.of(), walk.follower.lookedBack());
        assertEquals(List.of(), walk.north(SECOND).endings());
    }

    @Test void walkingOnEndsAfter45Seconds() {
        var walk = new Walk().north(45 * SECOND);
        assertEquals(1.5, walk.lastStep, 0.4);
        walk.events.clear();
        walk.stand(5);
        // Three seconds of nothing.
        walk.stand(2 * SECOND);
        assertEquals(List.of(), walk.events);
        walk.stand(10 * SECOND);
        var steps = walk.all(Event.Step.class);
        for (int i = 1; i < steps.size(); i++) assertTrue(walk.distance(steps.get(i)) > walk.distance(steps.get(i - 1)), "it doesn't go away");
        assertTrue(walk.distance(steps.getLast()) > 10);
        assertEquals(List.of(Ending.WALKED_ON), walk.endings());
    }

    @Test void itAlsoComesUpToSomebodyWhoStandsStill() {
        var walk = new Walk().north(8 * SECOND).stand(38 * SECOND);
        assertEquals(1.5, walk.lastStep, 0.4);
    }

    @Test void lookingBackBeforeTheFirstStepIsAllowed() {
        var walk = new Walk(behind(6), behind(20), behind(12));
        walk.view = SOUTH;
        walk.stand(8 * SECOND);
        assertEquals(List.of(), walk.events);
        assertEquals(List.of(), walk.follower.lookedBack());
        walk.view = NORTH;
        walk.north(5 * SECOND);
        assertEquals(3, walk.all(Event.LightOut.class).size());
        assertFalse(walk.all(Event.Step.class).isEmpty());
        assertEquals(List.of(), walk.endings());
    }

    @Test void everyWalkEnds() {
        for (int seed = 0; seed < 2_000; seed++) {
            var random = new Random(seed);
            var walk = new Walk(random.nextBoolean(), behind(6), behind(20), behind(12));
            double speed = SPEED;
            for (int i = 0; i < 90 * SECOND; i++) {
                if (random.nextInt(40) == 0) walk.view = random.nextInt(8) * 45;
                if (random.nextInt(30) == 0) speed = random.nextInt(3) * 0.14;
                if (random.nextInt(60) == 0) walk.isSneaking = !walk.isSneaking;
                if (random.nextInt(60) == 0) walk.isNarrow = !walk.isNarrow;
                walk.tick(-Math.sin(Math.toRadians(walk.view)) * speed, Math.cos(Math.toRadians(walk.view)) * speed);
            }
            assertEquals(1, walk.endings().size(), "endings of walk " + seed);
            assertTrue(walk.events.getLast() instanceof Event.Over, "something happens after the end of walk " + seed);
        }
    }
}

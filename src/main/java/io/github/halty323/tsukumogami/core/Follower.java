package io.github.halty323.tsukumogami.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Somebody walks behind the player. This decides where the steps are, which light goes out next, and how it ends. There's no luck in it: the same
 * walk always gives the same events.
 *
 * <p>In Japan it's called <a href="https://en.wikipedia.org/wiki/Betobeto-san">Betobeto-san</a>, and whoever steps aside gets rid of it.
 */
public final class Follower {
    public enum Ending { STEPPED_ASIDE, WALKED_ON, LOOKED_BACK }

    public record Light(long pos, double x, double z) {}

    /**
     * The player in this tick.
     *
     * @param viewYaw as in Minecraft: 0 looks along z, and 90 against x
     * @param narrow  whether there's no room to step aside
     * @param stepped whether a step of the player was heard in this tick
     */
    public record Walker(double x, double y, double z, float viewYaw, boolean moving, boolean sneaking, boolean narrow, boolean stepped) {}

    /** Whether the player could see that place, if they looked there. */
    public interface Sight {
        boolean isClear(double x, double y, double z);
    }

    public sealed interface Event {
        record LightOut(long pos) implements Event {}

        /** The first one is the warning, the second one is a hint. */
        record Whisper(int number) implements Event {}

        record Step(double x, double y, double z) implements Event {}

        /** From now on, nobody is behind the player. */
        record Passes() implements Event {}

        record Over(Ending ending) implements Event {}
    }

    private enum Phase {
        /** Only the lights go out. */
        DARKENS,
        FOLLOWS,
        /** Close behind the player, without a sound. */
        STANDS,
        /** Back to where it came from. */
        LEAVES,
        PASSES,
        OVER
    }

    // Times in ticks since the start
    private static final int FIRST_LIGHT = 40;
    private static final int WARNING = 100;
    private static final int HINT = 300;
    /** Then it comes up to the player, no matter what they do. */
    private static final int COMES_UP = 820;
    private static final int LAST_STEP = 900;
    /** Somebody who only looks around until then sees nothing at all. */
    private static final int GIVES_UP = 500;

    private static final int TICKS_IT_STANDS = 60;
    private static final int TICKS_ASIDE = 40;
    private static final int TICKS_TO_NOTICE = 10;
    private static final int TICKS_AFTER_IT_PASSED = 20;

    // The lights
    private static final double LONGEST_BETWEEN_LIGHTS = 26;
    private static final double SHORTEST_BETWEEN_LIGHTS = 2;
    private static final double FASTER = 0.8;
    /** From the middle of the view. Nobody has such a wide screen. */
    private static final double OUT_OF_VIEW = 75;
    private static final double RIGHT_ABOVE = 2;

    // The steps
    private static final double FARTHEST = 12;
    private static final double CLOSEST = 1.5;
    private static final double FARTHEST_TO_SEE = 3.5;
    /** One block in three seconds. */
    private static final double CLOSER_PER_TICK = 1 / 60.0;
    private static final double HURRIES_PER_TICK = 0.15;
    /** As long as a player's. */
    private static final double STRIDE = 1 / 0.6;
    private static final int TICKS_PER_STEP = 8;
    private static final int STEPS_AFTER_STOPPING = 2;
    private static final int STEPS_WHEN_LEAVING = 9;
    private static final double WAY_AHEAD = 15;
    private static final double LOOKED_AT = 50;
    private static final double ASIDE = 1.5;
    /** Where there's no room for more, standing at the wall is enough. */
    private static final double ASIDE_WHERE_IT_IS_NARROW = 0.65;

    private final Trail trail;
    private final Sight sight;
    private final Set<Long> out = new HashSet<>();
    private List<Light> lights;
    private Phase phase = Phase.DARKENS;
    private int time;
    private double untilNextLight;
    private double betweenLights = LONGEST_BETWEEN_LIGHTS;
    /** Blocks on the way between the player and whoever follows. */
    private double gap = FARTHEST;
    /** What the player has walked since their last step. */
    private double walked;
    private int stepsLeft;
    private int untilNextStep;
    private int ticksAside;
    private int ticksSeen;
    private int ticksStood;
    /** Where the next steps are, once it doesn't follow anymore. */
    private final Deque<Trail.Place> route = new ArrayDeque<>();

    /** @param trail the way that the player has walked until now. It goes on in here */
    public Follower(Trail trail, List<Light> lights, Sight sight) {
        this.trail = trail;
        this.lights = List.copyOf(lights);
        this.sight = sight;
    }

    /** The player gets to other lights. */
    public void see(List<Light> around) {
        lights = List.copyOf(around);
    }

    /** How many lights could go out if the player walked on. */
    public int lightsBehind(Walker walker) {
        return (int) lights.stream().filter(isBehind(walker)).count();
    }

    /** Runs 20 times per second. */
    public List<Event> tick(Walker walker) {
        if (phase == Phase.OVER) return List.of();
        var events = new ArrayList<Event>();
        double moved = trail.add(walker.x(), walker.y(), walker.z(), gap);
        time++;
        if (phase != Phase.PASSES) darken(walker, events);
        switch (phase) {
            case DARKENS -> waitForTheFirstStep(walker, events);
            case FOLLOWS -> follow(walker, moved, events);
            case STANDS -> stand(moved);
            case LEAVES, PASSES -> goOn(events);
            case OVER -> throw new IllegalStateException();
        }
        if (isBehind()) {
            if (isLookedAt(walker)) return over(Ending.LOOKED_BACK, events);
            if (phase != Phase.LEAVES && isAside(walker)) events.add(new Event.Passes());
        }
        return events;
    }

    /** The player's own game says that they see it now. It knows their camera. */
    public List<Event> lookedBack() {
        return isBehind() ? over(Ending.LOOKED_BACK, new ArrayList<>()) : List.of();
    }

    /** Where it stands for somebody who turns around. That's closer than it sounded, or nobody would see it in the dark. */
    public Trail.Place place() {
        return trail.at(phase == Phase.LEAVES ? FARTHEST_TO_SEE : Math.min(gap, FARTHEST_TO_SEE));
    }

    private boolean isBehind() {
        return phase == Phase.FOLLOWS || phase == Phase.STANDS || phase == Phase.LEAVES;
    }

    private List<Event> over(Ending ending, List<Event> events) {
        phase = Phase.OVER;
        events.add(new Event.Over(ending));
        return events;
    }

    // The lights

    private void darken(Walker walker, List<Event> events) {
        if (time < FIRST_LIGHT || --untilNextLight > 0 || isLookingWhereTheyCameFrom(walker)) return;
        lights.stream().filter(isBehind(walker)).max(Comparator.comparingDouble(light -> distance(walker, light))).ifPresent(light -> {
            out.add(light.pos());
            events.add(new Event.LightOut(light.pos()));
            untilNextLight = betweenLights;
            betweenLights = Math.max(SHORTEST_BETWEEN_LIGHTS, betweenLights * FASTER);
        });
    }

    private Predicate<Light> isBehind(Walker walker) {
        var before = trail.at(3);
        double ahead = yaw(walker.x() - before.x(), walker.z() - before.z());
        return light -> {
            double way = yaw(light.x() - walker.x(), light.z() - walker.z());
            return !out.contains(light.pos()) && distance(walker, light) > RIGHT_ABOVE
                    && between(walker.viewYaw(), way) > OUT_OF_VIEW && between(ahead, way) > OUT_OF_VIEW;
        };
    }

    private static double distance(Walker walker, Light light) {
        return Math.hypot(light.x() - walker.x(), light.z() - walker.z());
    }

    private boolean isLookingWhereTheyCameFrom(Walker walker) {
        var before = trail.at(4);
        return between(walker.viewYaw(), yaw(before.x() - walker.x(), before.z() - walker.z())) < OUT_OF_VIEW;
    }

    // The steps

    private void waitForTheFirstStep(Walker walker, List<Event> events) {
        if (time < WARNING) return;
        if (isLookingWhereTheyCameFrom(walker)) {
            if (time > GIVES_UP) over(Ending.WALKED_ON, events);
            return;
        }
        events.add(new Event.Whisper(1));
        phase = Phase.FOLLOWS;
        stopSoon();
    }

    private void follow(Walker walker, double moved, List<Event> events) {
        if (time == HINT) events.add(new Event.Whisper(2));
        boolean hurries = time >= COMES_UP;
        double before = gap;
        if (walker.moving()) {
            // Whoever walks backwards comes closer by themselves.
            gap = closer(Math.min(gap, gap + moved), hurries ? HURRIES_PER_TICK : CLOSER_PER_TICK);
            stopSoon();
            if (isHalfABeatLater(walker, moved)) step(events);
        } else if (hurries && gap > CLOSEST) {
            gap = closer(gap, HURRIES_PER_TICK);
            walked += before - gap;
            if (walked >= STRIDE || gap == CLOSEST) {
                walked = 0;
                step(events);
            }
        } else if (stepsLeft > 0 && --untilNextStep == 0) {
            stepsLeft--;
            untilNextStep = TICKS_PER_STEP;
            gap = closer(gap, 1);
            step(events);
        }
        if (time >= LAST_STEP && gap == CLOSEST) phase = Phase.STANDS;
    }

    /** When the player stops, it notices a little too late. */
    private void stopSoon() {
        stepsLeft = STEPS_AFTER_STOPPING;
        untilNextStep = TICKS_PER_STEP;
    }

    private static double closer(double gap, double blocks) {
        return Math.max(CLOSEST, gap - blocks);
    }

    private boolean isHalfABeatLater(Walker walker, double moved) {
        double before = walked;
        walked = walker.stepped() ? 0 : walked + Math.abs(moved);
        boolean isNow = before < STRIDE / 2 && walked >= STRIDE / 2;
        // Players who sneak make no steps that could be heard.
        if (walked >= STRIDE) walked -= STRIDE;
        return isNow;
    }

    private void step(List<Event> events) {
        var place = trail.at(gap);
        events.add(new Event.Step(place.x(), place.y(), place.z()));
    }

    /** It stays where it is, even when the player walks on. */
    private void stand(double moved) {
        gap = Math.max(CLOSEST, gap + moved);
        if (++ticksStood < TICKS_IT_STANDS) return;
        phase = Phase.LEAVES;
        for (int i = 1; i <= STEPS_WHEN_LEAVING; i++) route.add(trail.at(gap + i * STRIDE));
        untilNextStep = TICKS_PER_STEP;
    }

    private void goOn(List<Event> events) {
        if (--untilNextStep > 0) return;
        if (route.isEmpty()) {
            over(phase == Phase.PASSES ? Ending.STEPPED_ASIDE : Ending.WALKED_ON, events);
            return;
        }
        var place = route.remove();
        events.add(new Event.Step(place.x(), place.y(), place.z()));
        untilNextStep = route.isEmpty() ? TICKS_AFTER_IT_PASSED : TICKS_PER_STEP;
    }

    // What the player does about it

    private boolean isLookedAt(Walker walker) {
        var place = place();
        boolean isSeen = between(walker.viewYaw(), yaw(place.x() - walker.x(), place.z() - walker.z())) < LOOKED_AT
                && sight.isClear(place.x(), place.y(), place.z());
        ticksSeen = isSeen ? ticksSeen + 1 : 0;
        return ticksSeen >= TICKS_TO_NOTICE;
    }

    /** @return whether it passes from now on */
    private boolean isAside(Walker walker) {
        double left = whereTheyLeft(walker);
        boolean makesRoom = left >= 0 ? !walker.moving() || walker.sneaking() : walker.narrow() && !walker.moving() && walker.sneaking();
        ticksAside = makesRoom ? ticksAside + 1 : 0;
        if (ticksAside < TICKS_ASIDE) return false;
        pass(Math.max(0, left));
        return true;
    }

    /** @return how many blocks ago the player left their own way to the side, or -1 */
    private double whereTheyLeft(Walker walker) {
        double enough = walker.narrow() ? ASIDE_WHERE_IT_IS_NARROW : ASIDE - 0.05;
        double farthest = 0;
        double found = -1;
        for (double blocks = enough; blocks <= 5; blocks += 0.25) {
            var left = trail.at(blocks);
            var before = trail.at(blocks + 2);
            double dx = left.x() - before.x();
            double dz = left.z() - before.z();
            double length = Math.hypot(dx, dz);
            if (length < 1) continue;
            double x = walker.x() - left.x();
            double z = walker.z() - left.z();
            double aside = Math.abs(x * dz - z * dx) / length;
            double ahead = (x * dx + z * dz) / length;
            // Whoever only walks around a bend gets ahead, too.
            if (aside < enough || Math.abs(ahead) > aside * 1.2 || aside <= farthest) continue;
            farthest = aside;
            found = blocks;
        }
        return found;
    }

    private void pass(double left) {
        phase = Phase.PASSES;
        for (double blocks = gap - STRIDE; blocks > left; blocks -= STRIDE) route.add(trail.at(blocks));
        var last = trail.at(left);
        var before = trail.at(left + 2);
        double length = Math.max(0.1, Math.hypot(last.x() - before.x(), last.z() - before.z()));
        for (double ahead = 0; ahead <= WAY_AHEAD; ahead += STRIDE) {
            route.add(new Trail.Place(last.x() + (last.x() - before.x()) / length * ahead, last.y(), last.z() + (last.z() - before.z()) / length * ahead));
        }
        untilNextStep = TICKS_PER_STEP;
    }

    // Directions

    static double yaw(double dx, double dz) {
        return Math.toDegrees(Math.atan2(-dx, dz));
    }

    private static double between(double yaw, double other) {
        double turn = Math.abs(yaw - other) % 360;
        return Math.min(turn, 360 - turn);
    }
}

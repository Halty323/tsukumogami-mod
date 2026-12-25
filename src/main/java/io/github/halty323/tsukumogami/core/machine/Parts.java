package io.github.halty323.tsukumogami.core.machine;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Everything that a sentence can be made of, in the order of the dropdowns. All combinations work. */
public final class Parts {
    private static final int USUAL_NUMBER = 64;

    private static final List<Action> ACTIONS = Stream.<Action>concat(Stream.concat(Arrays.stream(Carrying.values()), PaperWork.ALL.stream()),
            Arrays.stream(SpiritWork.values())).toList();
    private static final List<Condition> CONDITIONS = List.of(
            new Condition.Always(), new Condition.Fewer(USUAL_NUMBER), new Condition.More(USUAL_NUMBER),
            new Condition.When("day", Condition.Moment::day), new Condition.When("night", moment -> !moment.day()),
            new Condition.When("rain", Condition.Moment::rain),
            new Condition.When("redstone_on", Condition.Moment::redstone), new Condition.When("redstone_off", moment -> !moment.redstone()));

    private Parts() {}

    public static List<Action> actions() {
        return ACTIONS;
    }

    public static List<Target> targetsFor(Action action) {
        return action.targets();
    }

    public static List<Condition> conditions() {
        return CONDITIONS;
    }

    public static Optional<Action> action(String id) {
        return find(ACTIONS, id);
    }

    public static Optional<Target> target(Action action, String id) {
        return find(targetsFor(action), id);
    }

    public static Optional<Condition> condition(String id) {
        return find(CONDITIONS, id);
    }

    private static <P extends Part<P>> Optional<P> find(List<P> parts, String id) {
        return parts.stream().filter(part -> part.id().equals(id)).findFirst();
    }
}

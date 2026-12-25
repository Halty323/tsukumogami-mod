package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.machine.Condition.Moment;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * What stands on a plaque: do what, with what, and when.
 *
 * @param conditions all of them have to be true
 */
public record Sentence(Action action, Target target, List<Condition> conditions) {
    public static final int MOST_CONDITIONS = 3;

    public Sentence {
        conditions = List.copyOf(conditions);
    }

    /** What stands on a new plaque. Empty if there is nothing that it could ask for here. */
    public static Optional<Sentence> usual(Hanging where) {
        return Parts.actions().stream().filter(action -> action.fits(where)).filter(action -> where == Hanging.STAND || action != Carrying.SORT)
                .findFirst().map(action -> new Sentence(action, Parts.targetsFor(action).get(where == Hanging.STAND ? 0 : 1),
                        List.of(Parts.conditions().getFirst())));
    }

    /** Whether it's made of parts that belong together, with sensible numbers. */
    public boolean isAllowed() {
        return !conditions.isEmpty() && conditions.size() <= MOST_CONDITIONS
                && Parts.targetsFor(action).stream().anyMatch(target -> target.id().equals(this.target.id()))
                && Stream.concat(target.fields().stream(), conditions.stream().flatMap(condition -> condition.fields().stream()))
                        .allMatch(Field::isAllowed);
    }

    public boolean fits(Hanging where) {
        return action.fits(where);
    }

    public boolean holds(Moment moment) {
        return conditions.stream().allMatch(condition -> condition.holds(moment));
    }

    public int fewerThan() {
        return conditions.stream().mapToInt(Condition::fewerThan).min().orElse(Integer.MAX_VALUE);
    }

    public int moreThan() {
        return conditions.stream().mapToInt(Condition::moreThan).max().orElse(-1);
    }

    /** Whether the number of things that are here fits. */
    public boolean countHolds(int count) {
        return count > moreThan() && count < fewerThan();
    }

    /** Why it can never do anything, no matter where it hangs. */
    public Optional<Problem> problem() {
        if (target.isEmpty()) return Optional.of(Problem.NOTHING_CHOSEN);
        boolean isEver = (long) fewerThan() - moreThan() > 1 && Stream.of(false, true).anyMatch(day -> Stream.of(false, true)
                .anyMatch(rain -> Stream.of(false, true).anyMatch(redstone -> holds(new Moment(day, rain, redstone)))));
        return isEver ? Optional.empty() : Optional.of(Problem.NEVER);
    }
}

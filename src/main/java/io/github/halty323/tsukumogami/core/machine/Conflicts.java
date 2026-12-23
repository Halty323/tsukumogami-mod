package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Condition.Moment;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Finds plaques that can't do what they say, so that the player learns why. */
public final class Conflicts {
    /** What an item is called that nobody has mentioned. */
    private static final String ANY = "";
    private static final List<Moment> MOMENTS = IntStream.range(0, 8)
            .mapToObj(i -> new Moment((i & 1) != 0, (i & 2) != 0, (i & 4) != 0)).toList();

    private Conflicts() {}

    /**
     * @param spirits which kinds sit on a stand here
     * @param groupOf the group of an item
     */
    public static Optional<Problem> of(Plaque plaque, Hanging where, Collection<Plaque> all, Set<SpiritKind> spirits, Function<String, String> groupOf) {
        var sentence = plaque.sentence();
        if (!sentence.fits(where)) return Optional.of(Problem.WRONG_PLACE);
        if (sentence.action().needs().filter(kind -> !spirits.contains(kind)).isPresent()) return Optional.of(Problem.WRONG_SPIRIT);
        var problem = sentence.problem();
        if (problem.isPresent()) return problem;
        for (var other : all) {
            if (other.id() == plaque.id() || other.sentence().problem().isPresent() || !doMeet(plaque, other, groupOf)) continue;
            var action = other.sentence().action();
            if (action == Carrying.LEAVE && sentence.action() instanceof Carrying && sentence.action() != Carrying.LEAVE
                    && (other.isOnTheStand() || other.chest() == plaque.chest())) return Optional.of(Problem.LEFT_ALONE);
            if (other.chest() != plaque.chest()) continue;
            if (sentence.action() == Carrying.BRING && action == Carrying.TAKE && !leavesEnough(other, plaque)) return Optional.of(Problem.TAKEN_AWAY);
            if (sentence.action() == Carrying.TAKE && action == Carrying.BRING && !leavesEnough(plaque, other)) return Optional.of(Problem.BROUGHT_BACK);
        }
        return Optional.empty();
    }

    /** One plaque may fill up to 64, and another one take away what is more than that. */
    private static boolean leavesEnough(Plaque takes, Plaque brings) {
        return takes.sentence().moreThan() >= brings.sentence().fewerThan();
    }

    /** Whether both are about the same things at the same time. */
    private static boolean doMeet(Plaque a, Plaque b, Function<String, String> groupOf) {
        if (MOMENTS.stream().noneMatch(moment -> a.sentence().holds(moment) && b.sentence().holds(moment))) return false;
        var one = a.sentence().target();
        var other = b.sentence().target();
        return Stream.concat(Stream.concat(one.named().stream(), other.named().stream()).map(id -> new ItemKey(id, groupOf.apply(id), 0, 1)),
                Stream.concat(groups(one), groups(other)).map(group -> new ItemKey(ANY, group, 0, 1)))
                .anyMatch(item -> one.matches(item) && other.matches(item));
    }

    private static Stream<String> groups(Target target) {
        return target instanceof Target.Group group ? Stream.of(group.group()) : Stream.of(ANY);
    }
}

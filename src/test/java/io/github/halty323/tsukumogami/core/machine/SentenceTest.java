package io.github.halty323.tsukumogami.core.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Condition.Moment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SentenceTest {
    private static final Moment NOW = new Moment(true, false, false);

    private static Condition when(String id) {
        return Parts.condition(id).orElseThrow();
    }

    private static Sentence sentence(Target target, Condition... conditions) {
        return new Sentence(Carrying.BRING, target, List.of(conditions));
    }

    @Test void everyPartHasItsOwnId() {
        var lists = new ArrayList<List<? extends Part<?>>>(List.of(Parts.actions(), Parts.conditions()));
        for (var action : Parts.actions()) lists.add(Parts.targetsFor(action));
        for (var parts : lists) {
            var ids = new HashSet<String>();
            for (var part : parts) assertTrue(ids.add(part.id()), part.id());
        }
    }

    /** The screen changes a part only by its fields. */
    @Test void fieldsFillAPart() {
        var parts = new ArrayList<Part<?>>(Parts.conditions());
        for (var action : Parts.actions()) {
            parts.add(action);
            parts.addAll(Parts.targetsFor(action));
        }
        for (var part : parts) {
            var fields = part.fields().stream().<Field>map(field -> switch (field) {
                case Field.Items items -> new Field.Items(items.row(), List.of("minecraft:diamond"));
                case Field.Number number -> new Field.Number(7);
                case Field.Choice choice -> new Field.Choice(choice.list(), "food");
            }).toList();
            assertEquals(fields, part.with(fields).fields(), part.id());
            assertEquals(part.id(), part.with(fields).id());
        }
    }

    @Test void everyPlaceOffersSomething() {
        for (var where : Hanging.values()) {
            assertTrue(Parts.actions().stream().anyMatch(action -> action.fits(where)), where.name());
        }
        for (var action : Parts.actions()) assertTrue(Arrays.stream(Hanging.values()).anyMatch(action::fits), action.id());
    }

    @Test void numbersHaveLimits() {
        assertTrue(sentence(Target.EVERYTHING, new Condition.Fewer(1), new Condition.More(9_999)).isAllowed());
        assertFalse(sentence(Target.EVERYTHING, new Condition.Fewer(0)).isAllowed());
        assertFalse(sentence(Target.EVERYTHING, new Condition.Fewer(10_000)).isAllowed());
        assertFalse(sentence(Target.EVERYTHING).isAllowed(), "no condition at all");
        assertFalse(sentence(Target.EVERYTHING, when("day"), when("day"), when("day"), when("day")).isAllowed(), "four conditions");
        assertTrue(sentence(new Target.These(IntStream.range(0, 9).mapToObj(String::valueOf).toList()), when("day")).isAllowed());
        assertFalse(sentence(new Target.These(IntStream.range(0, 10).mapToObj(String::valueOf).toList()), when("day")).isAllowed());
        assertFalse(sentence(new Target.These(List.of("a", "a")), when("day")).isAllowed(), "the same thing twice");
    }

    @Test void conditionsCountTogether() {
        var sentence = sentence(Target.EVERYTHING, new Condition.Fewer(64), new Condition.More(16), when("day"));
        assertTrue(sentence.countHolds(17));
        assertTrue(sentence.countHolds(63));
        assertFalse(sentence.countHolds(16));
        assertFalse(sentence.countHolds(64));
        assertTrue(sentence.holds(NOW));
        assertFalse(sentence.holds(new Moment(false, false, false)));
    }

    @Test void contradictionsAreFound() {
        assertEquals(Optional.empty(), sentence(Target.EVERYTHING, when("day"), when("rain"), when("redstone_on")).problem());
        assertEquals(Optional.of(Problem.NEVER), sentence(Target.EVERYTHING, when("day"), when("night")).problem());
        assertEquals(Optional.of(Problem.NEVER), sentence(Target.EVERYTHING, when("redstone_on"), when("redstone_off")).problem());
        assertEquals(Optional.of(Problem.NEVER), sentence(Target.EVERYTHING, new Condition.Fewer(5), new Condition.More(4)).problem());
        assertEquals(Optional.empty(), sentence(Target.EVERYTHING, new Condition.Fewer(6), new Condition.More(4)).problem());
        assertEquals(Optional.of(Problem.NOTHING_CHOSEN), sentence(new Target.These(List.of()), when("day")).problem());
    }

    // Two plaques

    private static Plaque plaque(int id, int chest, Action action, Target target, Condition... conditions) {
        return new Plaque(id, new Sentence(action, target, List.of(conditions)), chest, Set.of(), NOW);
    }

    private static Optional<Problem> conflict(Plaque plaque, Plaque other) {
        var where = plaque.isOnTheStand() ? Hanging.STAND : Hanging.CHEST;
        return Conflicts.of(plaque, where, List.of(plaque, other), Set.of(SpiritKind.BROOM), id -> id.equals("iron") ? "ore" : "food");
    }

    @Test void bothPlaquesWarnWhenTheyDisagree() {
        var iron = new Target.These(List.of("iron"));
        var bread = new Target.These(List.of("bread"));
        var brings = plaque(1, 7, Carrying.BRING, iron, when("always"));
        assertEquals(Optional.of(Problem.TAKEN_AWAY), conflict(brings, plaque(2, 7, Carrying.TAKE, Target.EVERYTHING, when("day"))));
        assertEquals(Optional.of(Problem.TAKEN_AWAY), conflict(brings, plaque(2, 7, Carrying.TAKE, new Target.Group("ore"), when("day"))));
        assertEquals(Optional.of(Problem.BROUGHT_BACK), conflict(plaque(2, 7, Carrying.TAKE, new Target.Except(List.of("bread")), when("day")), brings));
        assertEquals(Optional.empty(), conflict(brings, plaque(2, 7, Carrying.TAKE, bread, when("always"))));
        assertEquals(Optional.empty(), conflict(brings, plaque(2, 7, Carrying.TAKE, new Target.Except(List.of("iron")), when("always"))));
        assertEquals(Optional.empty(), conflict(brings, plaque(2, 8, Carrying.TAKE, iron, when("always"))), "another chest");
        assertEquals(Optional.empty(), conflict(plaque(1, 7, Carrying.BRING, iron, when("night")), plaque(2, 7, Carrying.TAKE, iron, when("day"))));
        assertEquals(Optional.empty(), conflict(plaque(1, 7, Carrying.BRING, iron, new Condition.Fewer(64)),
                plaque(2, 7, Carrying.TAKE, iron, new Condition.More(64))), "together they keep 64");
        assertEquals(Optional.of(Problem.LEFT_ALONE), conflict(brings, plaque(2, Plaque.ON_THE_STAND, Carrying.LEAVE, iron, when("always"))));
    }

    @Test void saysWhatIsMissing() {
        var sorts = plaque(1, 7, Carrying.SORT, Target.EVERYTHING, when("always"));
        assertEquals(Optional.of(Problem.WRONG_SPIRIT), Conflicts.of(sorts, Hanging.CHEST, List.of(sorts), Set.of(SpiritKind.LUTE), id -> ""));
        assertEquals(Optional.of(Problem.WRONG_PLACE), Conflicts.of(sorts, Hanging.MACHINE, List.of(sorts), Set.of(SpiritKind.BROOM), id -> ""));
        assertEquals(Optional.empty(), Conflicts.of(sorts, Hanging.CHEST, List.of(sorts), Set.of(SpiritKind.BROOM), id -> ""));
    }
}

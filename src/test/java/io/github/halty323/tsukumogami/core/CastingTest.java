package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.BodyType.*;
import static io.github.halty323.tsukumogami.core.Spirits.spirit;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class CastingTest {
    private final Random rng = new Random(1);

    private static Actor actor(BodyType body) {
        return new Actor(spirit(), body, true);
    }

    private static Role role(BodyType body) {
        return new Role(Optional.empty(), Optional.of(body));
    }

    private static Role role(SpiritKind kind) {
        return new Role(Optional.of(kind), Optional.empty());
    }

    @Test void everyRoleGetsItsOwnSpirit() {
        assertEquals(Optional.empty(), Casting.cast(List.of(role(HELMET), Role.ANYONE), List.of(actor(HELMET)), all -> true, rng));
    }

    @Test void findsTheOnlyPossibleCast() {
        for (int i = 0; i < 50; i++) {
            var cast = Casting.cast(List.of(Role.ANYONE, role(HELMET)), List.of(actor(HELMET), actor(BOOTS)), all -> true, rng);
            assertEquals(List.of(BOOTS, HELMET), cast.orElseThrow().stream().map(Actor::body).toList());
        }
    }

    @Test void copiesOfOneSpiritCanTalkToEachOther() {
        assertTrue(Casting.cast(List.of(Role.ANYONE, Role.ANYONE), List.of(actor(HELMET), actor(HELMET)), all -> true, rng).isPresent());
    }

    @Test void aRoleCanAskForTheNatureOfTheSpirit() {
        var broom = new Actor(spirit(SpiritKind.BROOM), HELMET, true);
        var cast = Casting.cast(List.of(role(SpiritKind.BROOM)), List.of(actor(HELMET), broom), all -> true, rng);
        assertEquals(Optional.of(List.of(broom)), cast);
    }

    @Test void everyoneGetsAChance() {
        var first = new HashSet<BodyType>();
        for (int i = 0; i < 100; i++) {
            first.add(Casting.cast(List.of(Role.ANYONE), List.of(actor(HELMET), actor(BOOTS), actor(SWORD)), all -> true, rng)
                    .orElseThrow().getFirst().body());
        }
        assertEquals(3, first.size());
    }
}

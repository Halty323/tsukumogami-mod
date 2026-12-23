package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.EnumSet;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DuetTest {
    @Test void all15PairsHaveADuet() {
        var found = EnumSet.noneOf(Duet.class);
        for (var one : SpiritKind.relics()) {
            for (var other : SpiritKind.relics()) {
                assertEquals(one != other, Duet.of(one, other).isPresent(), one + " and " + other);
                assertEquals(Duet.of(one, other), Duet.of(other, one));
                Duet.of(one, other).ifPresent(found::add);
            }
        }
        assertEquals(15, found.size());
        assertEquals(Optional.empty(), Duet.of(SpiritKind.LANTERN, SpiritKind.BOOK));
    }

    @Test void inseparableSpiritsGoOneLevelHigher() {
        for (int level = 1; level < 6; level++) assertTrue(Duet.strength(level) < Duet.strength(level + 1));
        assertEquals(1, Duet.strength(3));
        assertEquals(Duet.strength(6), Duet.strength(7));
    }
}

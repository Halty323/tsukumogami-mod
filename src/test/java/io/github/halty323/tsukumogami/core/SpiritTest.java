package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.Spirits.spirit;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SpiritTest {
    @Test void moodIsClamped() {
        assertEquals(100, spirit().withMood(250).mood());
        assertEquals(-100, spirit().withMood(-250).mood());
    }

    @Test void keepsOnlyTheNewestTwentyMemories() {
        Spirit s = spirit();
        for (int i = 0; i < 25; i++) s = s.remember(new Memory(MemoryType.LONG_TRIP, "trip" + i, i));
        assertEquals(20, s.memories().size());
        assertEquals("trip5", s.memories().getFirst().detail());
        assertEquals("trip24", s.memories().getLast().detail());
    }

    @Test void changingTheSourceListDoesNotChangeTheSpirit() {
        var source = new ArrayList<Memory>();
        var s = new Spirit(new UUID(1, 2), SpiritKind.BROOM, "Test", Temperament.VAIN, Quirk.HATES_RAIN, 0, 0, source, Look.EMPTY, 0, 0);
        source.add(new Memory(MemoryType.LONG_TRIP, "x", 0));
        assertEquals(List.of(), s.memories());
    }

    @Test void sameSeedGivesSameSpirit() {
        assertEquals(SpiritFactory.create(SpiritKind.LANTERN, 0, new Random(7)),
                SpiritFactory.create(SpiritKind.LANTERN, 0, new Random(7)));
    }

    @Test void newSpiritStartsNeutralAndCarriedNow() {
        Spirit s = SpiritFactory.create(SpiritKind.BROOM, 500, new Random(7));
        assertEquals(SpiritKind.BROOM, s.kind());
        assertEquals(0, s.mood());
        assertEquals(500, s.lastCarried());
        assertTrue(s.name().startsWith("PLACEHOLDER"));
    }

    @Test void changesKeepTheFace() {
        var face = new Look(Map.of(LookLayer.EYES, new Look.Part("one", 0xFF0000)));
        var s = spirit().withFace(face);
        assertEquals(face, s.withMood(5).withLastCarried(9).remember(new Memory(MemoryType.LONG_TRIP, "x", 0)).face());
    }
}

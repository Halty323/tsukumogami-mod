package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.LookLayer.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LookBookTest {
    private static LookBook.Options options(String... styles) {
        return new LookBook.Options(List.of(styles), List.of(1, 2, 3), false);
    }

    private static final LookBook BOOK = new LookBook(
            Map.of(SpiritKind.LANTERN, new LookBook.Item(Map.of(BODY, options("round", "tall"), PATTERN, options("bands")), Map.of())),
            Map.of(EYES, options("one", "two"), WISP, options("flame")));

    @Test void bodyHasOnlyItemLayersAndFaceOnlySpiritLayers() {
        var rng = new Random(1);
        assertEquals(Set.of(BODY, PATTERN), BOOK.randomBody(SpiritKind.LANTERN, rng).parts().keySet());
        assertEquals(Set.of(EYES, WISP), BOOK.randomFace(rng).parts().keySet());
    }

    @Test void sameSeedGivesSameLook() {
        assertEquals(BOOK.randomFace(new Random(4)), BOOK.randomFace(new Random(4)));
    }

    @Test void everyStyleAndColorTurnsUp() {
        var rng = new Random(2);
        var seen = new HashSet<Look.Part>();
        for (int i = 0; i < 500; i++) seen.add(BOOK.randomFace(rng).parts().get(EYES));
        assertEquals(2 * 3, seen.size());
    }

    @Test void settingsMayNotPutAFaceLayerOnAnItem() {
        var eyesOnItem = new LookBook.Item(Map.of(BODY, options("round"), EYES, options("one")), Map.of());
        assertThrows(IllegalArgumentException.class,
                () -> new LookBook(Map.of(SpiritKind.LANTERN, eyesOnItem), Map.of()));
    }

    private static final LookBook SHAPED = new LookBook(
            Map.of(SpiritKind.LANTERN, new LookBook.Item(Map.of(
                    BODY, options("round", "tall"),
                    FRAME, new LookBook.Options(List.of("caps"), List.of(7), true)), Map.of())),
            Map.of(EYES, options("one"), CHARM, options("none", "bell")));

    private static Look look(LookLayer layer, String style) {
        return new Look(Map.of(layer, new Look.Part(style, 5)));
    }

    @Test void picturesFollowTheDrawingOrderAndTheBodyShape() {
        var face = new Look(Map.of(CHARM, new Look.Part("bell", 9), EYES, new Look.Part("one", 8)));
        assertEquals(List.of(
                new LookBook.Picture(BODY, "tall", 5),
                new LookBook.Picture(FRAME, "caps_tall", 7),
                new LookBook.Picture(EYES, "one", 8),
                new LookBook.Picture(CHARM, "bell", 9)),
                SHAPED.pictures(SpiritKind.LANTERN, look(BODY, "tall"), face));
    }

    @Test void anItemWithoutALookShowsTheFirstBodyAndNoFace() {
        assertEquals(List.of(new LookBook.Picture(BODY, "round", 1), new LookBook.Picture(FRAME, "caps_round", 7)),
                SHAPED.pictures(SpiritKind.LANTERN, Look.EMPTY, Look.EMPTY));
    }

    @Test void aRemovedStyleBecomesTheFirstOneInTheSameColor() {
        var pictures = SHAPED.pictures(SpiritKind.LANTERN, look(BODY, "deleted"), look(EYES, "deleted"));
        assertTrue(pictures.contains(new LookBook.Picture(BODY, "round", 5)), pictures.toString());
        assertTrue(pictures.contains(new LookBook.Picture(FRAME, "caps_round", 7)), pictures.toString());
        assertTrue(pictures.contains(new LookBook.Picture(EYES, "one", 5)), pictures.toString());
    }

    @Test void noneDrawsNothing() {
        var pictures = SHAPED.pictures(SpiritKind.LANTERN, Look.EMPTY, look(CHARM, "none"));
        assertTrue(pictures.stream().noneMatch(picture -> picture.layer() == CHARM));
    }
}

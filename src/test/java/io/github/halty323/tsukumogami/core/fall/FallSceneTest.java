package io.github.halty323.tsukumogami.core.fall;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.halty323.tsukumogami.core.fall.FallScene.Stone;
import io.github.halty323.tsukumogami.core.fall.FallTimeline.Moment;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class FallSceneTest {
    private static final List<String> HEARD = List.of("One", "Two", "Three", "Four", "Five", "Six");
    private static final FallTimeline FIRST = FallTimeline.first(90, 7, HEARD);

    private static List<FallScene.Place> wall(FallScene scene) {
        return IntStream.range(0, 400).mapToObj(layer -> scene.place(layer, layer % 4, layer % 2)).toList();
    }

    @Test
    void theSameSeedBuildsTheSameWalls() {
        assertEquals(wall(new FallScene(FIRST, 7)), wall(new FallScene(FIRST, 7)));
        assertNotEquals(wall(new FallScene(FIRST, 7)), wall(new FallScene(FIRST, 8)));
    }

    @Test
    void itBeginsAsTheWellThatThePlayerKnows() {
        var scene = new FallScene(FIRST, 7);
        for (int layer = -10; layer < 12; layer++) {
            assertEquals(2, scene.columns(layer), "at " + layer);
            assertTrue(scene.hasRung(layer), "at " + layer);
            for (int side = 0; side < 4; side++) assertNotEquals(Stone.WOOD, scene.place(layer, side, 0).stone());
        }
    }

    @Test
    void thingsComeFromBelowAndAreInFrontOfTheEyesAtTheirTick() {
        for (var fall : List.of(FIRST, FallTimeline.first(20, 3, HEARD), FallTimeline.later(5))) {
            var scene = new FallScene(fall, 7);
            assertTrue(scene.passings().size() >= 3);
            for (var each : scene.passings()) {
                assertEquals(0, scene.height(each, each.tick()), 0.6);
                assertTrue(scene.height(each, each.tick() - 20) < -1);
                assertTrue(scene.height(each, Math.min(each.tick() + 20, fall.stop())) > 0.5);
                assertTrue(scene.height(each, scene.appears(each)) <= -FallScene.SHINES + 1.5, "It's suddenly there: " + each);
            }
        }
    }

    @Test
    void whispersPassCloseByAndAreNeverSuddenlyThere() {
        var scene = new FallScene(FIRST, 7);
        assertEquals(12, scene.whispers().size());
        for (var each : scene.whispers()) {
            assertTrue(each.distance() >= 2 && each.distance() <= 4);
            assertEquals(0, scene.strength(each, each.tick()), 0.001);
            assertEquals(0, scene.strength(each, each.tick() + FallScene.WHISPER_TICKS), 0.001);
            assertTrue(scene.strength(each, each.tick() + FallScene.WHISPER_TICKS / 2F) > 0.5);
            assertTrue(scene.height(each, each.tick()) < 0 && scene.height(each, each.tick() + FallScene.WHISPER_TICKS) > 2);
        }
    }

    @Test
    void theLargeOneIsOnlyThereWhenTheWallsAreGone() {
        var scene = new FallScene(FIRST, 7);
        for (int tick = 0; tick < FIRST.length(); tick++) {
            if (scene.giant(tick) > 0) assertEquals(Moment.GROANS, FIRST.moment(tick));
        }
        int last = FIRST.stop() - 1;
        assertTrue(scene.giant(last) > 0.5);
        assertTrue(scene.robeHeight(last) + FallScene.GIANT_HEIGHT > 5, "Its head comes last");
        var later = new FallScene(FallTimeline.later(5), 7);
        assertTrue(IntStream.range(0, 200).allMatch(tick -> later.giant(tick) == 0));
    }
}
